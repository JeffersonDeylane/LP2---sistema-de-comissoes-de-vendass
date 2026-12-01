import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Tabela de comissões e fechamento operacional da apuração (RN06, RN08, RN10).
 *
 * <p>Regras do fechamento (DC08):
 * <ul>
 *   <li>somente Administrador ativo consulta a prévia e fecha; Apoio e ADM consultam apurações fechadas;</li>
 *   <li>competência do item de venda é a data em que ficou INSTALADA; da Mudança de Tecnologia, o cadastro;</li>
 *   <li>entra apenas o que está elegível no momento do fechamento, com o valor definido pela precedência (DC07);</li>
 *   <li>item ou operação que já está em outra apuração fechada nunca é apurado de novo, por isso períodos
 *       sobrepostos ou reprocessados só acrescentam o que ainda não foi apurado;</li>
 *   <li>itens com revisão de comissão pendente, sem valor ou com principal não instalado ficam como pendência;</li>
 *   <li>vendas avulsas, sem contrato, ficam fora da apuração operacional (P1-03).</li>
 * </ul>
 */
public final class ServicoComissoes {
    private final ServicoAutorizacao autorizacao;
    private final RepositorioVendasExcel repositorio;

    public ServicoComissoes(RepositorioUsuariosExcel usuarios) {
        this.autorizacao = new ServicoAutorizacao(usuarios);
        this.repositorio = new RepositorioVendasExcel(usuarios.caminhoBase());
    }

    public TabelaComissoes consultarTabela(Usuario usuario) {
        autorizacao.exigirContaAtiva(usuario);
        return repositorio.listarTabelaComissoes();
    }

