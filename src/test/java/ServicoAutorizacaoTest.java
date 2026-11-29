import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.assertThrows;

public class ServicoAutorizacaoTest {
    @Rule
    public TemporaryFolder pasta = new TemporaryFolder();

    @Test
    public void revisaoPermiteTerceirosEBloqueiaProprioPedidoNosDoisCaminhos() {
        var repositorio = repositorio();
        var apoio = new Apoio(1, "Apoio", "apoio", "hash", true);
        var admin = new Administrador(2, "Admin", "admin", "hash", true);
        var vendedor = new Vendedor(3, "Vendedor", "vendedor", "hash", true, "V01");
        repositorio.salvar(apoio);
        repositorio.salvar(admin);
        repositorio.salvar(vendedor);

        var importacao = new ServicoImportacao(repositorio);
        var vendas = new RepositorioVendasExcel(repositorio.caminhoBase());
        vendas.salvar(new Cliente(1, "CLIENTE", "Fictício", true));
        vendas.salvar(new Contrato(1, "C-1", 1, true));
        vendas.salvar(new Contrato(2, "C-2", 1, true));
        var pedidoApoio = importacao.solicitar(1, SolicitacaoAlteracao.Campo.ATIVO, "false", apoio);
        var pedidoAdmin = importacao.solicitar(2, SolicitacaoAlteracao.Campo.ATIVO, "false", admin);

        assertThrows(IllegalArgumentException.class, () -> importacao.revisar(pedidoApoio.id(), apoio, true, "Motivo"));
        assertThrows(IllegalArgumentException.class, () -> importacao.revisar(pedidoApoio.id(), apoio, false, "Motivo"));
        assertThrows(IllegalArgumentException.class, () -> importacao.revisar(pedidoAdmin.id(), admin, true, "Motivo"));
        assertThrows(IllegalArgumentException.class, () -> importacao.revisar(pedidoApoio.id(), vendedor, false, "Motivo"));
        assertThrows(IllegalArgumentException.class,
            () -> importacao.solicitar(1, SolicitacaoAlteracao.Campo.ATIVO, "false", vendedor));
        org.junit.Assert.assertEquals(StatusSolicitacao.APROVADA,
            importacao.revisar(pedidoAdmin.id(), apoio, true, "Motivo").resultado());
        org.junit.Assert.assertEquals(StatusSolicitacao.RECUSADA,
            importacao.revisar(pedidoApoio.id(), admin, false, "Motivo").resultado());
    }

    @Test
    public void cancelamentoEReativacaoExigemApoioOuAdministradorAtivo() {
        var repositorio = repositorio();
        var apoio = new Apoio(1, "Apoio", "apoio", "hash", true);
        var admin = new Administrador(2, "Admin", "admin", "hash", true);
        var vendedor = new Vendedor(3, "Vendedor", "vendedor", "hash", true, "V01");
        repositorio.salvar(apoio);
        repositorio.salvar(admin);
        repositorio.salvar(vendedor);

        var cancelamento = new ServicoCancelamento(repositorio);
        var grupo = new GrupoCancelamento(java.util.UUID.randomUUID(), 1, 1, java.util.List.of(1));
        assertThrows(IllegalArgumentException.class,
            () -> cancelamento.cancelar(new Contrato(1, "C-1", 1, true), null, apoio, "Motivo"));
        assertThrows(IllegalArgumentException.class, () -> cancelamento.reativar(grupo, apoio));
        assertThrows(IllegalArgumentException.class, () -> cancelamento.reativar(grupo, admin));
        assertThrows(IllegalArgumentException.class, () -> cancelamento.reativar(grupo, vendedor));
        assertThrows(IllegalArgumentException.class, () -> cancelamento.reativar(grupo, null));

        repositorio.salvar(new Apoio(1, "Apoio", "apoio", "hash", false));
        assertThrows(IllegalArgumentException.class, () -> cancelamento.reativar(grupo, apoio));
    }

    @Test
    public void solicitacaoRespeitaDonoDaVendaEPermiteApoioParaTodaEquipe() {
        var repositorio = repositorio();
        var apoio = new Apoio(1, "Apoio", "apoio", "hash", true);
        var vendedor = new Vendedor(2, "Vendedor", "vendedor", "hash", true, "V01");
        repositorio.salvar(apoio);
        repositorio.salvar(vendedor);
        var autorizacao = new ServicoAutorizacao(repositorio);

        autorizacao.exigirSolicitante(vendedor, 2);
        autorizacao.exigirSolicitante(apoio, 2);
        autorizacao.exigirSolicitante(apoio, 3);
        assertThrows(IllegalArgumentException.class, () -> autorizacao.exigirSolicitante(vendedor, 3));
    }

    private RepositorioUsuariosExcel repositorio() {
        return new RepositorioUsuariosExcel(pasta.getRoot().toPath().resolve("base.xlsx"));
    }
}
