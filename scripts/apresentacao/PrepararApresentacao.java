import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class PrepararApresentacao {
    public static void main(String[] args) throws Exception {
        Path pasta = Path.of(System.getProperty("apresentacao.pasta")).toAbsolutePath().normalize();
        if (Boolean.getBoolean("apresentacao.verificar")) {
            conferir(pasta);
            return;
        }
        Path base = pasta.resolve("terminal/base.xlsx");
        if (Files.exists(base)) throw new IllegalArgumentException("A base de ensaio já existe.");
        Files.createDirectories(base.getParent());
        var usuarios = new RepositorioUsuariosExcel(base);
        String hash = Senhas.gerarHash("Demo123!");
        usuarios.salvar(new Administrador(1, "Administrador demonstracao", "demo.admin", hash, true));
        usuarios.salvar(new Apoio(2, "Apoio demonstracao", "demo.apoio", hash, true));
        usuarios.salvar(new Vendedor(3, "Vendedor demonstracao", "demo.vendedor", hash, true, "DEMO-003"));
        usuarios.salvar(new Vendedor(4, "Outro vendedor", "demo.outro", hash, true, "DEMO-004"));
        var dados = new RepositorioVendasExcel(base);
        dados.salvar(new Produto(1, "VIRTUA", "VIRTUA 600 MB", "VIRTUA", new BigDecimal("100.00"), "", false, true));
        dados.salvar(new Produto(2, "TV", "TV", "TV", new BigDecimal("50.00"), "ponto", false, true));
        dados.salvar(new Produto(3, "MESH", "Wi-Fi Mesh", "MESH", new BigDecimal("20.00"), "unidade", false, true));
        Files.createDirectories(pasta.resolve("gui"));
        Files.copy(base, pasta.resolve("gui/base.xlsx"));
        Files.createDirectories(pasta.resolve("entradas"));
        Files.writeString(pasta.resolve("entradas/contrato-novo.csv"), "NUMERO;CLIENTE_ID;ATIVO\n000002;1;true\n");
        Files.writeString(pasta.resolve("entradas/divergencia.csv"), "NUMERO;CLIENTE_ID;ATIVO\n000001;1;false\n");
        Files.writeString(pasta.resolve("entradas/comissao.csv"),
            "NUMERO;CLIENTE_ID;ATIVO;ITEM_ID;COMISSAO\n000001;1;true;1;85,00\n");
        Files.createDirectories(pasta.resolve("dados/importacao"));
        Files.writeString(pasta.resolve("dados/importacao/RDT_DEMO.csv"),
            "Contrato;Produtos;Supervisor;Vendedor;FormaPagamento;DataInstalacao;Valor\n"
                + "000001;VIRTUA;Supervisor teste;Vendedor teste;BOLETO;2026-11-30;100.00\n");
        System.out.println("Base fictícia e entradas preparadas.");
    }

    private static void conferir(Path pasta) {
        var usuarios = new RepositorioUsuariosExcel(pasta.resolve("terminal/base.xlsx"));
        var dados = new RepositorioVendasExcel(pasta.resolve("terminal/base.xlsx"));
        Usuario apoio = new ServicoAutenticacao(usuarios).autenticar("demo.apoio", "Demo123!");
        if (dados.listarContratos().size() != 2 || dados.listarVendas().size() != 1) {
            throw new IllegalStateException("Contagens diferentes do roteiro.");
        }
        Venda venda = dados.listarVendas().getFirst();
        if (!venda.getContratoId().equals(1) || venda.getVendedorId() != 3 || venda.getItens().size() != 2
                || venda.getTotal().compareTo(new BigDecimal("150.00")) != 0) {
            throw new IllegalStateException("Venda diferente do roteiro.");
        }
        var ciclo = new ServicoCancelamento(usuarios);
        if (ciclo.consultar(1, apoio).get(1) != StatusVenda.INSTALADA
                || ciclo.consultar(1, apoio).get(2) != StatusVenda.CADASTRADA) {
            throw new IllegalStateException("Estados diferentes do roteiro.");
        }
        var pedidos = dados.listarSolicitacoes();
        if (!pedidos.stream().map(SolicitacaoAlteracao::status).toList().equals(List.of(
                StatusSolicitacao.RECUSADA, StatusSolicitacao.APROVADA, StatusSolicitacao.APROVADA))) {
            throw new IllegalStateException("Decisões diferentes do roteiro.");
        }
        if (ComissaoImportada.ler(ComissaoImportada.aprovada(pedidos, 1, 1).orElseThrow().proposto())
                .valor().compareTo(new BigDecimal("85.00")) != 0
                || dados.listarMudancas().getFirst().getStatus() != StatusVenda.CANCELADA) {
            throw new IllegalStateException("Comissão ou Mudança de Tecnologia diferente do roteiro.");
        }
        System.out.println("Conferencia final: OK");
    }
}
