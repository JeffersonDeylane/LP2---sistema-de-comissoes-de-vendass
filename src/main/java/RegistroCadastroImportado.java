import java.time.LocalDateTime;

public record RegistroCadastroImportado(int contratoId, String numero, int clienteId, boolean ativo,
                                        String arquivo, String layout, int responsavelId,
                                        String perfil, LocalDateTime dataHora) {
}
