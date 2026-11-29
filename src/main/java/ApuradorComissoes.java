import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public final class ApuradorComissoes {
    private final CalculadoraComissao calculadora = new CalculadoraComissao();
    private final PoliticaElegibilidade venda = new ElegibilidadeVenda();
    private final PoliticaElegibilidade mudanca = new ElegibilidadeMudanca();

    public Resultado apurar(ItemVenda item, List<ItemVenda> itens, StatusVenda estado) {
        return apurar(calculadora.calcular(item, itens), venda, estado);
    }

    public Resultado apurar(MudancaTecnologia operacao) {
        return apurar(Optional.of(calculadora.calcular(operacao)), mudanca, operacao.getStatus());
    }

    private Resultado apurar(Optional<BigDecimal> calculada, PoliticaElegibilidade politica, StatusVenda estado) {
        return new Resultado(calculada, calculada.filter(valor -> politica.podePagar(estado)));
    }

    public record Resultado(Optional<BigDecimal> calculada, Optional<BigDecimal> elegivel) {}
}
