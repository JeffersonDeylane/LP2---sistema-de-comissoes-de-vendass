import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Adicionais (ex.: Wi-Fi Mesh): a categoria do item é a chave e a regra pode multiplicar pela quantidade. */
public final class ComissaoPorQuantidade implements PoliticaComissao {
    @Override
    public Optional<BigDecimal> calcular(ItemVenda item, List<ItemVenda> itens, TabelaComissoes tabela, LocalDate data) {
        String categoria = item.getCategoria();
        if (categoria == null) return Optional.empty();
        String chave = "MESH".equalsIgnoreCase(categoria.strip()) ? "WI-FI MESH" : categoria;
        return tabela.buscar(ParametrizacaoComissao.Grupo.ADICIONAL, chave, data)
            .map(regra -> regra.aplicar(item.getQuantidade()));
    }
}
