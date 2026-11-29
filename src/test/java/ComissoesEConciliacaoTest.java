import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class ComissoesEConciliacaoTest {
    @Rule public TemporaryFolder pasta = new TemporaryFolder();

    @Test
    public void conservaCalculoEHistoricoAoAprovarRecusarEReimportarComissao() throws Exception {
        Ambiente a = new Ambiente();
        int item = a.item();
        Path origem = a.csv("RDT.csv",
            "Contrato;Produtos;IdCliente;Cliente;ITEM_ID;Valor;MENSALIDADE\nC-01;TV;E1;Cliente fictício;"
                + item + ";95,00;120,00\n");
        var primeiro = a.importacao.importar(origem, a.admin).solicitacoes().getFirst();
        assertEquals("SEM_APROVACAO", primeiro.anterior());
        var comissao = ComissaoImportada.ler(primeiro.proposto());
        assertEquals(new BigDecimal("95.00"), comissao.valor());
        assertEquals(new BigDecimal("120.00"), comissao.mensalidade());
        assertTrue(a.importacao.importar(origem, a.admin).solicitacoes().isEmpty());
        assertTrue(ComissaoImportada.aprovada(a.dados.listarSolicitacoes(), 1, item).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> a.importacao.revisar(primeiro.id(), a.admin, true, "Próprio"));
        a.importacao.revisar(primeiro.id(), a.apoio, true, "Validado no analítico");
        assertTrue(a.importacao.importar(origem, a.admin).solicitacoes().isEmpty());

        var segunda = a.importacao.importar(a.comissao("ajuste.csv", item, "110,00"), a.admin).solicitacoes().getFirst();
        var terceira = a.importacao.importar(a.comissao("conferida.csv", item, "105,00"), a.admin).solicitacoes().getFirst();
        assertEquals(primeiro.id() + ":95.00", segunda.anterior());
        a.importacao.revisar(terceira.id(), a.apoio, true, "Valor correto");
        assertThrows(IllegalArgumentException.class, () -> a.importacao.revisar(segunda.id(), a.apoio, true, "Obsoleto"));
        a.importacao.revisar(segunda.id(), a.apoio, false, "Rejeitada");
        assertTrue(a.importacao.importar(origem, a.admin).solicitacoes().isEmpty());
        var reabertura = new RepositorioVendasExcel(a.base);
        var pedidos = reabertura.listarSolicitacoes();
        assertEquals(new BigDecimal("105.00"),
            ComissaoImportada.ler(ComissaoImportada.aprovada(pedidos, 1, item).orElseThrow().proposto()).valor());
        var recusa = pedidos.stream().filter(p -> p.id() == segunda.id()).findFirst().orElseThrow();
        assertEquals(a.apoio.getId(), recusa.decisao().responsavelId());
        assertEquals("Rejeitada", recusa.decisao().motivo());
        assertEquals(StatusSolicitacao.RECUSADA, recusa.status());
        assertEquals(new BigDecimal("89.00"), a.ciclo.comissoes(1, a.apoio).get(item).calculada().orElseThrow());
        assertEquals(new BigDecimal("200.00"), reabertura.listarVendas().getFirst().getItens().getFirst().getPrecoUnitario());
    }

    @Test
    public void separaEmpresasEEncaminhaVinculosAmbiguosAoRelatorio() throws Exception {
        Ambiente a = new Ambiente();
        int item = a.item();
        a.importacao.importar(a.csv("RDT.csv",
            "Contrato;Produtos;IdCliente;Cliente\nC-01;TV;E1;Cliente fictício\n"), a.admin);
        var vna = a.importacao.importar(a.csv("VNA.csv",
            "Contrato;Produtos;IdCliente;Cliente;ATIVO\nC-01;TV;E1;Cliente fictício;false\n"), a.apoio);
        assertTrue(vna.solicitacoes().isEmpty());
        assertTrue(vna.pendencias().getFirst().contains("conflito entre empresas"));
        assertTrue(a.dados.listarContratos().getFirst().isAtivo());

        var lote = a.importacao.importar(a.csv("conferencia.csv",
            "Contrato;Produtos;IdCliente;Cliente;ITEM_ID;COMISSAO\n"
                + "SEM-CLIENTE;TV;ERRADO;Cliente fictício;;\n"
                + "C-01;TV;E1;Cliente fictício;999;90,00\n"
                + "SEM-CONTRATO;TV;E1;Cliente fictício;" + item + ";80,00\n"
                + ";TV;E1;Cliente fictício;;\n"), a.admin);
        assertEquals(4, lote.pendencias().size());
        assertTrue(lote.solicitacoes().isEmpty());
        assertEquals(1, a.dados.listarContratos().size());
        assertEquals("RDT", a.dados.listarOrigensContratos().get(1));
    }

    @Test
    public void encaminhaValorSemItemEPreservaValorDoExportadorComoPreco() throws Exception {
        Ambiente a = new Ambiente();
        var entrada = a.csv("RDT.csv", "Contrato;Produtos;IdCliente;Cliente;Valor;ID_ITEM;ID_VENDA\n"
            + "NOVO;TV;E1;Cliente fictício;300,00;;\n"
            + "SISTEMA;TV;E1;Cliente fictício;210,00;1;1\n");
        var lote = a.importacao.importar(entrada, a.admin);
        assertEquals(2, lote.contratosCadastrados());
        assertEquals(1, lote.pendencias().size());
        assertTrue(lote.pendencias().getFirst().contains("NOVO"));
        assertTrue(lote.solicitacoes().isEmpty());
    }

    @Test
    public void pacoteEResponsavelDoContratoExigemEvidenciaAntesDeRevisarComissao() throws Exception {
        Ambiente a = new Ambiente();
        int item = a.item();
        a.dados.salvar(new Cliente(2, "E2", "Outro cliente", true));
        var arquivo = a.csv("VNA.csv", "Contrato;Produtos;IdCliente;Cliente;ITEM_ID;COMISSAO\n"
            + "C-01;TV;E2;Outro cliente;" + item + ";100,00\n");
        var titular = a.importacao.importar(arquivo, a.admin);
        assertEquals(SolicitacaoAlteracao.Campo.CLIENTE_ID, titular.solicitacoes().getFirst().campo());
        assertEquals(1, titular.solicitacoes().size());
        assertTrue(titular.pendencias().getFirst().contains("confirme o titular"));
        assertTrue(a.dados.listarOrigensContratos().isEmpty());

        var pacote = a.csv("RDT.csv", "Contrato;Produtos;IdCliente;Cliente;ITEM_ID;Valor\n"
            + "C-01;TV + VIRTUA;E1;Cliente fictício;" + item + ";100,00\n");
        var lote = a.importacao.importar(pacote, a.admin);
        assertTrue(lote.solicitacoes().isEmpty());
        assertTrue(lote.pendencias().getFirst().contains("pacote exige COMISSAO"));
    }

    @Test
    public void apuracaoFechadaPreservaFotografiaERecusaRegravacao() throws Exception {
        Ambiente a = new Ambiente();
        int item = a.item();
        a.ciclo.transicionar(1, item, StatusVenda.AGENDADA, a.apoio, "Agendada");
        a.ciclo.transicionar(1, item, StatusVenda.INSTALADA, a.apoio, "Instalada");
        var atual = a.ciclo.comissoes(1, a.apoio).get(item);
        var linhas = new ArrayList<>(List.of(
            new ApuracaoFechada.Linha(ApuracaoFechada.Tipo.VENDA, 1, item, a.vendedor.getId(), "TV",
                atual.calculada().orElseThrow(), atual.elegivel().orElseThrow(), new BigDecimal("89.00"))));
        var mudancas = new ServicoMudancaTecnologia(a.usuarios);
        var mudanca = mudancas.cadastrar(a.vendedor, a.vendedor.getId());
        var comissaoMudanca = new ApuradorComissoes().apurar(mudanca);
        linhas.add(new ApuracaoFechada.Linha(ApuracaoFechada.Tipo.MUDANCA_TECNOLOGIA, mudanca.getId(), null,
            a.vendedor.getId(), "Mudança de Tecnologia", comissaoMudanca.calculada().orElseThrow(),
            comissaoMudanca.elegivel().orElseThrow(), new BigDecimal("5.00")));
        var apuracao = new ApuracaoFechada(UUID.randomUUID(), LocalDate.of(2026, 10, 1),
            LocalDate.of(2026, 10, 31), LocalDateTime.of(2026, 11, 1, 15, 0), a.admin.getId(), "Administrador", linhas);
        a.dados.registrarApuracaoFechada(apuracao);
        linhas.clear();
        assertThrows(UnsupportedOperationException.class, () -> apuracao.linhas().clear());
        a.ciclo.cancelar(1, item, a.apoio, "Cancelamento posterior");
        a.dados.salvar(new Produto(1, "TV", "Produto renomeado", "TV", new BigDecimal("499"), "", false, true));
        var reabertura = new RepositorioVendasExcel(a.base);
        assertEquals(apuracao, reabertura.listarApuracoesFechadas().getFirst());
        assertEquals(new BigDecimal("94.00"), apuracao.totalApurado());
        assertTrue(a.ciclo.comissoes(1, a.apoio).get(item).elegivel().isEmpty());
        assertThrows(PersistenciaVendasException.class, () -> reabertura.registrarApuracaoFechada(apuracao));
        assertEquals(1, reabertura.listarApuracoesFechadas().size());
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

        Ambiente() {
            usuarios.salvar(admin);
            usuarios.salvar(apoio);
            usuarios.salvar(vendedor);
            dados.salvar(new Cliente(1, "E1", "Cliente fictício", true));
        }

        int item() {
            var vendas = new ServicoVendas(dados, usuarios);
            vendas.cadastrarContrato(vendedor, 1, "C-01");
            var produto = vendas.cadastrarProduto(admin, "TV", "TV", "TV", new BigDecimal("200.00"), "", false);
            Venda venda = vendas.criarRascunho(vendedor, 1, "C-01",
                List.of(new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE)));
            return vendas.confirmar(vendedor, venda.getId()).getItens().getFirst().getId();
        }

        Path csv(String nome, String conteudo) throws Exception {
            return Files.writeString(base.resolveSibling(nome), conteudo);
        }

        Path comissao(String nome, int item, String valor) throws Exception {
            return csv(nome, "NUMERO;CLIENTE_ID;ATIVO;ITEM_ID;COMISSAO\nC-01;1;true;" + item + ";" + valor + "\n");
        }
    }
}
