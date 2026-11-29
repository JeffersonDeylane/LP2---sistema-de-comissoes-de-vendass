import java.time.LocalDateTime;

/** Operação avulsa com comissão própria. */
public final class MudancaTecnologia extends OperacaoComercial {
    private final StatusVenda status;

    public MudancaTecnologia(int id, int vendedorId, LocalDateTime cadastradaEm, StatusVenda status) {
        super(id, vendedorId, cadastradaEm);
        if (status != StatusVenda.CADASTRADA && status != StatusVenda.CANCELADA) {
            throw new IllegalArgumentException("Estado inválido para Mudança de Tecnologia.");
        }
        this.status = status;
    }

    public LocalDateTime getCadastradaEm() { return getCriadaEm(); }
    public StatusVenda getStatus() { return status; }
}
