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
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.JTable;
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

public class FluxoInterfaceTest {
    @Rule public TemporaryFolder pasta = new TemporaryFolder();
    private final long pausaDemonstracao = Math.max(0, Long.getLong("pausaDemonstracao", 0L));
    private Path arquivo;
    private TelaLogin login;
    private TelaPrincipal principal;
    private TelaUsuarios gestao;

    @Before public void prepararBase() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless());
        arquivo = pasta.getRoot().toPath().resolve("base.xlsx");
        Files.copy(Path.of("dados", "exemplos", "BASE_GERAL_EXEMPLO.xlsx"), arquivo);
        abrirAplicacao();
    }

    @After public void fecharJanelas() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (Window janela : Window.getWindows()) {
                if (janela instanceof TelaLogin || janela instanceof TelaPrincipal) janela.dispose();
            }
        });
    }

    @Test public void loginDosTresPerfisMantemGestaoSomenteParaAdministrador() throws Exception {
        byte[] antes = Files.readAllBytes(arquivo);
        for (String perfil : List.of("Administrador", "Vendedor", "Apoio")) {
            String conta = perfil.equals("Administrador") ? "admin" : perfil.toLowerCase(java.util.Locale.ROOT);
            entrar("exemplo." + conta, "Exemplo123!");
            verificarPerfil(perfil);
            sairDaConta();
        }
        assertArrayEquals(antes, Files.readAllBytes(arquivo));
    }

    @Test public void cadastroDosTresPerfisPermaneceAposReabrirInterface() throws Exception {
        entrar("exemplo.admin", "Exemplo123!");
        abrirGestao();
        for (String perfil : List.of("VENDEDOR", "APOIO", "ADMINISTRADOR")) {
            String conta = "novo." + perfil.toLowerCase(java.util.Locale.ROOT);
            SwingUtilities.invokeAndWait(() -> {
                botao(gestao, "Novo").doClick();
                campo(gestao, "Nome", JTextField.class).setText("Novo " + perfil);
                campo(gestao, "Login", JTextField.class).setText(conta);
                campo(gestao, "Perfil", JComboBox.class).setSelectedItem(perfil);
                if (perfil.equals("VENDEDOR")) campo(gestao, "Matrícula", JTextField.class).setText("NOVO-01");
                campo(gestao, "Senha", JPasswordField.class).setText("Nova123!");
            });
            aguardar(botao(gestao, "Atualizar"), () -> botao(gestao, "Salvar").doClick());
            SwingUtilities.invokeAndWait(() -> assertEquals("Usuário cadastrado.", mensagem(gestao)));
        }

        abrirAplicacao();
        entrar("exemplo.admin", "Exemplo123!");
        abrirGestao();
        SwingUtilities.invokeAndWait(() -> {
            JTable tabela = encontrar(gestao, JTable.class);
            assertEquals(6, tabela.getRowCount());
            for (String perfil : List.of("VENDEDOR", "APOIO", "ADMINISTRADOR")) {
                int linha = linhaUsuario("novo." + perfil.toLowerCase(java.util.Locale.ROOT));
                assertEquals("Novo " + perfil, tabela.getValueAt(linha, 1));
                assertEquals(perfil, tabela.getValueAt(linha, 3).toString().toUpperCase(java.util.Locale.ROOT));
                assertEquals("Sim", tabela.getValueAt(linha, 4));
                assertEquals(perfil.equals("VENDEDOR") ? "NOVO-01" : "", tabela.getValueAt(linha, 5));
            }
        });

        for (String perfil : List.of("Vendedor", "Apoio", "Administrador")) {
            abrirAplicacao();
            entrar("novo." + perfil.toLowerCase(java.util.Locale.ROOT), "Nova123!");
            verificarPerfil(perfil);
            if (perfil.equals("Vendedor")) {
                SwingUtilities.invokeAndWait(() -> {
                    botao(principal.getContentPane(), "Minha conta").doClick();
                    assertTrue(componentes(principal.getContentPane()).stream().anyMatch(componente ->
                        componente instanceof JTextArea texto && texto.getText().contains("Matrícula: NOVO-01")));
                });
                pausar();
            }
        }
    }

    @Test public void edicaoEDesativacaoSaoRecuperadasAoReabrir() throws Exception {
        entrar("exemplo.admin", "Exemplo123!");
        abrirGestao();
        SwingUtilities.invokeAndWait(() -> {
            selecionarUsuario("exemplo.vendedor");
            campo(gestao, "Nome", JTextField.class).setText("Vendedor atualizado");
            campo(gestao, "Login", JTextField.class).setText("vendedor.atualizado");
        });
        aguardar(botao(gestao, "Atualizar"), () -> botao(gestao, "Salvar").doClick());
        SwingUtilities.invokeAndWait(() -> selecionarUsuario("vendedor.atualizado"));
        aguardar(botao(gestao, "Atualizar"), () -> botao(gestao, "Desativar").doClick());

        abrirAplicacao();
        entrar("vendedor.atualizado", "Exemplo123!");
        SwingUtilities.invokeAndWait(() -> {
            assertNull(principal);
            assertTrue(login.isShowing());
            assertEquals("Login ou senha inválidos.", mensagem(login.getContentPane()));
        });
        entrar("exemplo.admin", "Exemplo123!");
        abrirGestao();
        SwingUtilities.invokeAndWait(() -> {
            JTable tabela = encontrar(gestao, JTable.class);
            int linha = linhaUsuario("vendedor.atualizado");
            assertEquals("Vendedor atualizado", tabela.getValueAt(linha, 1));
            assertEquals("Não", tabela.getValueAt(linha, 4));
            selecionarUsuario("vendedor.atualizado");
        });
        aguardar(botao(gestao, "Atualizar"), () -> botao(gestao, "Ativar").doClick());

        abrirAplicacao();
        entrar("vendedor.atualizado", "Exemplo123!");
        verificarPerfil("Vendedor");
        SwingUtilities.invokeAndWait(() -> assertTrue(componentes(principal.getContentPane()).stream()
            .anyMatch(componente -> componente instanceof JLabel rotulo
                && rotulo.getText().equals("Nome: Vendedor atualizado"))));
    }

    private void abrirAplicacao() throws Exception {
        fecharJanelas();
        principal = null;
        gestao = null;
        TelaLogin.main(new String[] {arquivo.toString()});
        SwingUtilities.invokeAndWait(() -> {
            login = janelaAberta(TelaLogin.class);
            assertNotNull(login);
        });
        pausar();
    }

    private void entrar(String conta, String senha) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            campo(login.getContentPane(), "Login", JTextField.class).setText(conta);
            campo(login.getContentPane(), "Senha", JPasswordField.class).setText(senha);
        });
        aguardar(botao(login.getContentPane(), "Entrar"), () -> botao(login.getContentPane(), "Entrar").doClick());
        SwingUtilities.invokeAndWait(() -> principal = janelaAberta(TelaPrincipal.class));
    }

    private void verificarPerfil(String perfil) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assertNotNull(principal);
            assertFalse(login.isDisplayable());
            Container conteudo = principal.getContentPane();
            assertTrue(componentes(conteudo).stream().anyMatch(componente ->
                componente instanceof JLabel rotulo && rotulo.getText().equals("Perfil: " + perfil)));
            if (perfil.equals("Administrador")) {
                assertNotNull(botao(conteudo, "Usuários"));
                assertNotNull(encontrar(conteudo, TelaUsuarios.class));
            } else {
                assertNull(botao(conteudo, "Usuários"));
                assertNull(encontrar(conteudo, TelaUsuarios.class));
                assertNull(botao(conteudo, "Salvar"));
            }
        });
    }

    private void sairDaConta() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            botao(principal.getContentPane(), "Sair da conta").doClick();
            assertFalse(principal.isDisplayable());
            login = janelaAberta(TelaLogin.class);
            assertNotNull(login);
            assertEquals("", campo(login.getContentPane(), "Login", JTextField.class).getText());
            assertEquals(0, campo(login.getContentPane(), "Senha", JPasswordField.class).getPassword().length);
        });
        pausar();
    }

    private void abrirGestao() throws Exception {
        SwingUtilities.invokeAndWait(() -> gestao = encontrar(principal.getContentPane(), TelaUsuarios.class));
        assertNotNull(gestao);
        aguardar(botao(gestao, "Atualizar"), () -> botao(principal.getContentPane(), "Usuários").doClick());
        SwingUtilities.invokeAndWait(() -> assertEquals("Usuários carregados.", mensagem(gestao)));
    }

    private void selecionarUsuario(String conta) {
        int linha = linhaUsuario(conta);
        encontrar(gestao, JTable.class).setRowSelectionInterval(linha, linha);
    }

    private int linhaUsuario(String conta) {
        JTable tabela = encontrar(gestao, JTable.class);
        for (int linha = 0; linha < tabela.getRowCount(); linha++) {
            if (conta.equals(tabela.getValueAt(linha, 2))) return linha;
        }
        throw new AssertionError("Usuário não encontrado na tabela: " + conta);
    }

    private void aguardar(JButton controle, Runnable acao) throws Exception {
        pausar();
        CountDownLatch concluido = new CountDownLatch(1);
        PropertyChangeListener retorno = evento -> {
            if (Boolean.TRUE.equals(evento.getNewValue())) SwingUtilities.invokeLater(concluido::countDown);
        };
        SwingUtilities.invokeAndWait(() -> {
            controle.addPropertyChangeListener("enabled", retorno);
            acao.run();
            if (controle.isEnabled()) concluido.countDown();
        });
        try {
            assertTrue("A operação não terminou no tempo esperado.", concluido.await(20, TimeUnit.SECONDS));
        } finally {
            SwingUtilities.invokeAndWait(() -> controle.removePropertyChangeListener("enabled", retorno));
        }
        pausar();
    }

    private void pausar() throws InterruptedException {
        if (pausaDemonstracao > 0) Thread.sleep(pausaDemonstracao);
    }

    private <T extends Window> T janelaAberta(Class<T> tipo) {
        for (Window janela : Window.getWindows()) {
            if (tipo.isInstance(janela) && janela.isShowing()) return tipo.cast(janela);
        }
        return null;
    }

    private JButton botao(Container painel, String texto) {
        return componentes(painel).stream().filter(JButton.class::isInstance).map(JButton.class::cast)
            .filter(botao -> botao.getText().equals(texto)).findFirst().orElse(null);
    }

    private <T extends Component> T campo(Container painel, String nome, Class<T> tipo) {
        return componentes(painel).stream().filter(JLabel.class::isInstance).map(JLabel.class::cast)
            .filter(rotulo -> rotulo.getText().equals(nome + ":")).map(JLabel::getLabelFor)
            .filter(tipo::isInstance).map(tipo::cast).findFirst().orElseThrow();
    }

    private String mensagem(Container painel) { return encontrar(painel, JTextArea.class).getText(); }

    private <T extends Component> T encontrar(Container painel, Class<T> tipo) {
        return componentes(painel).stream().filter(tipo::isInstance).map(tipo::cast).findFirst().orElse(null);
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
