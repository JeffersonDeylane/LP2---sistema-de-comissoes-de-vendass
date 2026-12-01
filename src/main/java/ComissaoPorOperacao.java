import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/** FONE e Mudança de Tecnologia: valor fixo por operação. */
public final class ComissaoPorOperacao implements PoliticaComissao {
    @Override
    public Optional<BigDecimal> calcular(ItemVenda item, List<ItemVenda> itens, TabelaComissoes tabela, LocalDate data) {
        if (SeletorProdutoPrincipal.tipo(item) != TipoProduto.FONE) return Optional.empty();
        return tabela.buscar(ParametrizacaoComissao.Grupo.FONE, "FONE", data).map(r -> r.aplicar(item.getQuantidade()));
    }

    public Optional<BigDecimal> calcular(MudancaTecnologia mudanca, TabelaComissoes tabela) {
        Objects.requireNonNull(mudanca);
        return tabela.buscar(ParametrizacaoComissao.Grupo.MUDANCA_TECNOLOGIA, "MUDANCA_TECNOLOGIA",
            mudanca.getCadastradaEm().toLocalDate()).map(r -> r.aplicar(BigDecimal.ONE));
    }
}
