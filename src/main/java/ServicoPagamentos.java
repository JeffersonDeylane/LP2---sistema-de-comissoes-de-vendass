import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

public final class ServicoPagamentos {
    private final RepositorioUsuariosExcel usuarios;
    private final RepositorioVendasExcel dados;
    private final ServicoAutorizacao autorizacao;

    public ServicoPagamentos(RepositorioUsuariosExcel usuarios) {
        this.usuarios = usuarios;
        dados = new RepositorioVendasExcel(usuarios.caminhoBase());
        autorizacao = new ServicoAutorizacao(usuarios);
    }

    public List<PagamentoComissao> listar(Usuario responsavel) {
        Usuario conta = autorizacao.exigirContaAtiva(responsavel);
        return dados.listarPagamentos().stream().filter(registro -> !(conta instanceof Vendedor)
            || registro.vendedorId() == conta.getId()).toList();
    }

    public List<ComissaoDisponivel> disponiveis(Usuario responsavel) {
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            Usuario conta = autorizacao.exigirContaAtiva(responsavel);
            List<PagamentoComissao> pagamentos = dados.listarPagamentos();
            var estornados = pagamentos.stream().filter(registro -> registro.estornaId() != null)
                .map(PagamentoComissao::estornaId).collect(Collectors.toSet());
            var pagos = pagamentos.stream().filter(registro -> registro.estornaId() == null && !estornados.contains(registro.id()))
                .map(PagamentoComissao::chave).collect(Collectors.toSet());
            List<ComissaoDisponivel> resultado = new ArrayList<>();
            List<Venda> vendas = dados.listarVendas();
            List<SolicitacaoAlteracao> pedidos = dados.listarSolicitacoes();
            ApuradorComissoes apurador = new ApuradorComissoes(dados.listarTabelaComissoes());
            for (Venda venda : vendas) {
                if (venda.getEstado() != EstadoVenda.CONFIRMADA || venda.getContratoId() == null
                        || conta instanceof Vendedor && venda.getVendedorId() != conta.getId()) continue;
                List<ItemVenda> itens = vendas.stream().filter(outra -> outra.getEstado() == EstadoVenda.CONFIRMADA
                    && venda.getContratoId().equals(outra.getContratoId())).flatMap(outra -> outra.getItens().stream()).toList();
                var estados = itens.stream().collect(Collectors.toMap(ItemVenda::getId, ItemVenda::getStatus));
                dados.listarHistorico(venda.getContratoId()).forEach(evento -> estados.put(evento.itemId(), evento.novo()));
                boolean principalInstalado = SeletorProdutoPrincipal.selecionar(itens)
                    .map(item -> estados.get(item.getId()) == StatusVenda.INSTALADA).orElse(false);
                for (ItemVenda item : venda.getItens()) {
                    if (!principalInstalado || estados.get(item.getId()) != StatusVenda.INSTALADA) continue;
                    var aprovada = ComissaoImportada.aprovada(pedidos, venda.getContratoId(), item.getId())
                        .map(pedido -> ComissaoImportada.ler(pedido.proposto()).valor());
                    BigDecimal valor = apurador.apurar(item, itens, estados.get(item.getId()),
                        venda.getConfirmadaEm().toLocalDate(), aprovada).elegivel().orElse(null);
                    if (valor == null) continue;
                    var comissao = new ComissaoDisponivel(ApuracaoFechada.Tipo.VENDA, venda.getId(), item.getId(),
                        venda.getVendedorId(), item.getNomeProduto(), valor);
                    if (valor.signum() > 0 && !pagos.contains(comissao.chave())) resultado.add(comissao);
                }
            }
            for (MudancaTecnologia mudanca : new ServicoMudancaTecnologia(usuarios).listar(conta)) {
                apurador.apurar(mudanca).elegivel().filter(valor -> valor.signum() > 0).ifPresent(valor -> {
                    var comissao = new ComissaoDisponivel(ApuracaoFechada.Tipo.MUDANCA_TECNOLOGIA, mudanca.getId(), null,
                        mudanca.getVendedorId(), "Mudança de Tecnologia", valor);
                    if (!pagos.contains(comissao.chave())) resultado.add(comissao);
                });
            }
            return List.copyOf(resultado);
        }
    }

    public PagamentoComissao pagar(ApuracaoFechada.Tipo tipo, int operacaoId, Integer itemId,
                                   BigDecimal valor, Usuario responsavel, String motivo) {
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            Usuario conta = autorizacao.exigirContaAtiva(responsavel);
            var comissao = disponiveis(conta).stream().filter(registro -> registro.tipo() == tipo
                && registro.operacaoId() == operacaoId && java.util.Objects.equals(registro.itemId(), itemId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Comissão não elegível, já paga ou fora do escopo da conta."));
            if (valor == null || valor.compareTo(comissao.valor()) != 0) {
                throw new IllegalArgumentException("O pagamento deve corresponder ao valor integral disponível. Atualize a consulta.");
            }
            var pagamento = new PagamentoComissao(UUID.randomUUID(), tipo, operacaoId, itemId, comissao.vendedorId(),
                comissao.valor(), LocalDateTime.now(), conta.getId(), conta.getClass().getSimpleName(), motivo, null);
            dados.registrarPagamento(pagamento);
            return pagamento;
        }
    }

    public PagamentoComissao estornar(UUID pagamentoId, Usuario responsavel, String motivo) {
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            Usuario conta = autorizacao.exigirContaAtiva(responsavel);
            if (!(conta instanceof Administrador)) throw new IllegalArgumentException("Somente ADM pode autorizar estorno.");
            List<PagamentoComissao> registros = dados.listarPagamentos();
            var pagamento = registros.stream().filter(registro -> registro.id().equals(pagamentoId) && registro.estornaId() == null)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Pagamento não encontrado."));
            if (registros.stream().anyMatch(registro -> pagamentoId.equals(registro.estornaId()))) {
                throw new IllegalArgumentException("Pagamento já estornado.");
            }
            var estorno = new PagamentoComissao(UUID.randomUUID(), pagamento.tipo(), pagamento.operacaoId(), pagamento.itemId(),
                pagamento.vendedorId(), pagamento.valor(), LocalDateTime.now(), conta.getId(), conta.getClass().getSimpleName(), motivo, pagamento.id());
            dados.registrarPagamento(estorno);
            return estorno;
        }
    }

    public record ComissaoDisponivel(ApuracaoFechada.Tipo tipo, int operacaoId, Integer itemId,
                                     int vendedorId, String descricao, BigDecimal valor) {
        String chave() { return tipo + ":" + operacaoId + ":" + itemId; }
    }
}