    /** Cadastra uma vigência. A vigência aberta anterior da mesma chave é encerrada na véspera. */
    public ParametrizacaoComissao registrarVigencia(Usuario administrador, ParametrizacaoComissao.Grupo grupo,
            String chave, String modalidade, ParametrizacaoComissao.Base base, BigDecimal valor,
            LocalDate inicio, LocalDate fim) {
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            exigirAdministrador(administrador);
            String chaveNormalizada = ParametrizacaoComissao.normalizar(Validador.textoObrigatorio(chave, "Chave"));
            String id = grupo + "-" + chaveNormalizada.replaceAll("[^A-Z0-9*+]+", "-") + "-" + inicio;
            var nova = new ParametrizacaoComissao(id, grupo, chaveNormalizada, modalidade, base, valor, inicio, fim);
            repositorio.listarTabelaComissoes().incluir(nova);
            repositorio.atualizarTabelaComissoes(tabela -> tabela.incluir(nova));
            return nova;
        }
    }

    public List<ApuracaoFechada> listarApuracoes(Usuario usuario) {
        Usuario conta = autorizacao.exigirContaAtiva(usuario);
        if (!(conta instanceof Apoio) && !(conta instanceof Administrador)) {
            throw new IllegalArgumentException("Apenas Apoio ou Administrador consulta apurações fechadas.");
        }
        return repositorio.listarApuracoesFechadas();
    }

    public Previa previa(Usuario administrador, LocalDate inicio, LocalDate fim) {
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            exigirAdministrador(administrador);
            return montar(inicio, fim);
        }
    }

    /** Fecha o período e grava a fotografia imutável. Não registra pagamento. */
    public ApuracaoFechada fechar(Usuario administrador, LocalDate inicio, LocalDate fim) {
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            Usuario conta = exigirAdministrador(administrador);
            Previa previa = montar(inicio, fim);
            if (previa.linhas().isEmpty()) {
                throw new IllegalArgumentException("Nenhuma comissão elegível e ainda não apurada no período.");
            }
            var apuracao = new ApuracaoFechada(UUID.randomUUID(), inicio, fim, LocalDateTime.now(), conta.getId(),
                conta.getClass().getSimpleName(), previa.linhas());
            repositorio.registrarApuracaoFechada(apuracao);
            return apuracao;
        }
    }

    private Usuario exigirAdministrador(Usuario usuario) {
        Usuario conta = autorizacao.exigirContaAtiva(usuario);
        if (!(conta instanceof Administrador)) {
            throw new IllegalArgumentException("Apenas Administrador altera a tabela ou fecha apurações.");
        }
        return conta;
    }

    private Previa montar(LocalDate inicio, LocalDate fim) {
        Objects.requireNonNull(inicio, "Início do período obrigatório.");
        Objects.requireNonNull(fim, "Fim do período obrigatório.");
        if (fim.isBefore(inicio)) throw new IllegalArgumentException("O período termina antes de começar.");
        if (fim.isAfter(LocalDate.now())) throw new IllegalArgumentException("O período não pode terminar no futuro.");
        List<Venda> vendas = repositorio.listarVendas();
        List<RegistroHistorico> historico = repositorio.listarHistoricoCompleto();
        List<SolicitacaoAlteracao> pedidos = repositorio.listarSolicitacoes();
        TabelaComissoes tabela = repositorio.listarTabelaComissoes();
        Set<List<Object>> apurados = new HashSet<>();
        repositorio.listarApuracoesFechadas().forEach(a -> a.linhas().forEach(l -> apurados.add(ApuracaoFechada.chave(l))));
        List<ApuracaoFechada.Linha> linhas = new ArrayList<>();
        List<String> pendencias = new ArrayList<>();

        List<Venda> confirmadas = vendas.stream()
            .filter(v -> v.getEstado() == EstadoVenda.CONFIRMADA && v.getContratoId() != null)
            .sorted(Comparator.comparingInt(Venda::getId)).toList();
        Set<Integer> contratos = new java.util.TreeSet<>();
        confirmadas.forEach(v -> contratos.add(v.getContratoId()));
        for (int contratoId : contratos) {
            Map<Integer, StatusVenda> estados = ServicoCancelamento.estados(contratoId, vendas, historico);
            Map<Integer, ApuradorComissoes.Resultado> resultados =
                ServicoCancelamento.comissoes(contratoId, vendas, estados, pedidos, tabela);
            for (Venda venda : confirmadas) {
                if (venda.getContratoId().intValue() != contratoId) continue;
                for (ItemVenda item : venda.getItens()) {
                    if (estados.get(item.getId()) != StatusVenda.INSTALADA) continue;
                    LocalDate competencia = competencia(item, venda, historico);
                    if (competencia.isBefore(inicio) || competencia.isAfter(fim)) continue;
                    if (apurados.contains(List.of(ApuracaoFechada.Tipo.VENDA, item.getId()))) continue;
                    String rotulo = "Contrato " + contratoId + " item " + item.getId() + " (" + item.getNomeProduto() + ")";
                    if (revisaoPendente(pedidos, contratoId, item.getId())) {
                        pendencias.add(rotulo + ": revisão de comissão pendente.");
                        continue;
                    }
                    ApuradorComissoes.Resultado resultado = resultados.get(item.getId());
                    if (resultado.fonte() == ApuradorComissoes.Fonte.SEM_VALOR) {
                        pendencias.add(rotulo + ": sem regra vigente na tabela nem comissão aprovada.");
                        continue;
                    }
                    if (resultado.elegivel().isEmpty()) {
                        pendencias.add(rotulo + ": produto principal do contrato não está instalado.");
                        continue;
                    }
                    BigDecimal valor = resultado.elegivel().orElseThrow();
                    linhas.add(new ApuracaoFechada.Linha(ApuracaoFechada.Tipo.VENDA, venda.getId(), item.getId(),
                        venda.getVendedorId(), descricao(item, contratoId, competencia, resultado),
                        resultado.calculada().orElse(null), valor, valor));
                }
            }
        }

        ApuradorComissoes apurador = new ApuradorComissoes(tabela);
        for (MudancaTecnologia mudanca : repositorio.listarMudancas()) {
            LocalDate competencia = mudanca.getCadastradaEm().toLocalDate();
            if (competencia.isBefore(inicio) || competencia.isAfter(fim)
                    || apurados.contains(List.of(ApuracaoFechada.Tipo.MUDANCA_TECNOLOGIA, mudanca.getId()))) continue;
            ApuradorComissoes.Resultado resultado = apurador.apurar(mudanca);
            if (resultado.elegivel().isPresent()) {
                BigDecimal valor = resultado.elegivel().orElseThrow();
                linhas.add(new ApuracaoFechada.Linha(ApuracaoFechada.Tipo.MUDANCA_TECNOLOGIA, mudanca.getId(), null,
                    mudanca.getVendedorId(), "Mudança de Tecnologia | competência " + competencia,
                    resultado.calculada().orElse(null), valor, valor));
            } else if (mudanca.getStatus() != StatusVenda.CANCELADA) {
                pendencias.add("Mudança de Tecnologia " + mudanca.getId() + ": sem regra vigente na tabela.");
            }
        }
        return new Previa(inicio, fim, linhas, pendencias);
    }

    /** Data da última passagem para INSTALADA; sem histórico, a confirmação da venda já instalada. */
    static LocalDate competencia(ItemVenda item, Venda venda, List<RegistroHistorico> historico) {
        Optional<LocalDate> instalacao = historico.stream()
            .filter(e -> e.itemId() == item.getId() && e.novo() == StatusVenda.INSTALADA)
            .map(e -> e.dataHora().toLocalDate()).reduce((anterior, recente) -> recente);
        return instalacao.orElse(venda.getConfirmadaEm().toLocalDate());
    }

    private static boolean revisaoPendente(List<SolicitacaoAlteracao> pedidos, int contratoId, int itemId) {
        return pedidos.stream().anyMatch(p -> p.campo() == SolicitacaoAlteracao.Campo.COMISSAO_ITEM
            && p.contratoId() == contratoId && p.status() == StatusSolicitacao.PENDENTE
            && ComissaoImportada.ler(p.proposto()).itemId() == itemId);
    }

    private static String descricao(ItemVenda item, int contratoId, LocalDate competencia,
                                     ApuradorComissoes.Resultado resultado) {
        return item.getNomeProduto() + " | contrato " + contratoId + " | competência " + competencia
            + " | valor " + resultado.fonte().name().toLowerCase(Locale.ROOT);
    }

    public record Previa(LocalDate inicio, LocalDate fim, List<ApuracaoFechada.Linha> linhas, List<String> pendencias) {
        public Previa {
            linhas = List.copyOf(linhas);
            pendencias = List.copyOf(pendencias);
        }

        public BigDecimal total() {
            return linhas.stream().map(ApuracaoFechada.Linha::apurada).reduce(new BigDecimal("0.00"), BigDecimal::add);
        }
    }
}
