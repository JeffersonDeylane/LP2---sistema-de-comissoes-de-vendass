import java.time.LocalDateTime;
import java.util.UUID;

/** Transição registrada para um item, incluindo a origem das operações em cascata. */
public record RegistroHistorico(int contratoId, int itemId, int origemId, UUID grupo,
                               StatusVenda anterior, StatusVenda novo, LocalDateTime dataHora,
                               int responsavelId, String perfil, String motivo) {
}
