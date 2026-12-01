import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.List;
import java.util.function.Consumer;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

public class RepositorioVendasExcelTest {
    @Rule public TemporaryFolder pasta = new TemporaryFolder();
    private Path arquivo;
    private RepositorioUsuariosExcel usuarios;
    private RepositorioVendasExcel repositorio;
    private Usuario administrador;
    private Usuario apoio;
    private Usuario vendedor;
    private Venda venda;

    @Before public void prepararBase() throws Exception {
        arquivo = pasta.getRoot().toPath().resolve("base.xlsx");
        usuarios = new RepositorioUsuariosExcel(arquivo);
        repositorio = new RepositorioVendasExcel(arquivo);
        administrador = new Administrador(1, "Administrador", "admin", "hash admin", true);
        apoio = new Apoio(2, "Apoio", "apoio", "hash apoio", true);
        vendedor = new Vendedor(3, "Vendedor", "vendedor", "hash vendedor", true, "V03");
        usuarios.salvar(administrador);
        usuarios.salvar(apoio);
        usuarios.salvar(vendedor);
        ServicoVendas servico = new ServicoVendas(repositorio, usuarios);
        Cliente cliente = servico.cadastrarCliente(vendedor, "CLI-01", "Cliente fictício");
        servico.cadastrarContrato(vendedor, cliente.getId(), "RDT", "000123");
        Produto virtua = servico.cadastrarProduto(administrador, "VIRTUA", "VIRTUA 600 MB",
            "VIRTUA", new BigDecimal("100.00"), "", false);
        Produto tv = servico.cadastrarProduto(administrador, "TV", "TV", "TV",
            new BigDecimal("50.00"), "ponto", false);
        Venda rascunho = servico.criarRascunho(vendedor, cliente.getId(), "RDT", "000123", List.of(
            new ServicoVendas.ItemSolicitado(virtua.getId(), BigDecimal.ONE),
            new ServicoVendas.ItemSolicitado(tv.getId(), BigDecimal.valueOf(2))));
        venda = servico.confirmar(vendedor, rascunho.getId());
    }

    @Test public void gravacaoComercialPreservaUsuariosEAbasExtras() throws Exception {
        alterarPlanilha(planilha -> {
            var aba = planilha.createSheet("OBSERVACOES");
            aba.createRow(0).createCell(0).setCellValue("Anotação fictícia");
            var linha = aba.createRow(1);
            linha.setHeightInPoints(24);
            linha.createCell(0).setCellValue(12.5);
            linha.createCell(1).setCellFormula("A2*2");
            var estilo = planilha.createCellStyle();
            estilo.setDataFormat(planilha.createDataFormat().getFormat("0.00"));
            linha.getCell(0).setCellStyle(estilo);
        });
        byte[] anterior = Files.readAllBytes(arquivo);
        repositorio.salvar(new Cliente(2, "CLI-02", "Outro cliente", true));

        assertArrayEquals(anterior, Files.readAllBytes(backup()));
        var reaberto = new RepositorioUsuariosExcel(arquivo);
        assertEquals(3, reaberto.listar().size());
        Vendedor recuperado = (Vendedor) reaberto.listar().get(2);
        assertEquals("V03", recuperado.getMatricula());
        assertEquals("hash vendedor", recuperado.getSenhaHash());
        try (Workbook planilha = abrirPlanilha()) {
            var aba = planilha.getSheet("OBSERVACOES");
            assertEquals("Anotação fictícia", aba.getRow(0).getCell(0).getStringCellValue());
            assertEquals(12.5, aba.getRow(1).getCell(0).getNumericCellValue(), 0);
            assertEquals("A2*2", aba.getRow(1).getCell(1).getCellFormula());
            assertEquals("0.00", aba.getRow(1).getCell(0).getCellStyle().getDataFormatString());
            assertEquals(24, aba.getRow(1).getHeightInPoints(), 0);
        }
        assertEquals(2, new RepositorioVendasExcel(arquivo).listarClientes().size());
        verificarAusenciaDeTemporarios();
    }

