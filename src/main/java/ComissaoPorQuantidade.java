import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public final class ComissaoPorQuantidade implements PoliticaComissao {
    @Override
    public Optional<BigDecimal> calcular(ItemVenda item, List<ItemVenda> itens) {
        if ("WI-FI MESH".equalsIgnoreCase(item.getCategoria()) || "MESH".equalsIgnoreCase(item.getCategoria())) {
            return Optional.of(new BigDecimal("15.00").multiply(item.getQuantidade()));
        }
        return Optional.empty();
    }
}
