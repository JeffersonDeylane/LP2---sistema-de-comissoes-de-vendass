public record DadosVendaExportacao(String empresa, String tipoVenda) {
    public DadosVendaExportacao {
        if (!"VNA".equals(empresa) && !"RDT".equals(empresa)) {
            throw new IllegalArgumentException("A empresa deve ser VNA ou RDT.");
        }
        if (!"NOVA".equals(tipoVenda) && !"EXISTENTE".equals(tipoVenda)) {
            throw new IllegalArgumentException("O tipo de venda deve ser NOVA ou EXISTENTE.");
        }
    }

    public static DadosVendaExportacao criar(String empresa, boolean nova) {
        if (empresa == null) throw new IllegalArgumentException("A empresa da venda é obrigatória.");
        return new DadosVendaExportacao(empresa.trim().toUpperCase(java.util.Locale.ROOT),
            nova ? "NOVA" : "EXISTENTE");
    }
}
