import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;

/**
 * Linha da aba TABELA_COMISSOES: valor de comissão para um grupo e uma chave
 * (plano, combo, categoria ou operação) dentro de uma vigência fechada à esquerda
 * e, se informada, fechada à direita.
 */
public final class ParametrizacaoComissao {
    /** Grupo da tabela. Cada grupo é lido por uma estratégia de cálculo própria. */
    public enum Grupo { VIRTUA, CHIP, TV_COMBO, FONE, ADICIONAL, MUDANCA_TECNOLOGIA }

    /** FIXO paga o valor uma vez por item; POR_UNIDADE multiplica pela quantidade. */
    public enum Base { FIXO, POR_UNIDADE }

    private final String id;
    private final Grupo grupo;
    private final String chave;
    private final String modalidade;
    private final Base base;
    private final BigDecimal valor;
    private final LocalDate inicio;
    private final LocalDate fim;

    public ParametrizacaoComissao(String id, Grupo grupo, String chave, String modalidade, Base base,
                                  BigDecimal valor, LocalDate inicio, LocalDate fim) {
        this.id = Validador.textoObrigatorio(id, "ID da parametrização");
        this.grupo = Objects.requireNonNull(grupo, "Grupo da comissão obrigatório.");
        this.chave = normalizar(Validador.textoObrigatorio(chave, "Chave da comissão"));
        this.modalidade = modalidade == null || modalidade.isBlank()
            ? "COMUM" : modalidade.strip().toUpperCase(Locale.ROOT);
        this.base = Objects.requireNonNull(base, "Base da comissão obrigatória.");
        if (valor == null || valor.signum() < 0) throw new IllegalArgumentException("Valor de comissão inválido.");
        try {
            this.valor = valor.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("A comissão deve ter no máximo duas casas decimais.", e);
        }
        this.inicio = Objects.requireNonNull(inicio, "Início da vigência obrigatório.");
        if (fim != null && fim.isBefore(inicio)) throw new IllegalArgumentException("Vigência termina antes de começar.");
        this.fim = fim;
    }

    /** Normaliza chaves para comparar nomes de plano, combo ou categoria sem depender de caixa e espaços. */
    static String normalizar(String texto) {
        return texto.strip().toUpperCase(Locale.ROOT).replaceAll("\\s+", " ").replaceAll("\\s*\\+\\s*", "+");
    }

    public boolean vigenteEm(LocalDate data) {
        return !data.isBefore(inicio) && (fim == null || !data.isAfter(fim));
    }

    boolean mesmaRegra(ParametrizacaoComissao outra) {
        return grupo == outra.grupo && chave.equals(outra.chave);
    }

    boolean sobrepoe(ParametrizacaoComissao outra) {
        LocalDate fimA = fim == null ? LocalDate.MAX : fim;
        LocalDate fimB = outra.fim == null ? LocalDate.MAX : outra.fim;
        return mesmaRegra(outra) && !inicio.isAfter(fimB) && !outra.inicio.isAfter(fimA);
    }

    ParametrizacaoComissao encerrarEm(LocalDate novoFim) {
        return new ParametrizacaoComissao(id, grupo, chave, modalidade, base, valor, inicio, novoFim);
    }

    BigDecimal aplicar(BigDecimal quantidade) {
        return base == Base.FIXO ? valor : valor.multiply(quantidade).setScale(2, RoundingMode.HALF_UP);
    }

    public String getId() { return id; }
    public Grupo getGrupo() { return grupo; }
    public String getChave() { return chave; }
    public String getModalidade() { return modalidade; }
    public Base getBase() { return base; }
    public BigDecimal getValor() { return valor; }
    public LocalDate getInicio() { return inicio; }
    public LocalDate getFim() { return fim; }

    @Override
    public boolean equals(Object o) {
        return o instanceof ParametrizacaoComissao p && id.equals(p.id) && grupo == p.grupo && chave.equals(p.chave)
            && modalidade.equals(p.modalidade) && base == p.base && valor.equals(p.valor)
            && inicio.equals(p.inicio) && Objects.equals(fim, p.fim);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, grupo, chave, modalidade, base, valor, inicio, fim);
    }

    @Override
    public String toString() {
        return id + " | " + grupo + " | " + chave + " | " + modalidade + " | " + base + " | R$ "
            + valor.toPlainString() + " | " + inicio + " a " + (fim == null ? "sem fim" : fim);
    }
}
