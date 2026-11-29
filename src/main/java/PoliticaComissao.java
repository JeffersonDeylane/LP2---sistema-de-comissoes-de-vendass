import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

interface PoliticaComissao {
    Optional<BigDecimal> calcular(ItemVenda item, List<ItemVenda> itens);
}
