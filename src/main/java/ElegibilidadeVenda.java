public final class ElegibilidadeVenda implements PoliticaElegibilidade {
    @Override
    public boolean podePagar(StatusVenda estado) {
        return estado == StatusVenda.INSTALADA;
    }
}
