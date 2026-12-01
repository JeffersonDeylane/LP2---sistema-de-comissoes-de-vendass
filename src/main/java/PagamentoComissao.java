import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

public record PagamentoComissao(UUID id, ApuracaoFechada.Tipo tipo, int operacaoId, Integer itemId,
                               int vendedorId, BigDecimal valor, LocalDateTime dataHora,
                               int responsavelId, String perfil, String motivo, UUID estornaId) {
    public PagamentoComissao {
        Objects.requireNonNull(id);
        Objects.requireNonNull(tipo);
        Objects.requireNonNull(dataHora);
        Validador.inteiroPositivo(operacaoId, "ID da operação");
        Validador.inteiroPositivo(vendedorId, "ID do vendedor");
        Validador.inteiroPositivo(responsavelId, "ID do responsável");
        if ((tipo == ApuracaoFechada.Tipo.VENDA) != (itemId != null)) throw new IllegalArgumentException("Item incompatível com a operação.");
        if (itemId != null) Validador.inteiroPositivo(itemId, "ID do item");
        if (valor == null || valor.signum() <= 0) throw new IllegalArgumentException("O valor deve ser positivo.");
        valor = valor.setScale(2, RoundingMode.UNNECESSARY);
        perfil = Validador.textoObrigatorio(perfil, "Perfil");
        motivo = Validador.textoObrigatorio(motivo, "Motivo");
        if (id.equals(estornaId)) throw new IllegalArgumentException("Estorno não pode referenciar a si mesmo.");
    }

    String chave() { return tipo + ":" + operacaoId + ":" + itemId; }
}
