import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.Rule;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeFalse;

public class TelaPrincipalTest {
    @Rule public TemporaryFolder pasta = new TemporaryFolder();
    private TelaPrincipal tela;
    private RepositorioUsuariosExcel repositorio;
    private final AtomicInteger saidas = new AtomicInteger();

    @Before public void verificarAmbienteGrafico() {
        assumeFalse(GraphicsEnvironment.isHeadless());
        repositorio = new RepositorioUsuariosExcel(pasta.getRoot().toPath().resolve("base.xlsx"));
    }

    @After public void fecharTela() throws Exception {
        if (tela != null) SwingUtilities.invokeAndWait(() -> tela.dispose());
    }

    @Test public void vendedorVeIdentificacaoESeuMenu() throws Exception {
        Usuario vendedor = new Vendedor(1, "Vendedor teste", "vendedor", "hash teste", true, "V01");
        criarTela(vendedor);
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(mostraRotulo("Nome: Vendedor teste"));
            assertTrue(mostraRotulo("Perfil: Vendedor"));
            assertNotNull(botao("Minhas vendas"));
            assertNull(botao("Vendas"));
            assertNull(botao("Usuários"));
            assertNull(botao("Revisão"));
            assertNull(botao("Relatórios"));
            botao("Minha conta").doClick();
            assertTrue(paginaAtual().contains("Login: vendedor"));
            assertTrue(paginaAtual().contains("Matrícula: V01"));
            assertFalse(paginaAtual().contains("hash teste"));
        });
    }

    @Test public void apoioVeRevisaoSemGestaoAdministrativa() throws Exception {
        criarTela(new Apoio(2, "Apoio teste", "apoio", "hash", true));
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(mostraRotulo("Perfil: Apoio"));
            assertNotNull(botao("Revisão"));
            assertNull(botao("Minhas vendas"));
            assertNull(botao("Vendas"));
            assertNull(botao("Usuários"));
            assertNull(botao("Relatórios"));
            botao("Revisão").doClick();
            assertNotNull(botao("Aprovar solicitação"));
            assertNotNull(botao("Vendas da equipe"));
            assertNotNull(botao("Estados e histórico"));
        });
    }

    @Test public void administradorNavegaEntreAsAreasAutorizadas() throws Exception {
        criarTela(new Administrador(3, "Admin teste", "admin", "hash", true));
        CountDownLatch carregado = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            botao("Atualizar").addPropertyChangeListener("enabled", evento -> {
                if (Boolean.TRUE.equals(evento.getNewValue())) SwingUtilities.invokeLater(carregado::countDown);
            });
            botao("Usuários").doClick();
        });
        assertTrue(carregado.await(15, TimeUnit.SECONDS));
        SwingUtilities.invokeAndWait(() -> {
            assertTrue(mostraRotulo("Perfil: Administrador"));
            assertTrue(mostraRotulo("Usuários"));
            assertNotNull(botao("Salvar"));
            for (String nome : List.of("Vendas", "Revisão", "Relatórios", "Minha conta", "Início")) {
                assertNotNull(botao(nome));
                botao(nome).doClick();
                if (nome.equals("Minha conta") || nome.equals("Início")) {
                    assertTrue(paginaAtual().startsWith(nome + "\n"));
                } else {
                    assertTrue(componentes(tela.getContentPane()).stream()
                        .anyMatch(componente -> componente instanceof PainelOperacao && visivel(componente)));
                }
            }
            assertNull(botao("Minhas vendas"));
        });
    }

    @Test public void usuarioInativoNaoAbreJanelaPrincipal() throws Exception {
        SwingUtilities.invokeAndWait(() -> assertThrows(IllegalArgumentException.class,
            () -> new TelaPrincipal(new Administrador(1, "Admin", "admin", "hash", false),
                new ServicoUsuarios(repositorio), new ServicoAutenticacao(repositorio), saidas::incrementAndGet)));
    }

    @Test public void logoutEncerraSessaoEExecutaRetornoUmaVez() throws Exception {
        criarTela(new Administrador(1, "Admin", "admin", "hash", true));
        SwingUtilities.invokeAndWait(() -> {
            JButton sair = botao("Sair da conta");
            sair.doClick();
            sair.doClick();
            assertFalse(tela.isDisplayable());
            assertEquals(1, saidas.get());
        });
    }

    @Test public void navegacaoDeContaDesativadaRetornaAoLogin() throws Exception {
        Usuario apoio = new Apoio(1, "Apoio", "apoio", "hash", true);
        criarTela(apoio);
        SwingUtilities.invokeAndWait(() -> {
            apoio.desativar();
            botao("Revisão").doClick();
            assertFalse(tela.isDisplayable());
            assertEquals(1, saidas.get());
        });
    }

    private JButton botao(String texto) {
        return componentes(tela.getContentPane()).stream()
            .filter(componente -> componente instanceof JButton)
            .map(componente -> (JButton) componente)
            .filter(botao -> botao.getText().equals(texto))
            .findFirst().orElse(null);
    }

    private void criarTela(Usuario usuario) throws Exception {
        repositorio.salvar(usuario);
        SwingUtilities.invokeAndWait(() -> tela = new TelaPrincipal(usuario,
            new ServicoUsuarios(repositorio), new ServicoAutenticacao(repositorio), saidas::incrementAndGet));
    }

    private boolean visivel(Component componente) {
        for (Component atual = componente; atual != tela.getContentPane(); atual = atual.getParent()) {
            if (!atual.isVisible()) return false;
        }
        return true;
    }

    private boolean mostraRotulo(String texto) {
        return componentes(tela.getContentPane()).stream()
            .anyMatch(componente -> componente instanceof JLabel rotulo && rotulo.getText().equals(texto));
    }

    private String paginaAtual() {
        return componentes(tela.getContentPane()).stream()
            .filter(componente -> componente instanceof JTextArea && visivel(componente))
            .map(componente -> ((JTextArea) componente).getText())
            .findFirst().orElse("");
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
