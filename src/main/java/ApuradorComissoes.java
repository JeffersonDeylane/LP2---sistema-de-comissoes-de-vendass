import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Combina cálculo, revisão e elegibilidade (DC07):
 * <ol>
 *   <li>a comissão aprovada na revisão (COMISSAO_ITEM vigente) prevalece sobre a calculada;</li>
 *   <li>sem aprovação, vale a calculada pela tabela vigente na data da venda;</li>
 *   <li>sem nenhuma das duas, o item fica sem valor e não entra no fechamento;</li>
 *   <li>o valor escolhido só é elegível quando a política de elegibilidade permite.</li>
 * </ol>
 * Mudança de Tecnologia não passa por revisão de comissão e usa sempre a tabela.
 */
public final class ApuradorComissoes {
    public enum Fonte { APROVADA, CALCULADA, SEM_VALOR }

    private final CalculadoraComissao calculadora;
    private final PoliticaElegibilidade venda = new ElegibilidadeVenda();
    private final PoliticaElegibilidade mudanca = new ElegibilidadeMudanca();

    public ApuradorComissoes() {
        this(TabelaComissoes.padrao());
    }

    public ApuradorComissoes(TabelaComissoes tabela) {
        this.calculadora = new CalculadoraComissao(tabela);
    }

    public Resultado apurar(ItemVenda item, List<ItemVenda> itens, StatusVenda estado) {
        return apurar(item, itens, estado, LocalDate.now(), Optional.empty());
    }

    public Resultado apurar(ItemVenda item, List<ItemVenda> itens, StatusVenda estado,
                            LocalDate dataVenda, Optional<BigDecimal> aprovada) {
        return apurar(calculadora.calcular(item, itens, dataVenda), aprovada, venda, estado);
    }

    public Resultado apurar(MudancaTecnologia operacao) {
        return apurar(calculadora.calcular(operacao), Optional.empty(), mudanca, operacao.getStatus());
    }

    private Resultado apurar(Optional<BigDecimal> calculada, Optional<BigDecimal> aprovada,
                             PoliticaElegibilidade politica, StatusVenda estado) {
        Fonte fonte = aprovada.isPresent() ? Fonte.APROVADA : calculada.isPresent() ? Fonte.CALCULADA : Fonte.SEM_VALOR;
        Optional<BigDecimal> devida = aprovada.or(() -> calculada);
        return new Resultado(calculada, aprovada, fonte, devida.filter(valor -> politica.podePagar(estado)));
    }

    /** {@code elegivel} já aplica a precedência: é o valor que pode entrar no fechamento. */
    public record Resultado(Optional<BigDecimal> calculada, Optional<BigDecimal> aprovada, Fonte fonte,
                            Optional<BigDecimal> elegivel) {
        public Optional<BigDecimal> devida() {
            return aprovada.or(() -> calculada);
        }
    }
}
