import lp2.processamento.ProcessadorPlanilhas;
import lp2.processamento.ResultadoProcessamento;
import lp2.processamento.ProcessamentoException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Path arquivoBase = args.length == 0 ? Path.of("dados", "BASE_GERAL.xlsx") : Path.of(args[0]);
        Path arquivoExportacao = args.length < 2
            ? Path.of("dados", "exportacao", "vendas.xlsx") : Path.of(args[1]);
        RepositorioUsuariosExcel repositorio = new RepositorioUsuariosExcel(arquivoBase);
        ServicoUsuarios servicoUsuarios = new ServicoUsuarios(repositorio);
        ServicoAutenticacao autenticacao = new ServicoAutenticacao(repositorio);
        ServicoAutorizacao autorizacao = new ServicoAutorizacao(repositorio);
        ServicoVendas servicoVendas = new ServicoVendas(
            new RepositorioVendasExcel(arquivoBase), repositorio, arquivoExportacao);
        try {
            System.out.println("Usuários persistidos carregados: " + repositorio.listar().size());
        } catch (PersistenciaUsuariosException e) {
            System.err.println("Falha ao carregar usuários: " + e.getMessage());
            return;
        }
        try {
            servicoVendas.sincronizarVendasExportacao();
        } catch (PersistenciaVendasException e) {
            System.err.println("Falha ao sincronizar vendas confirmadas: " + e.getMessage());
        }
        ServicoCancelamento cicloComercial = new ServicoCancelamento(repositorio);
        ServicoMudancaTecnologia mudancas = new ServicoMudancaTecnologia(repositorio);
        ServicoImportacao importacao = new ServicoImportacao(repositorio);
        ServicoComissoes comissoes = new ServicoComissoes(repositorio);
        Usuario usuarioAutenticado = null;
        Scanner scanner = new Scanner(System.in);
        boolean executando = true;
        System.out.println("==================================");
        System.out.println("    SISTEMA DE VENDAS - LP2");
        System.out.println("==================================");
        while (executando) {
            System.out.println("\n===== MENU PRINCIPAL =====");
            System.out.println("1 - Login");
            System.out.println("2 - Sobre o sistema");
            System.out.println("3 - Tratamento de planilha");
            if (usuarioAutenticado != null && usuarioAutenticado.podeGerenciarUsuarios()) {
                System.out.println("4 - Cadastrar usuário");
            }
            System.out.println("5 - Sair da conta");
            if (usuarioAutenticado instanceof Vendedor || usuarioAutenticado instanceof Administrador) {
                System.out.println("6 - Cadastrar cliente");
                if (usuarioAutenticado instanceof Administrador) {
                    System.out.println("7 - Cadastrar produto");
                }
                System.out.println("8 - Cadastrar contrato");
                System.out.println("9 - Registrar venda em rascunho");
                System.out.println("10 - Confirmar venda");
                System.out.println(usuarioAutenticado instanceof Administrador
                    ? "11 - Consultar vendas" : "11 - Consultar minhas vendas");
            } else if (usuarioAutenticado instanceof Apoio) {
                System.out.println("11 - Consultar vendas da equipe");
            }
            if (usuarioAutenticado != null && usuarioAutenticado.podeGerenciarUsuarios()) {
                System.out.println("12 - Listar usuários");
                System.out.println("13 - Editar usuário");
                System.out.println("14 - Ativar ou desativar usuário");
            }
            if (usuarioAutenticado instanceof Apoio || usuarioAutenticado instanceof Administrador) {
                System.out.println("15 - Consultar estado do contrato, itens e origem do cadastro");
                System.out.println("16 - Atualizar estado de um item");
                System.out.println("19 - Cancelar Mudança de Tecnologia");
            }
            if (usuarioAutenticado instanceof Vendedor || usuarioAutenticado instanceof Administrador) {
                System.out.println("17 - Registrar Mudança de Tecnologia");
            }
            if (usuarioAutenticado != null) {
                System.out.println("18 - Relatório de Mudanças de Tecnologia");
                System.out.println("20 - Importar contratos de Excel/CSV (CONTRATOS, RDT ou VNA)");
                System.out.println("21 - Solicitar alteração de contrato");
                System.out.println("22 - Consultar solicitações");
                if (usuarioAutenticado.podeAprovarAlteracoes()) System.out.println("23 - Revisar campo");
            }
            if (usuarioAutenticado != null && usuarioAutenticado.podeGerenciarUsuarios()) {
                System.out.println("24 - Excluir usuário");
            }
            if (usuarioAutenticado != null) {
                System.out.println("25 - Consultar tabela de comissões");
            }
            if (usuarioAutenticado instanceof Administrador) {
                System.out.println("26 - Registrar vigência na tabela de comissões");
                System.out.println("27 - Prévia e fechamento da apuração de comissões");
            }
            if (usuarioAutenticado instanceof Apoio || usuarioAutenticado instanceof Administrador) {
                System.out.println("28 - Consultar apurações fechadas");
            }
            System.out.println("0 - Sair");
            if (usuarioAutenticado != null) {
                System.out.println("Conectado: " + usuarioAutenticado.getNome());
            }
            System.out.print("Escolha uma opção: ");
            if (!scanner.hasNextLine()) break;
            String opcao = scanner.nextLine().trim();
            try {
                switch (opcao) {
                    case "1":
                        if (usuarioAutenticado != null) {
                            System.out.println("Saia da conta antes de entrar com outro usuário.");
                            break;
                        }
                        String login = lerCampo(scanner, "Login: ");
                        String senha = lerSenha(scanner, "Senha: ");
                        usuarioAutenticado = autenticacao.autenticar(login, senha);
                        System.out.println("Bem-vindo, " + usuarioAutenticado.getNome() + "!");
                        break;
                    case "2":
                        System.out.println("Sistema de gestão de vendas");
                        System.out.println("e comissões de vendedores.");
                        break;
                    case "3":
                        if (usuarioAutenticado == null) {
                            System.out.println("Faça login para tratar as planilhas.");
                            break;
                        }
                        Usuario operadorPlanilhas = autorizacao.exigirContaAtiva(usuarioAutenticado);
                        if (operadorPlanilhas instanceof Vendedor) {
                            throw new IllegalArgumentException("O processamento da equipe exige Apoio ou ADM.");
                        }
                        System.out.println("Iniciando tratamento das planilhas...");
                        ResultadoProcessamento resultado = new ProcessadorPlanilhas(Path.of(".")).executar();
                        if (resultado.getArquivosGerados().isEmpty()) {
                            System.out.println("Nenhum arquivo foi processado.");
                        } else {
                            System.out.println("Processamento finalizado!");
                            System.out.println("Arquivo consolidado:");
                            System.out.println(resultado.getConsolidado());
                        }
                        System.out.println("Arquivos gerados:");
                        resultado.getArquivosGerados().forEach(System.out::println);
                        resultado.getAvisos().forEach(aviso -> System.out.println("Aviso: " + aviso));
                        break;
                    case "4":
                        if (usuarioAutenticado == null || !usuarioAutenticado.podeGerenciarUsuarios()) {
                            System.out.println("Apenas um administrador pode cadastrar usuários.");
                            break;
                        }
                        System.out.println("Perfil: 1 - Vendedor, 2 - Apoio, 3 - Administrador");
                        String opcaoPerfil = lerCampo(scanner, "Escolha o perfil: ").trim();
                        String perfil = switch (opcaoPerfil) {
                            case "1" -> "VENDEDOR";
                            case "2" -> "APOIO";
                            case "3" -> "ADMINISTRADOR";
                            default -> throw new IllegalArgumentException("Perfil inválido.");
                        };
                        String nome = lerCampo(scanner, "Nome: ");
                        String novoLogin = lerCampo(scanner, "Login: ");
                        String novaSenha = lerSenha(scanner, "Senha: ");
                        String matricula = perfil.equals("VENDEDOR")
                            ? lerCampo(scanner, "Matrícula: ") : "";
                        autenticacao.cadastrar(usuarioAutenticado, perfil,
                            nome, novoLogin, novaSenha, matricula);
                        System.out.println("Cadastro salvo! Use a opção 1 para entrar.");
                        break;
                    case "5":
                        usuarioAutenticado = null;
                        System.out.println("Você saiu da conta.");
                        break;
                    case "6":
                        exigirAcessoVendas(usuarioAutenticado);
                        Cliente cliente = servicoVendas.cadastrarCliente(usuarioAutenticado,
                            lerCampo(scanner, "Identificação do cliente: "),
                            lerCampo(scanner, "Nome do cliente: "));
                        System.out.println("Cliente cadastrado com ID " + cliente.getId() + ".");
                        break;
                    case "7":
                        exigirAdministrador(usuarioAutenticado);
                        Produto produto = servicoVendas.cadastrarProduto(usuarioAutenticado,
                            lerCampo(scanner, "Código: "),
                            lerCampo(scanner, "Nome: "),
                            lerCampo(scanner, "Categoria: "),
                            lerDecimal(scanner, "Preço unitário (ex.: 10,50): "),
                            lerCampo(scanner, "Unidade (vazio para item indivisível): "),
                            lerSimNao(scanner, "Permite quantidade fracionada? (s/n): "));
                        System.out.println("Produto cadastrado com ID " + produto.getId() + ".");
                        break;
                    case "8":
                        exigirAcessoVendas(usuarioAutenticado);
                        List<Cliente> clientesParaContrato =
                            servicoVendas.listarClientesAtivos(usuarioAutenticado);
                        if (clientesParaContrato.isEmpty()) {
                            System.out.println("Cadastre um cliente antes de cadastrar um contrato.");
                            break;
                        }
                        listarClientes(clientesParaContrato);
                        Contrato contrato = servicoVendas.cadastrarContrato(usuarioAutenticado,
                            lerInteiro(scanner, "ID do cliente: "),
                            lerCampo(scanner, "Código da empresa (vazio para contrato legado): "),
                            lerCampo(scanner, "Número do contrato: "));
                        System.out.println("Contrato cadastrado com ID " + contrato.getId() + ".");
                        break;
                    case "9":
                        exigirAcessoVendas(usuarioAutenticado);
                        registrarVenda(scanner, servicoVendas, usuarioAutenticado);
                        break;
                    case "10":
                        exigirAcessoVendas(usuarioAutenticado);
                        List<Venda> rascunhos = servicoVendas.listarVendas(usuarioAutenticado).stream()
                            .filter(venda -> venda.getEstado() == EstadoVenda.RASCUNHO)
                            .toList();
                        if (rascunhos.isEmpty()) {
                            System.out.println("Não há vendas em rascunho para confirmar.");
                            break;
                        }
                        listarVendas(rascunhos);
                        Venda confirmada = servicoVendas.confirmar(usuarioAutenticado,
                            lerInteiro(scanner, "ID da venda a confirmar: "));
                        System.out.println("Venda " + confirmada.getId() + " confirmada. Total: R$ "
                            + confirmada.getTotal().toPlainString());
                        break;
                    case "11":
                        List<Venda> vendasVisiveis = servicoVendas.listarVendas(usuarioAutenticado);
                        listarVendas(vendasVisiveis);
                        var itensPorContrato = servicoVendas.contarItensPorContrato(vendasVisiveis);
                        int totalItens = itensPorContrato.values().stream().mapToInt(Integer::intValue).sum();
                        System.out.println("Contratos vinculados: " + itensPorContrato.size()
                            + " | Itens vinculados: " + totalItens);
                        itensPorContrato.forEach((contratoId, quantidade) ->
                            System.out.println("Contrato " + contratoId + " - " + quantidade
                                + (quantidade == 1 ? " item" : " itens")));
                        for (var resumo : servicoVendas.resumirProdutosRepetidos(vendasVisiveis)) {
                            System.out.println("Contrato " + resumo.contratoId() + " - "
                                + resumo.codigoProduto() + " - " + resumo.itens() + " itens, "
                                + resumo.quantidade().stripTrailingZeros().toPlainString() + " unidades");
                        }
                        break;
                    case "12":
                        for (Usuario usuario : servicoUsuarios.listar(usuarioAutenticado)) {
                            System.out.println(usuario.getId() + " - " + usuario.getNome()
                                + " (" + usuario.getLogin() + ") - "
                                + usuario.getClass().getSimpleName() + " - "
                                + (usuario.isAtivo() ? "Ativo" : "Inativo"));
                        }
                        break;
                    case "13":
                        servicoUsuarios.exigirAdministrador(usuarioAutenticado);
                        Usuario editado = servicoUsuarios.alterar(usuarioAutenticado,
                            lerInteiro(scanner, "ID do usuário: "),
                            lerCampo(scanner, "Novo nome: "), lerCampo(scanner, "Novo login: "));
                        if (editado.getId() == usuarioAutenticado.getId()) usuarioAutenticado = editado;
                        System.out.println("Usuário atualizado.");
                        break;
                    case "14":
                        servicoUsuarios.exigirAdministrador(usuarioAutenticado);
                        Usuario atualizado = servicoUsuarios.alterarSituacao(usuarioAutenticado,
                            lerInteiro(scanner, "ID do usuário: "),
                            lerSimNao(scanner, "Manter a conta ativa? (s/n): "));
                        System.out.println(atualizado.isAtivo() ? "Usuário ativo." : "Usuário inativo.");
                        if (atualizado.getId() == usuarioAutenticado.getId() && !atualizado.isAtivo()) {
                            usuarioAutenticado = null;
                            System.out.println("Sessão encerrada.");
                        }
                        break;
                    case "15":
                        int contratoConsultado = lerInteiro(scanner, "ID do contrato: ");
                        cicloComercial.consultar(contratoConsultado, usuarioAutenticado).entrySet().stream()
                            .sorted(java.util.Map.Entry.comparingByKey())
                            .forEach(item -> System.out.println("Item " + item.getKey() + " - " + item.getValue()));
                        cicloComercial.comissoes(contratoConsultado, usuarioAutenticado).entrySet().stream()
                            .sorted(java.util.Map.Entry.comparingByKey())
                            .forEach(item -> imprimirComissao("Item " + item.getKey(), item.getValue()));
                        System.out.println("Estado do contrato: " + cicloComercial
                            .estadoContrato(contratoConsultado, usuarioAutenticado)
                            .map(StatusVenda::name).orElse("Sem produto principal definido"));
                        var comissoesImportadas = importacao.consultarComissoes(contratoConsultado, usuarioAutenticado);
                        comissoesImportadas.stream().map(p -> ComissaoImportada.ler(p.proposto()).itemId())
                            .distinct().sorted().forEach(item -> ComissaoImportada.aprovada(
                                comissoesImportadas, contratoConsultado, item).ifPresent(p ->
                                    System.out.println("Item " + item + " | Comissão aprovada: R$ "
                                        + ComissaoImportada.ler(p.proposto()).valor().toPlainString())));
                        importacao.consultarCadastros(contratoConsultado, usuarioAutenticado).forEach(cadastro ->
                            System.out.println("Cadastro importado de " + cadastro.arquivo() + " (" + cadastro.layout()
                                + ") em " + cadastro.dataHora() + " por " + cadastro.perfil() + " #"
                                + cadastro.responsavelId()));
                        var historico = cicloComercial.consultarHistorico(contratoConsultado, usuarioAutenticado);
                        System.out.println("Histórico dos itens:");
                        if (historico.isEmpty()) System.out.println("Nenhuma alteração registrada.");
                        historico.forEach(evento -> System.out.println(evento.dataHora() + " | Item " + evento.itemId()
                            + " | " + (evento.anterior() == null ? "Carga inicial" : evento.anterior()) + " -> " + evento.novo()
                            + " | Responsável " + evento.responsavelId() + " (" + evento.perfil() + ")"
                            + " | Motivo: " + evento.motivo() + " | Origem " + evento.origemId() + " | Grupo " + evento.grupo()));
                        break;
                    case "16":
                        int contratoAlterado = lerInteiro(scanner, "ID do contrato: ");
                        int itemAlterado = lerInteiro(scanner, "ID do item: ");
                        String destino = lerCampo(scanner,
                            "Estado (AGENDADA, INSTALADA, CANCELADA ou CADASTRADA para reativar): ");
                        cicloComercial.transicionar(contratoAlterado, itemAlterado,
                            StatusVenda.valueOf(destino.trim().toUpperCase(java.util.Locale.ROOT)),
                            usuarioAutenticado, lerCampo(scanner, "Motivo: "));
                        System.out.println("Estado atualizado.");
                        break;
                    case "17":
                        exigirAcessoVendas(usuarioAutenticado);
                        int vendedorId = usuarioAutenticado instanceof Vendedor ? usuarioAutenticado.getId()
                            : lerInteiro(scanner, "ID do vendedor: ");
                        MudancaTecnologia mudanca = mudancas.cadastrar(usuarioAutenticado, vendedorId);
                        System.out.println("Mudança de Tecnologia registrada com ID " + mudanca.getId() + ".");
                        break;
                    case "18":
                        List<MudancaTecnologia> relatorio = mudancas.listar(usuarioAutenticado);
                        System.out.println("Mudanças de Tecnologia registradas: " + relatorio.size());
                        ApuradorComissoes apurador = new ApuradorComissoes(comissoes.consultarTabela(usuarioAutenticado));
                        relatorio.forEach(m -> imprimirComissao("Operação " + m.getId() + " - " + m.getStatus(),
                            apurador.apurar(m)));
                        break;
                    case "19":
                        int mudancaId = lerInteiro(scanner, "ID da Mudança de Tecnologia: ");
                        mudancas.cancelar(usuarioAutenticado, mudancaId, lerCampo(scanner, "Motivo: "));
                        System.out.println("Mudança de Tecnologia cancelada.");
                        break;
                    case "20":
                        Usuario operador = autorizacao.exigirContaAtiva(usuarioAutenticado);
                        Path origemImportacao = Path.of(lerCampo(scanner, "Arquivo: ").trim());
                        boolean cargaInicial = operador.podeAprovarAlteracoes() && lerSimNao(scanner,
                            "O arquivo é oficial e contém ITEM_ID e STATUS explícito? Carregar apenas itens sem histórico? (s/n): ");
                        LoteImportacao lote = importacao.importar(origemImportacao, operador, cargaInicial);
                        System.out.println("Contratos novos: " + lote.contratosCadastrados()
                            + " | Estados iniciais: " + lote.estadosIniciais()
                            + " | Vínculos conciliados: " + lote.vinculosConciliados()
                            + " | Divergências encaminhadas: " + lote.solicitacoes().size());
                        lote.pendencias().forEach(pendencia -> System.out.println("Conciliação manual: " + pendencia));
                        lote.cadastros().forEach(cadastro -> System.out.println("Contrato " + cadastro.numero()
                            + " cadastrado com ID " + cadastro.contratoId() + "."));
                        break;
                    case "21":
                        int contratoSolicitado = lerInteiro(scanner, "ID do contrato: ");
                        var campo = SolicitacaoAlteracao.Campo.valueOf(lerCampo(scanner,
                            "Campo (CLIENTE_ID, ATIVO ou REATIVACAO_ITEM): ").trim().toUpperCase(java.util.Locale.ROOT));
                        var solicitacao = importacao.solicitar(contratoSolicitado, campo, lerCampo(scanner,
                            campo == SolicitacaoAlteracao.Campo.REATIVACAO_ITEM ? "ID do item: " : "Valor proposto: "),
                            usuarioAutenticado);
                        System.out.println("Solicitação registrada com ID " + solicitacao.id() + ".");
                        break;
                    case "22":
                        importacao.listar(usuarioAutenticado).forEach(p -> System.out.println("Solicitação " + p.id()
                            + " | Contrato " + p.contratoId() + " | " + descreverPedido(p) + " | " + p.status()
                            + (p.decisao() == null ? "" : " | " + p.decisao().motivo() + " | "
                                + p.decisao().perfil() + " #" + p.decisao().responsavelId()
                                + " em " + p.decisao().decididaEm())));
                        break;
                    case "23":
                        int pedidoId = lerInteiro(scanner, "ID da solicitação: ");
                        boolean aprovacao = lerSimNao(scanner, "Aprovar este campo? (s/n; n recusa): ");
                        var decisao = importacao.revisar(pedidoId, usuarioAutenticado, aprovacao,
                            lerCampo(scanner, "Motivo: "));
                        System.out.println("Decisão registrada: " + decisao.resultado() + ".");
                        break;
                    case "24":
                        servicoUsuarios.exigirAdministrador(usuarioAutenticado);
                        int idExclusao = lerInteiro(scanner, "ID do usuário: ");
                        Usuario usuarioExclusao = servicoUsuarios.listar(usuarioAutenticado).stream()
                            .filter(usuario -> usuario.getId() == idExclusao).findFirst()
                            .orElseThrow(() -> new IllegalArgumentException("Usuário não encontrado."));
                        if (lerSimNao(scanner, "Excluir o usuário " + usuarioExclusao.getLogin() + " da base? (s/n): ")) {
                            servicoUsuarios.excluir(usuarioAutenticado, idExclusao);
                            System.out.println("Usuário excluído.");
                        } else {
                            System.out.println("Exclusão cancelada.");
                        }
                        break;
                    case "25":
                        comissoes.consultarTabela(usuarioAutenticado).linhas().forEach(System.out::println);
                        break;
                    case "26":
                        var grupo = ParametrizacaoComissao.Grupo.valueOf(lerCampo(scanner,
                            "Grupo (VIRTUA, CHIP, TV_COMBO, FONE, ADICIONAL, MUDANCA_TECNOLOGIA): ")
                            .trim().toUpperCase(java.util.Locale.ROOT));
                        String chave = lerCampo(scanner, "Chave (plano, combo como TV+FONE, categoria ou operação): ");
                        String modalidade = lerCampo(scanner, "Modalidade (ex.: COMUM, SOLAR, EMP): ");
                        var baseComissao = lerSimNao(scanner, "Multiplicar pela quantidade? (s/n): ")
                            ? ParametrizacaoComissao.Base.POR_UNIDADE : ParametrizacaoComissao.Base.FIXO;
                        BigDecimal valorComissao = lerDecimal(scanner, "Valor da comissão: ");
                        java.time.LocalDate inicioVigencia = lerData(scanner, "Início da vigência (AAAA-MM-DD): ", false);
                        java.time.LocalDate fimVigencia = lerData(scanner, "Fim da vigência (AAAA-MM-DD, vazio sem fim): ", true);
                        System.out.println("Vigência registrada: " + comissoes.registrarVigencia(usuarioAutenticado,
                            grupo, chave, modalidade, baseComissao, valorComissao, inicioVigencia, fimVigencia));
                        break;
                    case "27":
                        java.time.LocalDate inicioApuracao = lerData(scanner, "Início do período (AAAA-MM-DD): ", false);
                        java.time.LocalDate fimApuracao = lerData(scanner, "Fim do período (AAAA-MM-DD): ", false);
                        var previa = comissoes.previa(usuarioAutenticado, inicioApuracao, fimApuracao);
                        previa.linhas().forEach(Main::imprimirLinhaApurada);
                        previa.pendencias().forEach(p -> System.out.println("Pendência: " + p));
                        System.out.println("Itens a apurar: " + previa.linhas().size() + " | Total: R$ "
                            + previa.total().toPlainString());
                        if (!previa.linhas().isEmpty() && lerSimNao(scanner, "Fechar a apuração? (s/n): ")) {
                            var fechada = comissoes.fechar(usuarioAutenticado, inicioApuracao, fimApuracao);
                            System.out.println("Apuração " + fechada.id() + " fechada com " + fechada.linhas().size()
                                + " item(ns), total R$ " + fechada.totalApurado().toPlainString() + ".");
                        }
                        break;
                    case "28":
                        comissoes.listarApuracoes(usuarioAutenticado).forEach(a -> {
                            System.out.println("Apuração " + a.id() + " | " + a.inicio() + " a " + a.fim()
                                + " | fechada em " + a.fechadaEm() + " por " + a.perfil() + " #" + a.responsavelId()
                                + " | Total R$ " + a.totalApurado().toPlainString());
                            a.linhas().forEach(Main::imprimirLinhaApurada);
                        });
                        break;
                    case "0":
                        System.out.println("Encerrando o sistema...");
                        executando = false;
                        break;
                    default:
                        System.out.println("Opção inválida!");
                }
            } catch (IllegalArgumentException | PersistenciaUsuariosException
                     | PersistenciaVendasException | ProcessamentoException e) {
                System.out.println("Erro: " + e.getMessage());
            } catch (java.util.NoSuchElementException e) {
                executando = false;
            }
        }
        scanner.close();
    }
    private static String descreverPedido(SolicitacaoAlteracao pedido) {
        if (pedido.campo() != SolicitacaoAlteracao.Campo.COMISSAO_ITEM) {
            return pedido.campo() + " | " + pedido.anterior() + " -> " + pedido.proposto();
        }
        ComissaoImportada comissao = ComissaoImportada.ler(pedido.proposto());
        String anterior = pedido.anterior().contains(":")
            ? "R$ " + pedido.anterior().split(":", 2)[1] : "Sem aprovação anterior";
        return "Item " + comissao.itemId() + " | Comissão anterior: " + anterior + " | Importada: R$ "
            + comissao.valor().toPlainString()
            + (comissao.mensalidade() == null ? "" : " | Mensalidade informada: R$ " + comissao.mensalidade())
            + " | Origem: " + comissao.arquivo();
    }

    private static void imprimirLinhaApurada(ApuracaoFechada.Linha linha) {
        System.out.println("  " + linha.tipo() + " " + linha.operacaoId()
            + (linha.itemId() == null ? "" : " item " + linha.itemId()) + " | vendedor " + linha.vendedorId()
            + " | " + linha.descricao() + " | R$ " + linha.apurada().toPlainString());
    }

    private static java.time.LocalDate lerData(Scanner scanner, String mensagem, boolean opcional) {
        String valor = lerCampo(scanner, mensagem).trim();
        if (opcional && valor.isEmpty()) return null;
        try {
            return java.time.LocalDate.parse(valor);
        } catch (java.time.format.DateTimeParseException e) {
            throw new IllegalArgumentException("Informe a data no formato AAAA-MM-DD.");
        }
    }

    private static void imprimirComissao(String rotulo, ApuradorComissoes.Resultado resultado) {
        System.out.println(rotulo + " | Calculada: "
            + resultado.calculada().map(valor -> "R$ " + valor.toPlainString()).orElse("Sem regra confirmada")
            + " | Elegível: "
            + resultado.elegivel().map(valor -> "R$ " + valor.toPlainString()).orElse("Indisponível")
            + resultado.aprovada().map(valor -> " | Aprovada: R$ " + valor.toPlainString()).orElse("")
            + " | Prevalece: " + resultado.fonte());
    }

    private static String lerCampo(Scanner scanner, String mensagem) {
        System.out.print(mensagem);
        return scanner.nextLine();
    }

    private static String lerSenha(Scanner scanner, String mensagem) {
        java.io.Console console = System.console();
        if (console != null) {
            char[] senha = console.readPassword(mensagem);
            if (senha == null) return "";
            try {
                return new String(senha);
            } finally {
                Arrays.fill(senha, '\0');
            }
        }
        return lerCampo(scanner, mensagem);
    }

    private static void registrarVenda(Scanner scanner, ServicoVendas servico, Usuario usuario) {
        List<Cliente> clientes = servico.listarClientesAtivos(usuario);
        if (clientes.isEmpty()) {
            throw new IllegalArgumentException("Cadastre um cliente antes de registrar uma venda.");
        }
        List<Produto> produtos = servico.listarProdutosAtivos(usuario);
        if (produtos.isEmpty()) {
            throw new IllegalArgumentException("Não há produtos ativos cadastrados.");
        }
        String empresa = lerCampo(scanner, "Empresa da venda (VNA/RDT): ")
            .trim().toUpperCase(java.util.Locale.ROOT);
        boolean nova = lerSimNao(scanner, "A venda é nova? (s/n): ");
        listarClientes(clientes);
        int clienteId = lerInteiro(scanner, "ID do cliente: ");
        String numeroContrato = lerCampo(scanner, "Número do contrato (vazio para venda avulsa): ");
        String empresaContrato = numeroContrato.isBlank() ? ""
            : lerCampo(scanner, "Código da empresa do contrato (vazio para contrato antigo): ");
        System.out.println("Produtos disponíveis:");
        for (Produto produto : produtos) {
            System.out.println(produto.getId() + " - " + produto.getNome()
                + " (" + produto.getCodigo() + ") R$ " + produto.getPreco().toPlainString()
                + (produto.getUnidade() == null ? "" : " / " + produto.getUnidade()));
        }
        List<ServicoVendas.ItemSolicitado> itens = new ArrayList<>();
        while (true) {
            int produtoId = lerInteiro(scanner, "ID do produto (0 para finalizar itens): ", true);
            if (produtoId == 0) break;
            itens.add(new ServicoVendas.ItemSolicitado(produtoId,
                lerDecimal(scanner, "Quantidade: ")));
        }
        Venda venda = servico.criarRascunho(usuario, clienteId, empresaContrato.isBlank() ? null : empresaContrato,
            numeroContrato, itens, empresa, nova);
        System.out.println("Venda " + venda.getId()
            + " salva em rascunho. Será exportada para vendas.xlsx ao confirmar pela opção 10.");
    }

    private static void listarClientes(List<Cliente> clientes) {
        System.out.println("Clientes disponíveis:");
        if (clientes.isEmpty()) {
            System.out.println("Nenhum cliente cadastrado.");
            return;
        }
        for (Cliente cliente : clientes) {
            System.out.println(cliente.getId() + " - " + cliente.getNome()
                + " (" + cliente.getIdentificacao() + ")");
        }
    }

    private static void listarVendas(List<Venda> vendas) {
        if (vendas.isEmpty()) {
            System.out.println("Nenhuma venda encontrada.");
            return;
        }
        long contratos = vendas.stream().map(Venda::getContratoId).filter(java.util.Objects::nonNull)
            .distinct().count();
        int itens = vendas.stream().mapToInt(venda -> venda.getItens().size()).sum();
        System.out.println("Vendas: " + vendas.size() + " | Contratos vinculados: " + contratos + " | Itens: " + itens);
        for (Venda venda : vendas) {
            System.out.println("Venda " + venda.getId() + " - " + venda.getEstado()
                + " - cliente " + venda.getClienteId() + " - " + venda.getItens().size()
                + " item(ns) - total R$ " + venda.getTotal().toPlainString());
        }
    }

    private static int lerInteiro(Scanner scanner, String mensagem) {
        return lerInteiro(scanner, mensagem, false);
    }

    private static int lerInteiro(Scanner scanner, String mensagem, boolean permitirZero) {
        String valor = lerCampo(scanner, mensagem).trim();
        try {
            int inteiro = Integer.parseInt(valor);
            if (inteiro < (permitirZero ? 0 : 1)) {
                throw new NumberFormatException();
            }
            return inteiro;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(permitirZero
                ? "Informe um ID inteiro não negativo." : "Informe um ID inteiro positivo.");
        }
    }

    private static BigDecimal lerDecimal(Scanner scanner, String mensagem) {
        String valor = lerCampo(scanner, mensagem).trim().replace(',', '.');
        try {
            return new BigDecimal(valor);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Informe um valor numérico válido.");
        }
    }

    private static boolean lerSimNao(Scanner scanner, String mensagem) {
        String resposta = lerCampo(scanner, mensagem).trim();
        if (resposta.equalsIgnoreCase("s") || resposta.equalsIgnoreCase("sim")) return true;
        if (resposta.equalsIgnoreCase("n") || resposta.equalsIgnoreCase("nao")
                || resposta.equalsIgnoreCase("não")) return false;
        throw new IllegalArgumentException("Responda s ou n.");
    }

    private static void exigirAcessoVendas(Usuario usuario) {
        if (!(usuario instanceof Vendedor) && !(usuario instanceof Administrador)) {
            throw new IllegalArgumentException("Faça login como vendedor ou administrador.");
        }
    }

    private static void exigirAdministrador(Usuario usuario) {
        if (!(usuario instanceof Administrador)) {
            throw new IllegalArgumentException("Apenas um administrador pode cadastrar produtos.");
        }
    }
}
