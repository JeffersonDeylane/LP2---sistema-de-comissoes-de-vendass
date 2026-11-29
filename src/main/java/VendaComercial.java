import java.time.LocalDateTime;
import java.util.List;

/** Operação de venda vinculada opcionalmente a um contrato. */
public abstract class VendaComercial extends OperacaoComercial {
    private final Integer contratoId;

    protected VendaComercial(int id, int vendedorId, Integer contratoId, LocalDateTime criadaEm) {
        super(id, vendedorId, criadaEm);
        if (contratoId != null) {
            Validador.inteiroPositivo(contratoId, "ID do contrato");
        }
        this.contratoId = contratoId;
    }

    public Integer getContratoId() {
        return contratoId;
    }

    public abstract List<ItemVenda> getItens();
}
