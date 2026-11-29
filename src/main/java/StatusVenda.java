public enum StatusVenda {
    CADASTRADA, AGENDADA, INSTALADA, CANCELADA;

    public boolean permite(StatusVenda destino) {
        if (destino == CANCELADA) return this != CANCELADA;
        return switch (this) {
            case CADASTRADA -> destino == AGENDADA;
            case AGENDADA -> destino == INSTALADA;
            case INSTALADA -> false;
            case CANCELADA -> destino == CADASTRADA;
        };
    }
}
