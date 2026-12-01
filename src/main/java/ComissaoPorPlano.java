import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** VIRTUA e CHIP: valor fixo por plano, procurado pelo código do produto e depois pelo nome do plano. */
public final class ComissaoPorPlano implements PoliticaComissao {
    @Override
    public Optional<BigDecimal> calcular(ItemVenda item, List<ItemVenda> itens, TabelaComissoes tabela, LocalDate data) {
        ParametrizacaoComissao.Grupo grupo = switch (SeletorProdutoPrincipal.tipo(item)) {
            case VIRTUA -> ParametrizacaoComissao.Grupo.VIRTUA;
            case CHIP -> ParametrizacaoComissao.Grupo.CHIP;
            default -> null;
        };
        if (grupo == null) return Optional.empty();
        return tabela.buscar(grupo, item.getCodigoProduto(), data)
            .or(() -> tabela.buscar(grupo, plano(grupo, item.getNomeProduto()), data))
            .map(regra -> regra.aplicar(item.getQuantidade()));
    }

    /** "600MB" e "600 MB" designam o mesmo plano; VIRTUA sem prefixo recebe o nome da família. */
    static String plano(ParametrizacaoComissao.Grupo grupo, String nome) {
        if (nome == null || nome.isBlank()) return null;
        String plano = ParametrizacaoComissao.normalizar(nome).replaceAll("(\\d)\\s*(MB|GB)\\b", "$1 $2");
        if (grupo == ParametrizacaoComissao.Grupo.VIRTUA && !plano.startsWith("VIRTUA") && !plano.startsWith("SOLAR")) {
            plano = "VIRTUA " + plano;
        }
        return plano;
    }
}
