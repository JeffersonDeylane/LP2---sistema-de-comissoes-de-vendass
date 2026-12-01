import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class ReaberturaSistemaTest {
    @Rule public TemporaryFolder pasta = new TemporaryFolder();

    @Test public void dadosEReativacaoSobrevivemAoEncerramentoDosProcessos() throws Exception {
        Path arquivo = pasta.getRoot().toPath().resolve("base.xlsx");
        executar(arquivo, "preparar");
        byte[] contratos = Files.readAllBytes(arquivo.resolveSibling("contratos.csv"));
        byte[] comissoes = Files.readAllBytes(arquivo.resolveSibling("comissoes.csv"));
        executar(arquivo, "reativar");
        byte[] anterior = Files.readAllBytes(arquivo);
        byte[] backupAnterior = Files.readAllBytes(arquivo.resolveSibling("base.xlsx.bak"));
        executar(arquivo, "conferir");
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        assertArrayEquals(backupAnterior, Files.readAllBytes(arquivo.resolveSibling("base.xlsx.bak")));
        assertArrayEquals(contratos, Files.readAllBytes(arquivo.resolveSibling("contratos.csv")));
        assertArrayEquals(comissoes, Files.readAllBytes(arquivo.resolveSibling("comissoes.csv")));
    }

    private void executar(Path arquivo, String etapa) throws Exception {
        Path registro = arquivo.resolveSibling(etapa + ".txt");
        String executavel = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        String classes = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        Process processo = new ProcessBuilder(executavel, "-Dfile.encoding=UTF-8", "-cp", classes,
            Execucao.class.getName(), arquivo.toString(), etapa)
            .directory(pasta.getRoot()).redirectErrorStream(true).redirectOutput(registro.toFile()).start();
        try {
            assertTrue("O processo não encerrou na etapa " + etapa, processo.waitFor(30, TimeUnit.SECONDS));
            assertEquals(Files.readString(registro), 0, processo.exitValue());
        } finally {
            if (processo.isAlive()) {
                processo.destroyForcibly();
                processo.waitFor(5, TimeUnit.SECONDS);
            }
        }
    }

    public static final class Execucao {
        public static void main(String[] args) throws Exception {
            Path arquivo = Path.of(args[0]);
            switch (args[1]) {
                case "preparar" -> preparar(arquivo);
                case "reativar" -> {
                    conferir(arquivo, false);
                    var usuarios = new RepositorioUsuariosExcel(arquivo);
                    Usuario apoio = new ServicoAutenticacao(usuarios).autenticar("apoio", "senha teste");
                    var importacao = new ServicoImportacao(usuarios);
                    var pedido = importacao.listar(apoio).stream()
                        .filter(p -> p.campo() == SolicitacaoAlteracao.Campo.REATIVACAO_ITEM).findFirst().orElseThrow();
                    importacao.revisar(pedido.id(), apoio, true, "Reativação conferida");
                }
                case "conferir" -> conferir(arquivo, true);
                default -> throw new IllegalArgumentException("Etapa desconhecida.");
            }
        }

        private static void preparar(Path arquivo) throws Exception {
            var usuarios = new RepositorioUsuariosExcel(arquivo);
            String hash = Senhas.gerarHash("senha teste");
            Usuario administrador = new Administrador(1, "Administrador", "admin", hash, true);
            Usuario apoio = new Apoio(2, "Apoio", "apoio", hash, true);
            Usuario vendedor = new Vendedor(3, "Vendedor", "vendedor", hash, true, "V03");
            usuarios.salvar(administrador);
            usuarios.salvar(apoio);
            usuarios.salvar(vendedor);
            var dados = new RepositorioVendasExcel(arquivo);
            var vendas = new ServicoVendas(dados, usuarios);
            vendas.cadastrarCliente(vendedor, "CLI-01", "Cliente fictício");
            vendas.cadastrarProduto(administrador, "VIRTUA", "VIRTUA 600 MB", "VIRTUA",
                new BigDecimal("100.00"), "", false);
            vendas.cadastrarProduto(administrador, "TV", "TV", "TV", new BigDecimal("50.00"), "ponto", false);
            var importacao = new ServicoImportacao(usuarios);
            Path contratos = Files.writeString(arquivo.resolveSibling("contratos.csv"),
                "NUMERO;CLIENTE_ID;ATIVO\n000123;1;true\n");
            assertEquals(1, importacao.importar(contratos, administrador).contratosCadastrados());
            Venda rascunho = vendas.criarRascunho(vendedor, 1, "000123", List.of(
                new ServicoVendas.ItemSolicitado(1, BigDecimal.ONE),
                new ServicoVendas.ItemSolicitado(2, BigDecimal.valueOf(2))));
            vendas.confirmar(vendedor, rascunho.getId());
            Path comissoes = Files.writeString(arquivo.resolveSibling("comissoes.csv"),
                "NUMERO;CLIENTE_ID;ATIVO;ITEM_ID;COMISSAO\n000123;1;true;1;85,00\n");
            var pedidoComissao = importacao.importar(comissoes, administrador).solicitacoes().getFirst();
            importacao.revisar(pedidoComissao.id(), apoio, true, "Valor conferido");
            importacao.solicitar(1, SolicitacaoAlteracao.Campo.ATIVO, "false", vendedor);
            var ciclo = new ServicoCancelamento(usuarios);
            ciclo.transicionar(1, 1, StatusVenda.AGENDADA, apoio, "Agendamento");
            ciclo.transicionar(1, 1, StatusVenda.INSTALADA, apoio, "Instalação");
            GrupoCancelamento grupo = ciclo.cancelar(1, 2, apoio, "Cancelamento da TV");
            Files.writeString(arquivo.resolveSibling("grupo.txt"), grupo.id().toString());
            importacao.solicitar(1, SolicitacaoAlteracao.Campo.REATIVACAO_ITEM, "2", vendedor);
            var mudanca = new ServicoMudancaTecnologia(usuarios).cadastrar(vendedor, vendedor.getId());
            var comissao = ciclo.comissoes(1, apoio).get(1);
            var comissaoMudanca = new ApuradorComissoes().apurar(mudanca);
            dados.registrarApuracaoFechada(new ApuracaoFechada(
                UUID.fromString("00000000-0000-0000-0000-000000000001"), LocalDate.of(2026, 11, 1),
                LocalDate.of(2026, 11, 29), LocalDateTime.of(2026, 11, 29, 18, 0),
                administrador.getId(), "Administrador", List.of(
                    new ApuracaoFechada.Linha(ApuracaoFechada.Tipo.VENDA, 1, 1, vendedor.getId(), "VIRTUA",
                        comissao.calculada().orElseThrow(), comissao.elegivel().orElseThrow(), new BigDecimal("79.90")),
                    new ApuracaoFechada.Linha(ApuracaoFechada.Tipo.MUDANCA_TECNOLOGIA, mudanca.getId(), null,
                        vendedor.getId(), "Mudança de Tecnologia", comissaoMudanca.calculada().orElseThrow(),
                        comissaoMudanca.elegivel().orElseThrow(), new BigDecimal("5.00")))));
        }

        private static void conferir(Path arquivo, boolean reativado) throws Exception {
            var usuarios = new RepositorioUsuariosExcel(arquivo);
            var autenticacao = new ServicoAutenticacao(usuarios);
            assertEquals(3, usuarios.listar().size());
            assertTrue(autenticacao.autenticar("admin", "senha teste") instanceof Administrador);
            Usuario apoio = autenticacao.autenticar("apoio", "senha teste");
            assertTrue(apoio instanceof Apoio);
            Vendedor vendedor = (Vendedor) autenticacao.autenticar("vendedor", "senha teste");
            assertEquals(3, vendedor.getId());
            assertEquals("V03", vendedor.getMatricula());
            var dados = new RepositorioVendasExcel(arquivo);
            assertEquals(1, dados.listarClientes().size());
            assertEquals("CLI-01", dados.listarClientes().getFirst().getIdentificacao());
            assertEquals(2, dados.listarProdutos().size());
            Contrato contrato = dados.listarContratos().getFirst();
            assertEquals(1, contrato.getId());
            assertEquals("000123", contrato.getNumero());
            assertEquals(1, contrato.getClienteId());
            assertTrue(contrato.isAtivo());
            assertEquals(1, dados.listarVendas().size());
            Venda venda = dados.listarVendas().getFirst();
            assertEquals(1, venda.getId());
            assertEquals(1, venda.getContratoId().intValue());
            assertEquals(1, venda.getClienteId());
            assertEquals(vendedor.getId(), venda.getVendedorId());
            assertEquals(EstadoVenda.CONFIRMADA, venda.getEstado());
            assertNotNull(venda.getConfirmadaEm());
            assertEquals(new BigDecimal("200.00"), venda.getTotal());
            assertEquals(List.of(1, 2), venda.getItens().stream().map(ItemVenda::getId).toList());
            assertEquals(List.of(1, 2), venda.getItens().stream().map(ItemVenda::getProdutoId).toList());
            assertEquals(List.of(BigDecimal.ONE, BigDecimal.valueOf(2)),
                venda.getItens().stream().map(ItemVenda::getQuantidade).toList());
            assertEquals(List.of(new BigDecimal("100.00"), new BigDecimal("50.00")),
                venda.getItens().stream().map(ItemVenda::getPrecoUnitario).toList());
            var cadastro = dados.listarCadastrosImportados().getFirst();
            assertEquals(1, dados.listarCadastrosImportados().size());
            assertEquals(1, cadastro.contratoId());
            assertEquals("000123", cadastro.numero());
            assertEquals("contratos.csv", cadastro.arquivo());
            assertEquals("CONTRATOS", cadastro.layout());
            assertEquals(1, cadastro.responsavelId());
            assertEquals("Administrador", cadastro.perfil());
            assertNotNull(cadastro.dataHora());
            var importacao = new ServicoImportacao(usuarios);
            var pedidos = importacao.listar(apoio);
            assertEquals(3, pedidos.size());
            var comissao = ComissaoImportada.aprovada(pedidos, 1, 1).orElseThrow();
            assertEquals(new BigDecimal("85.00"), ComissaoImportada.ler(comissao.proposto()).valor());
            assertEquals(StatusSolicitacao.APROVADA, comissao.status());
            assertEquals(1, comissao.solicitanteId());
            assertEquals(apoio.getId(), comissao.decisao().responsavelId());
            assertEquals("Valor conferido", comissao.decisao().motivo());
            assertNotNull(comissao.decisao().decididaEm());
            var atividade = pedidos.stream().filter(p -> p.campo() == SolicitacaoAlteracao.Campo.ATIVO)
                .findFirst().orElseThrow();
            assertEquals(StatusSolicitacao.PENDENTE, atividade.status());
            assertEquals("false", atividade.proposto());
            assertNull(atividade.decisao());
            var reativacao = pedidos.stream().filter(p -> p.campo() == SolicitacaoAlteracao.Campo.REATIVACAO_ITEM)
                .findFirst().orElseThrow();
            UUID grupo = UUID.fromString(Files.readString(arquivo.resolveSibling("grupo.txt")));
            assertEquals(grupo.toString(), reativacao.anterior());
            assertEquals(reativado ? StatusSolicitacao.APROVADA : StatusSolicitacao.PENDENTE, reativacao.status());
            var eventos = dados.listarHistorico(1);
            assertEquals(reativado ? 4 : 3, eventos.size());
            RegistroHistorico cancelamento = eventos.get(2);
            assertEquals(grupo, cancelamento.grupo());
            assertEquals(2, cancelamento.origemId());
            assertEquals(2, cancelamento.itemId());
            assertEquals(apoio.getId(), cancelamento.responsavelId());
            assertEquals("Apoio", cancelamento.perfil());
            assertEquals("Cancelamento da TV", cancelamento.motivo());
            if (reativado) {
                assertEquals(grupo, eventos.getLast().grupo());
                assertEquals(StatusVenda.CANCELADA, eventos.getLast().anterior());
                assertEquals(StatusVenda.CADASTRADA, eventos.getLast().novo());
            }
            var ciclo = new ServicoCancelamento(usuarios);
            assertEquals(StatusVenda.INSTALADA, ciclo.consultar(1, apoio).get(1));
            assertEquals(reativado ? StatusVenda.CADASTRADA : StatusVenda.CANCELADA, ciclo.consultar(1, apoio).get(2));
            var comissaoItem = ciclo.comissoes(1, apoio).get(1);
            assertEquals(new BigDecimal("79.90"), comissaoItem.calculada().orElseThrow());
            // DC07 (P2-03): a comissão aprovada na revisão prevalece sobre a calculada.
            assertEquals(new BigDecimal("85.00"), comissaoItem.elegivel().orElseThrow());
            var mudancas = new ServicoMudancaTecnologia(usuarios).listar(vendedor);
            assertEquals(1, mudancas.size());
            assertEquals(vendedor.getId(), mudancas.getFirst().getVendedorId());
            assertEquals(StatusVenda.CADASTRADA, mudancas.getFirst().getStatus());
            var apuracao = dados.listarApuracoesFechadas().getFirst();
            assertEquals(1, dados.listarApuracoesFechadas().size());
            assertEquals(UUID.fromString("00000000-0000-0000-0000-000000000001"), apuracao.id());
            assertEquals(LocalDate.of(2026, 11, 1), apuracao.inicio());
            assertEquals(LocalDate.of(2026, 11, 29), apuracao.fim());
            assertEquals(1, apuracao.responsavelId());
            assertEquals(2, apuracao.linhas().size());
            assertEquals(new BigDecimal("84.90"), apuracao.totalApurado());
            assertEquals(1, apuracao.linhas().getFirst().itemId().intValue());
            assertEquals(new BigDecimal("79.90"), apuracao.linhas().getFirst().apurada());
            assertEquals(0, importacao.importar(arquivo.resolveSibling("contratos.csv"), apoio).contratosCadastrados());
            assertTrue(importacao.importar(arquivo.resolveSibling("comissoes.csv"), apoio).solicitacoes().isEmpty());
            assertEquals(3, importacao.listar(apoio).size());
        }
    }
}
