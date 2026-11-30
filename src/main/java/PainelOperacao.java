import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

abstract class PainelOperacao extends JPanel {
    protected final RepositorioUsuariosExcel usuarios;
    protected final RepositorioVendasExcel dados;
    protected final JTextArea mensagem = new JTextArea(3, 45);
    private final Supplier<Usuario> sessao;
    private boolean ocupado;

    PainelOperacao(Supplier<Usuario> sessao, RepositorioUsuariosExcel usuarios) {
        super(new BorderLayout(8, 8));
        this.sessao = sessao;
        this.usuarios = usuarios;
        dados = new RepositorioVendasExcel(usuarios.caminhoBase());
        mensagem.setEditable(false);
        mensagem.setLineWrap(true);
        mensagem.setWrapStyleWord(true);
        mensagem.setOpaque(false);
        mensagem.getAccessibleContext().setAccessibleName("Resultado da operação");
        add(new JScrollPane(mensagem), BorderLayout.SOUTH);
    }

    abstract void carregar();

    final void abrir() {
        try { carregar(); }
        catch (IllegalArgumentException e) { mensagem.setText(e.getMessage()); }
    }

    protected Usuario usuario() {
        Usuario usuario = sessao.get();
        if (usuario == null) throw new IllegalArgumentException("Sessão encerrada.");
        return usuario;
    }

    protected <T> void executar(String aviso, Callable<T> operacao, Consumer<T> retorno) {
        if (ocupado) return;
        Usuario autor = usuario();
        ocupado = true;
        habilitar(this, false);
        mensagem.setText(aviso);
        new SwingWorker<T, Void>() {
            @Override protected T doInBackground() throws Exception {
                new ServicoAutorizacao(usuarios).exigirContaAtiva(autor);
                return operacao.call();
            }

            @Override protected void done() {
                if (!isDisplayable()) return;
                ocupado = false;
                habilitar(PainelOperacao.this, true);
                try {
                    retorno.accept(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    mensagem.setText("Operação interrompida. Tente novamente.");
                } catch (ExecutionException e) {
                    Throwable causa = e.getCause();
                    if (causa instanceof IllegalArgumentException
                            || causa instanceof PersistenciaUsuariosException
                            || causa instanceof PersistenciaVendasException
                            || causa instanceof lp2.processamento.ProcessamentoException) {
                        mensagem.setText(causa.getMessage());
                    } else {
                        mensagem.setText("Não foi possível concluir a operação. Verifique os arquivos e tente novamente.");
                    }
                }
            }
        }.execute();
    }

    protected JButton botao(String nome, Runnable acao) {
        JButton botao = new JButton(nome);
        botao.addActionListener(evento -> {
            if (ocupado) return;
            try {
                acao.run();
            } catch (IllegalArgumentException e) {
                mensagem.setText(e.getMessage());
            }
        });
        return botao;
    }

    protected JPanel campos() { return new JPanel(new GridLayout(0, 2, 8, 6)); }

    protected void campo(JPanel painel, String nome, JComponent campo) {
        JLabel rotulo = new JLabel(nome + ":");
        rotulo.setLabelFor(campo);
        painel.add(rotulo);
        painel.add(campo);
    }

    protected JPanel botoes(JButton... botoes) {
        JPanel painel = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        for (JButton botao : botoes) painel.add(botao);
        return painel;
    }

    protected DefaultTableModel modelo(String... colunas) {
        return new DefaultTableModel(colunas, 0) {
            @Override public boolean isCellEditable(int linha, int coluna) { return false; }
        };
    }

    protected JTable tabela(DefaultTableModel modelo) {
        JTable tabela = new JTable(modelo);
        tabela.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabela.setAutoCreateRowSorter(true);
        tabela.setPreferredScrollableViewportSize(new java.awt.Dimension(650, 140));
        return tabela;
    }

    protected int selecionado(JTable tabela) {
        if (tabela.getSelectedRow() < 0) throw new IllegalArgumentException("Selecione um registro na tabela.");
        return tabela.convertRowIndexToModel(tabela.getSelectedRow());
    }

    protected Opcao selecionado(JComboBox<Opcao> campo) {
        if (campo.getSelectedItem() == null) throw new IllegalArgumentException("Selecione uma opção.");
        return (Opcao) campo.getSelectedItem();
    }

    protected BigDecimal decimal(JTextField campo) {
        try {
            return new BigDecimal(campo.getText().strip().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Informe um valor numérico válido.");
        }
    }

    private void habilitar(Container painel, boolean habilitado) {
        for (Component componente : painel.getComponents()) {
            if (componente instanceof JButton || componente instanceof JTextField
                    || componente instanceof JComboBox || componente instanceof JCheckBox
                    || componente instanceof JTable || componente instanceof JTabbedPane) {
                componente.setEnabled(habilitado);
            }
            if (componente instanceof Container interno) habilitar(interno, habilitado);
        }
    }

    protected record Opcao(int id, String descricao) {
        @Override public String toString() { return id == 0 ? descricao : id + " - " + descricao; }
    }
}
