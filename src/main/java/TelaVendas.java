import java.awt.BorderLayout;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public final class TelaVendas extends PainelOperacao {
    private final ServicoVendas vendas;
    private final DefaultTableModel registros = modelo("ID", "Cliente", "Vendedor", "Contrato", "Estado", "Total");
    private final JTable tabela = tabela(registros);
    private final JTextArea detalhes = new JTextArea(6, 50);
    private final JComboBox<Opcao> cliente = new JComboBox<>();
    private final JComboBox<Opcao> contrato = new JComboBox<>();
    private final JComboBox<Opcao> produto = new JComboBox<>();
    private final JComboBox<String> empresa = new JComboBox<>(new String[] {"VNA", "RDT"});
    private final JCheckBox nova = new JCheckBox("Venda nova", true);
    private final JTextField quantidade = new JTextField("1", 12);
    private final DefaultTableModel itens = modelo("Produto", "Descrição", "Quantidade");
    private final JTable tabelaItens = tabela(itens);
    private List<Venda> carregadas = List.of();
    private List<Contrato> contratos = List.of();

    public TelaVendas(Supplier<Usuario> sessao, RepositorioUsuariosExcel usuarios) {
        super(sessao, usuarios);
        vendas = new ServicoVendas(dados, usuarios,
            usuarios.caminhoBase().getParent().resolve("exportacao/vendas.xlsx"));
        JTabbedPane abas = new JTabbedPane();
        JPanel consulta = new JPanel(new BorderLayout(8, 8));
        detalhes.setEditable(false);
        consulta.add(new JScrollPane(tabela), BorderLayout.CENTER);
        consulta.add(new JScrollPane(detalhes), BorderLayout.SOUTH);
        abas.addTab("Consultar vendas", consulta);
        JPanel acoes = botoes(botao("Atualizar vendas", this::carregar));
        if (!(usuario() instanceof Apoio)) {
            acoes.add(botao("Confirmar venda", this::confirmar));
            abas.addTab("Nova venda", formulario());
        }
        if (usuario() instanceof Administrador) {
            acoes.add(botao("Sincronizar exportação", () -> executar("Sincronizando exportação...", () -> {
                vendas.sincronizarVendasExportacao();
                return "Exportação sincronizada.";
            }, mensagem::setText)));
        }
        add(acoes, BorderLayout.NORTH);
        add(abas, BorderLayout.CENTER);
        cliente.addActionListener(evento -> preencherContratos());
        tabela.getSelectionModel().addListSelectionListener(evento -> {
            if (!evento.getValueIsAdjusting()) mostrarItens();
        });
    }

    private JPanel formulario() {
        JPanel formulario = new JPanel(new BorderLayout(8, 8));
        JPanel campos = campos();
        campo(campos, "Cliente da venda", cliente);
        campo(campos, "Contrato da venda", contrato);
        campo(campos, "Empresa da venda", empresa);
        campo(campos, "Tipo da venda", nova);
        campo(campos, "Produto da venda", produto);
        campo(campos, "Quantidade do produto", quantidade);
        formulario.add(campos, BorderLayout.NORTH);
        formulario.add(new JScrollPane(tabelaItens), BorderLayout.CENTER);
        formulario.add(botoes(botao("Adicionar item", this::adicionarItem), botao("Remover item", () ->
            itens.removeRow(selecionado(tabelaItens))), botao("Salvar rascunho", this::salvar)), BorderLayout.SOUTH);
        return formulario;
    }

    @Override public void carregar() { carregar("Vendas carregadas."); }

    private void carregar(String aviso) {
        Usuario autor = usuario();
        executar("Carregando vendas...", () -> {
            List<Venda> lista = vendas.listarVendas(autor);
            return autor instanceof Apoio ? new Dados(lista, List.of(), List.of(), List.of())
                : new Dados(lista, vendas.listarClientesAtivos(autor), vendas.listarProdutosAtivos(autor), dados.listarContratos());
        }, retorno -> {
            carregadas = retorno.vendas();
            contratos = retorno.contratos();
            registros.setRowCount(0);
            for (Venda venda : carregadas) registros.addRow(new Object[] {venda.getId(), venda.getClienteId(),
                venda.getVendedorId(), venda.getContratoId(), venda.getEstado(), venda.getTotal()});
            cliente.removeAllItems();
            produto.removeAllItems();
            retorno.clientes().forEach(registro -> cliente.addItem(new Opcao(registro.getId(), registro.getNome())));
            retorno.produtos().forEach(registro -> produto.addItem(new Opcao(registro.getId(), registro.getNome()
                + " - R$ " + registro.getPreco().toPlainString()
                + (registro.getUnidade() == null ? "" : " / " + registro.getUnidade()))));
            preencherContratos();
            detalhes.setText("");
            mensagem.setText(aviso);
        });
    }

    private void preencherContratos() {
        contrato.removeAllItems();
        contrato.addItem(new Opcao(0, "Sem contrato (venda avulsa)"));
        if (cliente.getSelectedItem() == null) return;
        int id = selecionado(cliente).id();
        contratos.stream().filter(registro -> registro.isAtivo() && registro.getClienteId() == id)
            .forEach(registro -> contrato.addItem(new Opcao(registro.getId(), registro.getNumero()
                + " / " + registro.getEmpresaId())));
    }

    private void adicionarItem() {
        Opcao escolhido = selecionado(produto);
        BigDecimal valor = decimal(quantidade);
        if (valor.signum() <= 0) throw new IllegalArgumentException("A quantidade deve ser positiva.");
        itens.addRow(new Object[] {escolhido.id(), escolhido.descricao(), valor});
        mensagem.setText("Item adicionado ao rascunho.");
    }

    private void salvar() {
        Usuario autor = usuario();
        int clienteId = selecionado(cliente).id();
        int contratoId = selecionado(contrato).id();
        Contrato escolhido = contratos.stream().filter(registro -> registro.getId() == contratoId).findFirst().orElse(null);
        String empresaVenda = (String) empresa.getSelectedItem();
        boolean vendaNova = nova.isSelected();
        List<ServicoVendas.ItemSolicitado> pedidos = new ArrayList<>();
        for (int linha = 0; linha < itens.getRowCount(); linha++) {
            pedidos.add(new ServicoVendas.ItemSolicitado((Integer) itens.getValueAt(linha, 0),
                (BigDecimal) itens.getValueAt(linha, 2)));
        }
        executar("Salvando rascunho...", () -> vendas.criarRascunho(autor, clienteId,
            escolhido == null ? null : escolhido.getEmpresaId(), escolhido == null ? "" : escolhido.getNumero(),
            pedidos, empresaVenda, vendaNova), venda -> {
            itens.setRowCount(0);
            carregar("Venda " + venda.getId() + " salva em rascunho. Selecione-a em Consultar vendas para confirmar.");
        });
    }

    private void confirmar() {
        Usuario autor = usuario();
        int id = (Integer) registros.getValueAt(selecionado(tabela), 0);
        executar("Confirmando venda...", () -> vendas.confirmar(autor, id), venda ->
            carregar("Venda " + venda.getId() + " confirmada e exportada."));
    }

    private void mostrarItens() {
        if (tabela.getSelectedRow() < 0) return;
        Venda venda = carregadas.get(selecionado(tabela));
        StringBuilder texto = new StringBuilder("Itens da venda " + venda.getId() + ":\n");
        for (ItemVenda item : venda.getItens()) texto.append("Item ").append(item.getId()).append(" | Produto ")
            .append(item.getProdutoId()).append(" | ").append(item.getNomeProduto() == null ? "Em rascunho" : item.getNomeProduto())
            .append(" | Quantidade: ").append(item.getQuantidade()).append(" | Preço: ")
            .append(item.getPrecoUnitario() == null ? "Definido na confirmação" : item.getPrecoUnitario()).append('\n');
        detalhes.setText(texto.toString());
    }

    private record Dados(List<Venda> vendas, List<Cliente> clientes, List<Produto> produtos, List<Contrato> contratos) {}
}
