import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

public final class TelaUsuarios extends JPanel {
    private Usuario responsavel;
    private final ServicoUsuarios usuarios;
    private final ServicoAutenticacao autenticacao;
    private final Consumer<Usuario> aoAtualizarConta;
    private final DefaultTableModel modelo = new DefaultTableModel(
        new String[] {"ID", "Nome", "Login", "Perfil", "Ativo", "Matrícula"}, 0) {
        @Override public boolean isCellEditable(int linha, int coluna) { return false; }
    };
    private final JTable tabela = new JTable(modelo);
    private final JTextField campoNome = new JTextField(25);
    private final JTextField campoLogin = new JTextField(25);
    private final JComboBox<String> campoPerfil = new JComboBox<>(new String[] {"VENDEDOR", "APOIO", "ADMINISTRADOR"});
    private final JTextField campoMatricula = new JTextField(25);
    private final JPasswordField campoSenha = new JPasswordField(25);
    private final JButton botaoNovo = new JButton("Novo");
    private final JButton botaoSalvar = new JButton("Salvar");
    private final JButton botaoAtivar = new JButton("Ativar");
    private final JButton botaoDesativar = new JButton("Desativar");
    private final JButton botaoExcluir = new JButton("Excluir");
    private final JButton botaoAtualizar = new JButton("Atualizar");
    private final JTextArea mensagem = new JTextArea(2, 40);
    private List<Usuario> usuariosCarregados = List.of();
    private Usuario selecionado;
    private boolean ocupado;

    public TelaUsuarios(Usuario responsavel, ServicoUsuarios usuarios,
                       ServicoAutenticacao autenticacao, Consumer<Usuario> aoAtualizarConta) {
        super(new BorderLayout(0, 10));
        this.responsavel = Objects.requireNonNull(responsavel);
        this.usuarios = Objects.requireNonNull(usuarios);
        this.autenticacao = Objects.requireNonNull(autenticacao);
        this.aoAtualizarConta = Objects.requireNonNull(aoAtualizarConta);
        if (!responsavel.isAtivo() || !responsavel.podeGerenciarUsuarios()) {
            throw new IllegalArgumentException("Apenas um administrador ativo pode gerenciar usuários.");
        }

        tabela.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        tabela.setPreferredScrollableViewportSize(new java.awt.Dimension(580, 130));
        int[] larguras = {36, 140, 140, 115, 48, 100};
        for (int coluna = 0; coluna < larguras.length; coluna++) {
            tabela.getColumnModel().getColumn(coluna).setPreferredWidth(larguras[coluna]);
        }
        tabela.getSelectionModel().addListSelectionListener(evento -> {
            if (!evento.getValueIsAdjusting() && !ocupado) selecionarUsuario();
        });
        JPanel lista = new JPanel(new BorderLayout(0, 6));
        lista.add(new JLabel("Usuários"), BorderLayout.NORTH);
        lista.add(new JScrollPane(tabela), BorderLayout.CENTER);

        JPanel campos = new JPanel(new GridLayout(0, 2, 8, 6));
        adicionarCampo(campos, "Nome", campoNome);
        adicionarCampo(campos, "Login", campoLogin);
        adicionarCampo(campos, "Perfil", campoPerfil);
        adicionarCampo(campos, "Matrícula", campoMatricula);
        adicionarCampo(campos, "Senha", campoSenha);

        JPanel botoes = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        for (JButton botao : List.of(botaoNovo, botaoSalvar, botaoAtivar, botaoDesativar, botaoExcluir, botaoAtualizar)) {
            botoes.add(botao);
        }
        mensagem.setEditable(false);
        mensagem.setFocusable(false);
        mensagem.setLineWrap(true);
        mensagem.setWrapStyleWord(true);
        mensagem.setOpaque(false);
        mensagem.getAccessibleContext().setAccessibleName("Resultado da operação");
        JPanel rodape = new JPanel(new BorderLayout(0, 8));
        rodape.add(botoes, BorderLayout.NORTH);
        rodape.add(mensagem, BorderLayout.CENTER);
        add(lista, BorderLayout.NORTH);
        add(campos, BorderLayout.CENTER);
        add(rodape, BorderLayout.SOUTH);

        botaoNovo.addActionListener(evento -> limparFormulario());
        botaoSalvar.addActionListener(evento -> salvar());
        botaoAtivar.addActionListener(evento -> alterarSituacao(true));
        botaoDesativar.addActionListener(evento -> alterarSituacao(false));
        botaoExcluir.addActionListener(evento -> excluir());
        botaoAtualizar.addActionListener(evento -> carregarUsuarios());
        campoPerfil.addActionListener(evento -> {
            if (!"VENDEDOR".equals(campoPerfil.getSelectedItem())) campoMatricula.setText("");
            atualizarControles();
        });
        atualizarControles();
    }

