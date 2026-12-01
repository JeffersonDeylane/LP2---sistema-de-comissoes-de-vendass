import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** Escolhe a estratégia pelo tipo do item e calcula com a tabela vigente na data de referência. */
public final class CalculadoraComissao {
    private final PoliticaComissao porPlano = new ComissaoPorPlano();
    private final PoliticaComissao porCombo = new ComissaoPorCombo();
    private final PoliticaComissao porQuantidade = new ComissaoPorQuantidade();
    private final ComissaoPorOperacao porOperacao = new ComissaoPorOperacao();
    private final TabelaComissoes tabela;

    public CalculadoraComissao() {
        this(TabelaComissoes.padrao());
    }

    public CalculadoraComissao(TabelaComissoes tabela) {
        this.tabela = Objects.requireNonNull(tabela);
    }

    public Optional<BigDecimal> calcular(ItemVenda item, List<ItemVenda> itens) {
        return calcular(item, itens, LocalDate.now());
    }

    /** @param data data da venda, que define a vigência aplicada. */
    public Optional<BigDecimal> calcular(ItemVenda item, List<ItemVenda> itens, LocalDate data) {
        PoliticaComissao politica = switch (SeletorProdutoPrincipal.tipo(item)) {
            case VIRTUA, CHIP -> porPlano;
            case TV -> porCombo;
            case FONE -> porOperacao;
            case OUTRO -> porQuantidade;
        };
        return politica.calcular(item, itens, tabela, data);
    }

    public Optional<BigDecimal> calcular(MudancaTecnologia mudanca) {
        return porOperacao.calcular(mudanca, tabela);
    }
}
