import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public final class ComissaoPorOperacao implements PoliticaComissao {
    @Override
    public Optional<BigDecimal> calcular(ItemVenda item, List<ItemVenda> itens) {
        return Optional.of(new BigDecimal("35.00"));
    }

    public BigDecimal calcular(MudancaTecnologia mudanca) {
        java.util.Objects.requireNonNull(mudanca);
        return new BigDecimal("5.00");
    }
}