    private void adicionarCampo(JPanel painel, String nome, JComponent campo) {
        JLabel rotulo = new JLabel(nome + ":");
        rotulo.setLabelFor(campo);
        painel.add(rotulo);
        painel.add(campo);
    }

    public void carregarUsuarios() {
        Usuario autor = responsavel;
        executar("Carregando usuários...", () -> usuarios.listar(autor), lista -> {
            preencherTabela(lista);
            mensagem.setText("Usuários carregados.");
        });
    }

    private void preencherTabela(List<Usuario> lista) {
        selecionado = null;
        tabela.clearSelection();
        usuariosCarregados = List.copyOf(lista);
        modelo.setRowCount(0);
        for (Usuario usuario : lista) {
            modelo.addRow(new Object[] {usuario.getId(), usuario.getNome(), usuario.getLogin(),
                usuario.getClass().getSimpleName(), usuario.isAtivo() ? "Sim" : "Não",
                usuario instanceof Vendedor vendedor ? vendedor.getMatricula() : ""});
        }
        limparFormulario();
    }

    private void selecionarUsuario() {
        int linha = tabela.getSelectedRow();
        if (linha < 0) return;
        selecionado = usuariosCarregados.get(linha);
        campoNome.setText(selecionado.getNome());
        campoLogin.setText(selecionado.getLogin());
        campoPerfil.setSelectedItem(selecionado instanceof Vendedor ? "VENDEDOR"
            : selecionado instanceof Apoio ? "APOIO" : "ADMINISTRADOR");
        campoMatricula.setText(selecionado instanceof Vendedor vendedor ? vendedor.getMatricula() : "");
        campoSenha.setText("");
        mensagem.setText("Edite o nome e o login ou altere a situação da conta.");
        atualizarControles();
    }

    private void limparFormulario() {
        selecionado = null;
        tabela.clearSelection();
        campoNome.setText("");
        campoLogin.setText("");
        campoPerfil.setSelectedItem("VENDEDOR");
        campoMatricula.setText("");
        campoSenha.setText("");
        mensagem.setText("");
        atualizarControles();
    }

    private void salvar() {
        if (ocupado) return;
        String nome = campoNome.getText();
        String login = campoLogin.getText();
        if (nome.isBlank() || login.isBlank()) {
            mensagem.setText("Informe o nome e o login.");
            if (nome.isBlank()) campoNome.requestFocusInWindow();
            else campoLogin.requestFocusInWindow();
            return;
        }
        Usuario autor = responsavel;
        if (selecionado != null) {
            int id = selecionado.getId();
            executar("Salvando usuário...", () -> usuarios.alterar(autor, id, nome, login),
                usuario -> atualizarUsuario(usuario, "Usuário atualizado."));
            return;
        }

        String perfil = (String) campoPerfil.getSelectedItem();
        String matricula = campoMatricula.getText();
        char[] senha = campoSenha.getPassword();
        if (new String(senha).isBlank() || ("VENDEDOR".equals(perfil) && matricula.isBlank())) {
            Arrays.fill(senha, '\0');
            mensagem.setText("Informe a senha e, para vendedor, a matrícula.");
            return;
        }
        campoSenha.setText("");
        executar("Salvando usuário...", () -> {
            try {
                return autenticacao.cadastrar(autor, perfil, nome, login, new String(senha), matricula);
            } finally {
                Arrays.fill(senha, '\0');
            }
        }, usuario -> atualizarUsuario(usuario, "Usuário cadastrado."));
    }

