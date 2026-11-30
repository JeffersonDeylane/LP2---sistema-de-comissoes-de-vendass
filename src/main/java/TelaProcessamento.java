import java.awt.BorderLayout;
import java.awt.Desktop;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import lp2.processamento.ConfiguracaoProcessamento;
import lp2.processamento.ProcessadorPlanilhas;

public final class TelaProcessamento extends PainelOperacao {
    private final JTextField pasta = new JTextField(Path.of(System.getProperty("sistema.raiz", ".")).toAbsolutePath().normalize().toString(), 35);
    private final JTextArea resultado = new JTextArea(8, 55);
    private final DefaultListModel<Path> arquivos = new DefaultListModel<>();
    private final JList<Path> lista = new JList<>(arquivos);

    public TelaProcessamento(Supplier<Usuario> sessao, RepositorioUsuariosExcel usuarios) {
        super(sessao, usuarios);
        JPanel formulario = campos();
        campo(formulario, "Pasta de trabalho do processamento", pasta);
        formulario.add(botao("Escolher pasta de trabalho", () -> {
            JFileChooser seletor = new JFileChooser(pasta.getText());
            seletor.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (seletor.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) pasta.setText(seletor.getSelectedFile().getAbsolutePath());
        }));
        formulario.add(botao("Adicionar arquivos de entrada", () -> escolher(false)));
        formulario.add(botao("Escolher base complementar", () -> escolher(true)));
        formulario.add(botao("Processar planilhas", this::processar));
        formulario.add(botao("Abrir arquivo gerado", () -> {
            Path escolhido = lista.getSelectedValue();
            if (escolhido == null) throw new IllegalArgumentException("Selecione um arquivo gerado.");
            executar("Abrindo arquivo...", () -> {
                exigirOperador(usuario());
                if (!Desktop.isDesktopSupported()) throw new IllegalArgumentException("A abertura de arquivos não está disponível neste computador.");
                Desktop.getDesktop().open(escolhido.toFile());
                return "Arquivo aberto.";
            }, mensagem::setText);
        }));
        resultado.setEditable(false);
        JPanel conteudo = new JPanel(new BorderLayout(8, 8));
        conteudo.add(new JScrollPane(lista), BorderLayout.CENTER);
        conteudo.add(new JScrollPane(resultado), BorderLayout.SOUTH);
        add(formulario, BorderLayout.NORTH);
        add(conteudo, BorderLayout.CENTER);
    }

    @Override public void carregar() {
        mensagem.setText("Adicione as planilhas à pasta de trabalho e execute o processamento. Os arquivos gerados aparecerão na lista.");
    }

    private void escolher(boolean complementar) {
        JFileChooser seletor = new JFileChooser();
        seletor.setFileFilter(new FileNameExtensionFilter("Planilhas", complementar ? new String[] {"xlsx"} : new String[] {"xlsx", "xls", "csv"}));
        seletor.setMultiSelectionEnabled(!complementar);
        if (seletor.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        List<Path> origens = complementar ? List.of(seletor.getSelectedFile().toPath())
            : java.util.Arrays.stream(seletor.getSelectedFiles()).map(java.io.File::toPath).toList();
        ConfiguracaoProcessamento config = configuracao();
        for (Path origem : origens) {
            Path destino = complementar ? config.baseClaro() : config.entrada().resolve(origem.getFileName());
            if (Files.exists(destino) && !origem.toAbsolutePath().normalize().equals(destino)
                    && JOptionPane.showConfirmDialog(this, "Substituir " + destino.getFileName() + "?", "Adicionar planilhas",
                        JOptionPane.YES_NO_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.YES_OPTION) return;
        }
        Usuario autor = usuario();
        executar("Copiando planilhas...", () -> {
            exigirOperador(autor);
            for (Path origem : origens) {
                Path destino = complementar ? config.baseClaro() : config.entrada().resolve(origem.getFileName());
                Files.createDirectories(destino.getParent());
                if (!origem.toAbsolutePath().normalize().equals(destino)) Files.copy(origem, destino, StandardCopyOption.REPLACE_EXISTING);
            }
            return "Planilhas adicionadas à pasta de trabalho.";
        }, mensagem::setText);
    }

    private ConfiguracaoProcessamento configuracao() {
        return new ConfiguracaoProcessamento(Path.of(Validador.textoObrigatorio(pasta.getText(), "Pasta de trabalho")));
    }

    private void processar() {
        ConfiguracaoProcessamento config = configuracao();
        if (JOptionPane.showOptionDialog(this, "O processamento substitui os arquivos em " + config.saida()
                + " e o consolidado vendas.xlsx. Continuar?", "Processar planilhas", JOptionPane.YES_NO_OPTION,
                JOptionPane.PLAIN_MESSAGE, null, new String[] {"Processar", "Cancelar"}, "Cancelar") != 0) return;
        Usuario autor = usuario();
        executar("Processando planilhas...", () -> {
            exigirOperador(autor);
            return new ProcessadorPlanilhas(config.raiz()).executar();
        }, retorno -> {
            arquivos.clear();
            retorno.getArquivosGerados().forEach(arquivos::addElement);
            if (retorno.getConsolidado() != null) arquivos.addElement(retorno.getConsolidado());
            resultado.setText(String.join("\n", retorno.getAvisos()));
            mensagem.setText(retorno.getArquivosGerados().isEmpty() ? "Nenhum arquivo foi processado. Confira os avisos."
                : "Processamento concluído. Confira os arquivos gerados e os avisos.");
        });
    }

    private void exigirOperador(Usuario autor) {
        new ServicoAutorizacao(usuarios).exigirResponsavelPorCancelamentoOuReativacao(autor);
    }
}
