import java.util.Locale;
import lp2.processamento.NormalizadorContrato;

public final class Contrato {
    private final int id;
    private final String empresaId;
    private final String numero;
    private final int clienteId;
    private final boolean ativo;

    public Contrato(int id, String empresaId, String numero, int clienteId, boolean ativo) {
        this(id, numero, clienteId, ativo,
            Validador.textoObrigatorio(empresaId, "ID da empresa do contrato"));
    }

    public Contrato(int id, String numero, int clienteId, boolean ativo) {
        this(id, numero, clienteId, ativo, "");
    }

    static Contrato restaurar(int id, String empresaId, String numero, int clienteId, boolean ativo) {
        return new Contrato(id, numero, clienteId, ativo, empresaId);
    }

    private Contrato(int id, String numero, int clienteId, boolean ativo, String empresaId) {
        this.id = Validador.inteiroPositivo(id, "ID do contrato");
        this.empresaId = empresaId;
        this.numero = Validador.textoObrigatorio(numero, "Número do contrato");
        this.clienteId = Validador.inteiroPositivo(clienteId, "ID do cliente do contrato");
        this.ativo = ativo;
    }

    public int getId() {
        return id;
    }

    public String getEmpresaId() {
        return empresaId;
    }

    public String getNumero() {
        return numero;
    }

    String chaveGlobal() {
        return chaveGlobal(numero);
    }

    static String chaveGlobal(String numero) {
        return NormalizadorContrato.normalizar(numero).toUpperCase(Locale.ROOT);
    }

    // A chave antiga permite ler homônimos legados sem alterar seus vínculos por ID.
    Chave chave() {
        return new Chave(empresaId, numero);
    }

    record Chave(String empresaId, String numero) {
        Chave {
            empresaId = empresaId.strip().toLowerCase(Locale.ROOT);
            numero = numero.strip().toLowerCase(Locale.ROOT);
        }
    }

    public int getClienteId() {
        return clienteId;
    }

    public boolean isAtivo() {
        return ativo;
    }
}
