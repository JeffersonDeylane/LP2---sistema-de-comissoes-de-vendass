import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.*;
import org.junit.*;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;
import static org.junit.Assume.assumeFalse;

public class FluxoComercialInterfaceTest {
    @Rule public TemporaryFolder pasta = new TemporaryFolder();
    private Path arquivo;
    private RepositorioUsuariosExcel usuarios;
    private RepositorioVendasExcel dados;
    private TelaPrincipal tela;
    private final Usuario admin = new Administrador(1, "Administrador", "admin", "hash", true);
    private final Usuario vendedor = new Vendedor(2, "Vendedor", "vendedor", "hash", true, "V02");
    private final Usuario apoio = new Apoio(3, "Apoio", "apoio", "hash", true);

    @Before public void preparar() {
        assumeFalse(GraphicsEnvironment.isHeadless());
        arquivo = pasta.getRoot().toPath().resolve("base.xlsx");
        usuarios = new RepositorioUsuariosExcel(arquivo);
        dados = new RepositorioVendasExcel(arquivo);
        usuarios.salvar(admin);
        usuarios.salvar(vendedor);
        usuarios.salvar(apoio);
    }

    @After public void fechar() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (Window janela : Window.getWindows()) if (janela instanceof TelaPrincipal || janela instanceof JDialog) janela.dispose();
        });
    }

    @Test public void cadastraClienteProdutosContratoEVendaSomentePelasTelas() throws Exception {
        abrir(admin);
        TelaCadastros cadastros = pagina("Cadastros", TelaCadastros.class);
        agir(cadastros, () -> {
            campo(cadastros, "Identificação do cliente", JTextField.class).setText("CLI");
            campo(cadastros, "Nome do cliente", JTextField.class).setText("Cliente fictício");
            botao(cadastros, "Cadastrar cliente").doClick();
        });
        for (String nome : List.of("VIRTUA 600 MB", "TV")) {
            agir(cadastros, () -> {
                aba(cadastros, "Produtos");
                campo(cadastros, "Código do produto", JTextField.class).setText(nome.startsWith("VIRTUA") ? "V600" : "TV");
                campo(cadastros, "Nome do produto", JTextField.class).setText(nome);
                campo(cadastros, "Categoria", JComboBox.class).setSelectedItem(nome.startsWith("VIRTUA") ? "VIRTUA" : "TV");
                campo(cadastros, "Preço", JTextField.class).setText("100,00");
                botao(cadastros, "Cadastrar produto").doClick();
            });
        }
        agir(cadastros, () -> {
            aba(cadastros, "Contratos");
            campo(cadastros, "Empresa do contrato (opcional)", JTextField.class).setText("VNA");
            campo(cadastros, "Número do contrato", JTextField.class).setText("000123");
            botao(cadastros, "Cadastrar contrato").doClick();
        });
        assertEquals(1, dados.listarClientes().size());
        assertEquals(2, dados.listarProdutos().size());
        assertEquals("000123", dados.listarContratos().getFirst().getNumero());

        abrir(vendedor);
        TelaVendas vendas = pagina("Minhas vendas", TelaVendas.class);
        agir(vendas, () -> {
            aba(vendas, "Nova venda");
            campo(vendas, "Contrato da venda", JComboBox.class).setSelectedIndex(1);
            for (int indice = 0; indice < 2; indice++) {
                campo(vendas, "Produto da venda", JComboBox.class).setSelectedIndex(indice);
                botao(vendas, "Adicionar item").doClick();
            }
            botao(vendas, "Salvar rascunho").doClick();
        });
        assertEquals(EstadoVenda.RASCUNHO, dados.listarVendas().getFirst().getEstado());
        agir(vendas, () -> {
            aba(vendas, "Consultar vendas");
            tabela(vendas).setRowSelectionInterval(0, 0);
            botao(vendas, "Confirmar venda").doClick();
        });
        assertEquals(EstadoVenda.CONFIRMADA, dados.listarVendas().getFirst().getEstado());
        assertEquals(2, dados.listarVendas().getFirst().getItens().size());
        assertTrue(Files.exists(arquivo.getParent().resolve("exportacao/vendas.xlsx")));
        assertTrue(vendas.mensagem.getText(), vendas.mensagem.getText().contains("confirmada e exportada"));
        abrir(vendedor);
        assertEquals(1, tabela(pagina("Minhas vendas", TelaVendas.class)).getRowCount());
    }

    @Test public void revisaPedidoEConsultaHistoricoAposAlterarEstados() throws Exception {
        prepararVenda();
        abrir(vendedor);
        TelaRevisao solicitacoes = pagina("Solicitações", TelaRevisao.class);
        agir(solicitacoes, () -> {
            aba(solicitacoes, "Nova solicitação");
            campo(solicitacoes, "Campo da solicitação", JComboBox.class).setSelectedItem(SolicitacaoAlteracao.Campo.ATIVO);
            campo(solicitacoes, "Valor proposto ou ID do item", JTextField.class).setText("false");
            botao(solicitacoes, "Enviar solicitação").doClick();
        });
        assertEquals(StatusSolicitacao.PENDENTE, dados.listarSolicitacoes().getFirst().status());
        assertNull(botao(solicitacoes, "Aprovar solicitação"));
        abrir(apoio);
        TelaRevisao revisao = pagina("Revisão", TelaRevisao.class);
        agir(revisao, () -> {
            tabela(revisao).setRowSelectionInterval(0, 0);
            campo(revisao, "Motivo da decisão", JTextField.class).setText("Conferido");
            botao(revisao, "Aprovar solicitação").doClick();
        });
        assertFalse(dados.listarContratos().getFirst().isAtivo());
        assertEquals(StatusSolicitacao.APROVADA, dados.listarSolicitacoes().getFirst().status());
        TelaContratos estados = pagina("Estados e histórico", TelaContratos.class);
        agir(estados, () -> botao(estados, "Consultar contrato").doClick());
        for (StatusVenda destino : List.of(StatusVenda.AGENDADA, StatusVenda.INSTALADA, StatusVenda.CANCELADA, StatusVenda.CADASTRADA)) {
            agir(estados, () -> {
                campo(estados, "Novo estado", JComboBox.class).setSelectedItem(destino);
                campo(estados, "Motivo da alteração", JTextField.class).setText("Alteração conferida");
                if (destino == StatusVenda.CANCELADA || destino == StatusVenda.CADASTRADA) confirmar("Confirmar");
                botao(estados, "Alterar estado").doClick();
            });
            assertTrue(estados.mensagem.getText(), estados.mensagem.getText().startsWith("Estado atualizado"));
        }
        assertEquals(4, dados.listarHistorico(1).size());
        assertEquals(StatusVenda.CADASTRADA, dados.listarHistorico(1).getLast().novo());
        SwingUtilities.invokeAndWait(() -> assertTrue(componentes(estados).stream().anyMatch(componente ->
            componente instanceof JTextArea texto && texto.getText().contains("Responsável 3 (Apoio)"))));
    }

    @Test public void importaPlanilhaEReimportaSemDuplicarCadastrosOuPedidos() throws Exception {
        prepararVenda();
        Path entrada = pasta.getRoot().toPath().resolve("contratos.csv");
        Files.writeString(entrada, "NUMERO;CLIENTE_ID;ATIVO\n000123;1;false\n000124;1;true\n");
        abrir(admin);
        TelaImportacao importacao = pagina("Importação", TelaImportacao.class);
        agir(importacao, () -> {
            campo(importacao, "Planilha de contratos", JTextField.class).setText(entrada.toString());
            botao(importacao, "Importar contratos").doClick();
        });
        assertEquals(2, dados.listarContratos().size());
        assertEquals(1, dados.listarSolicitacoes().size());
        agir(importacao, () -> botao(importacao, "Importar contratos").doClick());
        assertEquals(2, dados.listarContratos().size());
        assertEquals(1, dados.listarSolicitacoes().size());
    }

    @Test public void mudancaESeparadaDasVendasECancelamentoRetiraElegibilidade() throws Exception {
        abrir(vendedor);
        TelaMudancas mudancas = pagina("Mudanças de Tecnologia", TelaMudancas.class);
        agir(mudancas, () -> botao(mudancas, "Registrar mudança").doClick());
        assertTrue(dados.listarVendas().isEmpty());
        assertEquals(1, dados.listarMudancas().size());
        abrir(apoio);
        TelaMudancas painel = pagina("Mudanças de Tecnologia", TelaMudancas.class);
        agir(painel, () -> {
            tabela(painel).setRowSelectionInterval(0, 0);
            campo(painel, "Motivo do cancelamento", JTextField.class).setText("Cancelamento conferido");
            botao(painel, "Cancelar mudança").doClick();
        });
        assertEquals(StatusVenda.CANCELADA, dados.listarMudancas().getFirst().getStatus());
        assertNull(tabela(painel).getValueAt(0, 5));
        TelaRelatorios relatorios = pagina("Relatórios do perfil", TelaRelatorios.class);
        SwingUtilities.invokeAndWait(() -> assertTrue(componentes(relatorios).stream().anyMatch(componente ->
            componente instanceof JTextArea texto && texto.getText().contains("Vendas: 0"))));
    }

    @Test public void respeitaEscopoDoVendedorERecusaContaDesativada() throws Exception {
        prepararVenda();
        Usuario outro = new Vendedor(4, "Outro", "outro", "hash", true, "V04");
        usuarios.salvar(outro);
        abrir(outro);
        TelaVendas vendas = pagina("Minhas vendas", TelaVendas.class);
        assertEquals(0, tabela(vendas).getRowCount());
        assertNull(botao(tela.getContentPane(), "Processamento"));
        assertNull(botao(tela.getContentPane(), "Estados e histórico"));
        assertNull(botao(tela.getContentPane(), "Usuários"));
        outro.desativar();
        usuarios.salvar(outro);
        byte[] anterior = Files.readAllBytes(arquivo);
        agir(vendas, () -> botao(vendas, "Atualizar vendas").doClick());
        assertTrue(vendas.mensagem.getText(), vendas.mensagem.getText().contains("inativo"));
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
    }

    @Test public void processamentoRecusadoNaoLimpaArquivosDeSaida() throws Exception {
        abrir(admin);
        TelaProcessamento processamento = pagina("Processamento", TelaProcessamento.class);
        Path saida = pasta.getRoot().toPath().resolve("dados/exportacao/arquivos_para_processar/saida");
        Files.createDirectories(saida);
        Path anterior = Files.writeString(saida.resolve("preservar.txt"), "preservar");
        usuarios.salvar(new Administrador(1, "Administrador", "admin", "hash", false));
        agir(processamento, () -> {
            campo(processamento, "Pasta de trabalho do processamento", JTextField.class).setText(pasta.getRoot().toString());
            confirmar("Processar");
            botao(processamento, "Processar planilhas").doClick();
        });
        assertEquals("preservar", Files.readString(anterior));
        assertTrue(processamento.mensagem.getText().contains("inativo"));
    }

    @Test public void selecionaArquivoEProcessaPlanilhasPelaInterface() throws Exception {
        Path entrada = pasta.getRoot().toPath().resolve("RDT_EXEMPLO.csv");
        Files.writeString(entrada, "Contrato;Produtos;Supervisor;Vendedor;FormaPagamento;DataInstalacao;Valor\n"
            + "001;VIRTUA;Supervisor;Vendedor;DEBITO;01/11/2026;100\n");
        abrir(admin);
        TelaProcessamento processamento = pagina("Processamento", TelaProcessamento.class);
        agir(processamento, () -> {
            campo(processamento, "Pasta de trabalho do processamento", JTextField.class).setText(pasta.getRoot().toString());
            escolherArquivo(entrada);
            botao(processamento, "Adicionar arquivos de entrada").doClick();
        });
        assertTrue(Files.exists(pasta.getRoot().toPath().resolve("dados/importacao/RDT_EXEMPLO.csv")));
        agir(processamento, () -> {
            confirmar("Processar");
            botao(processamento, "Processar planilhas").doClick();
        });
        assertTrue(processamento.mensagem.getText(), processamento.mensagem.getText().startsWith("Processamento concluído"));
        assertTrue(Files.exists(pasta.getRoot().toPath().resolve("dados/exportacao/vendas.xlsx")));
        SwingUtilities.invokeAndWait(() -> assertTrue(componentes(processamento).stream().anyMatch(componente ->
            componente instanceof JList<?> lista && lista.getModel().getSize() == 2)));
    }

    @Test public void relatorioRespeitaPeriodoEEscopoESalvaPeloSeletor() throws Exception {
        prepararVenda();
        abrir(vendedor);
        TelaRelatorios relatorios = pagina("Relatórios do perfil", TelaRelatorios.class);
        Path destino = pasta.getRoot().toPath().resolve("relatorio.txt");
        agir(relatorios, () -> {
            escolherArquivo(destino);
            botao(relatorios, "Salvar relatório").doClick();
        });
        assertTrue(Files.readString(destino).contains("Vendas: 1"));
        agir(relatorios, () -> {
            campo(relatorios, "De (aaaa-mm-dd, opcional)", JTextField.class).setText("2999-01-01");
            botao(relatorios, "Gerar relatório").doClick();
        });
        SwingUtilities.invokeAndWait(() -> assertTrue(componentes(relatorios).stream().anyMatch(componente ->
            componente instanceof JTextArea texto && texto.getText().contains("Vendas: 0"))));
    }

    @Test public void falhaDeGravacaoPermiteTentarCadastroNovamente() throws Exception {
        abrir(admin);
        TelaCadastros cadastros = pagina("Cadastros", TelaCadastros.class);
        Path backup = arquivo.resolveSibling("base.xlsx.bak");
        Files.delete(backup);
        Files.createDirectory(backup);
        byte[] anterior = Files.readAllBytes(arquivo);
        agir(cadastros, () -> {
            campo(cadastros, "Identificação do cliente", JTextField.class).setText("CLI");
            campo(cadastros, "Nome do cliente", JTextField.class).setText("Cliente");
            botao(cadastros, "Cadastrar cliente").doClick();
        });
        assertTrue(dados.listarClientes().isEmpty());
        assertArrayEquals(anterior, Files.readAllBytes(arquivo));
        Files.delete(backup);
        agir(cadastros, () -> botao(cadastros, "Cadastrar cliente").doClick());
        assertEquals(1, dados.listarClientes().size());
    }

    @Test public void registraPagamentoEEstornoNaInterfaceComPermissoesPorPerfil() throws Exception {
        prepararVenda();
        var ciclo = new ServicoCancelamento(usuarios);
        ciclo.transicionar(1, 1, StatusVenda.AGENDADA, apoio, "Agendamento");
        ciclo.transicionar(1, 1, StatusVenda.INSTALADA, apoio, "Instalação");
        abrir(vendedor);
        TelaPagamentos pagamentos = pagina("Pagamentos", TelaPagamentos.class);
        assertNull(botao(pagamentos, "Autorizar estorno integral"));
        agir(pagamentos, () -> {
            tabela(pagamentos).setRowSelectionInterval(0, 0);
            campo(pagamentos, "Motivo ou comprovante", JTextField.class).setText("Comprovante de pagamento");
            confirmar("Confirmar");
            botao(pagamentos, "Registrar pagamento integral").doClick();
        });
        assertEquals(1, dados.listarPagamentos().size());
        assertEquals(0, tabela(pagamentos).getRowCount());
        abrir(admin);
        TelaPagamentos administrativo = pagina("Pagamentos", TelaPagamentos.class);
        agir(administrativo, () -> {
            aba(administrativo, "Pagamentos e estornos");
            JTable historico = componentes(administrativo).stream().filter(JTable.class::isInstance)
                .map(JTable.class::cast).skip(1).findFirst().orElseThrow();
            historico.setRowSelectionInterval(0, 0);
            campo(administrativo, "Motivo ou comprovante", JTextField.class).setText("Ajuste autorizado");
            confirmar("Confirmar");
            botao(administrativo, "Autorizar estorno integral").doClick();
        });
        assertEquals(2, dados.listarPagamentos().size());
        assertEquals(dados.listarPagamentos().getFirst().id(), dados.listarPagamentos().getLast().estornaId());
        abrir(apoio);
        TelaPagamentos consulta = pagina("Pagamentos", TelaPagamentos.class);
        assertNull(botao(consulta, "Autorizar estorno integral"));
        assertEquals(1, tabela(consulta).getRowCount());
    }

    private void prepararVenda() {
        var servico = new ServicoVendas(dados, usuarios);
        servico.cadastrarCliente(vendedor, "CLI", "Cliente");
        servico.cadastrarProduto(admin, "TV", "TV", "TV", new java.math.BigDecimal("50"), "", false);
        servico.cadastrarContrato(vendedor, 1, "000123");
        var venda = servico.criarRascunho(vendedor, 1, "000123",
            List.of(new ServicoVendas.ItemSolicitado(1, java.math.BigDecimal.ONE)));
        servico.confirmar(vendedor, venda.getId());
    }

    private void abrir(Usuario usuario) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            if (tela != null) tela.dispose();
            tela = new TelaPrincipal(usuario, new ServicoUsuarios(usuarios), new ServicoAutenticacao(usuarios), () -> {});
        });
    }

    private <T extends PainelOperacao> T pagina(String nome, Class<T> tipo) throws Exception {
        T painel = componentes(tela.getContentPane()).stream().filter(tipo::isInstance).map(tipo::cast).findFirst().orElseThrow();
        agir(painel, () -> botao(tela.getContentPane(), nome).doClick());
        return painel;
    }

    private void agir(PainelOperacao painel, Runnable acao) throws Exception {
        CountDownLatch fim = new CountDownLatch(1);
        Timer espera = new Timer(100, evento -> {
            if (!painel.mensagem.getText().endsWith("...")) fim.countDown();
        });
        SwingUtilities.invokeAndWait(() -> { acao.run(); espera.start(); });
        try { assertTrue("A operação não terminou.", fim.await(25, TimeUnit.SECONDS)); }
        finally { SwingUtilities.invokeAndWait(espera::stop); }
    }

    private void confirmar(String escolha) {
        Timer resposta = new Timer(100, evento -> {
            for (Window janela : Window.getWindows()) if (janela instanceof JDialog dialogo && dialogo.isShowing()) {
                componentes(dialogo).stream().filter(JOptionPane.class::isInstance).map(JOptionPane.class::cast)
                    .findFirst().ifPresent(painel -> { painel.setValue(escolha); ((Timer) evento.getSource()).stop(); });
            }
        });
        resposta.start();
    }

    private void escolherArquivo(Path arquivo) {
        Timer resposta = new Timer(100, evento -> {
            for (Window janela : Window.getWindows()) if (janela instanceof JDialog dialogo && dialogo.isShowing()) {
                componentes(dialogo).stream().filter(JFileChooser.class::isInstance).map(JFileChooser.class::cast)
                    .findFirst().ifPresent(seletor -> {
                        seletor.setSelectedFile(arquivo.toFile());
                        if (seletor.isMultiSelectionEnabled()) seletor.setSelectedFiles(new java.io.File[] {arquivo.toFile()});
                        seletor.approveSelection();
                        ((Timer) evento.getSource()).stop();
                    });
            }
        });
        resposta.start();
    }

    private JButton botao(Container painel, String nome) {
        return componentes(painel).stream().filter(JButton.class::isInstance).map(JButton.class::cast)
            .filter(botao -> botao.getText().equals(nome)).findFirst().orElse(null);
    }

    private <T> T campo(Container painel, String nome, Class<T> tipo) {
        return componentes(painel).stream().filter(JLabel.class::isInstance).map(JLabel.class::cast)
            .filter(rotulo -> rotulo.getText().equals(nome + ":")).map(rotulo -> tipo.cast(rotulo.getLabelFor())).findFirst().orElseThrow();
    }

    private JTable tabela(Container painel) {
        return componentes(painel).stream().filter(JTable.class::isInstance).map(JTable.class::cast).findFirst().orElseThrow();
    }

    private void aba(Container painel, String nome) {
        JTabbedPane abas = componentes(painel).stream().filter(JTabbedPane.class::isInstance).map(JTabbedPane.class::cast).findFirst().orElseThrow();
        abas.setSelectedIndex(abas.indexOfTab(nome));
    }

    private List<Component> componentes(Container painel) {
        List<Component> lista = new ArrayList<>();
        for (Component componente : painel.getComponents()) {
            lista.add(componente);
            if (componente instanceof Container interno) lista.addAll(componentes(interno));
        }
        return lista;
    }
}
