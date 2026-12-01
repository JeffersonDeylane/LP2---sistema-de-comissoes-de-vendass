import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lp2.processamento.PlanilhasIO;
import lp2.processamento.TabelaDados;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class ExemplosPreparacaoDadosTest {
    @Rule public TemporaryFolder pasta = new TemporaryFolder();

    private static final Path PASTA_EXEMPLOS = Path.of("dados", "exemplos");
    private static final Path ARQUIVO_BASE = PASTA_EXEMPLOS.resolve("BASE_GERAL_EXEMPLO.xlsx");

    @Test public void modeloDeEstadosImportaApenasNaCopiaDaBase() throws Exception {
        byte[] antes = Files.readAllBytes(ARQUIVO_BASE);
        Path copia = pasta.getRoot().toPath().resolve("base.xlsx");
        Files.copy(ARQUIVO_BASE, copia);
        var usuarios = new RepositorioUsuariosExcel(copia);
        Usuario apoio = new ServicoAutenticacao(usuarios).autenticar("exemplo.apoio", "Exemplo123!");
        var importacao = new ServicoImportacao(usuarios);
        Path modelo = PASTA_EXEMPLOS.resolve("ESTADOS_HISTORICOS_FICTICIOS.csv");
        assertEquals(2, importacao.importar(modelo, apoio, true).estadosIniciais());
        assertEquals(0, importacao.importar(modelo, apoio, true).estadosIniciais());
        var estados = new ServicoCancelamento(usuarios).consultar(1, apoio);
        assertEquals(StatusVenda.INSTALADA, estados.get(1));
        assertEquals(StatusVenda.AGENDADA, estados.get(2));
        assertArrayEquals(antes, Files.readAllBytes(ARQUIVO_BASE));
    }

    @Test public void administradorCadastraEConsultaVigenciaFicticiaNoTerminal() throws Exception {
        Path copia = pasta.getRoot().toPath().resolve("base.xlsx");
        Files.copy(ARQUIVO_BASE, copia);
        var entrada = System.in;
        var saida = System.out;
        var captura = new java.io.ByteArrayOutputStream();
        String comandos = "1\nexemplo.admin\nExemplo123!\n26\nVIRTUA\nPLANO DEMO SOLAR\n"
            + "SOLAR\nn\n32.00\n2026-01-01\n\n25\n0\n";
        try (var impressao = new java.io.PrintStream(captura, true, java.nio.charset.StandardCharsets.UTF_8)) {
            System.setIn(new java.io.ByteArrayInputStream(comandos.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            System.setOut(impressao);
            Main.main(new String[] {copia.toString(), copia.resolveSibling("vendas.xlsx").toString()});
        } finally {
            System.setIn(entrada);
            System.setOut(saida);
        }
        String texto = captura.toString(java.nio.charset.StandardCharsets.UTF_8);
        assertTrue(texto.contains("Vigência registrada"));
        assertEquals(2, texto.split("PLANO DEMO SOLAR", -1).length - 1);
        var linha = new RepositorioVendasExcel(copia).listarTabelaComissoes()
            .buscar(ParametrizacaoComissao.Grupo.VIRTUA, "PLANO DEMO SOLAR", java.time.LocalDate.of(2026, 11, 30))
            .orElseThrow();
        assertEquals("SOLAR", linha.getModalidade());
        assertEquals(new BigDecimal("32.00"), linha.getValor());
    }

    @Test public void baseExemploRecuperaContratoComVendaEDoisItens() throws Exception {
        byte[] antes = Files.readAllBytes(ARQUIVO_BASE);
        RepositorioVendasExcel repositorio = new RepositorioVendasExcel(ARQUIVO_BASE);
        assertEquals(1, repositorio.listarClientes().size());
        assertEquals(2, repositorio.listarProdutos().size());
        assertEquals(1, repositorio.listarContratos().size());
        assertEquals(1, repositorio.listarVendas().size());

        Contrato contrato = repositorio.listarContratos().get(0);
        Venda venda = repositorio.listarVendas().get(0);
        assertEquals("000001", contrato.getNumero());
        assertEquals(contrato.getId(), venda.getContratoId().intValue());
        assertEquals(contrato.getClienteId(), venda.getClienteId());
        assertEquals(2, venda.getVendedorId());
        assertEquals(EstadoVenda.CONFIRMADA, venda.getEstado());
        assertEquals(2, venda.getItens().size());
        assertEquals(List.of(1, 2), venda.getItens().stream().map(ItemVenda::getProdutoId).toList());
        assertEquals(new BigDecimal("150.00"), venda.getTotal());
        assertEquals(0, venda.getTotal().compareTo(venda.getItens().stream()
            .map(ItemVenda::getSubtotal).reduce(BigDecimal.ZERO, BigDecimal::add)));
        assertEquals("000001", new RepositorioVendasExcel(ARQUIVO_BASE)
            .listarContratos().get(0).getNumero());
        assertArrayEquals(antes, Files.readAllBytes(ARQUIVO_BASE));
    }

    @Test public void contasFicticiasAutenticamOsTresPerfisSemAlterarBase() throws Exception {
        byte[] antes = Files.readAllBytes(ARQUIVO_BASE);
        RepositorioUsuariosExcel repositorio = new RepositorioUsuariosExcel(ARQUIVO_BASE);
        ServicoAutenticacao autenticacao = new ServicoAutenticacao(repositorio);
        assertEquals(3, repositorio.listar().size());
        assertTrue(autenticacao.autenticar("exemplo.admin", "Exemplo123!") instanceof Administrador);
        Usuario vendedor = autenticacao.autenticar("exemplo.vendedor", "Exemplo123!");
        assertTrue(vendedor instanceof Vendedor);
        assertEquals(2, vendedor.getId());
        assertEquals("EX-002", ((Vendedor) vendedor).getMatricula());
        assertTrue(autenticacao.autenticar("exemplo.apoio", "Exemplo123!") instanceof Apoio);
        assertArrayEquals(antes, Files.readAllBytes(ARQUIVO_BASE));
        assertFalse(Files.exists(ARQUIVO_BASE.resolveSibling("BASE_GERAL_EXEMPLO.xlsx.bak")));
    }

    @Test public void entradasRepresentamContratoNovoEOutraSituacaoParaOExistente() throws Exception {
        byte[] antes = Files.readAllBytes(ARQUIVO_BASE);
        Contrato existente = new RepositorioVendasExcel(ARQUIVO_BASE).listarContratos().get(0);
        TabelaDados novos = PlanilhasIO.ler(PASTA_EXEMPLOS.resolve("CONTRATO_NOVO.csv"), null);
        TabelaDados divergentes = PlanilhasIO.ler(PASTA_EXEMPLOS.resolve("CONTRATO_DIVERGENTE.csv"), null);
        List<String> colunas = List.of("ID", "NUMERO", "CLIENTE_ID", "ATIVO");
        assertEquals(colunas, novos.colunas());
        assertEquals(colunas, divergentes.colunas());
        assertEquals(1, novos.linhas().size());
        assertEquals(1, divergentes.linhas().size());

        var novo = novos.linhas().get(0);
        assertEquals("2", novo.get("ID"));
        assertEquals("000002", novo.get("NUMERO"));
        assertNotEquals(existente.getNumero(), novo.get("NUMERO"));
        assertEquals(Integer.toString(existente.getClienteId()), novo.get("CLIENTE_ID"));
        assertEquals("true", novo.get("ATIVO"));

        var divergente = divergentes.linhas().get(0);
        assertEquals(Integer.toString(existente.getId()), divergente.get("ID"));
        assertEquals(existente.getNumero(), divergente.get("NUMERO"));
        assertEquals(Integer.toString(existente.getClienteId()), divergente.get("CLIENTE_ID"));
        assertTrue(existente.isAtivo());
        assertEquals("false", divergente.get("ATIVO"));
        assertArrayEquals(antes, Files.readAllBytes(ARQUIVO_BASE));
    }
}
