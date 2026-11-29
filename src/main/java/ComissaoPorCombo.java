import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public final class ComissaoPorCombo implements PoliticaComissao {
    @Override
    public Optional<BigDecimal> calcular(ItemVenda item, List<ItemVenda> itens) {
        long virtua = itens.stream().filter(i -> SeletorProdutoPrincipal.tipo(i) == TipoProduto.VIRTUA).count();
        long chip = itens.stream().filter(i -> SeletorProdutoPrincipal.tipo(i) == TipoProduto.CHIP).count();
        long tv = itens.stream().filter(i -> SeletorProdutoPrincipal.tipo(i) == TipoProduto.TV).count();
        if (tv != 1 || virtua > 1) return Optional.empty();
        if (virtua > 0) {
            return Optional.of(new BigDecimal(itens.size() == 2 ? "119.00" : "139.00"));
        }
        if (itens.size() == 1 || (itens.size() == 2 && chip == 1)) {
            return Optional.of(new BigDecimal("89.00"));
        }
        return Optional.empty();
    }
}
