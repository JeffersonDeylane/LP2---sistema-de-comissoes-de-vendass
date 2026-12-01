import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.junit.*;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.*;

public class ServicoPagamentosTest {
    @Rule public TemporaryFolder pasta = new TemporaryFolder();
    private Path arquivo;
    private RepositorioUsuariosExcel usuarios;
    private RepositorioVendasExcel dados;
    private ServicoPagamentos pagamentos;
    private ServicoCancelamento ciclo;
    private final Usuario admin = new Administrador(1, "Admin", "admin", "hash", true);
    private final Usuario vendedor = new Vendedor(2, "Vendedor", "vendedor", "hash", true, "V02");
    private final Usuario apoio = new Apoio(3, "Apoio", "apoio", "hash", true);

    @Before public void preparar() {
        arquivo = pasta.getRoot().toPath().resolve("base.xlsx");
        usuarios = new RepositorioUsuariosExcel(arquivo);
        dados = new RepositorioVendasExcel(arquivo);
        usuarios.salvar(admin); usuarios.salvar(vendedor); usuarios.salvar(apoio);
        var vendas = new ServicoVendas(dados, usuarios);
        vendas.cadastrarCliente(vendedor, "CLI", "Cliente");
        vendas.cadastrarContrato(vendedor, 1, "001");
        vendas.cadastrarProduto(admin, "V600", "VIRTUA 600 MB", "VIRTUA", BigDecimal.TEN, "", false);
        vendas.cadastrarProduto(admin, "TV", "TV", "TV", BigDecimal.TEN, "", false);
        var rascunho = vendas.criarRascunho(vendedor, 1, "001", List.of(
            new ServicoVendas.ItemSolicitado(1, BigDecimal.ONE), new ServicoVendas.ItemSolicitado(2, BigDecimal.ONE)));
        vendas.confirmar(vendedor, rascunho.getId());
        pagamentos = new ServicoPagamentos(usuarios);
        ciclo = new ServicoCancelamento(usuarios);
    }

    @Test public void secundarioExigeInstalacaoPropriaEPrincipal() {
        instalar(2);
        assertTrue(pagamentos.disponiveis(vendedor).isEmpty());
        instalar(1);
        assertEquals(2, pagamentos.disponiveis(vendedor).size());
        ciclo.cancelar(1, 2, apoio, "TV cancelada");
        assertEquals(List.of(1), pagamentos.disponiveis(vendedor).stream().map(ServicoPagamentos.ComissaoDisponivel::itemId).toList());
    }

    @Test public void pagamentoIntegralRecusaParcialDuplicadoEForaDoEscopo() throws Exception {
        instalar(1);
        BigDecimal valor = pagamentos.disponiveis(vendedor).getFirst().valor();
        byte[] anterior = Files.readAllBytes(arquivo);
        assertThrows(IllegalArgumentException.class, () -> pagar(1, BigDecimal.ONE, vendedor));
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        var outro = new Vendedor(4, "Outro", "outro", "hash", true, "V04"); usuarios.salvar(outro);
        assertThrows(IllegalArgumentException.class, () -> pagar(1, valor, outro));
        PagamentoComissao registro = pagar(1, valor, vendedor);
        assertEquals(valor, registro.valor());
        assertThrows(IllegalArgumentException.class, () -> pagar(1, valor, apoio));
        assertTrue(pagamentos.disponiveis(vendedor).isEmpty());
        assertTrue(pagamentos.listar(outro).isEmpty());
        assertEquals(List.of(registro), new ServicoPagamentos(new RepositorioUsuariosExcel(arquivo)).listar(admin));
    }

