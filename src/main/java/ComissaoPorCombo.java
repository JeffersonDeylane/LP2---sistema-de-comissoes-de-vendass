import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * TV: o valor depende da combinação do contrato. A chave é "TV" seguida dos demais
 * tipos em ordem de prioridade (ex.: TV+VIRTUA+CHIP). Sem chave exata, procura
 * prefixos com curinga, do mais específico ao mais geral (TV+VIRTUA+*, TV+*).
 */
public final class ComissaoPorCombo implements PoliticaComissao {
    @Override
    public Optional<BigDecimal> calcular(ItemVenda item, List<ItemVenda> itens, TabelaComissoes tabela, LocalDate data) {
        if (SeletorProdutoPrincipal.tipo(item) != TipoProduto.TV) return Optional.empty();
        long tv = itens.stream().filter(i -> SeletorProdutoPrincipal.tipo(i) == TipoProduto.TV).count();
        long virtua = itens.stream().filter(i -> SeletorProdutoPrincipal.tipo(i) == TipoProduto.VIRTUA).count();
        if (tv != 1 || virtua > 1) return Optional.empty();
        List<String> partes = chave(itens);
        Optional<ParametrizacaoComissao> regra = tabela.buscar(ParametrizacaoComissao.Grupo.TV_COMBO,
            String.join("+", partes), data);
        for (int tamanho = partes.size() - 1; regra.isEmpty() && tamanho >= 1; tamanho--) {
            regra = tabela.buscar(ParametrizacaoComissao.Grupo.TV_COMBO,
                String.join("+", partes.subList(0, tamanho)) + "+*", data);
        }
        return regra.map(r -> r.aplicar(BigDecimal.ONE));
    }

    static List<String> chave(List<ItemVenda> itens) {
        List<String> partes = new ArrayList<>();
        partes.add("TV");
        itens.stream().map(SeletorProdutoPrincipal::tipo).filter(tipo -> tipo != TipoProduto.TV).sorted()
            .map(tipo -> tipo == TipoProduto.OUTRO ? "ADICIONAL" : tipo.name()).forEach(partes::add);
        return partes;
    }
}
