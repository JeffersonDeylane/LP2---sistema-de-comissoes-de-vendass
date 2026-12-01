import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Estratégia que identifica a chave comercial do item e consulta a tabela vigente na data de referência. */
interface PoliticaComissao {
    Optional<BigDecimal> calcular(ItemVenda item, List<ItemVenda> itens, TabelaComissoes tabela, LocalDate data);
}
