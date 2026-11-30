import java.awt.BorderLayout;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public final class TelaRevisao extends PainelOperacao {
    private final ServicoImportacao importacao;
    private final DefaultTableModel pedidos = modelo("ID", "Contrato", "Solicitante", "Campo", "Situação");
    private final JTable tabela = tabela(pedidos);
    private final JTextArea detalhes = new JTextArea(6, 50);
    private final JComboBox<Opcao> contrato = new JComboBox<>();
    private final JComboBox<SolicitacaoAlteracao.Campo> tipo = new JComboBox<>(new SolicitacaoAlteracao.Campo[] {
        SolicitacaoAlteracao.Campo.CLIENTE_ID, SolicitacaoAlteracao.Campo.ATIVO, SolicitacaoAlteracao.Campo.REATIVACAO_ITEM});
    private final JTextField valor = new JTextField(22);
    private final JTextField motivo = new JTextField(22);
    private List<SolicitacaoAlteracao> carregados = List.of();

    public TelaRevisao(Supplier<Usuario> sessao, RepositorioUsuariosExcel usuarios) {
        super(sessao, usuarios);
        importacao = new ServicoImportacao(usuarios);
        JTabbedPane abas = new JTabbedPane();
        JPanel consulta = new JPanel(new BorderLayout(8, 8));
        consulta.add(new JScrollPane(tabela), BorderLayout.CENTER);
        detalhes.setEditable(false);
        JPanel decisao = new JPanel(new BorderLayout(8, 8));
        decisao.add(new JScrollPane(detalhes), BorderLayout.CENTER);
        if (usuario().podeAprovarAlteracoes()) {
            JPanel campos = campos();
            campo(campos, "Motivo da decisão", motivo);
            campos.add(botao("Aprovar solicitação", () -> decidir(true)));
            campos.add(botao("Recusar solicitação", () -> decidir(false)));
            decisao.add(campos, BorderLayout.SOUTH);
        }
        consulta.add(decisao, BorderLayout.SOUTH);
        abas.addTab("Solicitações", consulta);
        JPanel formulario = campos();
        campo(formulario, "Contrato da solicitação", contrato);
        campo(formulario, "Campo da solicitação", tipo);
        campo(formulario, "Valor proposto ou ID do item", valor);
        formulario.add(new JLabel("ATIVO: true ou false. REATIVACAO_ITEM: ID do item cancelado."));
        formulario.add(botao("Enviar solicitação", this::solicitar));
        JPanel nova = new JPanel(new BorderLayout());
        nova.add(formulario, BorderLayout.NORTH);
        abas.addTab("Nova solicitação", nova);
        add(botao("Atualizar solicitações", this::carregar), BorderLayout.NORTH);
        add(abas, BorderLayout.CENTER);
        tabela.getSelectionModel().addListSelectionListener(evento -> {
            if (!evento.getValueIsAdjusting() && tabela.getSelectedRow() >= 0) mostrarPedido();
        });
    }

    @Override public void carregar() { carregar("Solicitações carregadas."); }

    private void carregar(String aviso) {
        Usuario autor = usuario();
        executar("Carregando solicitações...", () -> {
            List<Venda> vendas = new ServicoVendas(dados, usuarios).listarVendas(autor);
            List<Contrato> permitidos = dados.listarContratos().stream().filter(registro -> !(autor instanceof Vendedor)
                || vendas.stream().anyMatch(venda -> Integer.valueOf(registro.getId()).equals(venda.getContratoId()))).toList();
            return new Dados(importacao.listar(autor), permitidos);
        }, retorno -> {
            carregados = retorno.pedidos();
            pedidos.setRowCount(0);
            contrato.removeAllItems();
            for (SolicitacaoAlteracao pedido : carregados) pedidos.addRow(new Object[] {pedido.id(), pedido.contratoId(),
                pedido.solicitanteId(), pedido.campo(), pedido.status()});
            retorno.contratos().forEach(registro -> contrato.addItem(new Opcao(registro.getId(), registro.getNumero())));
            detalhes.setText("");
            mensagem.setText(aviso);
        });
    }

    private void mostrarPedido() {
        SolicitacaoAlteracao pedido = carregados.get(selecionado(tabela));
        String proposto = pedido.proposto();
        if (pedido.campo() == SolicitacaoAlteracao.Campo.COMISSAO_ITEM) {
            ComissaoImportada comissao = ComissaoImportada.ler(proposto);
            proposto = "Item " + comissao.itemId() + ", comissão R$ " + comissao.valor()
                + ", mensalidade " + comissao.mensalidade() + ", origem " + comissao.arquivo();
        }
        detalhes.setText("Anterior: " + pedido.anterior() + "\nProposto: " + proposto
            + "\nSolicitante: " + pedido.solicitanteId() + " (" + pedido.perfil() + ") em " + pedido.criadaEm()
            + (pedido.decisao() == null ? "\nAguardando decisão." : "\nDecisão: " + pedido.decisao().resultado()
                + " por " + pedido.decisao().responsavelId() + " (" + pedido.decisao().perfil() + ") em "
                + pedido.decisao().decididaEm() + "\nMotivo: " + pedido.decisao().motivo()));
    }

    private void solicitar() {
        Usuario autor = usuario();
        int id = selecionado(contrato).id();
        var campo = (SolicitacaoAlteracao.Campo) tipo.getSelectedItem();
        String proposto = valor.getText();
        executar("Enviando solicitação...", () -> importacao.solicitar(id, campo, proposto, autor), pedido -> {
            valor.setText("");
            carregar("Solicitação " + pedido.id() + " registrada.");
        });
    }

    private void decidir(boolean aprovar) {
        Usuario autor = usuario();
        int id = (Integer) pedidos.getValueAt(selecionado(tabela), 0);
        String justificativa = motivo.getText();
        executar("Registrando decisão...", () -> importacao.revisar(id, autor, aprovar, justificativa), decisao -> {
            motivo.setText("");
            carregar("Decisão registrada: " + decisao.resultado() + ".");
        });
    }

    private record Dados(List<SolicitacaoAlteracao> pedidos, List<Contrato> contratos) {}
}
