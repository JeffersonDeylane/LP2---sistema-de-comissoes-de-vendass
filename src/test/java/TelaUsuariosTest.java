import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.beans.PropertyChangeListener;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeFalse;

public class TelaUsuariosTest {
    @Rule public TemporaryFolder pasta = new TemporaryFolder();
    private Path arquivo;
    private RepositorioUsuariosExcel repositorio;
    private Administrador administrador;
    private TelaPrincipal tela;
    private TelaUsuarios painel;
    private JTable tabela;
    private JTextField campoNome;
    private JTextField campoLogin;
    private JTextField campoMatricula;
    private JPasswordField campoSenha;
    private JComboBox<?> campoPerfil;
    private JTextArea mensagem;
    private final AtomicInteger saidas = new AtomicInteger();

    @Before public void prepararTela() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        arquivo = pasta.getRoot().toPath().resolve("base.xlsx");
        repositorio = new RepositorioUsuariosExcel(arquivo);
        administrador = new Administrador(1, "Administrador", "admin", "hash admin", true);
        repositorio.salvar(administrador);
        repositorio.salvar(new Vendedor(2, "Vendedor", "vendedor", "hash vendedor", true, "V02"));
        SwingUtilities.invokeAndWait(() -> {
            tela = new TelaPrincipal(administrador, new ServicoUsuarios(repositorio),
                new ServicoAutenticacao(repositorio), saidas::incrementAndGet);
            painel = componentes(tela.getContentPane()).stream().filter(TelaUsuarios.class::isInstance)
                .map(TelaUsuarios.class::cast).findFirst().orElseThrow();
            tabela = componentes(painel).stream().filter(JTable.class::isInstance)
                .map(JTable.class::cast).findFirst().orElseThrow();
            campoNome = campo("Nome", JTextField.class);
            campoLogin = campo("Login", JTextField.class);
            campoMatricula = campo("Matrícula", JTextField.class);
            campoSenha = campo("Senha", JPasswordField.class);
            campoPerfil = campo("Perfil", JComboBox.class);
            mensagem = componentes(painel).stream().filter(JTextArea.class::isInstance)
                .map(JTextArea.class::cast).findFirst().orElseThrow();
        });
        aguardar(() -> botao("Usuários").doClick());
    }

    @After public void fecharTela() throws Exception {
        if (tela != null) SwingUtilities.invokeAndWait(() -> tela.dispose());
    }

    @Test public void listaUsuariosComMatriculaSemExibirHash() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(2, tabela.getRowCount());
            assertEquals("V02", tabela.getValueAt(1, 5));
            for (int coluna = 0; coluna < tabela.getColumnCount(); coluna++) {
                assertFalse(tabela.getColumnName(coluna).contains("HASH"));
            }
            assertEquals("Usuários carregados.", mensagem.getText());
        });
    }

    @Test public void camposObrigatoriosNaoAlteramBase() throws Exception {
        byte[] antes = Files.readAllBytes(arquivo);
        aguardar(() -> botao("Salvar").doClick());
        SwingUtilities.invokeAndWait(() -> assertEquals("Informe o nome e o login.", mensagem.getText()));
        aguardar(() -> {
            preencherCadastro("VENDEDOR", "novo");
            campoMatricula.setText("");
            botao("Salvar").doClick();
        });
        SwingUtilities.invokeAndWait(() -> assertEquals(
            "Informe a senha e, para vendedor, a matrícula.", mensagem.getText()));
        assertArrayEquals(antes, Files.readAllBytes(arquivo));
    }

    @Test public void cadastraTresPerfisEmSegundoPlanoSemDuplicarClique() throws Exception {
        for (String perfil : List.of("VENDEDOR", "APOIO", "ADMINISTRADOR")) {
            String login = "novo." + perfil.toLowerCase(java.util.Locale.ROOT);
            int quantidade = repositorio.listar().size();
            aguardar(() -> {
                preencherCadastro(perfil, login);
                assertTrue(campoSenha.echoCharIsSet());
                botao("Salvar").doClick();
                assertFalse(botao("Salvar").isEnabled());
                assertFalse(campoNome.isEnabled());
                assertEquals("Salvando usuário...", mensagem.getText());
                botao("Salvar").doClick();
            });
            assertEquals(quantidade + 1, repositorio.listar().size());
            assertEquals(perfil, new ServicoAutenticacao(repositorio).autenticar(login, "senha teste")
                .getClass().getSimpleName().toUpperCase(java.util.Locale.ROOT));
            SwingUtilities.invokeAndWait(() -> {
                assertEquals("Usuário cadastrado.", mensagem.getText());
                assertEquals(0, campoSenha.getPassword().length);
            });
        }
    }

    @Test public void editaNomeELoginPreservandoDadosDoVendedor() throws Exception {
        aguardar(() -> {
            selecionar(2);
            assertFalse(campoPerfil.isEnabled());
            assertFalse(campoMatricula.isEnabled());
            assertFalse(campoSenha.isEnabled());
            campoNome.setText("Vendedor atualizado");
            campoLogin.setText("vendedor.novo");
            botao("Salvar").doClick();
        });
        Vendedor salvo = (Vendedor) new RepositorioUsuariosExcel(arquivo).listar().get(1);
        assertEquals("Vendedor atualizado", salvo.getNome());
        assertEquals("vendedor.novo", salvo.getLogin());
        assertEquals("V02", salvo.getMatricula());
        assertEquals("hash vendedor", salvo.getSenhaHash());
        assertTrue(salvo.isAtivo());
    }

    @Test public void ativaEDesativaUsuarioPersistindoSituacao() throws Exception {
        aguardar(() -> { selecionar(2); botao("Desativar").doClick(); });
        assertFalse(repositorio.listar().get(1).isAtivo());
        aguardar(() -> { selecionar(2); botao("Ativar").doClick(); });
        assertTrue(new RepositorioUsuariosExcel(arquivo).listar().get(1).isAtivo());
    }

    @Test public void cancelaExclusaoSemAlterarBaseNemTabela() throws Exception {
        byte[] anterior = Files.readAllBytes(arquivo);
        aguardar(() -> { selecionar(2); responderExclusao("Cancelar"); });
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        SwingUtilities.invokeAndWait(() -> assertEquals(2, tabela.getRowCount()));
    }

    @Test public void excluiUsuarioAposConfirmacaoEAtualizaTabela() throws Exception {
        aguardar(() -> {
            selecionar(2);
            responderExclusao("Excluir");
            assertFalse(botao("Excluir").isEnabled());
            assertFalse(botao("Atualizar").isEnabled());
        });
        assertEquals(1, new RepositorioUsuariosExcel(arquivo).listar().size());
        assertEquals(3, new RepositorioUsuariosExcel(arquivo).proximoId());
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(1, tabela.getRowCount());
            assertEquals("Usuário excluído.", mensagem.getText());
            assertFalse(botao("Excluir").isEnabled());
        });
    }

    @Test public void naoOfereceExclusaoDaPropriaConta() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            selecionar(1);
            assertFalse(botao("Excluir").isEnabled());
            selecionar(2);
            assertTrue(botao("Excluir").isEnabled());
        });
    }

    @Test public void vinculoImpedeExclusaoEExibeOrientacaoParaDesativar() throws Exception {
        new ServicoMudancaTecnologia(repositorio).cadastrar(administrador, 2);
        byte[] anterior = Files.readAllBytes(arquivo);
        aguardar(() -> { selecionar(2); responderExclusao("Excluir"); });
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        SwingUtilities.invokeAndWait(() -> {
            assertEquals(2, tabela.getRowCount());
            assertTrue(mensagem.getText().contains("Desative a conta"));
            assertTrue(botao("Excluir").isEnabled());
        });
    }

    @Test public void falhaNoBackupNaoConfirmaExclusaoEPermiteTentarNovamente() throws Exception {
        Path backup = arquivo.resolveSibling("base.xlsx.bak");
        Files.delete(backup);
        Files.createDirectory(backup);
        byte[] anterior = Files.readAllBytes(arquivo);
        aguardar(() -> { selecionar(2); responderExclusao("Excluir"); });
        verificarErroDeArquivo();
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        SwingUtilities.invokeAndWait(() -> assertEquals(2, tabela.getRowCount()));
        Files.delete(backup);
        aguardar(() -> responderExclusao("Excluir"));
        assertEquals(1, repositorio.listar().size());
    }

    @Test public void administradorDesativadoAposAbrirTelaNaoConsegueExcluir() throws Exception {
        repositorio.salvar(new Administrador(1, "Administrador", "admin", "hash admin", false));
        byte[] anterior = Files.readAllBytes(arquivo);
        aguardar(() -> { selecionar(2); responderExclusao("Excluir"); });
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        SwingUtilities.invokeAndWait(() -> assertTrue(mensagem.getText().contains("Usuário inativo")));
    }

    @Test public void loginDuplicadoNaoExibeSucessoNemGrava() throws Exception {
        byte[] antes = Files.readAllBytes(arquivo);
        aguardar(() -> { preencherCadastro("APOIO", " ADMIN "); botao("Salvar").doClick(); });
        SwingUtilities.invokeAndWait(() -> {
            assertEquals("Este login já está cadastrado.", mensagem.getText());
            assertTrue(botao("Salvar").isEnabled());
        });
        assertArrayEquals(antes, Files.readAllBytes(arquivo));
    }

    @Test public void leituraInvalidaPermiteCorrigirArquivoETentarNovamente() throws Exception {
        byte[] original = Files.readAllBytes(arquivo);
        Files.writeString(arquivo, "base inválida");
        byte[] invalido = Files.readAllBytes(arquivo);
        aguardar(() -> botao("Atualizar").doClick());
        verificarErroDeArquivo();
        assertArrayEquals(invalido, Files.readAllBytes(arquivo));
        Files.write(arquivo, original);
        aguardar(() -> botao("Atualizar").doClick());
        SwingUtilities.invokeAndWait(() -> assertEquals("Usuários carregados.", mensagem.getText()));
    }

    @Test public void falhaNoBackupNaoConfirmaCadastroEPermiteNovaTentativa() throws Exception {
        Path backup = arquivo.resolveSibling("base.xlsx.bak");
        Files.delete(backup);
        Files.createDirectory(backup);
        byte[] antes = Files.readAllBytes(arquivo);
        aguardar(() -> { preencherCadastro("APOIO", "novo.apoio"); botao("Salvar").doClick(); });
        verificarErroDeArquivo();
        assertArrayEquals(antes, Files.readAllBytes(arquivo));
        assertEquals(2, repositorio.listar().size());
        Files.delete(backup);
        aguardar(() -> { campoSenha.setText("senha teste"); botao("Salvar").doClick(); });
        assertEquals(3, repositorio.listar().size());
        SwingUtilities.invokeAndWait(() -> assertEquals("Usuário cadastrado.", mensagem.getText()));
    }

    @Test public void administradorDesativadoNaBaseNaoConsegueCadastrar() throws Exception {
        repositorio.salvar(new Administrador(1, "Administrador", "admin", "hash admin", false));
        byte[] antes = Files.readAllBytes(arquivo);
        aguardar(() -> { preencherCadastro("APOIO", "novo.apoio"); botao("Salvar").doClick(); });
        SwingUtilities.invokeAndWait(() -> assertTrue(mensagem.getText().contains("Usuário inativo")));
        assertArrayEquals(antes, Files.readAllBytes(arquivo));
    }

    @Test public void protegeUltimoAdministradorAtivo() throws Exception {
        byte[] antes = Files.readAllBytes(arquivo);
        aguardar(() -> { selecionar(1); botao("Desativar").doClick(); });
        SwingUtilities.invokeAndWait(() -> assertEquals(
            "O último administrador ativo não pode ser desativado.", mensagem.getText()));
        assertArrayEquals(antes, Files.readAllBytes(arquivo));
    }

    @Test public void edicaoDaPropriaContaAtualizaIdentificacaoESessao() throws Exception {
        aguardar(() -> {
            selecionar(1);
            campoNome.setText("Administrador atualizado");
            campoLogin.setText("admin.novo");
            botao("Salvar").doClick();
        });
        aguardar(() -> botao("Atualizar").doClick());
        SwingUtilities.invokeAndWait(() -> {
            assertEquals("Usuários carregados.", mensagem.getText());
            assertTrue(componentes(tela.getContentPane()).stream().anyMatch(componente ->
                componente instanceof JLabel rotulo && rotulo.getText().equals("Nome: Administrador atualizado")));
            botao("Minha conta").doClick();
            assertTrue(componentes(tela.getContentPane()).stream().anyMatch(componente ->
                componente instanceof JTextArea texto && texto.getText().contains("Login: admin.novo")));
        });
    }

    @Test public void autodesativacaoRetornaAoLoginQuandoHaOutroAdministrador() throws Exception {
        repositorio.salvar(new Administrador(3, "Outro admin", "admin2", "hash", true));
        aguardar(() -> { selecionar(1); botao("Desativar").doClick(); });
        assertFalse(repositorio.listar().get(0).isAtivo());
        assertEquals(1, saidas.get());
        SwingUtilities.invokeAndWait(() -> assertFalse(tela.isDisplayable()));
    }

    private void responderExclusao(String escolha) {
        Timer resposta = new Timer(100, evento -> {
            for (Window janela : Window.getWindows()) {
                if (janela instanceof JDialog dialogo && dialogo.isShowing()
                        && dialogo.getTitle().equals("Excluir usuário")) {
                    componentes(dialogo.getContentPane()).stream().filter(JOptionPane.class::isInstance)
                        .map(JOptionPane.class::cast).findFirst().orElseThrow().setValue(escolha);
                    ((Timer) evento.getSource()).stop();
                    return;
                }
            }
        });
        resposta.start();
        try {
            botao("Excluir").doClick();
        } finally {
            resposta.stop();
        }
    }

    private void preencherCadastro(String perfil, String login) {
        campoNome.setText("Novo usuário");
        campoLogin.setText(login);
        campoPerfil.setSelectedItem(perfil);
        if (perfil.equals("VENDEDOR")) campoMatricula.setText("V03");
        campoSenha.setText("senha teste");
    }

    private void selecionar(int id) {
        for (int linha = 0; linha < tabela.getRowCount(); linha++) {
            if ((Integer) tabela.getValueAt(linha, 0) == id) {
                tabela.setRowSelectionInterval(linha, linha);
                return;
            }
        }
        fail("Usuário não encontrado na tabela: " + id);
    }

    private void verificarErroDeArquivo() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assertEquals("Não foi possível acessar a base de usuários. Verifique o arquivo e tente novamente.", mensagem.getText());
            assertTrue(botao("Salvar").isEnabled());
            assertTrue(botao("Atualizar").isEnabled());
        });
    }

    private void aguardar(Runnable acao) throws Exception {
        CountDownLatch concluido = new CountDownLatch(1);
        PropertyChangeListener retorno = evento -> {
            if (Boolean.TRUE.equals(evento.getNewValue())) SwingUtilities.invokeLater(concluido::countDown);
        };
        SwingUtilities.invokeAndWait(() -> {
            botao("Atualizar").addPropertyChangeListener("enabled", retorno);
            acao.run();
            if (botao("Atualizar").isEnabled()) concluido.countDown();
        });
        try {
            assertTrue("A operação não terminou no tempo esperado.", concluido.await(20, TimeUnit.SECONDS));
        } finally {
            SwingUtilities.invokeAndWait(() -> botao("Atualizar").removePropertyChangeListener("enabled", retorno));
        }
    }

    private JButton botao(String texto) {
        return componentes(tela.getContentPane()).stream().filter(JButton.class::isInstance)
            .map(JButton.class::cast).filter(botao -> botao.getText().equals(texto)).findFirst().orElseThrow();
    }

    private <T> T campo(String nome, Class<T> tipo) {
        return componentes(painel).stream().filter(componente -> componente instanceof JLabel)
            .map(componente -> (JLabel) componente).filter(rotulo -> rotulo.getText().equals(nome + ":"))
            .map(rotulo -> tipo.cast(rotulo.getLabelFor())).findFirst().orElseThrow();
    }

    private List<Component> componentes(Container painel) {
        List<Component> resultado = new ArrayList<>();
        for (Component componente : painel.getComponents()) {
            resultado.add(componente);
            if (componente instanceof Container interno) resultado.addAll(componentes(interno));
        }
        return resultado;
    }
}
