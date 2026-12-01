import java.awt.BorderLayout;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;

public final class TelaContratos extends PainelOperacao {
    private final ServicoCancelamento ciclo;
    private final ServicoImportacao importacao;
    private final JComboBox<Opcao> contrato = new JComboBox<>();
    private final JComboBox<Opcao> item = new JComboBox<>();
    private final JComboBox<StatusVenda> estado = new JComboBox<>(StatusVenda.values());
    private final JTextField motivo = new JTextField(22);
    private final JTextArea consulta = new JTextArea(16, 55);

    public TelaContratos(Supplier<Usuario> sessao, RepositorioUsuariosExcel usuarios) {
        super(sessao, usuarios);
        ciclo = new ServicoCancelamento(usuarios);
        importacao = new ServicoImportacao(usuarios);
        JPanel campos = campos();
        campo(campos, "Contrato para consulta", contrato);
        campos.add(botao("Consultar contrato", this::consultar));
        campos.add(botao("Atualizar contratos", this::carregar));
        campo(campos, "Item do contrato", item);
        campo(campos, "Novo estado", estado);
        campo(campos, "Motivo da alteração", motivo);
        campos.add(new JLabel("CADASTRADA reativa; a origem pode alterar o grupo."));
        campos.add(botao("Alterar estado", this::alterar));
        consulta.setEditable(false);
        add(campos, BorderLayout.NORTH);
        add(new JScrollPane(consulta), BorderLayout.CENTER);
        contrato.addActionListener(evento -> { item.removeAllItems(); consulta.setText(""); });
    }

    @Override public void carregar() {
        Usuario autor = usuario();
        executar("Carregando contratos...", () -> {
            new ServicoAutorizacao(usuarios).exigirResponsavelPorCancelamentoOuReativacao(autor);
            return dados.listarContratos();
        }, lista -> {
            contrato.removeAllItems();
            lista.forEach(registro -> contrato.addItem(new Opcao(registro.getId(), registro.getNumero())));
            mensagem.setText("Selecione um contrato e clique em Consultar contrato.");
        });
    }

    private void consultar() { consultar("Contrato consultado."); }

    private void consultar(String aviso) {
        Usuario autor = usuario();
        int id = selecionado(contrato).id();
        executar("Consultando contrato...", () -> {
            synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
                var estados = ciclo.consultar(id, autor);
                var comissoes = ciclo.comissoes(id, autor);
                var itens = dados.listarVendas().stream().filter(venda -> venda.getEstado() == EstadoVenda.CONFIRMADA
                    && Integer.valueOf(id).equals(venda.getContratoId())).flatMap(venda -> venda.getItens().stream()).toList();
                StringBuilder texto = new StringBuilder("Estado do contrato: " + ciclo.estadoContrato(id, autor)
                    .map(StatusVenda::name).orElse("Sem produto principal definido") + "\n\nItens:\n");
                for (ItemVenda registro : itens) {
                    var comissao = comissoes.get(registro.getId());
                    texto.append("Item ").append(registro.getId()).append(" | ").append(registro.getNomeProduto())
                        .append(" | Quantidade: ").append(registro.getQuantidade()).append(" | ").append(estados.get(registro.getId()))
                        .append(" | Calculada: ").append(comissao.calculada().map(Object::toString).orElse("Sem regra confirmada"))
                        .append(" | Elegível: ").append(comissao.elegivel().map(Object::toString).orElse("Indisponível")).append('\n');
                }
                var pedidos = importacao.consultarComissoes(id, autor);
                pedidos.stream().map(pedido -> ComissaoImportada.ler(pedido.proposto()).itemId()).distinct()
                    .forEach(itemId -> ComissaoImportada.aprovada(pedidos, id, itemId).ifPresent(pedido -> texto
                        .append("Item ").append(itemId).append(" | Comissão aprovada: ")
                        .append(ComissaoImportada.ler(pedido.proposto()).valor()).append('\n')));
                texto.append("\nOrigem do cadastro:\n");
                importacao.consultarCadastros(id, autor).forEach(registro -> texto.append(registro.arquivo())
                    .append(" | ").append(registro.layout()).append(" | ").append(registro.dataHora())
                    .append(" | Responsável ").append(registro.responsavelId()).append('\n'));
                texto.append("\nHistórico dos itens:\n");
                ciclo.consultarHistorico(id, autor).forEach(registro -> texto.append(registro.dataHora()).append(" | Item ")
                    .append(registro.itemId()).append(" | ").append(registro.anterior()).append(" → ").append(registro.novo())
                    .append(" | Responsável ").append(registro.responsavelId()).append(" (").append(registro.perfil())
                    .append(") | ").append(registro.motivo()).append(" | Origem ").append(registro.origemId())
                    .append(" | Grupo ").append(registro.grupo()).append('\n'));
                return new Consulta(itens, texto.toString());
            }
        }, retorno -> {
            item.removeAllItems();
            retorno.itens().forEach(registro -> item.addItem(new Opcao(registro.getId(), registro.getNomeProduto())));
            consulta.setText(retorno.texto());
            consulta.setCaretPosition(0);
            mensagem.setText(aviso);
        });
    }

    private void alterar() {
        Usuario autor = usuario();
        int contratoId = selecionado(contrato).id();
        int itemId = selecionado(item).id();
        StatusVenda destino = (StatusVenda) estado.getSelectedItem();
        String justificativa = Validador.textoObrigatorio(motivo.getText(), "Motivo");
        if ((destino == StatusVenda.CANCELADA || destino == StatusVenda.CADASTRADA)
                && JOptionPane.showOptionDialog(this, "Confirmar a alteração? Os itens do grupo podem ser alterados juntos.",
                    "Alterar estado", JOptionPane.YES_NO_OPTION, JOptionPane.PLAIN_MESSAGE, null,
                    new String[] {"Confirmar", "Cancelar"}, "Cancelar") != 0) return;
        executar("Alterando estado...", () -> {
            ciclo.transicionar(contratoId, itemId, destino, autor, justificativa);
            return destino;
        }, retorno -> { motivo.setText(""); consultar("Estado atualizado: " + retorno + "."); });
    }

    private record Consulta(List<ItemVenda> itens, String texto) {}
}
