import java.math.BigDecimal;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.nio.file.Path;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import lp2.processamento.PlanilhasIO;
import lp2.processamento.TabelaDados;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class ServicoVendasTest {
    @Rule
    public final TemporaryFolder pasta = new TemporaryFolder();

    @Test
    public void impedeDuplicarNumeroGlobalEConfereEmpresaAoVincularVenda() throws Exception {
        Fixture fixture = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        Cliente cliente = fixture.servico.cadastrarCliente(fixture.vendedor, "CLI-01", "Cliente");
        Produto produto = fixture.servico.cadastrarProduto(fixture.admin, "P-01", "Produto",
            "Categoria", BigDecimal.TEN, null, false);
        Contrato primeiro = fixture.servico.cadastrarContrato(fixture.vendedor, cliente.getId(), "001", "000123");
        Cliente outro = fixture.servico.cadastrarCliente(fixture.vendedor, "CLI-02", "Outro cliente");
        assertThrows(IllegalArgumentException.class, () ->
            fixture.servico.cadastrarContrato(fixture.vendedor, cliente.getId(), "002", "000123"));
        assertThrows(IllegalArgumentException.class, () ->
            fixture.servico.cadastrarContrato(fixture.vendedor, outro.getId(), "001", "000123.0"));
        var itens = List.of(new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE));
        assertEquals(primeiro.getId(), fixture.servico.criarRascunho(
            fixture.vendedor, cliente.getId(), "000123.0", itens).getContratoId().intValue());
        assertEquals(primeiro.getId(), fixture.servico.criarRascunho(
            fixture.vendedor, cliente.getId(), "001", "000123", itens).getContratoId().intValue());
        assertThrows(IllegalArgumentException.class, () ->
            fixture.servico.criarRascunho(fixture.vendedor, cliente.getId(), "002", "000123", itens));
        assertEquals("000123", new RepositorioVendasExcel(fixture.arquivo).listarContratos().getFirst().getNumero());
    }

    @Test
    public void identificaItensRepetidosPorIdEmVezDeProduto() throws Exception {
        Fixture fixture = new Fixture(pasta.newFolder().toPath().resolve("base-itens.xlsx"));
        Cliente cliente = fixture.servico.cadastrarCliente(fixture.vendedor, "CLI-02", "Cliente");
        Produto produto = fixture.servico.cadastrarProduto(fixture.admin, "P-02", "Produto",
            "Categoria", BigDecimal.TEN, "un", false);
        Contrato contrato = fixture.servico.cadastrarContrato(
            fixture.vendedor, cliente.getId(), "001", "000123");
        Venda venda = fixture.servico.criarRascunho(fixture.vendedor, cliente.getId(),
            "001", "000123", List.of(
                new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE),
                new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.valueOf(2))));

        assertEquals(2, venda.getItens().size());
        assertTrue(venda.getItens().get(0).getId() != venda.getItens().get(1).getId());
        assertEquals(produto.getId(), venda.getItens().get(0).getProdutoId());
        assertEquals(produto.getId(), venda.getItens().get(1).getProdutoId());
        assertEquals(contrato.getId(), venda.getContratoId().intValue());
    }

    @Test
    public void preservaEmpresaVaziaNaPlanilhaAntigaAoCadastrarContrato() throws Exception {
        Fixture fixture = new Fixture(pasta.newFolder().toPath().resolve("base-antiga.xlsx"));
        Cliente cliente = fixture.servico.cadastrarCliente(fixture.vendedor, "CLI-01", "Cliente");
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(Files.readAllBytes(fixture.arquivo)))) {
            var sheet = workbook.createSheet("CONTRATOS");
            var header = sheet.createRow(0);
            List<String> colunas = List.of("ID", "NUMERO", "CLIENTE_ID", "ATIVO");
            for (int i = 0; i < colunas.size(); i++) header.createCell(i).setCellValue(colunas.get(i));
            var row = sheet.createRow(1);
            row.createCell(0).setCellValue(1);
            var numero = row.createCell(1);
            var formato = workbook.createCellStyle();
            formato.setDataFormat(workbook.createDataFormat().getFormat("000000"));
            numero.setCellStyle(formato);
            numero.setCellValue(123);
            row.createCell(2).setCellValue(cliente.getId());
            row.createCell(3).setCellValue(true);
            try (var saida = Files.newOutputStream(fixture.arquivo)) {
                workbook.write(saida);
            }
        }

        assertEquals("", fixture.repositorioVendas.listarContratos().get(0).getEmpresaId());
        fixture.servico.cadastrarContrato(fixture.vendedor, cliente.getId(), "001", "000124");
        List<Contrato> contratos = fixture.repositorioVendas.listarContratos();
        assertEquals(2, contratos.size());
        assertEquals("", contratos.get(0).getEmpresaId());
        assertEquals("000123", contratos.get(0).getNumero());
        assertEquals(cliente.getId(), contratos.get(0).getClienteId());
        assertEquals("001", contratos.get(1).getEmpresaId());
    }

    @Test
    public void preservaContratosLegadosHomonimosEImpedeNovoVinculoAmbiguo() throws Exception {
        Fixture f = new Fixture(pasta.newFolder().toPath().resolve("base-legada.xlsx"));
        Cliente cliente = f.servico.cadastrarCliente(f.vendedor, "CLI", "Cliente fictício");
        Produto produto = f.servico.cadastrarProduto(f.admin, "TV", "TV", "TV", BigDecimal.TEN, null, false);
        f.servico.cadastrarContrato(f.vendedor, cliente.getId(), "001", "000123");
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(Files.readAllBytes(f.arquivo)))) {
            var linha = workbook.getSheet("CONTRATOS").createRow(2);
            linha.createCell(0).setCellValue(2);
            linha.createCell(1).setCellValue("000123");
            linha.createCell(2).setCellValue("002");
            linha.createCell(3).setCellValue(cliente.getId());
            linha.createCell(4).setCellValue(true);
            try (var saida = Files.newOutputStream(f.arquivo)) {
                workbook.write(saida);
            }
        }

        var itens = List.of(new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE));
        assertEquals(List.of("001", "002"), f.repositorioVendas.listarContratos().stream()
            .map(Contrato::getEmpresaId).toList());
        assertThrows(IllegalArgumentException.class, () ->
            f.servico.criarRascunho(f.vendedor, cliente.getId(), "001", "000123", itens));
        var arquivo = Files.writeString(f.arquivo.resolveSibling("entrada.csv"),
            "NUMERO;CLIENTE_ID;ATIVO\n000123;1;false\n");
        var lote = new ServicoImportacao(f.repositorioUsuarios).importar(arquivo, f.admin);
        assertTrue(lote.pendencias().getFirst().contains("número ambíguo"));
        assertTrue(lote.solicitacoes().isEmpty());
        assertTrue(f.repositorioVendas.listarContratos().stream().allMatch(Contrato::isAtivo));
    }

    @Test
    public void reabreEMigraContratoAntigoComDoisProdutos() throws Exception {
        Fixture fixture = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        Cliente cliente = fixture.servico.cadastrarCliente(fixture.vendedor, "CLI-01", "Cliente");
        Contrato contrato = fixture.servico.cadastrarContrato(
            fixture.vendedor, cliente.getId(), "001", "000123");
        Produto virtua = fixture.servico.cadastrarProduto(fixture.admin, "VIRTUA", "Internet",
            "Internet", BigDecimal.TEN, null, false);
        Produto tv = fixture.servico.cadastrarProduto(fixture.admin, "TV", "TV",
            "TV", BigDecimal.TEN, "ponto", false);
        Venda rascunho = fixture.servico.criarRascunho(fixture.vendedor, cliente.getId(),
            "001", "000123", List.of(
                new ServicoVendas.ItemSolicitado(virtua.getId(), BigDecimal.ONE),
                new ServicoVendas.ItemSolicitado(tv.getId(), BigDecimal.valueOf(2))));

        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(Files.readAllBytes(fixture.arquivo)))) {
            for (var row : workbook.getSheet("ITENS_VENDA")) {
                row.removeCell(row.getCell(11));
                row.removeCell(row.getCell(10));
            }
            try (var saida = Files.newOutputStream(fixture.arquivo)) {
                workbook.write(saida);
            }
        }

        Venda antiga = fixture.repositorioVendas.listarVendas().getFirst();
        assertEquals(StatusVenda.CADASTRADA, antiga.getItens().getFirst().getStatus());
        assertNull(antiga.getItens().getFirst().getComissao());
        fixture.servico.confirmar(fixture.vendedor, rascunho.getId());

        var reaberto = new RepositorioVendasExcel(fixture.arquivo);
        List<Venda> vendas = reaberto.listarVendas();
        assertEquals(Map.of(contrato.getId(), 2), fixture.servico.contarItensPorContrato(vendas));
        VendaComercial recuperada = vendas.getFirst();
        OperacaoComercial operacao = recuperada;
        assertEquals(fixture.vendedor.getId(), operacao.getVendedorId());
        assertEquals(List.of(virtua.getId(), tv.getId()),
            recuperada.getItens().stream().map(ItemVenda::getProdutoId).toList());
        assertEquals(List.of(BigDecimal.ONE, BigDecimal.valueOf(2)),
            recuperada.getItens().stream().map(ItemVenda::getQuantidade).toList());
        for (ItemVenda item : recuperada.getItens()) {
            assertEquals(StatusVenda.CADASTRADA, item.getStatus());
            assertNull(item.getComissao());
        }
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(Files.readAllBytes(fixture.arquivo)))) {
            var itens = workbook.getSheet("ITENS_VENDA");
            assertEquals("STATUS", itens.getRow(0).getCell(10).getStringCellValue());
            assertEquals("COMISSAO", itens.getRow(0).getCell(11).getStringCellValue());
            assertEquals("CADASTRADA", itens.getRow(1).getCell(10).getStringCellValue());
        }
    }

    @Test
    public void preservaEstadoEComissaoIndividuaisAoGravarEConfirmarVenda() throws Exception {
        Fixture fixture = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        Cliente cliente = fixture.servico.cadastrarCliente(fixture.vendedor, "CLI-01", "Cliente");
        Produto produto = fixture.servico.cadastrarProduto(fixture.admin, "P-01", "Produto",
            "Categoria", BigDecimal.TEN, null, false);
        ItemVenda primeiro = ItemVenda.restaurar(1, produto.getId(), BigDecimal.ONE,
            null, null, null, null, null, null, StatusVenda.AGENDADA, new BigDecimal("12.50"));
        ItemVenda segundo = ItemVenda.rascunho(2, produto.getId(), BigDecimal.ONE);
        Venda venda = Venda.rascunho(1, cliente.getId(), fixture.vendedor.getId(), null,
            java.time.LocalDateTime.of(2026, 11, 29, 10, 0), List.of(primeiro, segundo));
        fixture.repositorioVendas.salvar(venda);

        fixture.servico.confirmar(fixture.vendedor, venda.getId());

        var reaberto = new RepositorioVendasExcel(fixture.arquivo);
        List<ItemVenda> itens = reaberto.listarVendas().getFirst().getItens();
        assertEquals(StatusVenda.AGENDADA, itens.get(0).getStatus());
        assertEquals(new BigDecimal("12.50"), itens.get(0).getComissao());
        assertEquals(StatusVenda.CADASTRADA, itens.get(1).getStatus());
        assertNull(itens.get(1).getComissao());
    }

    @Test
    public void vendedorRegistraRascunhoComContratoOpcionalEConfirmaFotografia() throws Exception {
        Fixture fixture = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        Produto produto = fixture.servico.cadastrarProduto(fixture.admin, "P-01",
            "Consultoria", "Serviços", new BigDecimal("20.00"), "hora", true);
        Cliente cliente = fixture.servico.cadastrarCliente(fixture.vendedor, "CLI-01", "Cliente teste");
        Contrato contrato = fixture.servico.cadastrarContrato(fixture.vendedor, cliente.getId(), "001", "000123");
        assertEquals("001", contrato.getEmpresaId());
        assertEquals("000123", contrato.getNumero());

        Venda rascunho = fixture.servico.criarRascunho(fixture.vendedor, cliente.getId(),
            contrato.getNumero(), List.of(
                new ServicoVendas.ItemSolicitado(produto.getId(), new BigDecimal("1.5")),
                new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE)));
        assertEquals(EstadoVenda.RASCUNHO, rascunho.getEstado());
        assertEquals(BigDecimal.ZERO.setScale(2), rascunho.getTotal());
        assertEquals(2, rascunho.getItens().size());

        Venda confirmada = fixture.servico.confirmar(fixture.vendedor, rascunho.getId());

        assertEquals(EstadoVenda.CONFIRMADA, confirmada.getEstado());
        assertEquals(new BigDecimal("50.00"), confirmada.getTotal());
        assertEquals(new BigDecimal("20.00"), confirmada.getItens().get(0).getPrecoUnitario());
        assertEquals(contrato.getId(), confirmada.getContratoId().intValue());

        Produto produtoAtualizado = new Produto(produto.getId(), produto.getCodigo(),
            produto.getNome(), produto.getCategoria(), new BigDecimal("30.00"),
            produto.getUnidade(), true, true);
        fixture.repositorioVendas.salvar(produtoAtualizado);
        Venda recuperada = new RepositorioVendasExcel(fixture.arquivo)
            .listarVendas().get(0);
        assertEquals(EstadoVenda.CONFIRMADA, recuperada.getEstado());
        assertEquals(new BigDecimal("50.00"), recuperada.getTotal());
        assertEquals("Consultoria", recuperada.getItens().get(0).getNomeProduto());
        assertEquals(fixture.vendedor.getId(), recuperada.getVendedorId());
        assertTrue(fixture.servico.listarVendas(fixture.vendedor).stream()
            .anyMatch(venda -> venda.getId() == recuperada.getId()));
        assertThrows(IllegalArgumentException.class,
            () -> fixture.servico.confirmar(fixture.vendedor, confirmada.getId()));
    }

    @Test
    public void vendaAvulsaEConfirmadaSemExigirContrato() throws Exception {
        Fixture fixture = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        Produto produto = fixture.servico.cadastrarProduto(fixture.admin, "P-02",
            "Peça", "Unidade", new BigDecimal("12.50"), null, false);
        Cliente cliente = fixture.servico.cadastrarCliente(fixture.vendedor, "CLI-02", "Outro cliente");

        Venda rascunho = fixture.servico.criarRascunho(fixture.vendedor, cliente.getId(),
            null, List.of(new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE)));
        Venda confirmada = fixture.servico.confirmar(fixture.vendedor, rascunho.getId());

        assertNull(confirmada.getContratoId());
        assertEquals(new BigDecimal("12.50"), confirmada.getTotal());
    }

    @Test
    public void arredondaCadaSubtotalParaCentavosComHalfUp() throws Exception {
        Fixture fixture = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        Produto produto = fixture.servico.cadastrarProduto(fixture.admin, "P-09",
            "Medida", "Serviços", new BigDecimal("10.01"), "kg", true);
        Cliente cliente = fixture.servico.cadastrarCliente(fixture.vendedor, "CLI-09", "Cliente");
        Venda rascunho = fixture.servico.criarRascunho(fixture.vendedor, cliente.getId(),
            null, List.of(new ServicoVendas.ItemSolicitado(
                produto.getId(), new BigDecimal("0.5"))));

        assertEquals(new BigDecimal("5.01"),
            fixture.servico.confirmar(fixture.vendedor, rascunho.getId()).getTotal());
    }

    @Test
    public void rejeitaVendasVaziasContratosAlheiosEConfirmacaoPorOutroVendedor() throws Exception {
        Fixture fixture = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        Produto produto = fixture.servico.cadastrarProduto(fixture.admin, "P-03",
            "Peça", "Unidade", new BigDecimal("5.00"), null, false);
        Cliente cliente = fixture.servico.cadastrarCliente(fixture.vendedor, "CLI-03", "Cliente A");
        Cliente outroCliente = fixture.servico.cadastrarCliente(fixture.vendedor, "CLI-04", "Cliente B");
        Contrato contrato = fixture.servico.cadastrarContrato(fixture.vendedor, outroCliente.getId(), "001", "C-04");

        assertThrows(IllegalArgumentException.class, () -> fixture.servico.criarRascunho(
            fixture.vendedor, cliente.getId(), null, List.of()));
        assertThrows(IllegalArgumentException.class, () -> fixture.servico.criarRascunho(
            fixture.vendedor, cliente.getId(), contrato.getNumero(),
            List.of(new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE))));
        IllegalArgumentException semContrato = assertThrows(IllegalArgumentException.class,
            () -> fixture.servico.criarRascunho(fixture.vendedor, cliente.getId(), "123456",
                List.of(new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE))));
        assertEquals("Contrato não cadastrado. Deixe em branco para venda sem contrato.",
            semContrato.getMessage());
        Venda rascunho = fixture.servico.criarRascunho(fixture.vendedor, cliente.getId(),
            null, List.of(new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE)));

        assertThrows(IllegalArgumentException.class,
            () -> fixture.servico.confirmar(fixture.outroVendedor, rascunho.getId()));
        assertEquals(EstadoVenda.RASCUNHO,
            fixture.servico.listarVendas(fixture.vendedor).get(0).getEstado());
    }

    @Test
    public void bloqueiaProdutoAUsuarioSemPermissaoEUsuarioInativo() throws Exception {
        Fixture fixture = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        assertThrows(IllegalArgumentException.class, () -> fixture.servico.cadastrarProduto(
            fixture.vendedor, "P-04", "Produto", "Categoria",
            new BigDecimal("1.00"), null, false));
        fixture.vendedor.desativar();
        fixture.repositorioUsuarios.salvar(fixture.vendedor);
        assertThrows(IllegalArgumentException.class, () -> fixture.servico.cadastrarCliente(
            fixture.vendedor, "CLI-05", "Inativo"));
        assertTrue(fixture.repositorioVendas.listarClientes().isEmpty());
    }

    @Test
    public void validaUnidadeFracaoEPrecoAntesDeSalvarVenda() throws Exception {
        Fixture fixture = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        Cliente cliente = fixture.servico.cadastrarCliente(fixture.vendedor, "CLI-06", "Cliente");
        Produto unitario = fixture.servico.cadastrarProduto(fixture.admin, "P-05",
            "Produto", "Unidade", new BigDecimal("1.00"), null, false);
        Produto indivisivel = fixture.servico.cadastrarProduto(fixture.admin, "P-06",
            "Caixa", "Unidade", new BigDecimal("2.00"), "caixa", false);

        assertThrows(IllegalArgumentException.class, () -> fixture.servico.criarRascunho(
            fixture.vendedor, cliente.getId(), null,
            List.of(new ServicoVendas.ItemSolicitado(unitario.getId(), new BigDecimal("2")))));
        assertThrows(IllegalArgumentException.class, () -> fixture.servico.criarRascunho(
            fixture.vendedor, cliente.getId(), null,
            List.of(new ServicoVendas.ItemSolicitado(indivisivel.getId(), new BigDecimal("1.5")))));
        assertThrows(IllegalArgumentException.class, () -> fixture.servico.cadastrarProduto(
            fixture.admin, "P-07", "Inválido", "Unidade",
            new BigDecimal("0.001"), "un", false));
        assertTrue(fixture.repositorioVendas.listarVendas().isEmpty());
    }

    @Test
    public void vendedorConsultaSomenteAsPropriasVendasEBasePreservaUsuarios() throws Exception {
        Fixture fixture = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        Produto produto = fixture.servico.cadastrarProduto(fixture.admin, "P-08",
            "Produto", "Unidade", new BigDecimal("3.00"), null, false);
        Cliente cliente = fixture.servico.cadastrarCliente(fixture.vendedor, "CLI-08", "Cliente");
        Venda venda = fixture.servico.criarRascunho(fixture.vendedor, cliente.getId(),
            null, List.of(new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE)));
        fixture.servico.criarRascunho(fixture.outroVendedor, cliente.getId(),
            null, List.of(new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE)));

        assertEquals(1, fixture.servico.listarVendas(fixture.vendedor).size());
        assertEquals(2, fixture.servico.listarVendas(fixture.admin).size());
        assertEquals(venda.getId(), fixture.servico.listarVendas(fixture.vendedor).get(0).getId());
        assertNotNull(fixture.repositorioUsuarios.listar().stream()
            .filter(usuario -> usuario.getId() == fixture.vendedor.getId()).findFirst().orElse(null));
        assertFalse(fixture.servico.listarVendas(fixture.vendedor).isEmpty());
    }

    @Test
    public void apoioConsultaVendasDaEquipeComContaAtiva() throws Exception {
        Fixture fixture = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        Apoio apoio = new Apoio(4, "Apoio", "apoio", "hash", true);
        fixture.repositorioUsuarios.salvar(apoio);
        Produto produto = fixture.servico.cadastrarProduto(fixture.admin, "P-10",
            "Produto", "Unidade", new BigDecimal("3.00"), null, false);
        Cliente cliente = fixture.servico.cadastrarCliente(fixture.vendedor, "CLI-10", "Cliente");
        var itens = List.of(new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE));
        Venda primeira = fixture.servico.criarRascunho(fixture.vendedor, cliente.getId(), null, itens);
        Venda segunda = fixture.servico.criarRascunho(fixture.outroVendedor, cliente.getId(), null, itens);

        assertEquals(List.of(primeira.getId(), segunda.getId()),
            fixture.servico.listarVendas(apoio).stream().map(Venda::getId).sorted().toList());
        assertThrows(IllegalArgumentException.class,
            () -> fixture.servico.criarRascunho(apoio, cliente.getId(), null, itens));
        assertThrows(IllegalArgumentException.class,
            () -> fixture.servico.confirmar(apoio, primeira.getId()));

        apoio.desativar();
        fixture.repositorioUsuarios.salvar(apoio);
        Apoio sessaoAnterior = new Apoio(apoio.getId(), "Apoio", "apoio", "hash", true);
        assertThrows(IllegalArgumentException.class, () -> fixture.servico.listarVendas(sessaoAnterior));
    }

    @Test
    public void menuPermiteAdministradorPrepararCatalogoEVendedorConfirmarVenda() throws Exception {
        Path arquivo = pasta.newFolder().toPath().resolve("base-menu.xlsx");
        Path arquivoExportacao = pasta.newFolder().toPath().resolve("vendas.xlsx");
        RepositorioUsuariosExcel repositorioUsuarios = new RepositorioUsuariosExcel(arquivo);
        repositorioUsuarios.salvar(new Administrador(1, "Admin", "admin",
            Senhas.gerarHash("senha-admin"), true));
        repositorioUsuarios.salvar(new Vendedor(2, "Vendedor", "vendedor",
            Senhas.gerarHash("senha-vendedor"), true, "V01"));

        repositorioUsuarios.salvar(new Apoio(3, "Apoio", "apoio",
            Senhas.gerarHash("senha-apoio"), true));

        InputStream entradaAnterior = System.in;
        PrintStream saidaAnterior = System.out;
        ByteArrayOutputStream captura = new ByteArrayOutputStream();
        String entradas = "1\nadmin\nsenha-admin\n7\nP-01\nProduto\nCategoria\n10,00\n\nn\n"
            + "5\n1\nvendedor\nsenha-vendedor\n6\nCLI-01\nCliente\n"
            + "8\n1\n001\n000123\n9\nRDT\ns\n1\n000123\n001\n1\n1\n0\n10\n1\n"
            + "9\nRDT\ns\n1\n000123\n001\n1\n1\n0\n"
            + "8\n1\n001\n000124\n9\nRDT\ns\n1\n000124\n001\n1\n1\n0\n"
            + "9\nRDT\ns\n1\n\n1\n1\n0\n11\n17\n18\n"
            + "5\n1\napoio\nsenha-apoio\n11\n16\n1\n1\nAGENDADA\nAgendamento teste\n15\n1\n"
            + "19\n1\nTeste cancelamento\n18\n0\n";
        try (PrintStream saida = new PrintStream(captura, true, StandardCharsets.UTF_8)) {
            System.setIn(new ByteArrayInputStream(entradas.getBytes(StandardCharsets.UTF_8)));
            System.setOut(saida);
            Main.main(new String[] {arquivo.toString(), arquivoExportacao.toString()});
        } finally {
            System.setIn(entradaAnterior);
            System.setOut(saidaAnterior);
        }

        String texto = captura.toString(StandardCharsets.UTF_8);
        assertTrue(texto.contains("Produto cadastrado com ID 1."));
        assertTrue(texto.contains("Cliente cadastrado com ID 1."));
        assertTrue(texto.contains("salva em rascunho"));
        assertTrue(texto.contains("Venda 1 confirmada. Total: R$ 10.00"));
        assertTrue(texto.contains("Contratos vinculados: 2 | Itens vinculados: 3"));
        assertTrue(texto.contains("Contrato 1 - 2 itens"));
        assertTrue(texto.contains("Contrato 1 - P-01 - 2 itens, 2 unidades"));
        assertFalse(texto.contains("Contrato 2 - P-01"));
        String sessaoApoio = texto.substring(texto.indexOf("Bem-vindo, Apoio!"));
        assertTrue(sessaoApoio.contains("11 - Consultar vendas da equipe"));
        assertTrue(sessaoApoio.contains("Venda 1 - CONFIRMADA"));
        assertTrue(texto.contains("Mudança de Tecnologia registrada com ID 1."));
        assertTrue(texto.contains("Elegível: R$ 5.00"));
        assertTrue(sessaoApoio.contains("Item 1 - AGENDADA"));
        assertTrue(sessaoApoio.contains("Operação 1 - CANCELADA | Calculada: R$ 5.00 | Elegível: Indisponível"));
        assertFalse(sessaoApoio.contains("9 - Registrar venda"));
        assertFalse(sessaoApoio.contains("10 - Confirmar venda"));
        Venda venda = new RepositorioVendasExcel(arquivo).listarVendas().get(0);
        assertEquals(EstadoVenda.CONFIRMADA, venda.getEstado());
        assertEquals(new DadosVendaExportacao("RDT", "NOVA"),
            new RepositorioVendasExcel(arquivo).listarMetadadosExportacao().get(venda.getId()));

        TabelaDados exportada = PlanilhasIO.ler(arquivoExportacao, "Analítico");
        assertEquals(1, exportada.linhas().size());
        Map<String, Object> linhaExportada = exportada.linhas().get(0);
        assertEquals("RDT", linhaExportada.get("Empresa"));
        assertEquals("NOVA", linhaExportada.get("TipoVenda"));
        assertEquals("Cliente", linhaExportada.get("Cliente"));
        assertEquals("Produto", linhaExportada.get("Produtos"));
        assertEquals(10.0, TabelaDados.numero(linhaExportada.get("Valor")), 0.001);
        assertEquals(venda.getCriadaEm().toLocalDate(),
            ((LocalDateTime) linhaExportada.get("DataInstalacao")).toLocalDate());
        new ServicoVendas(new RepositorioVendasExcel(arquivo), repositorioUsuarios,
            arquivoExportacao).sincronizarVendasExportacao();
        assertEquals(1, PlanilhasIO.ler(arquivoExportacao, "Analítico").linhas().size());
    }

    @Test
    public void reativacaoDaTvPreservaChipCanceladoAntesESobreviveAoReinicio() throws Exception {
        Fixture f = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        Cliente cliente = f.servico.cadastrarCliente(f.vendedor, "CLI-CICLO", "Cliente fictício");
        Contrato contrato = f.servico.cadastrarContrato(f.vendedor, cliente.getId(), "C-CICLO");
        int id = contrato.getId();
        List<ServicoVendas.ItemSolicitado> solicitados = new java.util.ArrayList<>();
        for (String tipo : List.of("VIRTUA", "TV", "CHIP", "FONE")) {
            Produto produto = f.servico.cadastrarProduto(f.admin, tipo, tipo, tipo, BigDecimal.TEN, "", false);
            solicitados.add(new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE));
        }
        Venda venda = f.servico.criarRascunho(f.vendedor, cliente.getId(), contrato.getNumero(), solicitados);
        f.servico.confirmar(f.vendedor, venda.getId());
        int virtua = venda.getItens().get(0).getId();
        int tv = venda.getItens().get(1).getId();
        int chip = venda.getItens().get(2).getId();
        int fone = venda.getItens().get(3).getId();
        var apoio = new Apoio(4, "Apoio", "apoio", "hash", true);
        f.repositorioUsuarios.salvar(apoio);
        var ciclo = new ServicoCancelamento(f.repositorioUsuarios);
        assertThrows(IllegalArgumentException.class,
            () -> ciclo.transicionar(id, virtua, StatusVenda.INSTALADA, apoio, "Saltar agendamento"));
        assertThrows(IllegalArgumentException.class, () -> ciclo.cancelar(id, chip, f.vendedor, "Sem acesso"));
        ciclo.transicionar(id, virtua, StatusVenda.AGENDADA, apoio, "Agendada");
        ciclo.transicionar(id, virtua, StatusVenda.INSTALADA, apoio, "Instalada");
        assertEquals(StatusVenda.INSTALADA, ciclo.estadoContrato(id, apoio).orElseThrow());

        ciclo.cancelar(id, chip, apoio, "Cancelamento independente");
        GrupoCancelamento grupo = ciclo.cancelar(id, tv, apoio, "Cancelar combo TV");
        assertEquals(List.of(tv, fone), grupo.itens());
        assertEquals(Map.of(virtua, StatusVenda.INSTALADA, tv, StatusVenda.CANCELADA,
            chip, StatusVenda.CANCELADA, fone, StatusVenda.CANCELADA), ciclo.consultar(id, apoio));

        var recarregado = new ServicoCancelamento(new RepositorioUsuariosExcel(f.arquivo));
        recarregado.reativar(grupo, f.admin);
        assertEquals(Map.of(virtua, StatusVenda.INSTALADA, tv, StatusVenda.CADASTRADA,
            chip, StatusVenda.CANCELADA, fone, StatusVenda.CADASTRADA), recarregado.consultar(id, apoio));
        List<RegistroHistorico> historico = new RepositorioVendasExcel(f.arquivo).listarHistorico(id);
        assertEquals(7, historico.size());
        assertEquals(grupo.id(), historico.get(6).grupo());
        assertEquals(f.admin.getId(), historico.get(6).responsavelId());

        GrupoCancelamento segundo = recarregado.cancelar(id, tv, apoio, "Novo cancelamento");
        recarregado.transicionar(id, fone, StatusVenda.CADASTRADA, apoio, "Reativação individual");
        assertEquals(StatusVenda.CANCELADA, recarregado.consultar(id, apoio).get(tv));
        recarregado.cancelar(id, fone, apoio, "Cancelamento posterior");
        assertThrows(IllegalArgumentException.class, () -> recarregado.reativar(grupo, f.admin));
        recarregado.reativar(segundo, f.admin);
        assertEquals(StatusVenda.CANCELADA, recarregado.consultar(id, apoio).get(fone));

        var revisao = new ServicoImportacao(f.repositorioUsuarios);
        assertThrows(IllegalArgumentException.class, () -> revisao.solicitar(id,
            SolicitacaoAlteracao.Campo.REATIVACAO_ITEM, Integer.toString(chip), f.outroVendedor));
        var pedido = revisao.solicitar(id, SolicitacaoAlteracao.Campo.REATIVACAO_ITEM,
            Integer.toString(chip), f.vendedor);
        assertEquals(StatusVenda.CANCELADA, recarregado.consultar(id, apoio).get(chip));
        revisao.revisar(pedido.id(), apoio, true, "Reativação confirmada");
        assertEquals(StatusVenda.CADASTRADA, recarregado.consultar(id, apoio).get(chip));
        assertEquals(StatusSolicitacao.APROVADA, revisao.listar(f.vendedor).getFirst().status());

        GrupoCancelamento geral = recarregado.cancelar(id, virtua, apoio, "Cancelar contrato");
        assertEquals(List.of(virtua, tv, chip), geral.itens());
        assertTrue(recarregado.consultar(id, apoio).values().stream()
            .allMatch(estado -> estado == StatusVenda.CANCELADA));
    }

    @Test
    public void itensDoMesmoProdutoMantemIdsQuantidadesEAlteracoesIndividuais() throws Exception {
        Fixture f = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        Cliente cliente = f.servico.cadastrarCliente(f.vendedor, "CLI", "Cliente fictício");
        Contrato contrato = f.servico.cadastrarContrato(f.vendedor, cliente.getId(), "0002");
        Produto produto = f.servico.cadastrarProduto(f.admin, "CHIP", "Chip", "CHIP",
            BigDecimal.TEN, "unidade", false);
        Venda rascunho = f.servico.criarRascunho(f.vendedor, cliente.getId(), contrato.getNumero(), List.of(
            new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE),
            new ServicoVendas.ItemSolicitado(produto.getId(), new BigDecimal("3"))));
        List<ItemVenda> itens = rascunho.getItens();
        int primeiro = itens.get(0).getId();
        int segundo = itens.get(1).getId();
        assertTrue(primeiro != segundo);

        Venda tentativa = Venda.rascunho(rascunho.getId() + 1, cliente.getId(), f.vendedor.getId(),
            contrato.getId(), rascunho.getCriadaEm(), List.of(itens.getFirst()));
        assertThrows(PersistenciaVendasException.class, () -> f.repositorioVendas.salvar(tentativa));
        assertEquals(2, f.repositorioVendas.listarVendas().getFirst().getItens().size());
        f.servico.confirmar(f.vendedor, rascunho.getId());

        var ciclo = new ServicoCancelamento(f.repositorioUsuarios);
        ciclo.transicionar(contrato.getId(), primeiro, StatusVenda.AGENDADA, f.admin, "Somente o primeiro");
        var reaberto = new ServicoCancelamento(new RepositorioUsuariosExcel(f.arquivo));
        assertEquals(Map.of(primeiro, StatusVenda.AGENDADA, segundo, StatusVenda.CADASTRADA),
            reaberto.consultar(contrato.getId(), f.admin));
        var persistidos = new RepositorioVendasExcel(f.arquivo).listarVendas().getFirst().getItens();
        assertEquals(List.of(BigDecimal.ONE, new BigDecimal("3")),
            persistidos.stream().map(ItemVenda::getQuantidade).toList());
    }

    @Test
    public void consultaHistoricoCompletoDepoisDeReabrirSemAlterarBase() throws Exception {
        Fixture f = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        Venda venda = prepararVendaComHistorico(f);
        var repositorio = new RepositorioVendasExcel(f.arquivo);
        byte[] anterior = Files.readAllBytes(f.arquivo);
        Path backup = f.arquivo.resolveSibling("base.xlsx.bak");
        byte[] backupAnterior = Files.readAllBytes(backup);

        var servico = new ServicoCancelamento(new RepositorioUsuariosExcel(f.arquivo));
        var eventos = servico.consultarHistorico(venda.getContratoId(), f.admin);

        assertEquals(4, eventos.size());
        assertEquals(List.of(StatusVenda.AGENDADA, StatusVenda.INSTALADA, StatusVenda.CANCELADA, StatusVenda.CADASTRADA),
            eventos.stream().map(RegistroHistorico::novo).toList());
        assertEquals(List.of(StatusVenda.CADASTRADA, StatusVenda.AGENDADA, StatusVenda.INSTALADA, StatusVenda.CANCELADA),
            eventos.stream().map(RegistroHistorico::anterior).toList());
        for (RegistroHistorico evento : eventos) {
            assertEquals(f.admin.getId(), evento.responsavelId());
            assertEquals("Administrador", evento.perfil());
            assertNotNull(evento.dataHora());
            assertEquals(venda.getItens().getFirst().getId(), evento.itemId());
            assertEquals("Conferido " + evento.novo(), evento.motivo());
        }
        assertEquals(eventos.get(2).grupo(), eventos.get(3).grupo());
        assertArrayEquals(anterior, Files.readAllBytes(f.arquivo));
        assertArrayEquals(backupAnterior, Files.readAllBytes(backup));
        repositorio.salvar(new Contrato(2, "OUTRO", venda.getClienteId(), true));
        assertTrue(servico.consultarHistorico(2, f.admin).isEmpty());
        assertEquals(eventos, servico.consultarHistorico(venda.getContratoId(), f.admin));
    }

    @Test
    public void consultaDeHistoricoRevalidaPerfilContaEContrato() throws Exception {
        Fixture f = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        Venda venda = prepararVendaComHistorico(f);
        var servico = new ServicoCancelamento(f.repositorioUsuarios);
        var apoio = new Apoio(4, "Apoio", "apoio", "hash", true);
        f.repositorioUsuarios.salvar(apoio);
        byte[] anterior = Files.readAllBytes(f.arquivo);
        assertEquals(4, servico.consultarHistorico(venda.getContratoId(), apoio).size());
        assertThrows(IllegalArgumentException.class, () -> servico.consultarHistorico(venda.getContratoId(), f.vendedor));
        assertThrows(IllegalArgumentException.class, () -> servico.consultarHistorico(venda.getContratoId(), null));
        assertThrows(IllegalArgumentException.class, () -> servico.consultarHistorico(0, apoio));
        assertThrows(IllegalArgumentException.class, () -> servico.consultarHistorico(99, apoio));
        assertArrayEquals(anterior, Files.readAllBytes(f.arquivo));
        apoio.desativar();
        f.repositorioUsuarios.salvar(apoio);
        anterior = Files.readAllBytes(f.arquivo);
        var sessao = new Apoio(4, "Apoio", "apoio", "hash", true);
        assertThrows(IllegalArgumentException.class, () -> servico.consultarHistorico(venda.getContratoId(), sessao));
        assertArrayEquals(anterior, Files.readAllBytes(f.arquivo));
    }

    @Test
    public void opcaoQuinzeMostraEventosComAutorDataValoresEMotivo() throws Exception {
        Fixture f = new Fixture(pasta.newFolder().toPath().resolve("base.xlsx"));
        Venda venda = prepararVendaComHistorico(f);
        f.repositorioUsuarios.salvar(new Administrador(1, "Admin", "admin", Senhas.gerarHash("senha"), true));
        byte[] anterior = Files.readAllBytes(f.arquivo);
        InputStream entradaAnterior = System.in;
        PrintStream saidaAnterior = System.out;
        var captura = new ByteArrayOutputStream();
        String comandos = "1\nadmin\nsenha\n15\n" + venda.getContratoId() + "\n0\n";
        try (var saida = new PrintStream(captura, true, StandardCharsets.UTF_8)) {
            System.setIn(new ByteArrayInputStream(comandos.getBytes(StandardCharsets.UTF_8)));
            System.setOut(saida);
            Main.main(new String[] {f.arquivo.toString(), f.arquivo.resolveSibling("exportacao.xlsx").toString()});
        } finally {
            System.setIn(entradaAnterior);
            System.setOut(saidaAnterior);
        }
        String texto = captura.toString(StandardCharsets.UTF_8);
        assertTrue(texto.contains("Histórico dos itens:"));
        for (RegistroHistorico evento : new ServicoCancelamento(f.repositorioUsuarios).consultarHistorico(venda.getContratoId(), f.admin)) {
            assertTrue(texto.contains(evento.dataHora().toString()));
            assertTrue(texto.contains(evento.anterior() + " -> " + evento.novo()));
            assertTrue(texto.contains("Responsável 1 (Administrador)"));
            assertTrue(texto.contains("Motivo: " + evento.motivo()));
        }
        assertArrayEquals(anterior, Files.readAllBytes(f.arquivo));
    }

    private Venda prepararVendaComHistorico(Fixture f) {
        Cliente cliente = f.servico.cadastrarCliente(f.vendedor, "CLI", "Cliente fictício");
        Produto produto = f.servico.cadastrarProduto(f.admin, "TV", "TV", "TV", BigDecimal.TEN, "", false);
        f.servico.cadastrarContrato(f.vendedor, cliente.getId(), "000123");
        Venda venda = f.servico.criarRascunho(f.vendedor, cliente.getId(), "000123",
            List.of(new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE)));
        venda = f.servico.confirmar(f.vendedor, venda.getId());
        var ciclo = new ServicoCancelamento(f.repositorioUsuarios);
        for (StatusVenda estado : List.of(StatusVenda.AGENDADA, StatusVenda.INSTALADA, StatusVenda.CANCELADA, StatusVenda.CADASTRADA)) {
            ciclo.transicionar(venda.getContratoId(), venda.getItens().getFirst().getId(), estado, f.admin, "Conferido " + estado);
        }
        return venda;
    }

    private static final class Fixture {
        private final Path arquivo;
        private final RepositorioUsuariosExcel repositorioUsuarios;
        private final RepositorioVendasExcel repositorioVendas;
        private final ServicoVendas servico;
        private final Usuario admin;
        private final Usuario vendedor;
        private final Usuario outroVendedor;

        private Fixture(Path arquivo) {
            this.arquivo = arquivo;
            repositorioUsuarios = new RepositorioUsuariosExcel(arquivo);
            repositorioVendas = new RepositorioVendasExcel(arquivo);
            admin = new Administrador(1, "Admin", "admin", "hash", true);
            vendedor = new Vendedor(2, "Vendedor", "vendedor", "hash", true, "V01");
            outroVendedor = new Vendedor(3, "Outro", "outro", "hash", true, "V02");
            repositorioUsuarios.salvar(admin);
            repositorioUsuarios.salvar(vendedor);
            repositorioUsuarios.salvar(outroVendedor);
            servico = new ServicoVendas(repositorioVendas, repositorioUsuarios);
        }
    }
}
