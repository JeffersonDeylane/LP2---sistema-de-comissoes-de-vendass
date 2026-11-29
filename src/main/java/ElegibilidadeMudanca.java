public final class ElegibilidadeMudanca implements PoliticaElegibilidade {
    @Override
    public boolean podePagar(StatusVenda estado) {
        return estado != null && estado != StatusVenda.CANCELADA;
    }
}
