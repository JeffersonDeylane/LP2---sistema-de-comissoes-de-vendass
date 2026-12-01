import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class TabelaEFechamentoComissoesTest {
    @Rule public TemporaryFolder pasta = new TemporaryFolder();

    private static final LocalDate JAN = LocalDate.of(2026, 1, 10);
    private static final LocalDate JUL = LocalDate.of(2026, 7, 10);

    @Test
    public void tabelaCompletaPlanosCombosEVigenciasSemAlterarValoresConfirmados() {
        ItemVenda tv = item(1, "TV", "TV", 1);
        ItemVenda virtua = item(2, "VIRTUA", "600MB", 1);
        ItemVenda chip = item(3, "CHIP", "PÓS 60 GB", 1);
        ItemVenda fone = item(4, "FONE", "Fone", 1);
        ItemVenda mesh = item(5, "MESH", "Mesh", 2);
        var padrao = new CalculadoraComissao(TabelaComissoes.padrao());
        assertEquals(valor("79.90"), padrao.calcular(virtua, List.of(virtua), JAN));
        assertEquals(valor("30.00"), padrao.calcular(mesh, List.of(mesh), JAN));
        assertTrue(padrao.calcular(chip, List.of(chip), JAN).isEmpty());
        assertTrue(padrao.calcular(tv, List.of(tv, fone), JAN).isEmpty());
        assertEquals(valor("139.00"), padrao.calcular(tv, List.of(tv, virtua, fone), JAN));

        TabelaComissoes tabela = TabelaComissoes.padrao()
            .incluir(regra("CHIP-POS60", ParametrizacaoComissao.Grupo.CHIP, "PÓS 60 GB", "40.00", JAN, null))
            .incluir(regra("TV-FONE", ParametrizacaoComissao.Grupo.TV_COMBO, "TV + FONE", "95.00", JAN, null))
            .incluir(regra("VIRTUA-600-2026", ParametrizacaoComissao.Grupo.VIRTUA, "VIRTUA 600 MB", "85.00",
                LocalDate.of(2026, 6, 1), null));
        var calculadora = new CalculadoraComissao(tabela);
        assertEquals(valor("40.00"), calculadora.calcular(chip, List.of(chip), JAN));
        assertEquals(valor("95.00"), calculadora.calcular(tv, List.of(tv, fone), JAN));
        assertEquals(valor("89.00"), calculadora.calcular(tv, List.of(tv, chip), JAN));
        assertEquals(valor("79.90"), calculadora.calcular(virtua, List.of(virtua), JAN));
        assertEquals(valor("85.00"), calculadora.calcular(virtua, List.of(virtua), JUL));
        assertEquals(LocalDate.of(2026, 5, 31), tabela.linhas().stream()
            .filter(l -> l.getId().equals("VIRTUA-600")).findFirst().orElseThrow().getFim());
        assertTrue(calculadora.calcular(chip, List.of(chip), LocalDate.of(2025, 12, 31)).isEmpty());

        assertThrows(IllegalArgumentException.class, () -> tabela.incluir(regra("SOBREPOSTA",
            ParametrizacaoComissao.Grupo.CHIP, "pós 60 gb", "50.00", LocalDate.of(2025, 6, 1), JAN)));
        assertThrows(IllegalArgumentException.class, () -> regra("X", ParametrizacaoComissao.Grupo.FONE, "FONE",
            "1.001", JAN, null));
    }

    @Test
    public void comissaoAprovadaPrevaleceSobreCalculadaSemDispensarElegibilidade() {
        ItemVenda tv = item(1, "TV", "TV", 1);
        ItemVenda chip = item(2, "CHIP", "Sem tabela", 1);
        var apurador = new ApuradorComissoes();
        var aprovada = apurador.apurar(tv, List.of(tv), StatusVenda.INSTALADA, JAN, Optional.of(new BigDecimal("95.00")));
        assertEquals(valor("89.00"), aprovada.calculada());
        assertEquals(ApuradorComissoes.Fonte.APROVADA, aprovada.fonte());
        assertEquals(valor("95.00"), aprovada.elegivel());
        assertTrue(apurador.apurar(tv, List.of(tv), StatusVenda.AGENDADA, JAN, Optional.of(new BigDecimal("95.00")))
            .elegivel().isEmpty());
        var semTabela = apurador.apurar(chip, List.of(chip), StatusVenda.INSTALADA, JAN, Optional.of(new BigDecimal("20.00")));
        assertTrue(semTabela.calculada().isEmpty());
        assertEquals(valor("20.00"), semTabela.elegivel());
        var semValor = apurador.apurar(chip, List.of(chip), StatusVenda.INSTALADA, JAN, Optional.empty());
        assertEquals(ApuradorComissoes.Fonte.SEM_VALOR, semValor.fonte());
        assertTrue(semValor.elegivel().isEmpty());
    }

    @Test
    public void tabelaPersistidaAlimentaConsultaESoAdministradorAltera() {
        Ambiente a = new Ambiente();
        int item = a.item("CHIP", "PÓS 60 GB");
        assertTrue(a.ciclo.comissoes(1, a.apoio).get(item).calculada().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> a.comissoes.registrarVigencia(a.apoio,
            ParametrizacaoComissao.Grupo.CHIP, "PÓS 60 GB", "", ParametrizacaoComissao.Base.FIXO,
            new BigDecimal("40"), TabelaComissoes.INICIO_PADRAO, null));
        a.comissoes.registrarVigencia(a.admin, ParametrizacaoComissao.Grupo.CHIP, "PÓS 60 GB", "Pós",
            ParametrizacaoComissao.Base.FIXO, new BigDecimal("40"), TabelaComissoes.INICIO_PADRAO, null);
        var reaberto = new ServicoCancelamento(new RepositorioUsuariosExcel(a.base));
        assertEquals(valor("40.00"), reaberto.comissoes(1, a.apoio).get(item).calculada());
        assertEquals(10, new RepositorioVendasExcel(a.base).listarTabelaComissoes().linhas().size());
        assertThrows(IllegalArgumentException.class, () -> a.comissoes.registrarVigencia(a.admin,
            ParametrizacaoComissao.Grupo.CHIP, "PÓS 60 GB", "Pós", ParametrizacaoComissao.Base.FIXO,
            new BigDecimal("45"), TabelaComissoes.INICIO_PADRAO, null));
    }

    @Test
    public void fechamentoAplicaPrecedenciaBloqueiaPendenciasENaoApuraDuasVezes() throws Exception {
        Ambiente a = new Ambiente();
        int tv = a.item("TV", "TV");
        LocalDate hoje = LocalDate.now();
        var mudanca = new ServicoMudancaTecnologia(a.usuarios).cadastrar(a.vendedor, a.vendedor.getId());
        assertThrows(IllegalArgumentException.class, () -> a.comissoes.previa(a.apoio, hoje, hoje));
        assertThrows(IllegalArgumentException.class, () -> a.comissoes.previa(a.admin, hoje, hoje.plusDays(1)));

        var antesDaInstalacao = a.comissoes.previa(a.admin, hoje, hoje);
        assertEquals(1, antesDaInstalacao.linhas().size());
        assertEquals(ApuracaoFechada.Tipo.MUDANCA_TECNOLOGIA, antesDaInstalacao.linhas().getFirst().tipo());

        a.ciclo.transicionar(1, tv, StatusVenda.AGENDADA, a.apoio, "Agendada");
        a.ciclo.transicionar(1, tv, StatusVenda.INSTALADA, a.apoio, "Instalada");
        Path csv = Files.writeString(a.base.resolveSibling("comissao.csv"),
            "NUMERO;CLIENTE_ID;ATIVO;ITEM_ID;COMISSAO\nC-01;1;true;" + tv + ";95,00\n");
        var pedido = a.importacao.importar(csv, a.admin).solicitacoes().getFirst();
        var pendente = a.comissoes.previa(a.admin, hoje, hoje);
        assertEquals(1, pendente.linhas().size());
        assertTrue(pendente.pendencias().getFirst().contains("revisão de comissão pendente"));

        a.importacao.revisar(pedido.id(), a.apoio, true, "Conferido no analítico");
        var previa = a.comissoes.previa(a.admin, hoje, hoje);
        assertEquals(2, previa.linhas().size());
        assertTrue(previa.pendencias().isEmpty());
        var linhaTv = previa.linhas().stream().filter(l -> l.tipo() == ApuracaoFechada.Tipo.VENDA).findFirst().orElseThrow();
        assertEquals(new BigDecimal("89.00"), linhaTv.calculada());
        assertEquals(new BigDecimal("95.00"), linhaTv.apurada());
        assertTrue(linhaTv.descricao().contains("aprovada"));
        assertEquals(new BigDecimal("100.00"), previa.total());

        assertThrows(IllegalArgumentException.class, () -> a.comissoes.fechar(a.apoio, hoje, hoje));
        ApuracaoFechada fechada = a.comissoes.fechar(a.admin, hoje, hoje);
        assertEquals(new BigDecimal("100.00"), fechada.totalApurado());
        assertEquals(a.admin.getId(), fechada.responsavelId());
        assertTrue(a.comissoes.previa(a.admin, hoje.minusDays(30), hoje).linhas().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> a.comissoes.fechar(a.admin, hoje.minusDays(30), hoje));
        assertThrows(PersistenciaVendasException.class, () -> new RepositorioVendasExcel(a.base).registrarApuracaoFechada(
            new ApuracaoFechada(java.util.UUID.randomUUID(), hoje, hoje, java.time.LocalDateTime.now(), a.admin.getId(),
                "Administrador", List.of(fechada.linhas().getFirst()))));

        a.ciclo.cancelar(1, tv, a.apoio, "Cancelado depois do fechamento");
        new ServicoMudancaTecnologia(a.usuarios).cancelar(a.apoio, mudanca.getId(), "Revertida");
        var reaberta = a.comissoes.listarApuracoes(a.apoio);
        assertEquals(List.of(fechada), reaberta);
        assertThrows(IllegalArgumentException.class, () -> a.comissoes.listarApuracoes(a.vendedor));
    }

    @Test
    public void secundarioInstaladoSemPrincipalFicaPendente() {
        Ambiente a = new Ambiente();
        int tv = a.item("TV", "TV");
        int virtua = a.item("VIRTUA", "VIRTUA 600 MB");
        LocalDate hoje = LocalDate.now();
        a.ciclo.transicionar(1, tv, StatusVenda.AGENDADA, a.apoio, "Agendada");
        a.ciclo.transicionar(1, tv, StatusVenda.INSTALADA, a.apoio, "Instalada");
        var previa = a.comissoes.previa(a.admin, hoje, hoje);
        assertTrue(previa.linhas().isEmpty());
        assertTrue(previa.pendencias().getFirst().contains("principal"));
        a.ciclo.transicionar(1, virtua, StatusVenda.AGENDADA, a.apoio, "Agendada");
        a.ciclo.transicionar(1, virtua, StatusVenda.INSTALADA, a.apoio, "Instalada");
        var completa = a.comissoes.previa(a.admin, hoje, hoje);
        assertEquals(List.of(new BigDecimal("119.00"), new BigDecimal("79.90")),
            completa.linhas().stream().map(ApuracaoFechada.Linha::apurada).toList());
    }

    private static ParametrizacaoComissao regra(String id, ParametrizacaoComissao.Grupo grupo, String chave,
                                                String valor, LocalDate inicio, LocalDate fim) {
        return new ParametrizacaoComissao(id, grupo, chave, "COMUM", ParametrizacaoComissao.Base.FIXO,
            new BigDecimal(valor), inicio, fim);
    }

    private static Optional<BigDecimal> valor(String decimal) {
        return Optional.of(new BigDecimal(decimal));
    }

    private static ItemVenda item(int id, String categoria, String nome, int quantidade) {
        Produto produto = new Produto(id, "P-" + id, nome, categoria, new BigDecimal("200.00"), "unidade", false, true);
        return ItemVenda.rascunho(id, id, BigDecimal.valueOf(quantidade)).confirmar(produto);
    }

    private final class Ambiente {
        final Path base = pasta.getRoot().toPath().resolve("base.xlsx");
        final RepositorioUsuariosExcel usuarios = new RepositorioUsuariosExcel(base);
        final RepositorioVendasExcel dados = new RepositorioVendasExcel(base);
        final Usuario admin = new Administrador(1, "Admin", "admin", "hash", true);
        final Usuario apoio = new Apoio(2, "Apoio", "apoio", "hash", true);
        final Usuario vendedor = new Vendedor(3, "Vend", "vend", "hash", true, "V-01");
        final ServicoImportacao importacao = new ServicoImportacao(usuarios);
        final ServicoCancelamento ciclo = new ServicoCancelamento(usuarios);
        final ServicoComissoes comissoes = new ServicoComissoes(usuarios);
        final ServicoVendas vendas = new ServicoVendas(dados, usuarios);
        int produtos;

        Ambiente() {
            usuarios.salvar(admin);
            usuarios.salvar(apoio);
            usuarios.salvar(vendedor);
            dados.salvar(new Cliente(1, "E1", "Cliente fictício", true));
            vendas.cadastrarContrato(vendedor, 1, "C-01");
        }

        int item(String categoria, String nome) {
            produtos++;
            var produto = vendas.cadastrarProduto(admin, "P-" + produtos, nome, categoria,
                new BigDecimal("200.00"), "", false);
            Venda venda = vendas.criarRascunho(vendedor, 1, "C-01",
                List.of(new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE)));
            return vendas.confirmar(vendedor, venda.getId()).getItens().getFirst().getId();
        }
    }
}
