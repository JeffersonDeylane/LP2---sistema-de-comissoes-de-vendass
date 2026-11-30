import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

public final class TelaLogin extends JFrame {
    private final ServicoAutenticacao autenticacao;
    private final ServicoUsuarios usuarios;
    private final JTextField campoLogin = new JTextField(25);
    private final JPasswordField campoSenha = new JPasswordField(25);
    private final JButton botaoEntrar = new JButton("Entrar");
    private final JButton botaoBase = new JButton("Escolher base");
    private final JButton botaoInicial = new JButton("Primeiro acesso");
    private final JTextArea mensagem = new JTextArea(3, 25);

    public TelaLogin(ServicoAutenticacao autenticacao, ServicoUsuarios usuarios) {
        super("Login - Sistema de vendas");
        this.autenticacao = Objects.requireNonNull(autenticacao);
        this.usuarios = Objects.requireNonNull(usuarios);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setResizable(false);

        JLabel rotuloLogin = new JLabel("Login:");
        rotuloLogin.setLabelFor(campoLogin);
        JLabel rotuloSenha = new JLabel("Senha:");
        rotuloSenha.setLabelFor(campoSenha);

        JPanel campos = new JPanel(new GridLayout(0, 1, 4, 4));
        campos.add(rotuloLogin);
        campos.add(campoLogin);
        campos.add(rotuloSenha);
        campos.add(campoSenha);

        mensagem.setEditable(false);
        mensagem.setFocusable(false);
        mensagem.setLineWrap(true);
        mensagem.setWrapStyleWord(true);
        mensagem.setOpaque(false);
        mensagem.getAccessibleContext().setAccessibleName("Resultado do login");

        JPanel rodape = new JPanel(new BorderLayout(0, 8));
        rodape.add(botaoEntrar, BorderLayout.NORTH);
        rodape.add(mensagem, BorderLayout.CENTER);
        JPanel opcoes = new JPanel(new GridLayout(0, 1, 4, 4));
        opcoes.add(new JLabel("Base: " + usuarios.repositorio().caminhoBase()));
        opcoes.add(botaoBase);
        opcoes.add(botaoInicial);
        rodape.add(opcoes, BorderLayout.SOUTH);

        JPanel painel = new JPanel(new BorderLayout(0, 12));
        painel.setBorder(BorderFactory.createEmptyBorder(16, 16, 8, 16));
        painel.add(campos, BorderLayout.CENTER);
        painel.add(rodape, BorderLayout.SOUTH);
        setContentPane(painel);

        botaoEntrar.addActionListener(evento -> entrar());
        botaoBase.addActionListener(evento -> escolherBase());
        botaoInicial.addActionListener(evento -> primeiroAcesso());
        getRootPane().setDefaultButton(botaoEntrar);
        pack();
        setLocationRelativeTo(null);
    }

    private void entrar() {
        String login = campoLogin.getText();
        char[] senha = campoSenha.getPassword();
        if (login.isBlank() || senha.length == 0) {
            Arrays.fill(senha, '\0');
            mensagem.setText("Informe o login e a senha.");
            if (login.isBlank()) campoLogin.requestFocusInWindow();
            else campoSenha.requestFocusInWindow();
            return;
        }

        campoSenha.setText("");
        habilitarCampos(false);
        mensagem.setText("Entrando...");

        new SwingWorker<Usuario, Void>() {
            @Override
            protected Usuario doInBackground() {
                try {
                    return autenticacao.autenticar(login, new String(senha));
                } finally {
                    Arrays.fill(senha, '\0');
                }
            }

            @Override
            protected void done() {
                if (!isDisplayable()) return;
                habilitarCampos(true);
                try {
                    Usuario usuario = get();
                    TelaPrincipal principal = new TelaPrincipal(usuario, usuarios, autenticacao,
                        () -> new TelaLogin(autenticacao, usuarios).setVisible(true));
                    principal.setVisible(true);
                    dispose();
                    return;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    mensagem.setText("Login interrompido. Tente novamente.");
                } catch (ExecutionException e) {
                    if (e.getCause() instanceof IllegalArgumentException) {
                        mensagem.setText("Login ou senha inválidos.");
                    } else if (e.getCause() instanceof PersistenciaUsuariosException) {
                        mensagem.setText("Não foi possível carregar os usuários. Verifique o arquivo da base.");
                    } else {
                        mensagem.setText("Não foi possível entrar. Tente novamente.");
                    }
                }
                campoSenha.requestFocusInWindow();
            }
        }.execute();
    }

