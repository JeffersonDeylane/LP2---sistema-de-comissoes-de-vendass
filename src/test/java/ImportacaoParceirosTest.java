import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class ImportacaoParceirosTest {
    @Rule public TemporaryFolder pasta = new TemporaryFolder();

    @Test
    public void integraRdtExcelEVnaCsvComRevisaoEHistoricoSemDuplicatas() throws Exception {
        Ambiente a = new Ambiente();
        a.dados.salvar(new Contrato(1, "0001", 1, true));
        Path rdt = pasta.getRoot().toPath().resolve("RDT.xlsx");
        try (var excel = new XSSFWorkbook(); var saida = Files.newOutputStream(rdt)) {
            excel.createSheet("Resumo").createRow(0).createCell(0).setCellValue("Vendedor");
            var aba = excel.createSheet("Analítico");
            String[][] linhas = {
                {"Contrato", "Produtos", "IdCliente", "Cliente", "DataInstalacao"},
                {"0001.0", "TV", "02", "Segundo", "2020-01-01"},
                {"0002", "VIRTUA", "01", "Primeiro", "2020-02-01"},
                {"0002", "TV", "01", "Primeiro", "2020-02-01"}
            };
            for (int i = 0; i < linhas.length; i++) {
                var linha = aba.createRow(i);
                for (int j = 0; j < linhas[i].length; j++) linha.createCell(j).setCellValue(linhas[i][j]);
            }
            excel.write(saida);
        }
        var lote = a.importacao.importar(rdt, a.admin, true);
        assertEquals(1, lote.contratosCadastrados());
        assertEquals(0, lote.estadosIniciais());
        assertEquals(1, lote.solicitacoes().size());
        assertEquals(1, a.dados.listarContratos().getFirst().getClienteId());
        assertEquals(0, a.importacao.importar(rdt, a.admin).contratosCadastrados());
        a.importacao.revisar(lote.solicitacoes().getFirst().id(), a.apoio, true, "Confirmado");
        assertEquals(2, a.dados.listarContratos().getFirst().getClienteId());

        Path vna = a.csv("VNA.csv", "Contrato;Produtos;IdCliente;Cliente;ATIVO\n0003;FONE;02;Segundo;false\n");
        assertEquals(1, a.importacao.importar(vna, a.apoio).contratosCadastrados());
        assertEquals(0, a.importacao.importar(vna, a.apoio).contratosCadastrados());
        var reaberto = new ServicoImportacao(new RepositorioUsuariosExcel(a.base));
        var cadastroRdt = reaberto.consultarCadastros(2, a.apoio).getFirst();
        assertEquals("0002", cadastroRdt.numero());
        assertEquals("RDT.xlsx", cadastroRdt.arquivo());
        assertEquals("RDT", cadastroRdt.layout());
        assertEquals(a.admin.getId(), cadastroRdt.responsavelId());
        assertEquals("Administrador", cadastroRdt.perfil());
        assertNotNull(cadastroRdt.dataHora());
        assertEquals(1, reaberto.consultarCadastros(2, a.apoio).size());
        var cadastroVna = reaberto.consultarCadastros(3, a.admin).getFirst();
        assertEquals("VNA", cadastroVna.layout());
        assertFalse(cadastroVna.ativo());
        assertEquals(2, cadastroVna.clienteId());
    }

    @Test
    public void cargaInicialESeparadaDaRevisaoEValidacoesOperacionais() throws Exception {
        Ambiente a = new Ambiente();
        int item = a.vendaConfirmada();
        Path inicial = a.csv("VNA_inicial.csv", a.estado(item, "instalada"));
        assertThrows(IllegalArgumentException.class, () -> a.importacao.importar(inicial, a.vendedor, true));
        var lote = a.importacao.importar(inicial, a.admin, true);
        assertEquals(1, lote.estadosIniciais());
        assertTrue(lote.solicitacoes().isEmpty());
        assertEquals(StatusVenda.INSTALADA, a.ciclo.consultar(1, a.apoio).get(item));
        var evento = a.dados.listarHistorico(1).getFirst();
        assertNull(evento.anterior());
        assertEquals("Carga inicial de VNA_inicial.csv", evento.motivo());
        assertEquals(a.admin.getId(), evento.responsavelId());

        Path voltar = a.csv("RDT_voltar.csv", a.estado(item, "agendada"));
        var invalida = a.importacao.importar(voltar, a.admin, true);
        assertEquals(0, invalida.estadosIniciais());
        assertEquals(1, invalida.solicitacoes().size());
        assertThrows(IllegalArgumentException.class, () ->
            a.importacao.revisar(invalida.solicitacoes().getFirst().id(), a.apoio, true, "Impossível"));
        assertEquals(StatusVenda.INSTALADA, a.ciclo.consultar(1, a.apoio).get(item));

        Path cancelar = a.csv("VNA_cancelar.csv", a.estado(item, "CANCELADA"));
        var aprovar = a.importacao.importar(cancelar, a.admin);
        assertTrue(a.importacao.importar(cancelar, a.admin).solicitacoes().isEmpty());
        a.importacao.revisar(aprovar.solicitacoes().getFirst().id(), a.apoio, true, "Confirmado");
        var reaberto = new ServicoCancelamento(new RepositorioUsuariosExcel(a.base));
        assertEquals(StatusVenda.CANCELADA, reaberto.consultar(1, a.apoio).get(item));
        assertTrue(a.importacao.importar(inicial, a.admin, true).solicitacoes().isEmpty());
        assertEquals(2, a.dados.listarHistorico(1).size());
    }

    @Test
    public void naoInfereEstadoDaDataEExigeItemIdParaEstadoExplicito() throws Exception {
        Ambiente a = new Ambiente();
        int item = a.vendaConfirmada();
        Path analitico = a.csv("VNA_sem_status.csv",
            "Contrato;Produtos;IdCliente;Cliente;DataInstalacao\n"
                + "CT-01;TV;01;Primeiro;2020-02-01\n");

        var loteSemStatus = a.importacao.importar(analitico, a.admin, true);
        assertEquals(0, loteSemStatus.estadosIniciais());
        assertTrue(loteSemStatus.pendencias().stream().anyMatch(p -> p.contains("STATUS explícito ausente")));
        assertEquals(StatusVenda.CADASTRADA, a.ciclo.consultar(1, a.apoio).get(item));

        Path semChave = a.csv("VNA_status_sem_item.csv",
            "Contrato;Produtos;IdCliente;Cliente;STATUS\n"
                + "CT-01;TV;01;Primeiro;INSTALADA\n");
        assertThrows(IllegalArgumentException.class,
            () -> a.importacao.importar(semChave, a.admin, true));
        assertTrue(a.dados.listarHistorico(1).isEmpty());
        assertEquals(StatusVenda.CADASTRADA, a.ciclo.consultar(1, a.apoio).get(item));
    }

    @Test
    public void vendaAvulsaFicaForaDoCicloDeEstadoEComissao() throws Exception {
        Ambiente a = new Ambiente();
        var vendas = new ServicoVendas(a.dados, a.usuarios);
        Produto produto = vendas.cadastrarProduto(a.admin, "AV-01", "Produto avulso",
            "TV", BigDecimal.TEN, "un", false);
        Venda avulsa = vendas.criarRascunho(a.vendedor, 1, null, List.of(
            new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE)));
        Venda confirmada = vendas.confirmar(a.vendedor, avulsa.getId());
        int item = confirmada.getItens().getFirst().getId();

        assertNull(confirmada.getContratoId());
        assertEquals(StatusVenda.CADASTRADA, confirmada.getItens().getFirst().getStatus());
        assertTrue(a.ciclo.consultar(1, a.apoio).isEmpty());
        assertTrue(a.ciclo.comissoes(1, a.apoio).isEmpty());
        assertThrows(IllegalArgumentException.class,
            () -> a.ciclo.transicionar(1, item, StatusVenda.AGENDADA, a.apoio, "Agendada"));
        assertTrue(a.dados.listarHistorico(1).isEmpty());
    }

    @Test
    public void pedidoDeEstadoPerdeValidadeMesmoSeOItemVoltarAoEstadoOriginal() throws Exception {
        Ambiente a = new Ambiente();
        int item = a.vendaConfirmada();
        Path inicial = a.csv("VNA_cancelada.csv", a.estado(item, "CANCELADA"));
        assertEquals(1, a.importacao.importar(inicial, a.admin, true).estadosIniciais());
        var primeiro = a.dados.listarHistorico(1).getFirst();
        assertNull(primeiro.anterior());
        assertNotNull(primeiro.grupo());
        Path reativar = a.csv("VNA_reativar.csv", a.estado(item, "CADASTRADA"));
        var pedido = a.importacao.importar(reativar, a.admin).solicitacoes().getFirst();

        a.ciclo.transicionar(1, item, StatusVenda.CADASTRADA, a.apoio, "Reativação operacional");
        a.ciclo.cancelar(1, item, a.apoio, "Novo cancelamento operacional");
        assertThrows(IllegalArgumentException.class, () ->
            a.importacao.revisar(pedido.id(), a.apoio, true, "Referência antiga"));
        assertEquals(StatusVenda.CANCELADA, a.ciclo.consultar(1, a.apoio).get(item));
        assertEquals(StatusSolicitacao.PENDENTE, a.importacao.listar(a.admin).getFirst().status());
    }

    @Test
    public void rejeitaEstadoDesconhecidoCabecalhoEConflitosSemGravarCadastro() throws Exception {
        Ambiente a = new Ambiente();
        int item = a.vendaConfirmada();
        Path desconhecido = a.csv("RDT_desconhecido.csv", a.estado(item, "PENDENTE")
            + "NOVA;TV;01;Primeiro;;\n");
        assertThrows(IllegalArgumentException.class, () -> a.importacao.importar(desconhecido, a.admin, true));
        Path semProduto = a.csv("RDT_sem_produto.csv", "Contrato;IdCliente;Cliente\nNOVA;01;Primeiro\n");
        assertThrows(lp2.processamento.ProcessamentoException.class,
            () -> a.importacao.importar(semProduto, a.admin));
        Path duplicado = a.csv("VNA_duplicado.csv",
            "Contrato;Produtos;IdCliente;Cliente;Contrato\nX;TV;01;Primeiro;Y\n");
        assertThrows(IllegalArgumentException.class, () -> a.importacao.importar(duplicado, a.admin));
        Path conflito = a.csv("VNA_conflito.csv",
            "Contrato;Produtos;IdCliente;Cliente\nX;TV;01;Primeiro\nX;TV;02;Segundo\n");
        var lote = a.importacao.importar(conflito, a.admin);
        assertTrue(lote.pendencias().getFirst().contains("clientes ou dados de cadastro conflitantes"));
        assertEquals(0, lote.contratosCadastrados());
        assertTrue(lote.solicitacoes().isEmpty());
        assertEquals(1, a.dados.listarContratos().size());
        assertTrue(a.dados.listarHistorico(1).isEmpty());
        assertTrue(a.dados.listarCadastrosImportados().isEmpty());
    }

    @Test
    public void preservaNumeroFormatadoEmExcelERejeitaEmpresaConflitanteNaReimportacao() throws Exception {
        Ambiente a = new Ambiente();
        Path origem = pasta.getRoot().toPath().resolve("contratos-formatados.xlsx");
        try (var workbook = new XSSFWorkbook(); var saida = Files.newOutputStream(origem)) {
            var aba = workbook.createSheet("CONTRATOS");
            var cabecalho = aba.createRow(0);
            String[] colunas = {"NUMERO", "CLIENTE_ID", "ATIVO", "EMPRESA_ID"};
            for (int i = 0; i < colunas.length; i++) cabecalho.createCell(i).setCellValue(colunas[i]);
            var formato = workbook.createCellStyle();
            formato.setDataFormat(workbook.createDataFormat().getFormat("000000"));
            var linha = aba.createRow(1);
            var numero = linha.createCell(0);
            numero.setCellStyle(formato);
            numero.setCellValue(123);
            linha.createCell(1).setCellValue(1);
            linha.createCell(2).setCellValue(true);
            linha.createCell(3).setCellValue("001");
            workbook.write(saida);
        }
        assertEquals(1, a.importacao.importar(origem, a.admin).contratosCadastrados());
        assertEquals(0, a.importacao.importar(origem, a.admin).contratosCadastrados());
        Contrato persistido = new RepositorioVendasExcel(a.base).listarContratos().getFirst();
        assertEquals("000123", persistido.getNumero());
        assertEquals("001", persistido.getEmpresaId());

        var conflito = a.csv("outra-empresa.csv", "NUMERO;CLIENTE_ID;ATIVO;EMPRESA_ID\n000123;2;false;002\n");
        var lote = a.importacao.importar(conflito, a.admin);
        assertTrue(lote.pendencias().getFirst().contains("conflito entre empresas"));
        assertTrue(lote.solicitacoes().isEmpty());
        assertEquals(1, a.dados.listarContratos().size());
        assertEquals(1, a.dados.listarContratos().getFirst().getClienteId());
        assertTrue(a.dados.listarContratos().getFirst().isAtivo());
    }

    @Test
    public void terminalImportaConsultaRevisaEDesativaUsuario() throws Exception {
        Ambiente a = new Ambiente();
        int item = a.vendaConfirmada();
        Path inicial = a.csv("VNA_menu.csv", a.estado(item, "AGENDADA") + "NOVO;FONE;01;Primeiro;;\n");
        Path depois = a.csv("RDT_menu.csv", a.estado(item, "INSTALADA"));
        String entradas = "1\nadmin\nsenha-admin\n20\n" + inicial + "\ns\n15\n2\n20\n" + depois
            + "\nn\n22\n14\n3\nn\n5\n1\napoio\nsenha-apoio\n23\n1\ns\nConferido\n15\n1\n0\n";
        var entradaAnterior = System.in;
        var saidaAnterior = System.out;
        var captura = new ByteArrayOutputStream();
        try (var saida = new PrintStream(captura, true, StandardCharsets.UTF_8)) {
            System.setIn(new ByteArrayInputStream(entradas.getBytes(StandardCharsets.UTF_8)));
            System.setOut(saida);
            Main.main(new String[] {a.base.toString(), a.base.resolveSibling("exportacao.xlsx").toString()});
        } finally {
            System.setIn(entradaAnterior);
            System.setOut(saidaAnterior);
        }
        String texto = captura.toString(StandardCharsets.UTF_8);
        assertTrue(texto.contains("Contratos novos: 1 | Estados iniciais: 1"));
        assertTrue(texto.contains("Cadastro importado de VNA_menu.csv (VNA)"));
        assertTrue(texto.contains("ESTADO_ITEM"));
        assertTrue(texto.contains("Decisão registrada: APROVADA"));
        assertTrue(texto.contains("Item " + item + " - INSTALADA"));
        assertFalse(a.usuarios.listar().stream().filter(u -> u.getId() == a.vendedor.getId())
            .findFirst().orElseThrow().isAtivo());
    }

    @Test
    public void conciliaItemExternoComAuditoriaEReutilizaAposReabrir() throws Exception {
        Ambiente a = new Ambiente();
        var servico = new ServicoVendas(a.dados, a.usuarios);
        servico.cadastrarContrato(a.vendedor, 1, "RDT", "000123");
        var produto = servico.cadastrarProduto(a.admin, "TV", "TV", "TV", BigDecimal.TEN, "", false);
        var solicitado = new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE);
        var venda = servico.criarRascunho(a.vendedor, 1, "RDT", "000123", List.of(solicitado, solicitado));
        var itens = servico.confirmar(a.vendedor, venda.getId()).getItens();
        int primeiro = itens.getFirst().getId();
        int segundo = itens.getLast().getId();
        String cabecalho = "NUMERO;CLIENTE_ID;EMPRESA_ID;ORIGEM_ITEM;ITEM_EXTERNO_ID;ITEM_ID;MOTIVO_VINCULO\n";
        var vinculo = a.csv("conciliacao.csv", cabecalho + "000123;1;RDT;ORIGEM TESTE;00007;" + segundo + ";Conferido\n");
        var estados = a.csv("estados.csv", "NUMERO;CLIENTE_ID;ATIVO;EMPRESA_ID;ORIGEM_ITEM;ITEM_EXTERNO_ID;STATUS\n"
            + "000123;1;true;RDT;ORIGEM TESTE;00007;AGENDADA\n");

        assertEquals(1, a.importacao.importar(estados, a.apoio, true).pendencias().size());
        assertThrows(IllegalArgumentException.class, () -> a.importacao.importar(vinculo, a.vendedor));
        assertEquals(1, a.importacao.importar(vinculo, a.apoio).vinculosConciliados());
        var reaberto = new ServicoImportacao(new RepositorioUsuariosExcel(a.base));
        assertEquals(0, reaberto.importar(vinculo, a.apoio).vinculosConciliados());
        var historico = new RepositorioVendasExcel(a.base).listarVinculosItensExternos().getFirst();
        assertEquals("00007", historico.chave().identificador());
        assertEquals(a.apoio.getId(), historico.responsavelId());
        assertEquals("Conferido", historico.motivo());
        assertEquals("conciliacao.csv", historico.arquivo());
        assertEquals(segundo, historico.itemId());
        assertTrue(a.dados.possuiVinculoUsuario(a.apoio.getId()));

        var conflito = a.csv("conflito.csv", cabecalho
            + "000123;1;RDT;ORIGEM TESTE;00008;" + primeiro + ";Primeira linha válida\n"
            + "000123;1;RDT;ORIGEM TESTE;00007;" + primeiro + ";Conflito\n");
        assertThrows(IllegalArgumentException.class, () -> reaberto.importar(conflito, a.admin));
        assertEquals(1, a.dados.listarVinculosItensExternos().size());
        var empresaErrada = a.csv("outra-empresa.csv", cabecalho
            + "000123;1;VNA;ORIGEM TESTE;00008;" + primeiro + ";Empresa divergente\n");
        assertThrows(IllegalArgumentException.class, () -> reaberto.importar(empresaErrada, a.admin));
        var idsIncompativeis = a.csv("ids-conflitantes.csv",
            "NUMERO;CLIENTE_ID;ATIVO;EMPRESA_ID;ORIGEM_ITEM;ITEM_EXTERNO_ID;ITEM_ID;STATUS\n"
                + "000123;1;true;RDT;ORIGEM TESTE;00007;" + primeiro + ";INSTALADA\n");
        assertEquals(1, reaberto.importar(idsIncompativeis, a.admin, true).pendencias().size());
        assertTrue(a.dados.listarHistorico(1).isEmpty());

        assertEquals(1, reaberto.importar(estados, a.admin, true).estadosIniciais());
        assertEquals(0, reaberto.importar(estados, a.admin, true).estadosIniciais());
        assertEquals(StatusVenda.CADASTRADA, a.ciclo.consultar(1, a.apoio).get(primeiro));
        assertEquals(StatusVenda.AGENDADA, a.ciclo.consultar(1, a.apoio).get(segundo));
        assertEquals(1, a.dados.listarHistorico(1).size());
    }


    @Test
    public void revisaoDeEstadoPreservaArquivoMotivoEDeduplicaOutraCopia() throws Exception {
        Ambiente a = new Ambiente();
        int item = a.vendaConfirmada();
        var entrada = a.csv("estados-origem.csv", a.estado(item, "AGENDADA"));
        var copia = a.csv("estados-copia.csv", a.estado(item, "AGENDADA"));
        var primeiro = a.importacao.importar(entrada, a.admin);
        assertEquals(1, primeiro.solicitacoes().size());
        assertTrue(a.importacao.importar(copia, a.admin).solicitacoes().isEmpty());
        var pedido = primeiro.solicitacoes().getFirst();
        a.importacao.revisar(pedido.id(), a.apoio, true, "Conferido com a origem");
        var evento = new RepositorioVendasExcel(a.base).listarHistorico(1).getFirst();
        assertEquals(a.apoio.getId(), evento.responsavelId());
        assertTrue(evento.motivo().contains("estados-origem.csv"));
        assertTrue(evento.motivo().contains("Conferido com a origem"));
    }

    private final class Ambiente {
        final Path base = pasta.getRoot().toPath().resolve("base.xlsx");
        final RepositorioUsuariosExcel usuarios = new RepositorioUsuariosExcel(base);
        final RepositorioVendasExcel dados = new RepositorioVendasExcel(base);
        final Usuario admin = new Administrador(1, "Admin", "admin", Senhas.gerarHash("senha-admin"), true);
        final Usuario apoio = new Apoio(2, "Apoio", "apoio", Senhas.gerarHash("senha-apoio"), true);
        final Usuario vendedor = new Vendedor(3, "Vendedor", "vend", "hash", true, "V-1");
        final ServicoImportacao importacao = new ServicoImportacao(usuarios);
        final ServicoCancelamento ciclo = new ServicoCancelamento(usuarios);

        Ambiente() {
            usuarios.salvar(admin);
            usuarios.salvar(apoio);
            usuarios.salvar(vendedor);
            dados.salvar(new Cliente(1, "01", "Primeiro", true));
            dados.salvar(new Cliente(2, "02", "Segundo", true));
        }

        int vendaConfirmada() {
            var vendas = new ServicoVendas(dados, usuarios);
            vendas.cadastrarContrato(vendedor, 1, "CT-01");
            Produto produto = vendas.cadastrarProduto(admin, "TV", "TV", "TV", BigDecimal.TEN, "", false);
            Venda venda = vendas.criarRascunho(vendedor, 1, "CT-01",
                List.of(new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE)));
            return vendas.confirmar(vendedor, venda.getId()).getItens().getFirst().getId();
        }

        Path csv(String nome, String conteudo) throws Exception {
            return Files.writeString(base.resolveSibling(nome), conteudo);
        }

        String estado(int item, String estado) {
            return "Contrato;Produtos;IdCliente;Cliente;ITEM_ID;STATUS\nCT-01;TV;01;Primeiro;"
                + item + ";" + estado + "\n";
        }
    }
}
