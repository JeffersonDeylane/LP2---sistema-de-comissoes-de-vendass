import java.awt.BorderLayout;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.function.Supplier;
import javax.swing.*;

public final class TelaRelatorios extends PainelOperacao {
    private final JTextField inicio = new JTextField(12);
    private final JTextField fim = new JTextField(12);
    private final JTextArea resultado = new JTextArea(20, 60);

    public TelaRelatorios(Supplier<Usuario> sessao, RepositorioUsuariosExcel usuarios) {
        super(sessao, usuarios);
        JPanel filtros = campos();
        campo(filtros, "De (aaaa-mm-dd, opcional)", inicio);
        campo(filtros, "Até (aaaa-mm-dd, opcional)", fim);
        filtros.add(botao("Gerar relatório", this::carregar));
        filtros.add(botao("Salvar relatório", this::salvar));
        resultado.setEditable(false);
        add(filtros, BorderLayout.NORTH);
        add(new JScrollPane(resultado), BorderLayout.CENTER);
    }

    @Override public void carregar() {
        Usuario autor = usuario();
        LocalDate de = data(inicio.getText());
        LocalDate ate = data(fim.getText());
        if (de != null && ate != null && ate.isBefore(de)) throw new IllegalArgumentException("O fim deve ser igual ou posterior ao início.");
        executar("Gerando relatório...", () -> {
            var servico = new ServicoVendas(dados, usuarios);
            List<Venda> vendas = servico.listarVendas(autor).stream()
                .filter(venda -> noPeriodo(venda.getCriadaEm().toLocalDate(), de, ate)).toList();
            StringBuilder texto = new StringBuilder("Relatório de vendas — " + autor.getNome() + "\n");
            var contratos = servico.contarItensPorContrato(vendas);
            texto.append("Vendas: ").append(vendas.size()).append(" | Contratos: ").append(contratos.size())
                .append(" | Itens: ").append(vendas.stream().mapToInt(venda -> venda.getItens().size()).sum())
                .append("\nTotal confirmado: R$ ").append(vendas.stream().filter(venda -> venda.getEstado() == EstadoVenda.CONFIRMADA)
                    .map(Venda::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add)).append("\n\n");
            for (Venda venda : vendas) texto.append("Venda ").append(venda.getId()).append(" | Cliente ")
                .append(venda.getClienteId()).append(" | Vendedor ").append(venda.getVendedorId()).append(" | Contrato ")
                .append(venda.getContratoId()).append(" | ").append(venda.getEstado()).append(" | R$ ").append(venda.getTotal()).append('\n');
            servico.resumirProdutosRepetidos(vendas).forEach(resumo -> texto.append("Contrato ").append(resumo.contratoId())
                .append(" | ").append(resumo.codigoProduto()).append(" | ").append(resumo.itens()).append(" itens, ")
                .append(resumo.quantidade()).append(" unidades\n"));
            texto.append("\nMudanças de Tecnologia (separadas das vendas):\n");
            var apurador = new ApuradorComissoes(dados.listarTabelaComissoes());
            new ServicoMudancaTecnologia(usuarios).listar(autor).stream()
                .filter(registro -> noPeriodo(registro.getCadastradaEm().toLocalDate(), de, ate)).forEach(registro -> {
                    var comissao = apurador.apurar(registro);
                    texto.append("Mudança ").append(registro.getId()).append(" | Vendedor ").append(registro.getVendedorId())
                        .append(" | ").append(registro.getStatus()).append(" | Calculada ").append(comissao.calculada().orElse(null))
                        .append(" | Elegível ").append(comissao.elegivel().map(Object::toString).orElse("Indisponível")).append('\n');
                });
            if (autor.podeAprovarAlteracoes()) {
                texto.append("\nFotografias de apurações fechadas (não representam pagamentos):\n");
                dados.listarApuracoesFechadas().stream().filter(registro -> noPeriodo(registro.fechadaEm().toLocalDate(), de, ate))
                    .forEach(registro -> {
                        texto.append(registro.id()).append(" | Período ").append(registro.inicio()).append(" a ")
                            .append(registro.fim()).append(" | Responsável ").append(registro.responsavelId())
                            .append(" | Total R$ ").append(registro.totalApurado()).append('\n');
                        registro.linhas().forEach(linha -> texto.append("  ").append(linha.descricao()).append(" | Vendedor ")
                            .append(linha.vendedorId()).append(" | Calculada ").append(linha.calculada()).append(" | Elegível ")
                            .append(linha.elegivel()).append(" | Apurada ").append(linha.apurada()).append('\n'));
                    });
            }
            return texto.toString();
        }, texto -> { resultado.setText(texto); resultado.setCaretPosition(0); mensagem.setText("Relatório gerado."); });
    }

    private void salvar() {
        if (resultado.getText().isBlank()) throw new IllegalArgumentException("Gere o relatório antes de salvar.");
        JFileChooser seletor = new JFileChooser();
        seletor.setSelectedFile(new java.io.File("relatorio.txt"));
        if (seletor.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) return;
        Path arquivo = seletor.getSelectedFile().toPath();
        if (Files.exists(arquivo) && JOptionPane.showConfirmDialog(this, "Substituir o relatório existente?",
                "Salvar relatório", JOptionPane.YES_NO_OPTION, JOptionPane.PLAIN_MESSAGE) != JOptionPane.YES_OPTION) return;
        String texto = resultado.getText();
        executar("Salvando relatório...", () -> Files.writeString(arquivo, texto), salvo -> mensagem.setText("Relatório salvo em " + salvo));
    }

    private LocalDate data(String texto) {
        if (texto.isBlank()) return null;
        try { return LocalDate.parse(texto.strip()); }
        catch (DateTimeParseException e) { throw new IllegalArgumentException("Informe a data no formato aaaa-mm-dd."); }
    }

    private boolean noPeriodo(LocalDate data, LocalDate de, LocalDate ate) {
        return (de == null || !data.isBefore(de)) && (ate == null || !data.isAfter(ate));
    }
}
