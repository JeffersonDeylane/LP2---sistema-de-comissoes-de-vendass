import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.GridLayout;
import java.util.Objects;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;

public final class TelaPrincipal extends JFrame {
    private Usuario usuarioAutenticado;
    private final Runnable aoSair;
    private final CardLayout navegacao = new CardLayout();
    private final JPanel paginas = new JPanel(navegacao);
    private final JLabel rotuloNome = new JLabel();
    private final JTextArea paginaInicio;
    private final JTextArea paginaConta;

    public TelaPrincipal(Usuario usuario, ServicoUsuarios usuarios,
                         ServicoAutenticacao autenticacao, Runnable aoSair) {
        super("Sistema de vendas");
        usuarioAutenticado = Objects.requireNonNull(usuario);
        this.aoSair = Objects.requireNonNull(aoSair);
        Objects.requireNonNull(usuarios);
        Objects.requireNonNull(autenticacao);
        if (!usuario.isAtivo()) {
            throw new IllegalArgumentException("Usuário inativo não pode acessar o sistema.");
        }
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        String perfil = perfilUsuario();
        JPanel identificacao = new JPanel(new GridLayout(0, 1, 0, 4));
        rotuloNome.setText("Nome: " + usuario.getNome());
        identificacao.add(rotuloNome);
        identificacao.add(new JLabel("Perfil: " + perfil));

        JPanel menu = new JPanel(new GridLayout(0, 1, 0, 6));
        paginaInicio = adicionarPagina(menu, "Início", "Bem-vindo, " + usuario.getNome() + "!\n\nSelecione uma opção no menu.");
        paginaConta = adicionarPagina(menu, "Minha conta", dadosConta());

        if (usuario instanceof Vendedor || usuario instanceof Administrador) {
            String nomePagina = usuario instanceof Vendedor ? "Minhas vendas" : "Vendas";
            adicionarPagina(menu, nomePagina, "A consulta de vendas estará disponível nesta área.");
        }
        if (usuario.podeGerenciarUsuarios()) {
            adicionarPagina(menu, "Usuários", new TelaUsuarios(usuario, usuarios, autenticacao, this::atualizarConta));
        }
        if (usuario.podeAprovarAlteracoes()) {
            adicionarPagina(menu, "Revisão", "A revisão de solicitações e a reativação de vendas estarão disponíveis nesta área.");
        }
        if (usuario instanceof Administrador) {
            adicionarPagina(menu, "Relatórios", "Os relatórios gerais estarão disponíveis nesta área.");
        }

        JButton botaoSair = new JButton("Sair da conta");
        botaoSair.addActionListener(evento -> sairDaConta());
        JPanel lateral = new JPanel(new BorderLayout());
        lateral.add(menu, BorderLayout.NORTH);

        JPanel painel = new JPanel(new BorderLayout(16, 12));
        painel.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        painel.add(identificacao, BorderLayout.NORTH);
        painel.add(lateral, BorderLayout.WEST);
        painel.add(paginas, BorderLayout.CENTER);
        painel.add(botaoSair, BorderLayout.SOUTH);
        setContentPane(painel);
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(null);
    }

    private JTextArea adicionarPagina(JPanel menu, String nome, String texto) {
        JTextArea conteudo = new JTextArea(nome + "\n\n" + texto, 10, 30);
        conteudo.setEditable(false);
        conteudo.setFocusable(false);
        conteudo.setLineWrap(true);
        conteudo.setWrapStyleWord(true);
        conteudo.setOpaque(false);
        adicionarPagina(menu, nome, conteudo);
        return conteudo;
    }

    private void adicionarPagina(JPanel menu, String nome, JComponent conteudo) {
        paginas.add(conteudo, nome);

        JButton botao = new JButton(nome);
        botao.addActionListener(evento -> {
            if (usuarioAutenticado == null) return;
            if (!usuarioAutenticado.isAtivo()) {
                sairDaConta();
                return;
            }
            navegacao.show(paginas, nome);
            if (conteudo instanceof TelaUsuarios telaUsuarios) telaUsuarios.carregarUsuarios();
        });
        menu.add(botao);
    }

    private String dadosConta() {
        String conta = "Nome: " + usuarioAutenticado.getNome() + "\nLogin: "
            + usuarioAutenticado.getLogin() + "\nPerfil: " + perfilUsuario();
        if (usuarioAutenticado instanceof Vendedor vendedor) conta += "\nMatrícula: " + vendedor.getMatricula();
        return conta;
    }

    private void atualizarConta(Usuario usuario) {
        if (usuarioAutenticado == null || usuario.getId() != usuarioAutenticado.getId()) return;
        if (!usuario.isAtivo()) {
            sairDaConta();
            return;
        }
        usuarioAutenticado = usuario;
        rotuloNome.setText("Nome: " + usuario.getNome());
        paginaInicio.setText("Início\n\nBem-vindo, " + usuario.getNome() + "!\n\nSelecione uma opção no menu.");
        paginaConta.setText("Minha conta\n\n" + dadosConta());
    }

    private String perfilUsuario() {
        if (usuarioAutenticado instanceof Administrador) return "Administrador";
        if (usuarioAutenticado instanceof Apoio) return "Apoio";
        if (usuarioAutenticado instanceof Vendedor) return "Vendedor";
        throw new IllegalArgumentException("Perfil de usuário inválido.");
    }

    private void sairDaConta() {
        if (usuarioAutenticado == null) return;
        dispose();
        aoSair.run();
    }

    @Override
    public void dispose() {
        usuarioAutenticado = null;
        super.dispose();
    }
}
