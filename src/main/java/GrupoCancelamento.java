import java.util.List;
import java.util.UUID;

/** Identifica o cancelamento e os itens efetivamente alterados pela ação. */
public record GrupoCancelamento(UUID id, int contratoId, int origemId, List<Integer> itens) {
    public GrupoCancelamento {
        itens = List.copyOf(itens);
    }
}