    private void habilitarCampos(boolean habilitados) {
        campoLogin.setEnabled(habilitados);
        campoSenha.setEnabled(habilitados);
        botaoEntrar.setEnabled(habilitados);
        botaoBase.setEnabled(habilitados);
        botaoInicial.setEnabled(habilitados);
    }

    private void escolherBase() {
        JFileChooser seletor = new JFileChooser(usuarios.repositorio().caminhoBase().getParent().toFile());
        seletor.setDialogTitle("Escolha uma base existente ou informe o nome de uma nova base");
        seletor.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Base Excel", "xlsx"));
        if (seletor.showDialog(this, "Usar base") != JFileChooser.APPROVE_OPTION) return;
        Path arquivo = seletor.getSelectedFile().toPath();
        if (!arquivo.getFileName().toString().toLowerCase(java.util.Locale.ROOT).endsWith(".xlsx")) {
            mensagem.setText("Escolha um arquivo .xlsx.");
            return;
        }
        RepositorioUsuariosExcel repositorio = new RepositorioUsuariosExcel(arquivo);
        new TelaLogin(new ServicoAutenticacao(repositorio), new ServicoUsuarios(repositorio)).setVisible(true);
        dispose();
    }

    private void primeiroAcesso() {
        JTextField nome = new JTextField(22);
        JTextField login = new JTextField(22);
        JPasswordField senha = new JPasswordField(22);
        JPasswordField confirmacao = new JPasswordField(22);
        JPanel campos = new JPanel(new GridLayout(0, 1, 4, 4));
        campos.add(new JLabel("Use apenas em uma base sem usuários."));
        campos.add(new JLabel("Nome do administrador:"));
        campos.add(nome);
        campos.add(new JLabel("Login do administrador:"));
        campos.add(login);
        campos.add(new JLabel("Senha:"));
        campos.add(senha);
        campos.add(new JLabel("Confirmar senha:"));
        campos.add(confirmacao);
        int resposta = JOptionPane.showOptionDialog(this, campos, "Primeiro acesso", JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE, null, new String[] {"Cadastrar", "Cancelar"}, "Cancelar");
        char[] segredo = senha.getPassword();
        char[] repetida = confirmacao.getPassword();
        boolean iguais = Arrays.equals(segredo, repetida);
        Arrays.fill(repetida, '\0');
        senha.setText("");
        confirmacao.setText("");
        if (resposta != 0 || !iguais || segredo.length == 0) {
            Arrays.fill(segredo, '\0');
            if (resposta == 0) mensagem.setText("Informe a senha e confirme o mesmo valor.");
            return;
        }
        String nomeInformado = nome.getText();
        String loginInformado = login.getText();
        habilitarCampos(false);
        mensagem.setText("Cadastrando administrador...");
        new SwingWorker<Usuario, Void>() {
            @Override protected Usuario doInBackground() {
                try { return autenticacao.cadastrarAdministradorInicial(nomeInformado, loginInformado, new String(segredo)); }
                finally { Arrays.fill(segredo, '\0'); }
            }
            @Override protected void done() {
                if (!isDisplayable()) return;
                habilitarCampos(true);
                try {
                    campoLogin.setText(get().getLogin());
                    mensagem.setText("Administrador cadastrado. Informe a senha para entrar.");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    mensagem.setText("Cadastro interrompido.");
                } catch (ExecutionException e) {
                    mensagem.setText(e.getCause() instanceof IllegalArgumentException ? e.getCause().getMessage()
                        : "Não foi possível cadastrar. Verifique a base e tente novamente.");
                }
            }
        }.execute();
    }

    public static void main(String[] args) {
        Path arquivoBase = args.length == 0 ? Path.of(System.getProperty("sistema.base", "dados/BASE_GERAL.xlsx")) : Path.of(args[0]);
        RepositorioUsuariosExcel repositorio = new RepositorioUsuariosExcel(arquivoBase);
        ServicoAutenticacao autenticacao = new ServicoAutenticacao(repositorio);
        ServicoUsuarios usuarios = new ServicoUsuarios(repositorio);
        SwingUtilities.invokeLater(() -> new TelaLogin(autenticacao, usuarios).setVisible(true));
    }
}
