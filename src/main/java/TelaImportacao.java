import java.awt.BorderLayout;
import java.nio.file.Path;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;

public final class TelaImportacao extends PainelOperacao {
    private final JTextField arquivo = new JTextField(35);
    private final JCheckBox inicial = new JCheckBox("Carregar estados históricos apenas em itens sem histórico");
    private final JTextArea resultado = new JTextArea(18, 55);

    public TelaImportacao(Supplier<Usuario> sessao, RepositorioUsuariosExcel usuarios) {
        super(sessao, usuarios);
        JPanel formulario = campos();
        campo(formulario, "Planilha de contratos", arquivo);
        formulario.add(botao("Escolher planilha", () -> {
            JFileChooser seletor = new JFileChooser();
            seletor.setFileFilter(new FileNameExtensionFilter("Planilhas Excel ou CSV", "xlsx", "xls", "csv"));
            if (seletor.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) arquivo.setText(seletor.getSelectedFile().getAbsolutePath());
        }));
        formulario.add(botao("Importar contratos", this::importar));
        if (usuario().podeAprovarAlteracoes()) formulario.add(inicial);
        resultado.setEditable(false);
        add(formulario, BorderLayout.NORTH);
        add(new JScrollPane(resultado), BorderLayout.CENTER);
    }

    @Override public void carregar() {
        mensagem.setText("Escolha uma planilha CONTRATOS, RDT ou VNA. Divergências serão encaminhadas para revisão.");
    }

    private void importar() {
        Usuario autor = usuario();
        Path origem = Path.of(Validador.textoObrigatorio(arquivo.getText(), "Arquivo"));
        boolean cargaInicial = inicial.isSelected();
        executar("Importando contratos...", () -> new ServicoImportacao(usuarios).importar(origem, autor, cargaInicial), lote -> {
            StringBuilder texto = new StringBuilder("Contratos novos: " + lote.contratosCadastrados()
                + "\nEstados iniciais: " + lote.estadosIniciais()
                + "\nVínculos conciliados: " + lote.vinculosConciliados() + "\nSolicitações criadas: " + lote.solicitacoes().size() + "\n");
            lote.cadastros().forEach(registro -> texto.append("Contrato ").append(registro.numero()).append(" cadastrado com ID ")
                .append(registro.contratoId()).append('\n'));
            lote.solicitacoes().forEach(pedido -> texto.append("Solicitação ").append(pedido.id()).append(" | Contrato ")
                .append(pedido.contratoId()).append(" | ").append(pedido.campo()).append('\n'));
            lote.pendencias().forEach(pendencia -> texto.append("Conciliação manual: ").append(pendencia).append('\n'));
            resultado.setText(texto.toString());
            mensagem.setText("Importação concluída. Consulte as divergências em Solicitações ou Revisão.");
        });
    }
}
