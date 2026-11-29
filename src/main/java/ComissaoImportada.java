import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

record ComissaoImportada(int itemId, BigDecimal valor, BigDecimal mensalidade, String arquivo) {
    ComissaoImportada {
        Validador.inteiroPositivo(itemId, "ITEM_ID");
        valor = monetario(valor);
        if (mensalidade != null) mensalidade = monetario(mensalidade);
        arquivo = Validador.textoObrigatorio(arquivo, "Arquivo de origem");
    }

    private static BigDecimal monetario(BigDecimal valor) {
        if (valor == null || valor.signum() < 0) throw new IllegalArgumentException("Valor monetário inválido.");
        return valor.setScale(2, RoundingMode.UNNECESSARY);
    }

    String proposta() {
        return itemId + ":" + valor.toPlainString() + ":"
            + (mensalidade == null ? "" : mensalidade.toPlainString()) + ":" + arquivo;
    }

    static ComissaoImportada ler(String proposta) {
        String[] partes = proposta.split(":", 4);
        if (partes.length != 4) throw new IllegalArgumentException("Proposta de comissão inválida.");
        return new ComissaoImportada(Integer.parseInt(partes[0]), new BigDecimal(partes[1]),
            partes[2].isEmpty() ? null : new BigDecimal(partes[2]), partes[3]);
    }

    static Optional<SolicitacaoAlteracao> aprovada(List<SolicitacaoAlteracao> pedidos, int contratoId, int itemId) {
        List<SolicitacaoAlteracao> aprovacoes = pedidos.stream()
            .filter(p -> p.campo() == SolicitacaoAlteracao.Campo.COMISSAO_ITEM && p.contratoId() == contratoId
                && p.status() == StatusSolicitacao.APROVADA && ler(p.proposto()).itemId() == itemId).toList();
        var substituidos = aprovacoes.stream().map(p -> p.anterior().split(":", 2)[0])
            .collect(java.util.stream.Collectors.toSet());
        return aprovacoes.stream().filter(p -> !substituidos.contains(Integer.toString(p.id()))).findFirst();
    }

    static String anterior(Optional<SolicitacaoAlteracao> aprovada) {
        return aprovada.map(p -> p.id() + ":" + ler(p.proposto()).valor().toPlainString())
            .orElse("SEM_APROVACAO");
    }
}