    private void alterarSituacao(boolean ativo) {
        if (ocupado || selecionado == null) return;
        int id = selecionado.getId();
        Usuario autor = responsavel;
        executar("Salvando situação...", () -> usuarios.alterarSituacao(autor, id, ativo),
            usuario -> atualizarUsuario(usuario, ativo ? "Usuário ativado." : "Usuário desativado."));
    }

    private void excluir() {
        if (ocupado || selecionado == null) return;
        int id = selecionado.getId();
        int resposta = JOptionPane.showOptionDialog(this,
            "Excluir o usuário " + selecionado.getLogin() + " da base?", "Excluir usuário",
            JOptionPane.YES_NO_OPTION, JOptionPane.PLAIN_MESSAGE, null,
            new String[] {"Excluir", "Cancelar"}, "Cancelar");
        if (resposta != 0) return;
        Usuario autor = responsavel;
        executar("Excluindo usuário...", () -> {
            usuarios.excluir(autor, id);
            return id;
        }, excluido -> {
            List<Usuario> lista = new ArrayList<>(usuariosCarregados);
            lista.removeIf(usuario -> usuario.getId() == excluido);
            preencherTabela(lista);
            mensagem.setText("Usuário excluído.");
        });
    }

    private void atualizarUsuario(Usuario usuario, String aviso) {
        List<Usuario> lista = new ArrayList<>(usuariosCarregados);
        lista.removeIf(existente -> existente.getId() == usuario.getId());
        lista.add(usuario);
        lista.sort(java.util.Comparator.comparingInt(Usuario::getId));
        boolean propriaConta = usuario.getId() == responsavel.getId();
        if (propriaConta) responsavel = usuario;
        preencherTabela(lista);
        mensagem.setText(aviso);
        if (propriaConta) aoAtualizarConta.accept(usuario);
    }

    private <T> void executar(String aviso, Callable<T> operacao, Consumer<T> concluido) {
        if (ocupado) return;
        ocupado = true;
        atualizarControles();
        mensagem.setText(aviso);
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception { return operacao.call(); }

            @Override protected void done() {
                if (!isDisplayable()) return;
                ocupado = false;
                atualizarControles();
                try {
                    concluido.accept(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    mensagem.setText("Operação interrompida. Tente novamente.");
                } catch (ExecutionException e) {
                    if (e.getCause() instanceof IllegalArgumentException) {
                        mensagem.setText(e.getCause().getMessage());
                    } else if (e.getCause() instanceof PersistenciaUsuariosException
                            || e.getCause() instanceof PersistenciaVendasException) {
                        mensagem.setText("Não foi possível acessar a base de usuários. Verifique o arquivo e tente novamente.");
                    } else {
                        mensagem.setText("Não foi possível concluir a operação. Tente novamente.");
                    }
                }
            }
        }.execute();
    }

    private void atualizarControles() {
        boolean novo = selecionado == null;
        tabela.setEnabled(!ocupado);
        campoNome.setEnabled(!ocupado);
        campoLogin.setEnabled(!ocupado);
        campoPerfil.setEnabled(!ocupado && novo);
        campoMatricula.setEnabled(!ocupado && novo && "VENDEDOR".equals(campoPerfil.getSelectedItem()));
        campoSenha.setEnabled(!ocupado && novo);
        botaoNovo.setEnabled(!ocupado);
        botaoSalvar.setEnabled(!ocupado);
        botaoAtivar.setEnabled(!ocupado && !novo && !selecionado.isAtivo());
        botaoDesativar.setEnabled(!ocupado && !novo && selecionado.isAtivo());
        botaoExcluir.setEnabled(!ocupado && !novo && selecionado.getId() != responsavel.getId());
        botaoAtualizar.setEnabled(!ocupado);
    }
}