    @Test public void resultadoBooleanoDeFormulaPermiteCadastrarCliente() throws Exception {
        alterarPlanilha(planilha -> {
            var ativo = planilha.getSheet("CLIENTES").getRow(1).getCell(3);
            ativo.setCellFormula("TRUE()");
            planilha.getCreationHelper().createFormulaEvaluator().evaluateFormulaCell(ativo);
        });

        repositorio.salvar(new Cliente(2, "CLI-02", "Outro cliente", true));

        List<Cliente> clientes = new RepositorioVendasExcel(arquivo).listarClientes();
        assertEquals(2, clientes.size());
        assertTrue(clientes.getFirst().isAtivo());
        verificarAusenciaDeTemporarios();
    }

    @Test public void baseCorrompidaNaoERecriadaNemSubstituiBackup() throws Exception {
        Files.writeString(arquivo, "base inválida de teste");
        verificarBaseRecusada();
    }

    @Test public void cabecalhoIncompativelImpedeLeituraEGravacao() throws Exception {
        byte[] original = Files.readAllBytes(arquivo);
        for (String aba : List.of("CLIENTES", "PRODUTOS", "CONTRATOS", "VENDAS", "ITENS_VENDA")) {
            Files.write(arquivo, original);
            alterarPlanilha(planilha -> planilha.getSheet(aba).getRow(0).getCell(0).setCellValue("INCOMPATIVEL"));
            verificarBaseRecusada();
        }
    }

    @Test public void dadosComerciaisInvalidosNaoSaoCorrigidosSilenciosamente() throws Exception {
        byte[] original = Files.readAllBytes(arquivo);
        List<Consumer<Workbook>> alteracoes = List.of(
            planilha -> planilha.getSheet("CLIENTES").getRow(1).getCell(2).setCellValue(""),
            planilha -> planilha.getSheet("ITENS_VENDA").getRow(1).getCell(3).setCellValue("-1"),
            planilha -> planilha.getSheet("ITENS_VENDA").getRow(1).getCell(10).setCellValue("DESCONHECIDO"),
            planilha -> planilha.getSheet("ITENS_VENDA").getRow(1).getCell(11).setCellValue("-10.00"),
            planilha -> planilha.getSheet("VENDAS").getRow(1).getCell(7).setCellValue("999.00"));
        for (Consumer<Workbook> alteracao : alteracoes) {
            Files.write(arquivo, original);
            alterarPlanilha(alteracao);
            verificarBaseRecusada();
        }
    }

    @Test public void referenciasQuebradasImpedemLeituraEGravacao() throws Exception {
        byte[] original = Files.readAllBytes(arquivo);
        List<Consumer<Workbook>> alteracoes = List.of(
            planilha -> planilha.getSheet("CONTRATOS").getRow(1).getCell(3).setCellValue(999),
            planilha -> planilha.getSheet("VENDAS").getRow(1).getCell(3).setCellValue(999),
            planilha -> planilha.getSheet("ITENS_VENDA").getRow(1).getCell(2).setCellValue(999));
        for (Consumer<Workbook> alteracao : alteracoes) {
            Files.write(arquivo, original);
            alterarPlanilha(alteracao);
            verificarBaseRecusada();
        }
    }

    @Test public void referenciaInexistenteNaGravacaoPreservaBaseEBackup() throws Exception {
        byte[] anterior = Files.readAllBytes(arquivo);
        byte[] backupAnterior = Files.readAllBytes(backup());
        assertThrows(PersistenciaVendasException.class,
            () -> repositorio.salvar(new Contrato(2, "000456", 999, true)));
        Venda invalida = Venda.rascunho(2, 1, vendedor.getId(), 1, LocalDateTime.now(),
            List.of(ItemVenda.rascunho(3, 999, BigDecimal.ONE)));
        assertThrows(PersistenciaVendasException.class, () -> repositorio.salvar(invalida));
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        assertArrayEquals(backupAnterior, Files.readAllBytes(backup()));
        assertEquals(1, new RepositorioVendasExcel(arquivo).listarVendas().size());
        verificarAusenciaDeTemporarios();
    }

    @Test public void falhaNoBackupPreservaBaseEPermiteNovaTentativa() throws Exception {
        byte[] anterior = Files.readAllBytes(arquivo);
        impedirBackup();
        Cliente cliente = new Cliente(2, "CLI-02", "Outro cliente", true);
        assertThrows(PersistenciaVendasException.class, () -> repositorio.salvar(cliente));
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        assertEquals(1, new RepositorioVendasExcel(arquivo).listarClientes().size());
        verificarAusenciaDeTemporarios();

        liberarBackup();
        repositorio.salvar(cliente);
        assertEquals(2, new RepositorioVendasExcel(arquivo).listarClientes().size());
        assertArrayEquals(anterior, Files.readAllBytes(backup()));
    }

