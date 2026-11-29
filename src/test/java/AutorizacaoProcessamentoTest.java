import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import lp2.processamento.PlanilhasIO;

import static org.junit.Assert.*;

public class AutorizacaoProcessamentoTest {
    @Rule public TemporaryFolder pasta = new TemporaryFolder();

    @Test public void apoioEAdministradorAtivosPodemProcessar() throws Exception {
        String hash = Senhas.gerarHash("senha");
        List<Usuario> usuarios = List.of(
            new Apoio(2, "Apoio", "apoio", hash, true),
            new Administrador(3, "Administrador", "admin", hash, true));

        for (Usuario usuario : usuarios) {
            Cenario cenario = new Cenario(pasta.newFolder().toPath(), usuario);
            PlanilhasIO.salvarAnalitico(new lp2.processamento.TabelaDados(List.of("Contrato")), cenario.consolidado);
            String saida = cenario.executar(() -> { });
            assertTrue(saida, saida.contains("Processamento finalizado!"));
            assertFalse(Files.exists(cenario.arquivoAnterior));
            assertEquals(1, PlanilhasIO.ler(cenario.consolidado, null).linhas().size());
        }
    }

    @Test public void vendedorAtivoNaoProcessaDadosDaEquipe() throws Exception {
        Cenario cenario = new Cenario(pasta.newFolder().toPath(), vendedor());
        String saida = cenario.executar(() -> { });
        assertTrue(saida.contains("O processamento da equipe exige Apoio ou ADM."));
        assertTrue(Files.exists(cenario.arquivoAnterior));
    }

    @Test public void contaDesativadaAposLoginPreservaArquivosDeSaida() throws Exception {
        Cenario cenario = new Cenario(pasta.newFolder().toPath(), vendedor());
        String saida = cenario.executar(() -> {
            Usuario usuario = cenario.repositorio.listar().get(0);
            usuario.desativar();
            cenario.repositorio.salvar(usuario);
        });
        cenario.verificarRecusa(saida);
    }

    @Test public void loginAlteradoAposEntradaPreservaArquivosDeSaida() throws Exception {
        Cenario cenario = new Cenario(pasta.newFolder().toPath(), vendedor());
        String saida = cenario.executar(() -> {
            Usuario usuario = cenario.repositorio.listar().get(0);
            usuario.alterarLogin("login.alterado");
            cenario.repositorio.salvar(usuario);
        });
        cenario.verificarRecusa(saida);
    }

    @Test public void perfilAlteradoAposLoginPreservaArquivosDeSaida() throws Exception {
        Cenario cenario = new Cenario(pasta.newFolder().toPath(), vendedor());
        String saida = cenario.executar(() -> {
            Usuario usuario = cenario.repositorio.listar().get(0);
            cenario.repositorio.salvar(new Apoio(usuario.getId(), usuario.getNome(),
                usuario.getLogin(), usuario.getSenhaHash(), true));
        });
        cenario.verificarRecusa(saida);
    }

    private Vendedor vendedor() {
        return new Vendedor(1, "Vendedor", "vendedor", Senhas.gerarHash("senha"), true, "V01");
    }

    private static final class Cenario {
        private final Path raiz;
        private final Path arquivoBase;
        private final Path pastaSaida;
        private final Path arquivoAnterior;
        private final Path consolidado;
        private final RepositorioUsuariosExcel repositorio;
        private final Usuario usuario;

        private Cenario(Path raiz, Usuario usuario) throws Exception {
            this.raiz = raiz;
            this.usuario = usuario;
            arquivoBase = raiz.resolve("usuarios.xlsx");
            repositorio = new RepositorioUsuariosExcel(arquivoBase);
            repositorio.salvar(usuario);
            Path entrada = Files.createDirectories(raiz.resolve("dados/importacao"));
            pastaSaida = Files.createDirectories(raiz.resolve("dados/exportacao/arquivos_para_processar/saida"));
            arquivoAnterior = pastaSaida.resolve("anterior.txt");
            consolidado = raiz.resolve("dados/exportacao/vendas.xlsx");
            Files.writeString(arquivoAnterior, "resultado anterior", StandardCharsets.UTF_8);
            Files.writeString(consolidado, "consolidado anterior", StandardCharsets.UTF_8);
            Files.writeString(entrada.resolve("RDT_EXEMPLO.csv"),
                "Contrato;Produtos;Supervisor;Vendedor;FormaPagamento;DataInstalacao;Valor\n"
                    + "000010;VIRTUA;Supervisor teste;Vendedor teste;BOLETO;2026-11-29;10.00\n",
                StandardCharsets.UTF_8);
        }

        private String executar(Runnable depoisDoLogin) throws Exception {
            Path registro = raiz.resolve("terminal.txt");
            String executavel = Path.of(System.getProperty("java.home"), "bin", "java").toString();
            String classes = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
            Process processo = new ProcessBuilder(executavel, "-Dfile.encoding=UTF-8",
                "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-cp", classes,
                "Main", arquivoBase.toAbsolutePath().toString())
                .directory(raiz.toFile()).redirectErrorStream(true).redirectOutput(registro.toFile()).start();
            try {
                try (OutputStreamWriter entrada = new OutputStreamWriter(processo.getOutputStream(), StandardCharsets.UTF_8)) {
                    entrada.write("1\n" + usuario.getLogin() + "\nsenha\n");
                    entrada.flush();
                    esperarLogin(processo, registro);
                    depoisDoLogin.run();
                    entrada.write("3\n0\n");
                    entrada.flush();
                }
                assertTrue("O terminal não encerrou no tempo esperado.", processo.waitFor(15, TimeUnit.SECONDS));
                assertEquals(0, processo.exitValue());
                return Files.readString(registro, StandardCharsets.UTF_8);
            } finally {
                if (processo.isAlive()) {
                    processo.destroyForcibly();
                    processo.waitFor(5, TimeUnit.SECONDS);
                }
            }
        }

        private void esperarLogin(Process processo, Path registro) throws Exception {
            long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
            while (processo.isAlive() && System.nanoTime() < limite) {
                if (Files.readString(registro, StandardCharsets.UTF_8).contains("Bem-vindo,")) return;
                Thread.sleep(20);
            }
            fail("O terminal não concluiu o login: " + Files.readString(registro, StandardCharsets.UTF_8));
        }

        private void verificarRecusa(String saida) throws Exception {
            assertTrue(saida.contains("Usuário inativo ou sessão não corresponde à conta persistida."));
            assertFalse(saida.contains("Iniciando tratamento das planilhas..."));
            assertArrayEquals("resultado anterior".getBytes(StandardCharsets.UTF_8), Files.readAllBytes(arquivoAnterior));
            assertArrayEquals("consolidado anterior".getBytes(StandardCharsets.UTF_8), Files.readAllBytes(consolidado));
            try (var arquivos = Files.list(pastaSaida)) {
                assertEquals(1, arquivos.count());
            }
        }
    }
}
