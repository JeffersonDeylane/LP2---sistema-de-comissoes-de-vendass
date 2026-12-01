import java.awt.BorderLayout;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public final class TelaPagamentos extends PainelOperacao {
    private final ServicoPagamentos servico;
    private final DefaultTableModel disponiveis = modelo("Tipo", "Operação", "Item", "Vendedor", "Descrição", "Valor integral");
    private final DefaultTableModel registros = modelo("ID", "Evento", "Operação", "Item", "Vendedor", "Valor", "Data", "Responsável", "Motivo", "Estorna");
    private final JTable tabelaDisponiveis = tabela(disponiveis);
    private final JTable tabelaRegistros = tabela(registros);
    private final JTextField motivo = new JTextField(25);
    private List<ServicoPagamentos.ComissaoDisponivel> comissoes = List.of();
    private List<PagamentoComissao> pagamentos = List.of();

    public TelaPagamentos(Supplier<Usuario> sessao, RepositorioUsuariosExcel usuarios) {
        super(sessao, usuarios);
        servico = new ServicoPagamentos(usuarios);
        JTabbedPane abas = new JTabbedPane();
        abas.addTab("Disponíveis para pagamento", new JScrollPane(tabelaDisponiveis));
        abas.addTab("Pagamentos e estornos", new JScrollPane(tabelaRegistros));
        JPanel formulario = campos();
        campo(formulario, "Motivo ou comprovante", motivo);
        formulario.add(botao("Atualizar pagamentos", this::carregar));
        formulario.add(botao("Registrar pagamento integral", this::pagar));
        if (usuario() instanceof Administrador) formulario.add(botao("Autorizar estorno integral", this::estornar));
        add(formulario, BorderLayout.NORTH);
        add(abas, BorderLayout.CENTER);
    }

    @Override public void carregar() { carregar("Pagamentos carregados. Registrar não realiza transferência bancária."); }

    private void carregar(String aviso) {
        Usuario autor = usuario();
        executar("Carregando pagamentos...", () -> new Dados(servico.disponiveis(autor), servico.listar(autor)), retorno -> {
            comissoes = retorno.disponiveis();
            pagamentos = retorno.registros();
            disponiveis.setRowCount(0);
            registros.setRowCount(0);
            comissoes.forEach(comissao -> disponiveis.addRow(new Object[] {comissao.tipo(), comissao.operacaoId(),
                comissao.itemId(), comissao.vendedorId(), comissao.descricao(), comissao.valor()}));
            pagamentos.forEach(registro -> registros.addRow(new Object[] {registro.id(), registro.estornaId() == null ? "Pagamento" : "Estorno",
                registro.operacaoId(), registro.itemId(), registro.vendedorId(), registro.valor(), registro.dataHora(),
                registro.responsavelId() + " (" + registro.perfil() + ")", registro.motivo(), registro.estornaId()}));
            mensagem.setText(aviso);
        });
    }

    private void pagar() {
        var comissao = comissoes.get(selecionado(tabelaDisponiveis));
        String justificativa = Validador.textoObrigatorio(motivo.getText(), "Motivo ou comprovante");
        Usuario autor = usuario();
        if (!confirmar("Registrar o pagamento integral de R$ " + comissao.valor() + "?")) return;
        executar("Registrando pagamento...", () -> servico.pagar(comissao.tipo(), comissao.operacaoId(), comissao.itemId(),
            comissao.valor(), autor, justificativa), registro -> { motivo.setText(""); carregar("Pagamento registrado."); });
    }

    private void estornar() {
        var pagamento = pagamentos.get(selecionado(tabelaRegistros));
        String justificativa = Validador.textoObrigatorio(motivo.getText(), "Motivo do estorno");
        Usuario autor = usuario();
        if (!confirmar("Autorizar estorno integral de R$ " + pagamento.valor() + "? O registro original será preservado.")) return;
        executar("Registrando estorno...", () -> servico.estornar(pagamento.id(), autor, justificativa), registro -> {
            motivo.setText(""); carregar("Estorno autorizado e registrado.");
        });
    }

    private boolean confirmar(String texto) {
        return JOptionPane.showOptionDialog(this, texto, "Pagamentos de comissão", JOptionPane.YES_NO_OPTION,
            JOptionPane.PLAIN_MESSAGE, null, new String[] {"Confirmar", "Cancelar"}, "Cancelar") == 0;
    }

    private record Dados(List<ServicoPagamentos.ComissaoDisponivel> disponiveis, List<PagamentoComissao> registros) {}
}