    @Test public void arquivoBloqueadoPreservaBaseEBackupNoWindows() throws Exception {
        assumeTrue(System.getProperty("os.name").startsWith("Windows"));
        byte[] anterior = Files.readAllBytes(arquivo);
        byte[] backupAnterior = Files.readAllBytes(backup());
        try (FileChannel canal = FileChannel.open(arquivo, StandardOpenOption.READ, StandardOpenOption.WRITE);
             var bloqueio = canal.lock()) {
            assertTrue(bloqueio.isValid());
            assertThrows(PersistenciaVendasException.class, () -> repositorio.listarVendas());
            assertThrows(PersistenciaVendasException.class,
                () -> repositorio.salvar(new Cliente(2, "CLI-02", "Outro cliente", true)));
        }
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        assertArrayEquals(backupAnterior, Files.readAllBytes(backup()));
        assertEquals(1, new RepositorioVendasExcel(arquivo).listarVendas().size());
        verificarAusenciaDeTemporarios();
    }

    @Test public void baseSomenteLeituraPreservaUltimaVersaoNoWindows() throws Exception {
        assumeTrue(System.getProperty("os.name").startsWith("Windows"));
        byte[] anterior = Files.readAllBytes(arquivo);
        Files.setAttribute(arquivo, "dos:readonly", true);
        try {
            assertThrows(PersistenciaVendasException.class,
                () -> repositorio.salvar(new Cliente(2, "CLI-02", "Outro cliente", true)));
            assertArrayEquals(anterior, Files.readAllBytes(arquivo));
            assertArrayEquals(anterior, Files.readAllBytes(backup()));
            assertEquals(1, new RepositorioVendasExcel(arquivo).listarClientes().size());
            verificarAusenciaDeTemporarios();
        } finally {
            Files.setAttribute(arquivo, "dos:readonly", false);
        }
    }

    @Test public void falhaNaRevisaoNaoSeparaDecisaoDaAlteracaoDoContrato() throws Exception {
        var importacao = new ServicoImportacao(usuarios);
        var pedido = importacao.solicitar(1, SolicitacaoAlteracao.Campo.ATIVO, "false", vendedor);
        byte[] anterior = Files.readAllBytes(arquivo);
        impedirBackup();
        assertThrows(PersistenciaVendasException.class,
            () -> importacao.revisar(pedido.id(), apoio, true, "Conferido"));
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        var reaberto = new RepositorioVendasExcel(arquivo);
        assertTrue(reaberto.listarContratos().getFirst().isAtivo());
        assertEquals(StatusSolicitacao.PENDENTE, reaberto.listarSolicitacoes().getFirst().status());
        assertNull(reaberto.listarSolicitacoes().getFirst().decisao());
        verificarAusenciaDeTemporarios();

        liberarBackup();
        new ServicoImportacao(new RepositorioUsuariosExcel(arquivo))
            .revisar(pedido.id(), apoio, true, "Conferido");
        assertFalse(reaberto.listarContratos().getFirst().isAtivo());
        assertEquals(StatusSolicitacao.APROVADA, reaberto.listarSolicitacoes().getFirst().status());
        assertEquals(apoio.getId(), reaberto.listarSolicitacoes().getFirst().decisao().responsavelId());
    }

    @Test public void falhaNaCascataNaoGravaParteDoHistorico() throws Exception {
        var ciclo = new ServicoCancelamento(usuarios);
        int origem = venda.getItens().getFirst().getId();
        var estadosAnteriores = ciclo.consultar(1, apoio);
        byte[] anterior = Files.readAllBytes(arquivo);
        impedirBackup();
        assertThrows(PersistenciaVendasException.class, () -> ciclo.cancelar(1, origem, apoio, "Cancelamento"));
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        assertTrue(new RepositorioVendasExcel(arquivo).listarHistorico(1).isEmpty());
        assertEquals(estadosAnteriores, new ServicoCancelamento(new RepositorioUsuariosExcel(arquivo)).consultar(1, apoio));
        verificarAusenciaDeTemporarios();

        liberarBackup();
        GrupoCancelamento grupo = ciclo.cancelar(1, origem, apoio, "Cancelamento");
        var eventos = new RepositorioVendasExcel(arquivo).listarHistorico(1);
        assertEquals(2, eventos.size());
        assertEquals(grupo.itens(), eventos.stream().map(RegistroHistorico::itemId).toList());
        for (RegistroHistorico evento : eventos) {
            assertEquals(grupo.id(), evento.grupo());
            assertEquals(origem, evento.origemId());
            assertEquals(apoio.getId(), evento.responsavelId());
            assertEquals("Cancelamento", evento.motivo());
            assertEquals(StatusVenda.CANCELADA, evento.novo());
        }
    }

