import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Conjunto das parametrizações de comissão. Garante IDs únicos e no máximo uma
 * vigência por grupo e chave em cada data, de modo que a busca é determinística.
 */
public final class TabelaComissoes {
    /** Início usado para os valores confirmados na RN06, cuja data de início não foi informada. */
    public static final LocalDate INICIO_PADRAO = LocalDate.of(2000, 1, 1);

    private final List<ParametrizacaoComissao> linhas;

    public TabelaComissoes(List<ParametrizacaoComissao> linhas) {
        this.linhas = List.copyOf(linhas);
        Set<String> ids = new HashSet<>();
        for (int i = 0; i < this.linhas.size(); i++) {
            ParametrizacaoComissao atual = this.linhas.get(i);
            if (!ids.add(atual.getId())) {
                throw new IllegalArgumentException("ID de parametrização repetido: " + atual.getId() + ".");
            }
            for (int j = 0; j < i; j++) {
                if (atual.sobrepoe(this.linhas.get(j))) {
                    throw new IllegalArgumentException("Vigências sobrepostas para " + atual.getGrupo()
                        + " " + atual.getChave() + ".");
                }
            }
        }
    }

    /** Valores confirmados da RN06 e da RN09. Planos e combos não confirmados ficam fora até serem cadastrados. */
    public static TabelaComissoes padrao() {
        return new TabelaComissoes(List.of(
            linha("VIRTUA-600", ParametrizacaoComissao.Grupo.VIRTUA, "VIRTUA 600 MB", "COMUM", "79.90"),
            linha("VIRTUA-SOLAR-600", ParametrizacaoComissao.Grupo.VIRTUA, "SOLAR VIRTUA 600 MB", "SOLAR", "99.90"),
            linha("TV", ParametrizacaoComissao.Grupo.TV_COMBO, "TV", "COMUM", "89.00"),
            linha("TV-CHIP", ParametrizacaoComissao.Grupo.TV_COMBO, "TV+CHIP", "COMUM", "89.00"),
            linha("TV-VIRTUA", ParametrizacaoComissao.Grupo.TV_COMBO, "TV+VIRTUA", "COMUM", "119.00"),
            linha("TV-VIRTUA-OUTRO", ParametrizacaoComissao.Grupo.TV_COMBO, "TV+VIRTUA+*", "COMUM", "139.00"),
            linha("FONE", ParametrizacaoComissao.Grupo.FONE, "FONE", "COMUM", "35.00"),
            new ParametrizacaoComissao("WIFI-MESH", ParametrizacaoComissao.Grupo.ADICIONAL, "WI-FI MESH", "COMUM",
                ParametrizacaoComissao.Base.POR_UNIDADE, new BigDecimal("15.00"), INICIO_PADRAO, null),
            linha("MUDANCA-TECNOLOGIA", ParametrizacaoComissao.Grupo.MUDANCA_TECNOLOGIA, "MUDANCA_TECNOLOGIA",
                "COMUM", "5.00")));
    }

    private static ParametrizacaoComissao linha(String id, ParametrizacaoComissao.Grupo grupo, String chave,
                                                String modalidade, String valor) {
        return new ParametrizacaoComissao(id, grupo, chave, modalidade, ParametrizacaoComissao.Base.FIXO,
            new BigDecimal(valor), INICIO_PADRAO, null);
    }

    public Optional<ParametrizacaoComissao> buscar(ParametrizacaoComissao.Grupo grupo, String chave, LocalDate data) {
        if (chave == null || chave.isBlank() || data == null) return Optional.empty();
        String normalizada = ParametrizacaoComissao.normalizar(chave);
        return linhas.stream().filter(l -> l.getGrupo() == grupo && l.getChave().equals(normalizada)
            && l.vigenteEm(data)).findFirst();
    }

    /**
     * Inclui uma nova vigência. Se a regra vigente da mesma chave estiver aberta e
     * tiver começado antes, ela é encerrada na véspera; qualquer outra sobreposição é recusada.
     */
    public TabelaComissoes incluir(ParametrizacaoComissao nova) {
        List<ParametrizacaoComissao> resultado = new ArrayList<>();
        for (ParametrizacaoComissao existente : linhas) {
            boolean encerrar = existente.mesmaRegra(nova) && existente.getFim() == null
                && existente.getInicio().isBefore(nova.getInicio());
            resultado.add(encerrar ? existente.encerrarEm(nova.getInicio().minusDays(1)) : existente);
        }
        resultado.add(nova);
        return new TabelaComissoes(resultado);
    }

    public List<ParametrizacaoComissao> linhas() {
        return linhas.stream().sorted(Comparator.comparing(ParametrizacaoComissao::getGrupo)
            .thenComparing(ParametrizacaoComissao::getChave).thenComparing(ParametrizacaoComissao::getInicio))
            .toList();
    }
}
