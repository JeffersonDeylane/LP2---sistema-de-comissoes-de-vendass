import java.time.LocalDateTime;
import java.util.List;

public final class ServicoMudancaTecnologia {
    private final RepositorioUsuariosExcel usuarios;
    private final RepositorioVendasExcel repositorio;
    private final ServicoAutorizacao autorizacao;

    public ServicoMudancaTecnologia(RepositorioUsuariosExcel usuarios) {
        this.usuarios = usuarios;
        this.repositorio = new RepositorioVendasExcel(usuarios.caminhoBase());
        this.autorizacao = new ServicoAutorizacao(usuarios);
    }

    public MudancaTecnologia cadastrar(Usuario autor, int vendedorId) {
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            Usuario conta = autorizacao.exigirContaAtiva(autor);
            if (!(conta instanceof Administrador)
                    && (!(conta instanceof Vendedor) || conta.getId() != vendedorId)) {
                throw new IllegalArgumentException("Mudança de Tecnologia fora do escopo da conta.");
            }
            boolean vendedorAtivo = usuarios.listar().stream()
                .anyMatch(u -> u.getId() == vendedorId && u instanceof Vendedor && u.isAtivo());
            if (!vendedorAtivo) throw new IllegalArgumentException("Vendedor inexistente ou inativo.");
            int maiorId = repositorio.listarMudancas().stream().mapToInt(MudancaTecnologia::getId).max().orElse(0);
            var mudanca = new MudancaTecnologia(Math.incrementExact(maiorId), vendedorId,
                LocalDateTime.now(), StatusVenda.CADASTRADA);
            repositorio.registrarMudanca(mudanca, conta, "Cadastro");
            return mudanca;
        }
    }

    public void cancelar(Usuario autor, int id, String motivo) {
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            autorizacao.exigirResponsavelPorCancelamentoOuReativacao(autor);
            MudancaTecnologia existente = repositorio.listarMudancas().stream().filter(m -> m.getId() == id
                && m.getStatus() == StatusVenda.CADASTRADA).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Mudança de Tecnologia ativa não encontrada."));
            var cancelada = new MudancaTecnologia(id, existente.getVendedorId(), existente.getCadastradaEm(),
                StatusVenda.CANCELADA);
            repositorio.registrarMudanca(cancelada, autor, Validador.textoObrigatorio(motivo, "Motivo"));
        }
    }

    public List<MudancaTecnologia> listar(Usuario autor) {
        Usuario conta = autorizacao.exigirContaAtiva(autor);
        return repositorio.listarMudancas().stream()
            .filter(m -> !(conta instanceof Vendedor) || m.getVendedorId() == conta.getId()).toList();
    }
}
