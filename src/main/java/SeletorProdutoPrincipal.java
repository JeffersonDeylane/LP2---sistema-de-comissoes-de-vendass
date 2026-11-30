import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class SeletorProdutoPrincipal {
    private SeletorProdutoPrincipal() {}

    public static Optional<ItemVenda> selecionar(List<ItemVenda> itens) {
        if (itens == null || itens.isEmpty()) return Optional.empty();
        return itens.stream()
            .filter(java.util.Objects::nonNull)
            .min(Comparator
                .comparing(SeletorProdutoPrincipal::tipo)
                .thenComparingInt(ItemVenda::getId));
    }

    static boolean cancelaCom(ItemVenda origem, ItemVenda outro) {
        return switch (tipo(origem)) {
            case VIRTUA -> true;
            case TV -> tipo(outro) != TipoProduto.VIRTUA;
            default -> false;
        };
    }

    static TipoProduto tipo(ItemVenda item) {
        String categoria = item.getCategoria();
        if (categoria == null) return TipoProduto.OUTRO;
        return switch (categoria.strip().toUpperCase(Locale.ROOT)) {
            case "VIRTUA" -> TipoProduto.VIRTUA;
            case "TV" -> TipoProduto.TV;
            case "CHIP" -> TipoProduto.CHIP;
            case "FONE" -> TipoProduto.FONE;
            default -> TipoProduto.OUTRO;
        };
    }
}