    @Test public void cancelamentoPreservaPagamentoEEstornoExigeAdmSemApagarOriginal() {
        instalar(1);
        PagamentoComissao original = pagar(1, new BigDecimal("79.90"), apoio);
        ciclo.cancelar(1, 1, apoio, "Cancelamento posterior");
        assertEquals(List.of(original), pagamentos.listar(admin));
        assertThrows(IllegalArgumentException.class, () -> pagamentos.estornar(original.id(), vendedor, "Cancelado"));
        assertThrows(IllegalArgumentException.class, () -> pagamentos.estornar(original.id(), apoio, "Cancelado"));
        PagamentoComissao estorno = pagamentos.estornar(original.id(), admin, "Estorno conferido");
        assertEquals(original.id(), estorno.estornaId());
        assertEquals(original.valor(), estorno.valor());
        assertEquals(original, pagamentos.listar(admin).getFirst());
        assertTrue(pagamentos.disponiveis(vendedor).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> pagamentos.estornar(original.id(), admin, "Repetido"));
        ciclo.transicionar(1, 1, StatusVenda.CADASTRADA, apoio, "Reativação");
        instalar(1);
        assertEquals(1, pagamentos.disponiveis(vendedor).size());
        pagar(1, original.valor(), admin);
        assertEquals(3, pagamentos.listar(admin).size());
    }

    @Test public void usaValorAprovadoSemAlterarCalculoOuFotografiaFechada() {
        instalar(1);
        var importacao = new ServicoImportacao(usuarios);
        Path entrada = pasta.getRoot().toPath().resolve("comissoes.csv");
        try { Files.writeString(entrada, "NUMERO;CLIENTE_ID;ATIVO;ITEM_ID;COMISSAO\n001;1;true;1;90,00\n"); }
        catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        var pedido = importacao.importar(entrada, vendedor).solicitacoes().getFirst();
        importacao.revisar(pedido.id(), apoio, true, "Comissão conferida");
        var foto = new ApuracaoFechada(UUID.randomUUID(), java.time.LocalDate.now(), java.time.LocalDate.now(),
            LocalDateTime.now(), 1, "Administrador", List.of(new ApuracaoFechada.Linha(ApuracaoFechada.Tipo.VENDA,
                1, 1, 2, "VIRTUA", new BigDecimal("79.90"), new BigDecimal("79.90"), new BigDecimal("79.90"))));
        dados.registrarApuracaoFechada(foto);
        var pagamento = pagar(1, new BigDecimal("90.00"), apoio);
        pagamentos.estornar(pagamento.id(), admin, "Ajuste autorizado");
        assertEquals(new BigDecimal("79.90"), ciclo.comissoes(1, apoio).get(1).calculada().orElseThrow());
        assertEquals(foto, dados.listarApuracoesFechadas().getFirst());
    }

    @Test public void revisaoPendenteBloqueiaFechamentoMasNaoSuspendeValorElegivelAtual() throws Exception {
        instalar(1);
        var importacao = new ServicoImportacao(usuarios);
        Path entrada = pasta.getRoot().toPath().resolve("comissao-pendente.csv");
        Files.writeString(entrada, "NUMERO;CLIENTE_ID;ATIVO;ITEM_ID;COMISSAO\n001;1;true;1;90,00\n");
        var pedido = importacao.importar(entrada, vendedor).solicitacoes().getFirst();

        var fechamentos = new ServicoComissoes(usuarios).previa(admin,
            java.time.LocalDate.now(), java.time.LocalDate.now());
        assertTrue(fechamentos.linhas().isEmpty());
        assertTrue(fechamentos.pendencias().stream().anyMatch(texto -> texto.contains("revisão de comissão pendente")));
        assertEquals(new BigDecimal("79.90"), pagamentos.disponiveis(vendedor).getFirst().valor());

        importacao.revisar(pedido.id(), apoio, true, "Comissão conferida");
        assertEquals(new BigDecimal("90.00"), pagamentos.disponiveis(vendedor).getFirst().valor());
    }

