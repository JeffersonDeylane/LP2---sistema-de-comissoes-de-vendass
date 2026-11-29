import java.time.LocalDateTime;

/** Dados de identificação das operações comerciais. */
public abstract class OperacaoComercial {
    private final int id;
    private final int vendedorId;
    private final LocalDateTime criadaEm;

    protected OperacaoComercial(int id, int vendedorId, LocalDateTime criadaEm) {
        this.id = Validador.inteiroPositivo(id, "ID da operação");
        this.vendedorId = Validador.inteiroPositivo(vendedorId, "ID do vendedor");
        if (criadaEm == null) {
            throw new IllegalArgumentException("Data de cadastro obrigatória.");
        }
        this.criadaEm = criadaEm;
    }

    public int getId() {
        return id;
    }

    public int getVendedorId() {
        return vendedorId;
    }

    public LocalDateTime getCriadaEm() {
        return criadaEm;
    }
}