    @Test public void falhaNaReativacaoPreservaPedidoEHistorico() throws Exception {
        int item = venda.getItens().getLast().getId();
        var ciclo = new ServicoCancelamento(usuarios);
        GrupoCancelamento grupo = ciclo.cancelar(1, item, apoio, "Cancelamento da TV");
        var importacao = new ServicoImportacao(usuarios);
        var pedido = importacao.solicitar(1, SolicitacaoAlteracao.Campo.REATIVACAO_ITEM,
            Integer.toString(item), vendedor);
        var historicoAnterior = repositorio.listarHistorico(1);
        byte[] anterior = Files.readAllBytes(arquivo);
        impedirBackup();
        assertThrows(PersistenciaVendasException.class,
            () -> importacao.revisar(pedido.id(), apoio, true, "Reativação conferida"));
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        var reaberto = new RepositorioVendasExcel(arquivo);
        assertEquals(historicoAnterior, reaberto.listarHistorico(1));
        assertEquals(StatusSolicitacao.PENDENTE, reaberto.listarSolicitacoes().getFirst().status());
        assertEquals(StatusVenda.CANCELADA, ciclo.consultar(1, apoio).get(item));
        verificarAusenciaDeTemporarios();

        liberarBackup();
        new ServicoImportacao(new RepositorioUsuariosExcel(arquivo))
            .revisar(pedido.id(), apoio, true, "Reativação conferida");
        assertEquals(StatusSolicitacao.APROVADA, reaberto.listarSolicitacoes().getFirst().status());
        assertEquals(historicoAnterior.size() + 1, reaberto.listarHistorico(1).size());
        assertEquals(grupo.id(), reaberto.listarHistorico(1).getLast().grupo());
        assertEquals(StatusVenda.CADASTRADA, ciclo.consultar(1, apoio).get(item));
    }

    private void verificarBaseRecusada() throws Exception {
        byte[] anterior = Files.readAllBytes(arquivo);
        byte[] backupAnterior = Files.readAllBytes(backup());
        var reaberto = new RepositorioVendasExcel(arquivo);
        assertThrows(PersistenciaVendasException.class, () -> reaberto.listarVendas());
        assertThrows(PersistenciaVendasException.class,
            () -> reaberto.salvar(new Cliente(2, "CLI-02", "Outro cliente", true)));
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        assertArrayEquals(backupAnterior, Files.readAllBytes(backup()));
        verificarAusenciaDeTemporarios();
    }

    private Workbook abrirPlanilha() throws Exception {
        return new XSSFWorkbook(new ByteArrayInputStream(Files.readAllBytes(arquivo)));
    }

    private void alterarPlanilha(Consumer<Workbook> alteracao) throws Exception {
        try (Workbook planilha = abrirPlanilha()) {
            alteracao.accept(planilha);
            try (var saida = Files.newOutputStream(arquivo)) { planilha.write(saida); }
        }
    }

    private Path backup() { return arquivo.resolveSibling("base.xlsx.bak"); }

    private void impedirBackup() throws Exception {
        Files.delete(backup());
        Files.createDirectory(backup());
        Files.writeString(backup().resolve("impedimento.txt"), "teste");
    }

    private void liberarBackup() throws Exception {
        Files.delete(backup().resolve("impedimento.txt"));
        Files.delete(backup());
    }

    private void verificarAusenciaDeTemporarios() throws Exception {
        try (var arquivos = Files.list(arquivo.getParent())) {
            assertFalse(arquivos.anyMatch(caminho -> caminho.getFileName().toString().endsWith(".tmp")));
        }
    }
}
