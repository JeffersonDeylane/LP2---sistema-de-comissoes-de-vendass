import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public final class CalculadoraComissao {
    private final PoliticaComissao porPlano = new ComissaoPorPlano();
    private final PoliticaComissao porCombo = new ComissaoPorCombo();
    private final PoliticaComissao porQuantidade = new ComissaoPorQuantidade();
    private final ComissaoPorOperacao porOperacao = new ComissaoPorOperacao();

    public Optional<BigDecimal> calcular(ItemVenda item, List<ItemVenda> itens) {
        PoliticaComissao politica = switch (SeletorProdutoPrincipal.tipo(item)) {
            case VIRTUA, CHIP -> porPlano;
            case TV -> porCombo;
            case FONE -> porOperacao;
            case OUTRO -> porQuantidade;
        };
        return politica.calcular(item, itens);
    }

    public BigDecimal calcular(MudancaTecnologia mudanca) {
        return porOperacao.calcular(mudanca);
    }
}
