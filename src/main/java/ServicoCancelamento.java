import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class ServicoCancelamento {
    private final ServicoAutorizacao autorizacao;
    private final RepositorioVendasExcel repositorio;

    public ServicoCancelamento(RepositorioUsuariosExcel usuarios) {
        this.autorizacao = new ServicoAutorizacao(usuarios);
        this.repositorio = new RepositorioVendasExcel(usuarios.caminhoBase());
    }

    public GrupoCancelamento cancelar(Contrato contrato, ItemVenda item, Usuario responsavel, String motivo) {
        autorizacao.exigirResponsavelPorCancelamentoOuReativacao(responsavel);
        if (contrato == null || item == null) throw new IllegalArgumentException("Informe contrato e item.");
        return cancelar(contrato.getId(), item.getId(), responsavel, motivo);
    }

    public GrupoCancelamento cancelar(int contratoId, int itemId, Usuario responsavel, String motivo) {
        UUID grupo = UUID.randomUUID();
        List<RegistroHistorico> eventos = executar(contratoId, itemId, StatusVenda.CANCELADA,
            responsavel, motivo, grupo);
        return new GrupoCancelamento(grupo, contratoId, itemId,
            eventos.stream().map(RegistroHistorico::itemId).toList());
    }

    public void reativar(GrupoCancelamento grupo, Usuario responsavel) {
        autorizacao.exigirResponsavelPorCancelamentoOuReativacao(responsavel);
        if (grupo == null) throw new IllegalArgumentException("Informe o grupo de cancelamento.");
        executar(grupo.contratoId(), grupo.origemId(), StatusVenda.CADASTRADA, responsavel,
            "Reativação do grupo", grupo.id());
    }

    public void transicionar(int contratoId, int itemId, StatusVenda destino, Usuario responsavel, String motivo) {
        executar(contratoId, itemId, destino, responsavel, motivo,
            destino == StatusVenda.CANCELADA ? UUID.randomUUID() : null);
    }

    public Map<Integer, StatusVenda> consultar(int contratoId, Usuario responsavel) {
        autorizacao.exigirResponsavelPorCancelamentoOuReativacao(responsavel);
        Map<Integer, RegistroHistorico> ultimos = ultimos(repositorio.listarHistorico(contratoId));
        return itens(contratoId, repositorio.listarVendas()).stream()
            .collect(Collectors.toMap(ItemVenda::getId, item -> estado(item, ultimos.get(item.getId()))));
    }

    public List<RegistroHistorico> consultarHistorico(int contratoId, Usuario responsavel) {
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            autorizacao.exigirResponsavelPorCancelamentoOuReativacao(responsavel);
            Validador.inteiroPositivo(contratoId, "ID do contrato");
            if (repositorio.listarContratos().stream().noneMatch(contrato -> contrato.getId() == contratoId)) {
                throw new IllegalArgumentException("Contrato não encontrado.");
            }
            return repositorio.listarHistorico(contratoId);
        }
    }

    public java.util.Optional<StatusVenda> estadoContrato(int contratoId, Usuario responsavel) {
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            Map<Integer, StatusVenda> estados = consultar(contratoId, responsavel);
            return SeletorProdutoPrincipal.selecionar(itens(contratoId, repositorio.listarVendas()))
                .map(item -> estados.get(item.getId()));
        }
    }

    /** Comissão por item com tabela vigente na data da venda, precedência da aprovada e elegibilidade. */
    public Map<Integer, ApuradorComissoes.Resultado> comissoes(int contratoId, Usuario responsavel) {
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            Map<Integer, StatusVenda> estados = consultar(contratoId, responsavel);
            return comissoes(contratoId, repositorio.listarVendas(), estados,
                repositorio.listarSolicitacoes(), repositorio.listarTabelaComissoes());
        }
    }

    static Map<Integer, ApuradorComissoes.Resultado> comissoes(int contratoId, List<Venda> vendas,
            Map<Integer, StatusVenda> estados, List<SolicitacaoAlteracao> pedidos, TabelaComissoes tabela) {
        List<ItemVenda> itens = itens(contratoId, vendas);
        Map<Integer, java.time.LocalDate> datas = new java.util.HashMap<>();
        vendas.stream().filter(venda -> venda.getEstado() == EstadoVenda.CONFIRMADA
                && Integer.valueOf(contratoId).equals(venda.getContratoId()))
            .forEach(venda -> venda.getItens().forEach(item ->
                datas.put(item.getId(), venda.getConfirmadaEm().toLocalDate())));
        StatusVenda estadoPrincipal = SeletorProdutoPrincipal.selecionar(itens)
            .map(item -> estados.get(item.getId())).orElse(null);
        ApuradorComissoes apurador = new ApuradorComissoes(tabela);
        return itens.stream().collect(Collectors.toMap(ItemVenda::getId, item -> apurador.apurar(item, itens,
            estadoPrincipal == StatusVenda.INSTALADA ? estados.get(item.getId()) : null, datas.get(item.getId()),
            ComissaoImportada.aprovada(pedidos, contratoId, item.getId())
                .map(p -> ComissaoImportada.ler(p.proposto()).valor()))));
    }

    static Map<Integer, StatusVenda> estados(int contratoId, List<Venda> vendas, List<RegistroHistorico> historico) {
        Map<Integer, RegistroHistorico> ultimos = ultimos(historico.stream()
            .filter(evento -> evento.contratoId() == contratoId).toList());
        return itens(contratoId, vendas).stream()
            .collect(Collectors.toMap(ItemVenda::getId, item -> estado(item, ultimos.get(item.getId()))));
    }

    private List<RegistroHistorico> executar(int contratoId, int itemId, StatusVenda destino,
                                          Usuario responsavel, String motivo, UUID grupoEsperado) {
        autorizacao.exigirResponsavelPorCancelamentoOuReativacao(responsavel);
        String justificativa = Validador.textoObrigatorio(motivo, "Motivo");
        return repositorio.atualizarHistorico(contratoId, (vendas, historico) -> {
            autorizacao.exigirResponsavelPorCancelamentoOuReativacao(responsavel);
            return prepararTransicao(contratoId, itemId, destino, responsavel, justificativa,
                grupoEsperado, vendas, historico);
        });
    }

    static List<RegistroHistorico> prepararTransicao(int contratoId, int itemId, StatusVenda destino,
            Usuario responsavel, String justificativa, UUID grupoEsperado,
            List<Venda> vendas, List<RegistroHistorico> historico) {
        List<ItemVenda> itens = itens(contratoId, vendas);
        ItemVenda origem = itens.stream().filter(item -> item.getId() == itemId).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Item confirmado não pertence ao contrato."));
        Map<Integer, RegistroHistorico> ultimos = ultimos(historico);
        RegistroHistorico anterior = ultimos.get(itemId);
        StatusVenda atual = estado(origem, anterior);
        if (destino == null || !atual.permite(destino)) {
            throw new IllegalArgumentException("Transição inválida a partir de " + atual + ".");
        }
        UUID grupo = destino == StatusVenda.CADASTRADA
            ? (anterior == null ? UUID.randomUUID() : anterior.grupo()) : grupoEsperado;
        if (destino == StatusVenda.CADASTRADA && grupoEsperado != null && !grupoEsperado.equals(grupo)) {
            throw new IllegalArgumentException("O item já pertence a outro grupo de cancelamento.");
        }
        LocalDateTime agora = LocalDateTime.now();
        List<RegistroHistorico> eventos = new ArrayList<>();
        for (ItemVenda item : itens) {
            int id = item.getId();
            RegistroHistorico ultimo = ultimos.get(id);
            StatusVenda estadoItem = estado(item, ultimo);
            boolean cancelarJunto = destino == StatusVenda.CANCELADA && estadoItem != StatusVenda.CANCELADA
                && SeletorProdutoPrincipal.cancelaCom(origem, item);
            boolean reativarJunto = destino == StatusVenda.CADASTRADA && anterior != null && anterior.origemId() == itemId
                && estadoItem == StatusVenda.CANCELADA && grupo.equals(ultimo.grupo());
            if (id == itemId || cancelarJunto || reativarJunto) {
                eventos.add(new RegistroHistorico(contratoId, id, itemId, grupo, estadoItem, destino,
                    agora, responsavel.getId(), responsavel.getClass().getSimpleName(), justificativa));
            }
        }
        return eventos;
    }

    private static List<ItemVenda> itens(int contratoId, List<Venda> vendas) {
        return vendas.stream().filter(venda -> venda.getEstado() == EstadoVenda.CONFIRMADA
            && Integer.valueOf(contratoId).equals(venda.getContratoId()))
            .flatMap(venda -> venda.getItens().stream()).toList();
    }

    private static Map<Integer, RegistroHistorico> ultimos(List<RegistroHistorico> historico) {
        return historico.stream().collect(Collectors.toMap(RegistroHistorico::itemId,
            Function.identity(), (antigo, recente) -> recente));
    }

    private static StatusVenda estado(ItemVenda item, RegistroHistorico evento) {
        return evento == null ? item.getStatus() : evento.novo();
    }
}
