import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class ComissaoPorPlano implements PoliticaComissao {
    @Override
    public Optional<BigDecimal> calcular(ItemVenda item, List<ItemVenda> itens) {
        if (SeletorProdutoPrincipal.tipo(item) != TipoProduto.VIRTUA) return Optional.empty();
        String plano = item.getNomeProduto().toUpperCase(Locale.ROOT).replaceAll("\\s+", " ");
        return switch (plano) {
            case "600 MB", "600MB", "VIRTUA 600 MB", "VIRTUA 600MB" -> Optional.of(new BigDecimal("79.90"));
            case "SOLAR VIRTUA 600 MB", "SOLAR VIRTUA 600MB" -> Optional.of(new BigDecimal("99.90"));
            default -> Optional.empty();
        };
    }
}
