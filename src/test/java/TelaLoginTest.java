import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JButton;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeFalse;

public class TelaLoginTest {
    @Rule public TemporaryFolder pasta = new TemporaryFolder();
    private Path arquivo;
    private RepositorioUsuariosExcel repositorio;
    private TelaLogin tela;
    private JTextField campoLogin;
    private JPasswordField campoSenha;
    private JButton botaoEntrar;
    private JTextArea mensagem;

    @Before public void prepararTela() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        arquivo = pasta.getRoot().toPath().resolve("base.xlsx");
        repositorio = new RepositorioUsuariosExcel(arquivo);
        SwingUtilities.invokeAndWait(() -> {
            tela = new TelaLogin(new ServicoAutenticacao(repositorio), new ServicoUsuarios(repositorio));
            campoLogin = encontrar(tela.getContentPane(), JTextField.class);
            campoSenha = encontrar(tela.getContentPane(), JPasswordField.class);
            botaoEntrar = encontrar(tela.getContentPane(), JButton.class);
            mensagem = encontrar(tela.getContentPane(), JTextArea.class);
        });
    }

    @After public void fecharTela() throws Exception {
        if (tela == null) return;
        SwingUtilities.invokeAndWait(() -> {
            for (Window janela : Window.getWindows()) {
                if (janela instanceof TelaLogin || janela instanceof TelaPrincipal) janela.dispose();
            }
        });
    }

    @Test public void camposObrigatoriosNaoIniciamLogin() throws Exception {
        entrar("", "senha teste");
        SwingUtilities.invokeAndWait(() -> assertEquals("Informe o login e a senha.", mensagem.getText()));
        entrar("teste", "");
        SwingUtilities.invokeAndWait(() -> assertEquals("Informe o login e a senha.", mensagem.getText()));
        assertFalse(Files.exists(arquivo));
    }

    @Test public void primeiroAcessoPelaJanelaCriaContaSemReinicializarBaseExistente() throws Exception {
        preencherPrimeiroAcesso();
        assertEquals(1, repositorio.listar().size());
        assertTrue(new ServicoAutenticacao(repositorio).autenticar("primeiro", "senha teste") instanceof Administrador);
        byte[] anterior = Files.readAllBytes(arquivo);
        preencherPrimeiroAcesso();
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        SwingUtilities.invokeAndWait(() -> assertTrue(mensagem.getText().contains("já possui usuários")));
    }

    private void preencherPrimeiroAcesso() throws Exception {
        CountDownLatch fim = new CountDownLatch(1);
        javax.swing.Timer resposta = new javax.swing.Timer(100, evento -> {
            for (Window janela : Window.getWindows()) if (janela instanceof javax.swing.JDialog dialogo && dialogo.isShowing()) {
                javax.swing.JOptionPane opcoes = encontrar(dialogo, javax.swing.JOptionPane.class);
                if (opcoes == null) continue;
                java.util.List<JTextField> campos = new java.util.ArrayList<>();
                coletarCampos(dialogo, campos);
                campos.get(0).setText("Administrador inicial");
                campos.get(1).setText("primeiro");
                campos.get(2).setText("senha teste");
                campos.get(3).setText("senha teste");
                opcoes.setValue("Cadastrar");
                ((javax.swing.Timer) evento.getSource()).stop();
            }
        });
        SwingUtilities.invokeAndWait(() -> {
            botaoEntrar.addPropertyChangeListener("enabled", evento -> {
                if (Boolean.TRUE.equals(evento.getNewValue())) SwingUtilities.invokeLater(fim::countDown);
            });
            resposta.start();
            encontrarBotao(tela.getContentPane(), "Primeiro acesso").doClick();
        });
        assertTrue(fim.await(20, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(resposta::stop);
    }

    private void coletarCampos(Container painel, java.util.List<JTextField> campos) {
        for (Component componente : painel.getComponents()) {
            if (componente instanceof JTextField campo) campos.add(campo);
            else if (componente instanceof Container interno) coletarCampos(interno, campos);
        }
    }

    @Test public void autenticaUsuarioPersistidoComSenhaOcultaSemAlterarBase() throws Exception {
        guardarUsuario(true);
        byte[] antes = Files.readAllBytes(arquivo);
        SwingUtilities.invokeAndWait(() -> assertSame(botaoEntrar, tela.getRootPane().getDefaultButton()));

        entrar(" TESTE ", "senha teste");

        SwingUtilities.invokeAndWait(() -> {
            assertFalse(tela.isDisplayable());
            assertNotNull(principalAberta());
            assertTrue(campoSenha.echoCharIsSet());
            assertNotEquals(0, campoSenha.getEchoChar());
            assertEquals(0, campoSenha.getPassword().length);
            assertTrue(botaoEntrar.isEnabled());
        });
        assertArrayEquals(antes, Files.readAllBytes(arquivo));
        assertFalse(Files.exists(arquivo.resolveSibling("base.xlsx.bak")));
    }

    @Test public void senhaIncorretaPermiteNovaTentativa() throws Exception {
        guardarUsuario(true);
        entrar("teste", "senha errada");
        SwingUtilities.invokeAndWait(() -> {
            assertEquals("Login ou senha inválidos.", mensagem.getText());
            assertTrue(campoLogin.isEnabled());
            assertTrue(campoSenha.isEnabled());
        });

        entrar("teste", "senha teste");
        SwingUtilities.invokeAndWait(() -> assertNotNull(principalAberta()));
    }

    @Test public void sairDaContaRetornaLoginLimpoEPermiteTrocarDePerfil() throws Exception {
        guardarUsuario(true);
        repositorio.salvar(new Administrador(2, "Administrador teste", "admin",
            Senhas.gerarHash("senha admin"), true));
        entrar("admin", "senha admin");

        SwingUtilities.invokeAndWait(() -> {
            TelaPrincipal principal = principalAberta();
            assertNotNull(principal);
            assertNotNull(encontrarBotao(principal.getContentPane(), "Usuários"));
            encontrarBotao(principal.getContentPane(), "Sair da conta").doClick();
            assertFalse(principal.isDisplayable());
            for (Window janela : Window.getWindows()) {
                if (janela instanceof TelaLogin login && login.isShowing()) tela = login;
            }
            assertTrue(tela.isShowing());
            campoLogin = encontrar(tela.getContentPane(), JTextField.class);
            campoSenha = encontrar(tela.getContentPane(), JPasswordField.class);
            botaoEntrar = encontrar(tela.getContentPane(), JButton.class);
            mensagem = encontrar(tela.getContentPane(), JTextArea.class);
            assertEquals("", campoLogin.getText());
            assertEquals(0, campoSenha.getPassword().length);
            assertEquals("", mensagem.getText());
        });

        entrar("teste", "senha teste");
        SwingUtilities.invokeAndWait(() -> {
            TelaPrincipal principal = principalAberta();
            assertNotNull(principal);
            assertNotNull(encontrarBotao(principal.getContentPane(), "Minhas vendas"));
            assertNull(encontrarBotao(principal.getContentPane(), "Usuários"));
            assertNull(encontrarBotao(principal.getContentPane(), "Revisão"));
        });
    }

    @Test public void contaInativaNaoEntra() throws Exception {
        guardarUsuario(false);
        entrar("teste", "senha teste");
        SwingUtilities.invokeAndWait(() -> assertEquals("Login ou senha inválidos.", mensagem.getText()));
    }

    @Test public void baseAusenteNaoCriaContaNemArquivo() throws Exception {
        entrar("teste", "senha teste");
        SwingUtilities.invokeAndWait(() -> assertEquals("Login ou senha inválidos.", mensagem.getText()));
        assertFalse(Files.exists(arquivo));
    }

    @Test public void baseCorrompidaExibeErroSemSobrescreverArquivo() throws Exception {
        Files.writeString(arquivo, "base inválida de teste");
        byte[] antes = Files.readAllBytes(arquivo);
        entrar("teste", "senha teste");
        SwingUtilities.invokeAndWait(() -> assertEquals(
            "Não foi possível carregar os usuários. Verifique o arquivo da base.", mensagem.getText()));
        assertArrayEquals(antes, Files.readAllBytes(arquivo));
    }

    private void guardarUsuario(boolean ativo) {
        repositorio.salvar(new Vendedor(1, "Usuário teste", "teste",
            Senhas.gerarHash("senha teste"), ativo, "V01"));
    }

    private void entrar(String login, String senha) throws Exception {
        CountDownLatch concluido = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            botaoEntrar.addPropertyChangeListener("enabled", evento -> {
                if (Boolean.TRUE.equals(evento.getNewValue())) {
                    SwingUtilities.invokeLater(concluido::countDown);
                }
            });
            campoLogin.setText(login);
            campoSenha.setText(senha);
            botaoEntrar.doClick();
            if (botaoEntrar.isEnabled()) concluido.countDown();
        });
        assertTrue("O login não terminou no tempo esperado.", concluido.await(15, TimeUnit.SECONDS));
    }

    private <T extends Component> T encontrar(Container painel, Class<T> tipo) {
        for (Component componente : painel.getComponents()) {
            if (tipo.isInstance(componente)) return tipo.cast(componente);
            if (componente instanceof Container interno) {
                T encontrado = encontrar(interno, tipo);
                if (encontrado != null) return encontrado;
            }
        }
        return null;
    }

    private TelaPrincipal principalAberta() {
        for (Window janela : Window.getWindows()) {
            if (janela instanceof TelaPrincipal principal && principal.isShowing()) return principal;
        }
        return null;
    }

    private JButton encontrarBotao(Container painel, String texto) {
        for (Component componente : painel.getComponents()) {
            if (componente instanceof JButton botao && botao.getText().equals(texto)) return botao;
            if (componente instanceof Container interno) {
                JButton encontrado = encontrarBotao(interno, texto);
                if (encontrado != null) return encontrado;
            }
        }
        return null;
    }
}
