import java.time.LocalDateTime;

public record SolicitacaoAlteracao(int id, int contratoId, int solicitanteId, String perfil,
                                  LocalDateTime criadaEm, Campo campo, String anterior, String proposto,
                                  DecisaoAlteracao decisao) {
    public enum Campo { CLIENTE_ID, ATIVO, REATIVACAO_ITEM, ESTADO_ITEM, COMISSAO_ITEM }

    public StatusSolicitacao status() {
        return decisao == null ? StatusSolicitacao.PENDENTE : decisao.resultado();
    }
}
