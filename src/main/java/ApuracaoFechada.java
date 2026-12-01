import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record ApuracaoFechada(UUID id, LocalDate inicio, LocalDate fim, LocalDateTime fechadaEm,
                             int responsavelId, String perfil, List<Linha> linhas) {
    public ApuracaoFechada {
        Objects.requireNonNull(id);
        Objects.requireNonNull(inicio);
        Objects.requireNonNull(fim);
        Objects.requireNonNull(fechadaEm);
        Validador.inteiroPositivo(responsavelId, "ID do responsável");
        perfil = Validador.textoObrigatorio(perfil, "Perfil");
        linhas = List.copyOf(linhas);
        if (fim.isBefore(inicio) || linhas.isEmpty()) throw new IllegalArgumentException("Período ou itens inválidos.");
        if (linhas.stream().map(ApuracaoFechada::chave).distinct().count() != linhas.size()) {
            throw new IllegalArgumentException("Item repetido na apuração.");
        }
    }

    /** Item de venda (IDs globais) ou Mudança de Tecnologia; a mesma chave não pode aparecer em duas apurações. */
    static List<Object> chave(Linha linha) {
        return linha.itemId() == null ? List.of(linha.tipo(), linha.operacaoId()) : List.of(linha.tipo(), linha.itemId());
    }

    public BigDecimal totalApurado() {
        return linhas.stream().map(Linha::apurada).reduce(new BigDecimal("0.00"), BigDecimal::add);
    }

    public enum Tipo { VENDA, MUDANCA_TECNOLOGIA }

    /** Valores entregues pelo fechamento; uma fotografia não é registro de pagamento. */
    public record Linha(Tipo tipo, int operacaoId, Integer itemId, int vendedorId, String descricao,
                        BigDecimal calculada, BigDecimal elegivel, BigDecimal apurada) {
        public Linha {
            Objects.requireNonNull(tipo);
            Validador.inteiroPositivo(operacaoId, "ID da operação");
            Validador.inteiroPositivo(vendedorId, "ID do vendedor");
            if ((tipo == Tipo.VENDA) != (itemId != null)) throw new IllegalArgumentException("Tipo de item incompatível.");
            if (itemId != null) Validador.inteiroPositivo(itemId, "ID do item");
            descricao = Validador.textoObrigatorio(descricao, "Descrição");
            calculada = valorOpcional(calculada);
            elegivel = valorOpcional(elegivel);
            apurada = valorOpcional(Objects.requireNonNull(apurada));
        }

        private static BigDecimal valorOpcional(BigDecimal valor) {
            if (valor == null) return null;
            if (valor.signum() < 0) throw new IllegalArgumentException("Valor de comissão negativo.");
            return valor.setScale(2, java.math.RoundingMode.UNNECESSARY);
        }
    }
}
