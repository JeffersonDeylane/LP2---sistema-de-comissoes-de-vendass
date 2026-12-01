import java.time.LocalDateTime;
import java.util.List;

public record LoteImportacao(String nomeArquivo, LocalDateTime dataImportacao,
                            List<RegistroCadastroImportado> cadastros, int estadosIniciais,
                            List<SolicitacaoAlteracao> solicitacoes, List<String> pendencias,
                            int vinculosConciliados) {
    public LoteImportacao(String nomeArquivo, LocalDateTime dataImportacao,
                          List<RegistroCadastroImportado> cadastros, int estadosIniciais,
                          List<SolicitacaoAlteracao> solicitacoes, List<String> pendencias) {
        this(nomeArquivo, dataImportacao, cadastros, estadosIniciais, solicitacoes, pendencias, 0);
    }

    public LoteImportacao {
        cadastros = List.copyOf(cadastros);
        solicitacoes = List.copyOf(solicitacoes);
        pendencias = List.copyOf(pendencias);
    }

    public int contratosCadastrados() {
        return cadastros.size();
    }
}
