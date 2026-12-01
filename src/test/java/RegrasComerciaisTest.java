import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class RegrasComerciaisTest {
    @Rule
    public TemporaryFolder pasta = new TemporaryFolder();

    @Test
    public void importacaoPreservaContratoAteDecisaoPorCampo() throws Exception {
        Path base = pasta.getRoot().toPath().resolve("base.xlsx");
        var usuarios = new RepositorioUsuariosExcel(base);
        var admin = new Administrador(1, "Admin", "admin", "hash", true);
        var apoio = new Apoio(2, "Apoio", "apoio", "hash", true);
        usuarios.salvar(admin);
        usuarios.salvar(apoio);
        var dados = new RepositorioVendasExcel(base);
        dados.salvar(new Cliente(1, "A", "Cliente fictício A", true));
        dados.salvar(new Cliente(2, "B", "Cliente fictício B", true));
        dados.salvar(new Contrato(1, "001", 1, true));
        Path arquivo = pasta.getRoot().toPath().resolve("contratos.csv");
        String origem = "NUMERO;CLIENTE_ID;ATIVO\n001.0;2;false\n002;1;true\n";
        Files.writeString(arquivo, origem);
        var importacao = new ServicoImportacao(usuarios);

        var lote = importacao.importar(arquivo, admin);
        assertEquals(1, lote.contratosCadastrados());
        assertEquals(2, lote.solicitacoes().size());
        assertEquals(1, dados.listarContratos().getFirst().getClienteId());
        assertTrue(dados.listarContratos().getFirst().isAtivo());
        assertTrue(importacao.importar(arquivo, admin).solicitacoes().isEmpty());

        var pedidoCliente = lote.solicitacoes().get(0);
        var pedidoAtivo = lote.solicitacoes().get(1);
        assertEquals(StatusSolicitacao.APROVADA, importacao.revisar(pedidoCliente.id(), apoio, true,
            "Vínculo confirmado").resultado());
        assertEquals(StatusSolicitacao.RECUSADA, importacao.revisar(pedidoAtivo.id(), apoio, false,
            "Contrato permanece ativo").resultado());
        assertEquals(2, dados.listarContratos().getFirst().getClienteId());
        assertTrue(dados.listarContratos().getFirst().isAtivo());
        assertEquals(origem, Files.readString(arquivo));
        var reaberto = new ServicoImportacao(new RepositorioUsuariosExcel(base));
        assertEquals(2, reaberto.listar(apoio).size());
        assertEquals(apoio.getId(), reaberto.listar(apoio).getFirst().decisao().responsavelId());
        assertTrue(reaberto.importar(arquivo, admin).solicitacoes().isEmpty());
    }

    @Test
    public void importaExcelPreservandoZerosAEsquerda() throws Exception {
        Path base = pasta.getRoot().toPath().resolve("base.xlsx");
        var usuarios = new RepositorioUsuariosExcel(base);
        var admin = new Administrador(1, "Admin", "admin", "hash", true);
        usuarios.salvar(admin);
        var dados = new RepositorioVendasExcel(base);
        dados.salvar(new Cliente(1, "A", "Cliente fictício", true));
        Path arquivo = pasta.getRoot().toPath().resolve("contratos.xlsx");
        try (var excel = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
             var saida = Files.newOutputStream(arquivo)) {
            var aba = excel.createSheet("CONTRATOS");
            var cabecalho = aba.createRow(0);
            cabecalho.createCell(0).setCellValue("NUMERO");
            cabecalho.createCell(1).setCellValue("CLIENTE_ID");
            cabecalho.createCell(2).setCellValue("ATIVO");
            var linha = aba.createRow(1);
            linha.createCell(0).setCellValue("00023");
            linha.createCell(1).setCellValue(1);
            linha.createCell(2).setCellValue(true);
            excel.write(saida);
        }
        byte[] original = Files.readAllBytes(arquivo);
        var lote = new ServicoImportacao(usuarios).importar(arquivo, admin);
        assertEquals(1, lote.contratosCadastrados());
        assertEquals("00023", dados.listarContratos().getFirst().getNumero());
        assertArrayEquals(original, Files.readAllBytes(arquivo));
    }

    @Test
    public void comissoesConfirmadasDistinguemCalculoElegibilidadeEPreco() {
        ItemVenda tv = item(1, "TV", "TV", 1);
        ItemVenda chip = item(2, "CHIP", "Plano sem tabela", 1);
        ItemVenda virtua = item(3, "VIRTUA", "VIRTUA 600 MB", 1);
        ItemVenda fone = item(4, "FONE", "Fone", 1);
        ItemVenda solar = item(5, "VIRTUA", "SOLAR VIRTUA 600 MB", 1);
        ItemVenda mesh = item(6, "Wi-Fi Mesh", "Mesh", 3);
        CalculadoraComissao calculadora = new CalculadoraComissao();
        assertEquals(valor("89.00"), calculadora.calcular(tv, List.of(tv)));
        assertEquals(valor("89.00"), calculadora.calcular(tv, List.of(tv, chip)));
        assertEquals(valor("119.00"), calculadora.calcular(tv, List.of(tv, virtua)));
        assertEquals(valor("139.00"), calculadora.calcular(tv, List.of(tv, virtua, chip)));
        assertEquals(valor("79.90"), calculadora.calcular(virtua, List.of(virtua)));
        assertEquals(valor("99.90"), calculadora.calcular(solar, List.of(solar)));
        assertEquals(valor("35.00"), calculadora.calcular(fone, List.of(fone)));
        assertEquals(valor("45.00"), calculadora.calcular(mesh, List.of(mesh)));
        assertTrue(calculadora.calcular(chip, List.of(chip)).isEmpty());
        assertTrue(calculadora.calcular(tv, List.of(tv, fone)).isEmpty());
        assertTrue(calculadora.calcular(tv, List.of(tv, virtua, solar)).isEmpty());
        assertEquals(virtua, SeletorProdutoPrincipal.selecionar(List.of(virtua, solar, tv)).orElseThrow());
        assertEquals(mesh, SeletorProdutoPrincipal.selecionar(List.of(mesh)).orElseThrow());
        ItemVenda meshSegundo = item(7, "WI-FI MESH", "Segundo Mesh", 1);
        assertEquals(mesh, SeletorProdutoPrincipal.selecionar(List.of(meshSegundo, mesh)).orElseThrow());
        var apurador = new ApuradorComissoes();
        for (StatusVenda estado : StatusVenda.values()) {
            var apurada = apurador.apurar(tv, List.of(tv), estado);
            assertEquals(valor("89.00"), apurada.calculada());
            assertEquals(estado == StatusVenda.INSTALADA, apurada.elegivel().isPresent());
        }
    }

    @Test
    public void mudancaTecnologicaSobreviveReaberturaESaiDaElegibilidadeAoCancelar() {
        Path base = pasta.getRoot().toPath().resolve("base.xlsx");
        var usuarios = new RepositorioUsuariosExcel(base);
        var vendedor = new Vendedor(1, "Vendedor", "vendedor", "hash", true, "V01");
        var outro = new Vendedor(2, "Outro", "outro", "hash", true, "V02");
        var apoio = new Apoio(3, "Apoio", "apoio", "hash", true);
        usuarios.salvar(vendedor);
        usuarios.salvar(outro);
        usuarios.salvar(apoio);
        var apurador = new ApuradorComissoes();
        var servico = new ServicoMudancaTecnologia(usuarios);
        assertThrows(IllegalArgumentException.class, () -> servico.cadastrar(vendedor, outro.getId()));
        MudancaTecnologia mudanca = servico.cadastrar(vendedor, vendedor.getId());
        assertEquals(valor("5.00"), apurador.apurar(mudanca).elegivel());
        assertTrue(servico.listar(outro).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> servico.cancelar(vendedor, mudanca.getId(), "Motivo"));
        servico.cancelar(apoio, mudanca.getId(), "Operação revertida");
        var reaberto = new ServicoMudancaTecnologia(new RepositorioUsuariosExcel(base));
        var cancelada = reaberto.listar(vendedor).getFirst();
        assertEquals(mudanca.getCadastradaEm(), cancelada.getCadastradaEm());
        assertEquals(StatusVenda.CANCELADA, cancelada.getStatus());
        assertEquals(valor("5.00"), apurador.apurar(cancelada).calculada());
        assertTrue(apurador.apurar(cancelada).elegivel().isEmpty());
        assertTrue(new RepositorioVendasExcel(base).listarVendas().isEmpty());
    }

    private static Optional<BigDecimal> valor(String decimal) {
        return Optional.of(new BigDecimal(decimal));
    }

    private static ItemVenda item(int id, String categoria, String nome, int quantidade) {
        Produto produto = new Produto(id, "P-" + id, nome, categoria,
            new BigDecimal("200.00"), "unidade", false, true);
        return ItemVenda.rascunho(id, id, BigDecimal.valueOf(quantidade)).confirmar(produto);
    }
}
