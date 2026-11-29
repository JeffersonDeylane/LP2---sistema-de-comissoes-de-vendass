import java.time.LocalDateTime;

public record DecisaoAlteracao(int solicitacaoId, int responsavelId, String perfil,
                              LocalDateTime decididaEm, StatusSolicitacao resultado, String motivo) {
}