    @Test public void pagamentoEEstornoPersistemEADisponibilidadeRevalidaAposReabertura() {
        instalar(1);
        PagamentoComissao pagamento = pagar(1, new BigDecimal("79.90"), apoio);
        var reaberto = new ServicoPagamentos(new RepositorioUsuariosExcel(arquivo));
        assertEquals(List.of(pagamento), reaberto.listar(admin));
        assertTrue(reaberto.disponiveis(vendedor).isEmpty());

        PagamentoComissao estorno = reaberto.estornar(pagamento.id(), admin, "Estorno confirmado");
        var segundaReabertura = new ServicoPagamentos(new RepositorioUsuariosExcel(arquivo));
        assertEquals(List.of(pagamento, estorno), segundaReabertura.listar(admin));
        assertEquals(1, segundaReabertura.disponiveis(vendedor).size());
    }

    @Test public void falhaNoBackupNaoRegistraPagamentoEPermiteTentarNovamente() throws Exception {
        instalar(1);
        Path backup = arquivo.resolveSibling("base.xlsx.bak");
        Files.delete(backup); Files.createDirectory(backup);
        byte[] anterior = Files.readAllBytes(arquivo);
        assertThrows(PersistenciaVendasException.class, () -> pagar(1, new BigDecimal("79.90"), admin));
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        assertTrue(pagamentos.listar(admin).isEmpty());
        Files.delete(backup);
        pagar(1, new BigDecimal("79.90"), admin);
        assertEquals(1, pagamentos.listar(admin).size());
    }

    @Test public void revalidaContaEPreservaVinculosDoResponsavelPeloPagamento() throws Exception {
        instalar(1);
        apoio.desativar(); usuarios.salvar(apoio);
        byte[] anterior = Files.readAllBytes(arquivo);
        assertThrows(IllegalArgumentException.class, () -> pagar(1, new BigDecimal("79.90"), apoio));
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        apoio.ativar(); usuarios.salvar(apoio);
        pagar(1, new BigDecimal("79.90"), apoio);
        assertThrows(IllegalArgumentException.class, () -> new ServicoUsuarios(usuarios).excluir(admin, 3));
    }

    @Test public void pagamentosConcorrentesNaoDuplicamComissao() throws Exception {
        instalar(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            java.util.concurrent.Callable<Boolean> registrar = () -> {
                try { pagar(1, new BigDecimal("79.90"), admin); return true; }
                catch (IllegalArgumentException e) { return false; }
            };
            var resultados = executor.invokeAll(List.of(registrar, registrar));
            assertNotEquals(resultados.get(0).get(), resultados.get(1).get());
            assertEquals(1, pagamentos.listar(admin).size());
        } finally { executor.shutdownNow(); }
    }

    @Test public void mudancaPodeSerPagaDesdeCadastroEEstornoParcialEhRecusado() throws Exception {
        var mudanca = new ServicoMudancaTecnologia(usuarios).cadastrar(vendedor, 2);
        var pagamento = pagamentos.pagar(ApuracaoFechada.Tipo.MUDANCA_TECNOLOGIA, mudanca.getId(), null,
            new BigDecimal("5.00"), vendedor, "Comprovante");
        byte[] anterior = Files.readAllBytes(arquivo);
        var invalido = new PagamentoComissao(UUID.randomUUID(), pagamento.tipo(), pagamento.operacaoId(), null, 2,
            BigDecimal.ONE, LocalDateTime.now(), 1, "Administrador", "Parcial", pagamento.id());
        assertThrows(PersistenciaVendasException.class, () -> dados.registrarPagamento(invalido));
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
    }

    private void instalar(int item) {
        ciclo.transicionar(1, item, StatusVenda.AGENDADA, apoio, "Agendamento");
        ciclo.transicionar(1, item, StatusVenda.INSTALADA, apoio, "Instalação");
    }

    private PagamentoComissao pagar(int item, BigDecimal valor, Usuario autor) {
        return pagamentos.pagar(ApuracaoFechada.Tipo.VENDA, 1, item, valor, autor, "Comprovante conferido");
    }
}
