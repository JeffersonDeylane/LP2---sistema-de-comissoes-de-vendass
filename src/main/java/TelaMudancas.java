import java.awt.BorderLayout;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

public final class TelaMudancas extends PainelOperacao {
    private final ServicoMudancaTecnologia mudancas;
    private final JComboBox<Opcao> vendedor = new JComboBox<>();
    private final JTextField motivo = new JTextField(22);
    private final DefaultTableModel registros = modelo("ID", "Vendedor", "Data", "Estado", "Calculada", "Elegível");
    private final JTable tabela = tabela(registros);

    public TelaMudancas(Supplier<Usuario> sessao, RepositorioUsuariosExcel usuarios) {
        super(sessao, usuarios);
        mudancas = new ServicoMudancaTecnologia(usuarios);
        JPanel campos = campos();
        if (!(usuario() instanceof Apoio)) {
            campo(campos, "Vendedor da mudança", vendedor);
            campos.add(botao("Registrar mudança", this::registrar));
            campos.add(new JLabel("Comissão por operação, separada das vendas."));
        }
        if (usuario().podeAprovarAlteracoes()) {
            campo(campos, "Motivo do cancelamento", motivo);
            campos.add(botao("Cancelar mudança", this::cancelar));
        }
        campos.add(botao("Atualizar mudanças", this::carregar));
        add(campos, BorderLayout.NORTH);
        add(new JScrollPane(tabela), BorderLayout.CENTER);
    }

    @Override public void carregar() { carregar("Mudanças carregadas. Estas operações não entram na contagem de vendas."); }

    private void carregar(String aviso) {
        Usuario autor = usuario();
        executar("Carregando mudanças...", () -> new Dados(mudancas.listar(autor), usuarios.listar().stream()
            .filter(conta -> conta instanceof Vendedor && conta.isAtivo()
                && (!(autor instanceof Vendedor) || conta.getId() == autor.getId())).toList(), dados.listarTabelaComissoes()), retorno -> {
            registros.setRowCount(0);
            vendedor.removeAllItems();
            retorno.vendedores().forEach(conta -> vendedor.addItem(new Opcao(conta.getId(), conta.getNome())));
            ApuradorComissoes apurador = new ApuradorComissoes(retorno.tabelaComissoes());
            for (MudancaTecnologia registro : retorno.mudancas()) {
                var comissao = apurador.apurar(registro);
                registros.addRow(new Object[] {registro.getId(), registro.getVendedorId(), registro.getCadastradaEm(),
                    registro.getStatus(), comissao.calculada().orElse(null), comissao.elegivel().orElse(null)});
            }
            mensagem.setText(aviso);
        });
    }

    private void registrar() {
        Usuario autor = usuario();
        int id = selecionado(vendedor).id();
        executar("Registrando mudança...", () -> mudancas.cadastrar(autor, id), registro ->
            carregar("Mudança " + registro.getId() + " registrada."));
    }

    private void cancelar() {
        Usuario autor = usuario();
        int id = (Integer) registros.getValueAt(selecionado(tabela), 0);
        String justificativa = Validador.textoObrigatorio(motivo.getText(), "Motivo");
        executar("Cancelando mudança...", () -> { mudancas.cancelar(autor, id, justificativa); return id; }, registro -> {
            motivo.setText("");
            carregar("Mudança " + registro + " cancelada.");
        });
    }

    private record Dados(List<MudancaTecnologia> mudancas, List<Usuario> vendedores,
                         TabelaComissoes tabelaComissoes) {}
}
