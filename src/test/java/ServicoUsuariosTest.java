import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.Files;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class ServicoUsuariosTest {
    @Rule
    public TemporaryFolder pasta = new TemporaryFolder();

    @Test
    public void editaPorIdERejeitaLoginDuplicadoSemAlterarDados() {
        var repositorio = repositorio();
        var admin = admin(1);
        var vendedor = new Vendedor(2, "Vendedor", "venda", "hash", true, "V01");
        repositorio.salvar(admin);
        repositorio.salvar(vendedor);
        var servico = new ServicoUsuarios(repositorio);

        assertThrows(IllegalArgumentException.class,
            () -> servico.alterar(admin, 2, "Outro nome", " ADMIN1 "));
        assertEquals("Vendedor", servico.listar(admin).get(1).getNome());
        assertThrows(IllegalArgumentException.class,
            () -> servico.alterar(vendedor, 2, "Outro nome", "novo"));

        Usuario editado = servico.alterar(admin, 2, "Outro nome", "novo");
        assertEquals(2, editado.getId());
        Vendedor persistido = (Vendedor) servico.listar(admin).get(1);
        assertEquals("Outro nome", persistido.getNome());
        assertEquals("novo", persistido.getLogin());
        assertEquals("hash", persistido.getSenhaHash());
        assertEquals("V01", persistido.getMatricula());
        assertTrue(persistido.isAtivo());
    }

    @Test
    public void protegeUltimoAdministradorEPermiteDesativarAPropriaContaComOutroAtivo() {
        var repositorio = repositorio();
        var primeiro = admin(1);
        var segundo = admin(2);
        repositorio.salvar(primeiro);
        var servico = new ServicoUsuarios(repositorio);

        assertThrows(IllegalArgumentException.class, () -> servico.alterarSituacao(primeiro, 1, false));
        assertTrue(servico.listar(primeiro).get(0).isAtivo());

        repositorio.salvar(segundo);
        assertFalse(servico.alterarSituacao(primeiro, 1, false).isAtivo());
        assertThrows(IllegalArgumentException.class, () -> servico.listar(primeiro));
        assertThrows(IllegalArgumentException.class, () -> servico.alterarSituacao(segundo, 2, false));
        assertTrue(servico.alterarSituacao(segundo, 1, true).isAtivo());
        assertEquals(2, servico.listar(primeiro).size());
    }

    @Test
    public void menuAtualizaSessaoAoEditarLoginEEncerraAoDesativarPropriaConta() {
        Path arquivo = pasta.getRoot().toPath().resolve("base.xlsx");
        var repositorio = new RepositorioUsuariosExcel(arquivo);
        repositorio.salvar(new Administrador(1, "Admin 1", "admin1", Senhas.gerarHash("senha"), true));
        repositorio.salvar(admin(2));

        InputStream entradaAnterior = System.in;
        PrintStream saidaAnterior = System.out;
        var captura = new ByteArrayOutputStream();
        String comandos = "1\nadmin1\nsenha\n13\n1\nNome editado\nnovo\n12\n14\n1\nn\n0\n";
        try (var saida = new PrintStream(captura, true, StandardCharsets.UTF_8)) {
            System.setIn(new ByteArrayInputStream(comandos.getBytes(StandardCharsets.UTF_8)));
            System.setOut(saida);
            Main.main(new String[] {arquivo.toString()});
        } finally {
            System.setIn(entradaAnterior);
            System.setOut(saidaAnterior);
        }

        String texto = captura.toString(StandardCharsets.UTF_8);
        assertTrue(texto.contains("Usuário atualizado."));
        assertTrue(texto.contains("Nome editado (novo) - Administrador - Ativo"));
        assertTrue(texto.contains("Sessão encerrada."));
        assertFalse(repositorio.listar().get(0).isAtivo());
    }

    @Test
    public void excluiContaSemVinculosEInvalidaSessaoSemReutilizarId() {
        var repositorio = repositorio();
        var admin = admin(1);
        repositorio.salvar(admin);
        var autenticacao = new ServicoAutenticacao(repositorio);
        Usuario usuario = autenticacao.cadastrar(admin, "APOIO", "Apoio", "apoio", "senha", "");
        Usuario sessao = autenticacao.autenticar("apoio", "senha");

        new ServicoUsuarios(repositorio).excluir(admin, usuario.getId());

        assertEquals(1, new RepositorioUsuariosExcel(repositorio.caminhoBase()).listar().size());
        assertThrows(IllegalArgumentException.class, () -> autenticacao.autenticar("apoio", "senha"));
        assertThrows(IllegalArgumentException.class,
            () -> new ServicoAutorizacao(repositorio).exigirContaAtiva(sessao));
        Usuario novo = autenticacao.cadastrar(admin, "APOIO", "Outro apoio", "apoio", "senha", "");
        assertTrue(novo.getId() > usuario.getId());
        assertThrows(IllegalArgumentException.class,
            () -> new ServicoAutorizacao(repositorio).exigirContaAtiva(sessao));
    }

    @Test
    public void exclusaoExigeAdministradorAtualDaBase() throws Exception {
        var repositorio = repositorio();
        var admin = admin(1);
        var vendedor = vendedor();
        repositorio.salvar(admin);
        repositorio.salvar(vendedor);
        var servico = new ServicoUsuarios(repositorio);
        byte[] anterior = Files.readAllBytes(repositorio.caminhoBase());
        assertThrows(IllegalArgumentException.class, () -> servico.excluir(null, 2));
        assertThrows(IllegalArgumentException.class, () -> servico.excluir(vendedor, 1));
        assertThrows(IllegalArgumentException.class, () -> servico.excluir(admin(9), 2));
        assertThrows(IllegalArgumentException.class, () -> servico.excluir(admin, 99));
        assertArrayEquals(anterior, Files.readAllBytes(repositorio.caminhoBase()));

        repositorio.salvar(new Administrador(1, "Admin 1", "admin1", "hash", false));
        anterior = Files.readAllBytes(repositorio.caminhoBase());
        assertThrows(IllegalArgumentException.class, () -> servico.excluir(admin, 2));
        assertArrayEquals(anterior, Files.readAllBytes(repositorio.caminhoBase()));
        repositorio.salvar(new Apoio(1, "Admin 1", "admin1", "hash", true));
        anterior = Files.readAllBytes(repositorio.caminhoBase());
        assertThrows(IllegalArgumentException.class, () -> servico.excluir(admin, 2));
        assertArrayEquals(anterior, Files.readAllBytes(repositorio.caminhoBase()));
    }

    @Test
    public void protegeUltimoAdministradorEImpedeExcluirAPropriaConta() throws Exception {
        var repositorio = repositorio();
        var admin = admin(1);
        repositorio.salvar(admin);
        var servico = new ServicoUsuarios(repositorio);
        byte[] anterior = Files.readAllBytes(repositorio.caminhoBase());
        assertTrue(assertThrows(IllegalArgumentException.class, () -> servico.excluir(admin, 1))
            .getMessage().contains("último administrador ativo"));
        assertArrayEquals(anterior, Files.readAllBytes(repositorio.caminhoBase()));

        repositorio.salvar(admin(2));
        anterior = Files.readAllBytes(repositorio.caminhoBase());
        assertTrue(assertThrows(IllegalArgumentException.class, () -> servico.excluir(admin, 1))
            .getMessage().contains("própria conta"));
        assertArrayEquals(anterior, Files.readAllBytes(repositorio.caminhoBase()));
        servico.alterarSituacao(admin, 2, false);
        servico.excluir(admin, 2);
        assertEquals(List.of(1), repositorio.listar().stream().map(Usuario::getId).toList());
    }

    @Test
    public void impedeExcluirVendedorComVendaMesmoDesativado() throws Exception {
        var repositorio = repositorio();
        prepararVenda(repositorio);
        var servico = new ServicoUsuarios(repositorio);
        servico.alterarSituacao(admin(1), 2, false);
        verificarVinculo(repositorio, 2);
    }

    @Test
    public void preservaSolicitantePendenteERevisorDeAlteracaoDecidida() throws Exception {
        var repositorio = repositorio();
        repositorio.salvar(admin(1));
        var solicitante = new Apoio(3, "Solicitante", "solicitante", "hash", true);
        var revisor = new Apoio(4, "Revisor", "revisor", "hash", true);
        repositorio.salvar(solicitante);
        repositorio.salvar(revisor);
        var dados = new RepositorioVendasExcel(repositorio.caminhoBase());
        dados.salvar(new Cliente(1, "CLI", "Cliente", true));
        dados.salvar(new Contrato(1, "001", 1, true));
        var importacao = new ServicoImportacao(repositorio);
        var pedido = importacao.solicitar(1, SolicitacaoAlteracao.Campo.ATIVO, "false", solicitante);
        verificarVinculo(repositorio, 3);
        importacao.revisar(pedido.id(), revisor, true, "Conferido");
        verificarVinculo(repositorio, 3);
        verificarVinculo(repositorio, 4);
    }

    @Test
    public void preservaResponsavelPorHistoricoDeItem() throws Exception {
        var repositorio = repositorio();
        Venda venda = prepararVenda(repositorio);
        var apoio = new Apoio(3, "Apoio", "apoio", "hash", true);
        repositorio.salvar(apoio);
        new ServicoCancelamento(repositorio).transicionar(venda.getContratoId(),
            venda.getItens().getFirst().getId(), StatusVenda.AGENDADA, apoio, "Agendamento");
        verificarVinculo(repositorio, 3);
    }

    @Test
    public void preservaVendedorEResponsavelPorMudancaCancelada() throws Exception {
        var repositorio = repositorio();
        repositorio.salvar(admin(1));
        repositorio.salvar(vendedor());
        var apoio = new Apoio(3, "Apoio", "apoio", "hash", true);
        repositorio.salvar(apoio);
        var mudancas = new ServicoMudancaTecnologia(repositorio);
        var mudanca = mudancas.cadastrar(vendedor(), 2);
        mudancas.cancelar(apoio, mudanca.getId(), "Cancelada");
        verificarVinculo(repositorio, 2);
        verificarVinculo(repositorio, 3);
    }

    @Test
    public void preservaResponsavelPorCadastroImportadoSemVenda() throws Exception {
        var repositorio = repositorio();
        repositorio.salvar(admin(1));
        var apoio = new Apoio(3, "Apoio", "apoio", "hash", true);
        repositorio.salvar(apoio);
        new RepositorioVendasExcel(repositorio.caminhoBase()).salvar(new Cliente(1, "CLI", "Cliente", true));
        Path entrada = pasta.getRoot().toPath().resolve("contratos.csv");
        Files.writeString(entrada, "NUMERO;CLIENTE_ID;ATIVO\n000123;1;true\n");
        assertEquals(1, new ServicoImportacao(repositorio).importar(entrada, apoio).contratosCadastrados());
        verificarVinculo(repositorio, 3);
    }

    @Test
    public void preservaResponsavelPorApuracaoFechada() throws Exception {
        var repositorio = repositorio();
        Venda venda = prepararVenda(repositorio);
        repositorio.salvar(admin(4));
        var linha = new ApuracaoFechada.Linha(ApuracaoFechada.Tipo.VENDA, venda.getId(),
            venda.getItens().getFirst().getId(), 2, "TV", BigDecimal.TEN, null, BigDecimal.TEN);
        var apuracao = new ApuracaoFechada(UUID.randomUUID(), LocalDate.of(2026, 10, 1),
            LocalDate.of(2026, 10, 31), LocalDateTime.of(2026, 11, 1, 10, 0), 4, "Administrador", List.of(linha));
        new RepositorioVendasExcel(repositorio.caminhoBase()).registrarApuracaoFechada(apuracao);
        verificarVinculo(repositorio, 4);
    }

    @Test
    public void baseComercialInvalidaImpedeExclusao() throws Exception {
        var repositorio = repositorio();
        repositorio.salvar(admin(1));
        repositorio.salvar(vendedor());
        Path arquivo = repositorio.caminhoBase();
        try (var entrada = new ByteArrayInputStream(Files.readAllBytes(arquivo));
             var planilha = new XSSFWorkbook(entrada)) {
            planilha.createSheet("VENDAS").createRow(0).createCell(0).setCellValue("INVALIDO");
            try (var saida = Files.newOutputStream(arquivo)) {
                planilha.write(saida);
            }
        }
        byte[] anterior = Files.readAllBytes(arquivo);
        assertThrows(PersistenciaVendasException.class,
            () -> new ServicoUsuarios(repositorio).excluir(admin(1), 2));
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
    }

    @Test
    public void menuCancelaEConfirmaExclusaoSemPermitirAcessoDeVendedor() {
        var repositorio = repositorio();
        repositorio.salvar(new Administrador(1, "Admin 1", "admin1", Senhas.gerarHash("senha"), true));
        repositorio.salvar(new Vendedor(2, "Vendedor", "venda", Senhas.gerarHash("senha"), true, "V01"));
        String recusa = executarMenu(repositorio, "1\nvenda\nsenha\n24\n0\n");
        assertFalse(recusa.contains("ID do usuário:"));
        assertEquals(2, repositorio.listar().size());
        String cancelamento = executarMenu(repositorio, "1\nadmin1\nsenha\n24\n2\nn\n0\n");
        assertTrue(cancelamento.contains("Exclusão cancelada."));
        assertEquals(2, repositorio.listar().size());
        String exclusao = executarMenu(repositorio, "1\nadmin1\nsenha\n24\n2\ns\n12\n0\n");
        assertTrue(exclusao.contains("Usuário excluído."));
        assertEquals(1, repositorio.listar().size());
    }

    private String executarMenu(RepositorioUsuariosExcel repositorio, String comandos) {
        InputStream entradaAnterior = System.in;
        PrintStream saidaAnterior = System.out;
        var captura = new ByteArrayOutputStream();
        Path arquivo = repositorio.caminhoBase();
        try (var saida = new PrintStream(captura, true, StandardCharsets.UTF_8)) {
            System.setIn(new ByteArrayInputStream(comandos.getBytes(StandardCharsets.UTF_8)));
            System.setOut(saida);
            Main.main(new String[] {arquivo.toString(), arquivo.resolveSibling("exportacao.xlsx").toString()});
        } finally {
            System.setIn(entradaAnterior);
            System.setOut(saidaAnterior);
        }
        return captura.toString(StandardCharsets.UTF_8);
    }

    private void verificarVinculo(RepositorioUsuariosExcel repositorio, int id) throws Exception {
        Path arquivo = repositorio.caminhoBase();
        byte[] anterior = Files.readAllBytes(arquivo);
        byte[] backup = Files.readAllBytes(arquivo.resolveSibling("base.xlsx.bak"));
        var servico = new ServicoUsuarios(repositorio);
        assertTrue(assertThrows(IllegalArgumentException.class, () -> servico.excluir(admin(1), id))
            .getMessage().contains("vínculos"));
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        assertArrayEquals(backup, Files.readAllBytes(arquivo.resolveSibling("base.xlsx.bak")));
    }

    private Venda prepararVenda(RepositorioUsuariosExcel repositorio) {
        repositorio.salvar(admin(1));
        repositorio.salvar(vendedor());
        var servico = new ServicoVendas(new RepositorioVendasExcel(repositorio.caminhoBase()), repositorio,
            repositorio.caminhoBase().resolveSibling("exportacao.xlsx"));
        Cliente cliente = servico.cadastrarCliente(vendedor(), "CLI", "Cliente");
        Produto produto = servico.cadastrarProduto(admin(1), "TV", "TV", "TV", BigDecimal.TEN, "", false);
        servico.cadastrarContrato(vendedor(), cliente.getId(), "001", "000123");
        Venda venda = servico.criarRascunho(vendedor(), cliente.getId(), "001", "000123",
            List.of(new ServicoVendas.ItemSolicitado(produto.getId(), BigDecimal.ONE)));
        return servico.confirmar(vendedor(), venda.getId());
    }

    private Vendedor vendedor() {
        return new Vendedor(2, "Vendedor", "venda", "hash", true, "V01");
    }

    private RepositorioUsuariosExcel repositorio() {
        return new RepositorioUsuariosExcel(pasta.getRoot().toPath().resolve("base.xlsx"));
    }

    private Administrador admin(int id) {
        return new Administrador(id, "Admin " + id, "admin" + id, "hash", true);
    }
}
