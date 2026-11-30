import java.awt.BorderLayout;
import java.math.BigDecimal;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public final class TelaCadastros extends PainelOperacao {
    private final ServicoVendas vendas;
    private final JTextField identificacao = new JTextField(22);
    private final JTextField nomeCliente = new JTextField(22);
    private final JTextField codigo = new JTextField(22);
    private final JTextField nomeProduto = new JTextField(22);
    private final JComboBox<String> categoria = new JComboBox<>(new String[] {"VIRTUA", "TV", "CHIP", "FONE", "WI-FI MESH", "OUTRO"});
    private final JTextField preco = new JTextField(22);
    private final JTextField unidade = new JTextField(22);
    private final JCheckBox fracao = new JCheckBox("Permitir quantidade fracionada");
    private final JComboBox<Opcao> cliente = new JComboBox<>();
    private final JTextField empresa = new JTextField(22);
    private final JTextField numero = new JTextField(22);
    private final DefaultTableModel clientes = modelo("ID", "Identificação", "Nome", "Ativo");
    private final DefaultTableModel produtos = modelo("ID", "Código", "Nome", "Categoria", "Preço", "Unidade");
    private final DefaultTableModel contratos = modelo("ID", "Empresa", "Número", "Cliente", "Ativo");

    public TelaCadastros(Supplier<Usuario> sessao, RepositorioUsuariosExcel usuarios) {
        super(sessao, usuarios);
        vendas = new ServicoVendas(dados, usuarios);
        JTabbedPane abas = new JTabbedPane();
        JPanel camposCliente = campos();
        campo(camposCliente, "Identificação do cliente", identificacao);
        campo(camposCliente, "Nome do cliente", nomeCliente);
        abas.addTab("Clientes", pagina(clientes, camposCliente, botao("Cadastrar cliente", this::cadastrarCliente)));

        JPanel camposProduto = campos();
        campo(camposProduto, "Código do produto", codigo);
        campo(camposProduto, "Nome do produto", nomeProduto);
        campo(camposProduto, "Categoria", categoria);
        campo(camposProduto, "Preço", preco);
        campo(camposProduto, "Unidade (opcional)", unidade);
        campo(camposProduto, "Quantidade", fracao);
        if (usuario() instanceof Administrador) {
            abas.addTab("Produtos", pagina(produtos, camposProduto, botao("Cadastrar produto", this::cadastrarProduto)));
        } else {
            abas.addTab("Produtos", new JScrollPane(tabela(produtos)));
        }

        JPanel camposContrato = campos();
        campo(camposContrato, "Cliente do contrato", cliente);
        campo(camposContrato, "Empresa do contrato (opcional)", empresa);
        campo(camposContrato, "Número do contrato", numero);
        abas.addTab("Contratos", pagina(contratos, camposContrato, botao("Cadastrar contrato", this::cadastrarContrato)));
        JPanel conteudo = new JPanel(new BorderLayout(8, 8));
        conteudo.add(botao("Atualizar cadastros", this::carregar), BorderLayout.NORTH);
        conteudo.add(abas, BorderLayout.CENTER);
        add(conteudo, BorderLayout.CENTER);
    }

    private JPanel pagina(DefaultTableModel modelo, JPanel campos, JButton salvar) {
        JPanel painel = new JPanel(new BorderLayout(8, 8));
        painel.add(new JScrollPane(tabela(modelo)), BorderLayout.CENTER);
        JPanel formulario = new JPanel(new BorderLayout(8, 8));
        formulario.add(campos, BorderLayout.CENTER);
        formulario.add(botoes(salvar), BorderLayout.SOUTH);
        painel.add(formulario, BorderLayout.SOUTH);
        return painel;
    }

    @Override public void carregar() { carregar("Cadastros carregados."); }

    private void carregar(String aviso) {
        Usuario autor = usuario();
        executar("Carregando cadastros...", () -> new Cadastros(vendas.listarClientesAtivos(autor),
            vendas.listarProdutosAtivos(autor), dados.listarContratos()), retorno -> {
            clientes.setRowCount(0);
            produtos.setRowCount(0);
            contratos.setRowCount(0);
            cliente.removeAllItems();
            for (Cliente registro : retorno.clientes()) {
                clientes.addRow(new Object[] {registro.getId(), registro.getIdentificacao(), registro.getNome(), registro.isAtivo()});
                cliente.addItem(new Opcao(registro.getId(), registro.getNome()));
            }
            for (Produto registro : retorno.produtos()) produtos.addRow(new Object[] {registro.getId(), registro.getCodigo(),
                registro.getNome(), registro.getCategoria(), registro.getPreco(), registro.getUnidade()});
            for (Contrato registro : retorno.contratos()) contratos.addRow(new Object[] {registro.getId(), registro.getEmpresaId(),
                registro.getNumero(), registro.getClienteId(), registro.isAtivo()});
            mensagem.setText(aviso);
        });
    }

    private void cadastrarCliente() {
        Usuario autor = usuario();
        String documento = identificacao.getText();
        String nome = nomeCliente.getText();
        executar("Cadastrando cliente...", () -> vendas.cadastrarCliente(autor, documento, nome), registro -> {
            identificacao.setText("");
            nomeCliente.setText("");
            carregar("Cliente cadastrado com ID " + registro.getId() + ".");
        });
    }

    private void cadastrarProduto() {
        Usuario autor = usuario();
        String codigoProduto = codigo.getText();
        String nome = nomeProduto.getText();
        String tipo = (String) categoria.getSelectedItem();
        BigDecimal valor = decimal(preco);
        String medida = unidade.getText();
        boolean permiteFracao = fracao.isSelected();
        executar("Cadastrando produto...", () -> vendas.cadastrarProduto(autor, codigoProduto, nome, tipo,
            valor, medida, permiteFracao), registro -> {
            codigo.setText("");
            nomeProduto.setText("");
            preco.setText("");
            carregar("Produto cadastrado com ID " + registro.getId() + ".");
        });
    }

    private void cadastrarContrato() {
        Usuario autor = usuario();
        int clienteId = selecionado(cliente).id();
        String codigoEmpresa = empresa.getText();
        String numeroContrato = numero.getText();
        executar("Cadastrando contrato...", () -> vendas.cadastrarContrato(autor, clienteId, codigoEmpresa, numeroContrato), registro -> {
            numero.setText("");
            carregar("Contrato cadastrado com ID " + registro.getId() + ".");
        });
    }

    private record Cadastros(List<Cliente> clientes, List<Produto> produtos, List<Contrato> contratos) {}
}
