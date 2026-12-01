import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;
import lp2.processamento.PlanilhasIO;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import static org.apache.poi.ss.usermodel.Row.MissingCellPolicy.CREATE_NULL_AS_BLANK;

public final class RepositorioVendasExcel {
    private static final String CLIENTES = "CLIENTES";
    private static final String PRODUTOS = "PRODUTOS";
    private static final String CONTRATOS = "CONTRATOS";
    private static final String VENDAS = "VENDAS";
    private static final String ITENS = "ITENS_VENDA";
    private static final String METADADOS_EXPORTACAO = "METADADOS_EXPORTACAO";
    private static final List<String> COLUNAS_CLIENTES =
        List.of("ID", "IDENTIFICACAO", "NOME", "ATIVO");
    private static final List<String> COLUNAS_PRODUTOS =
        List.of("ID", "CODIGO", "NOME", "CATEGORIA", "PRECO", "UNIDADE", "PERMITE_FRACAO", "ATIVO");
    private static final List<String> COLUNAS_CONTRATOS =
        List.of("ID", "NUMERO", "EMPRESA_ID", "CLIENTE_ID", "ATIVO");
    private static final List<String> COLUNAS_CONTRATOS_ANTIGAS =
        List.of("ID", "NUMERO", "CLIENTE_ID", "ATIVO");
    private static final List<String> COLUNAS_VENDAS =
        List.of("ID", "CLIENTE_ID", "VENDEDOR_ID", "CONTRATO_ID", "CRIADA_EM",
            "CONFIRMADA_EM", "ESTADO", "TOTAL");
    private static final List<String> COLUNAS_METADADOS_EXPORTACAO =
        List.of("VENDA_ID", "EMPRESA", "TIPO_VENDA");
    private static final List<String> COLUNAS_ITENS_ANTIGAS =
        List.of("ID", "VENDA_ID", "PRODUTO_ID", "QUANTIDADE", "CODIGO_PRODUTO",
            "NOME_PRODUTO", "CATEGORIA", "UNIDADE", "PRECO_UNITARIO", "SUBTOTAL");
    private static final int COLUNA_STATUS_ITEM = COLUNAS_ITENS_ANTIGAS.size();
    private static final int COLUNA_COMISSAO_ITEM = COLUNA_STATUS_ITEM + 1;
    private static final List<String> COLUNAS_ITENS = Stream.concat(
        COLUNAS_ITENS_ANTIGAS.stream(), Stream.of("STATUS", "COMISSAO")).toList();

    private final Path arquivo;

    public RepositorioVendasExcel(Path arquivo) {
        if (arquivo == null) {
            throw new IllegalArgumentException("O caminho da base comercial é obrigatório.");
        }
        this.arquivo = arquivo.toAbsolutePath().normalize();
    }

    boolean possuiVinculoUsuario(int usuarioId) {
        return ler("vínculos do usuário", planilha -> {
            validarAbasComerciais(planilha);
            for (Sheet aba : planilha) {
                int[] colunas = switch (aba.getSheetName()) {
                    case VENDAS -> new int[] {2};
                    case REVISOES -> new int[] {2, 8};
                    case HISTORICO -> new int[] {7};
                    case MUDANCAS -> new int[] {1, 4};
                    case CADASTROS_IMPORTADOS -> new int[] {6};
                    case VINCULOS_ITENS -> new int[] {5};
                    case APURACOES -> new int[] {4, 9};
                    case PAGAMENTOS -> new int[] {4, 7};
                    default -> new int[0];
                };
                if (colunas.length == 0) continue;
                for (Row linha : registros(aba)) {
                    for (int coluna : colunas) {
                        String campo = aba.getRow(0).getCell(coluna).getStringCellValue();
                        if (Integer.valueOf(usuarioId).equals(lerInteiroOpcional(linha, coluna, campo))) {
                            return true;
                        }
                    }
                }
            }
            return false;
        });
    }

    public List<Cliente> listarClientes() {
        return ler("clientes", workbook -> {
            validarAbasComerciais(workbook);
            return lerClientes(workbook);
        });
    }

    public List<Produto> listarProdutos() {
        return ler("produtos", workbook -> {
            validarAbasComerciais(workbook);
            return lerProdutos(workbook);
        });
    }

    public List<Contrato> listarContratos() {
        return ler("contratos", workbook -> {
            validarAbasComerciais(workbook);
            return lerContratos(workbook);
        });
    }

    public List<Venda> listarVendas() {
        return ler("vendas", workbook -> {
            validarAbasComerciais(workbook);
            return lerVendas(workbook);
        });
    }

    public int proximoIdCliente() {
        return proximoId(listarClientes().stream().mapToInt(Cliente::getId).max().orElse(0));
    }

    public int proximoIdProduto() {
        return proximoId(listarProdutos().stream().mapToInt(Produto::getId).max().orElse(0));
    }

    public int proximoIdContrato() {
        return proximoId(listarContratos().stream().mapToInt(Contrato::getId).max().orElse(0));
    }

    public int proximoIdVenda() {
        return proximoId(listarVendas().stream().mapToInt(Venda::getId).max().orElse(0));
    }

    public int proximoIdItem() {
        return ler("itens", workbook -> {
            validarAbasComerciais(workbook);
            Sheet sheet = workbook.getSheet(ITENS);
            if (sheet == null) return 1;
            validarCabecalhoItens(sheet);
            int maior = 0;
            for (Row row : sheet) {
                if (row.getRowNum() > 0 && !linhaVazia(row)) {
                    maior = Math.max(maior, lerInteiro(row, 0, "ID do item"));
                }
            }
            return proximoId(maior);
        });
    }

    public void salvar(Cliente cliente) {
        if (cliente == null) throw new IllegalArgumentException("O cliente é obrigatório.");
        alterar("salvar cliente", workbook -> {
            List<Cliente> existentes = lerClientes(workbook);
            for (Cliente existente : existentes) {
                if (existente.getId() != cliente.getId()
                        && existente.getIdentificacao().equalsIgnoreCase(cliente.getIdentificacao())) {
                    throw new IllegalArgumentException("A identificação do cliente já está cadastrada.");
                }
            }
            Sheet sheet = obterAba(workbook, CLIENTES, COLUNAS_CLIENTES);
            escreverRegistro(sheet, cliente.getId(), new Object[] {
                cliente.getId(), cliente.getIdentificacao(), cliente.getNome(), cliente.isAtivo()
            });
        });
    }

    public void salvar(Produto produto) {
        if (produto == null) throw new IllegalArgumentException("O produto é obrigatório.");
        alterar("salvar produto", workbook -> {
            for (Produto existente : lerProdutos(workbook)) {
                if (existente.getId() != produto.getId()
                        && existente.getCodigo().equalsIgnoreCase(produto.getCodigo())) {
                    throw new IllegalArgumentException("O código do produto já está cadastrado.");
                }
            }
            Sheet sheet = obterAba(workbook, PRODUTOS, COLUNAS_PRODUTOS);
            escreverRegistro(sheet, produto.getId(), new Object[] {
                produto.getId(), produto.getCodigo(), produto.getNome(), produto.getCategoria(),
                produto.getPreco().toPlainString(), textoOuVazio(produto.getUnidade()),
                produto.isPermiteFracao(), produto.isAtivo()
            });
        });
    }

    public void salvar(Contrato contrato) {
        if (contrato == null) throw new IllegalArgumentException("O contrato é obrigatório.");
        alterar("salvar contrato", workbook -> salvarContrato(workbook, contrato));
    }

    private void salvarContrato(Workbook workbook, Contrato contrato) {
        for (Contrato existente : lerContratos(workbook)) {
            if (existente.getId() != contrato.getId()
                    && existente.chaveGlobal().equals(contrato.chaveGlobal())) {
                throw new IllegalArgumentException("O número do contrato já existe. Encaminhe o conflito para revisão.");
            }
        }
        Sheet anterior = workbook.getSheet(CONTRATOS);
        if (anterior != null && temCabecalhoAntigoDeContratos(anterior)) {
            anterior.shiftColumns(2, 3, 1);
            anterior.getRow(0).createCell(2).setCellValue("EMPRESA_ID");
        }
        Sheet sheet = obterAba(workbook, CONTRATOS, COLUNAS_CONTRATOS);
        escreverRegistro(sheet, contrato.getId(), new Object[] {
            contrato.getId(), contrato.getNumero(), contrato.getEmpresaId(),
            contrato.getClienteId(), contrato.isAtivo()
        });
    }

    public void salvar(Venda venda) {
        if (venda == null) throw new IllegalArgumentException("A venda é obrigatória.");
        alterar("salvar venda", workbook -> salvarVenda(workbook, venda));
    }

    public void salvar(Venda venda, DadosVendaExportacao metadados) {
        if (venda == null) throw new IllegalArgumentException("A venda é obrigatória.");
        if (metadados == null) throw new IllegalArgumentException("Os dados de exportação são obrigatórios.");
        if (venda.getEstado() != EstadoVenda.RASCUNHO) {
            throw new IllegalArgumentException("Os dados de exportação devem ser definidos no rascunho.");
        }
        alterar("salvar venda", workbook -> {
            salvarVenda(workbook, venda);
            Sheet sheet = obterAba(workbook, METADADOS_EXPORTACAO, COLUNAS_METADADOS_EXPORTACAO);
            escreverRegistro(sheet, venda.getId(), new Object[] {
                venda.getId(), metadados.empresa(), metadados.tipoVenda()
            });
        });
    }

    public Map<Integer, DadosVendaExportacao> listarMetadadosExportacao() {
        return ler("metadados de exportação", workbook -> {
            validarAbasComerciais(workbook);
            return lerMetadadosExportacao(workbook);
        });
    }

    private void salvarVenda(Workbook workbook, Venda venda) {
        List<Cliente> clientes = lerClientes(workbook);
        Cliente cliente = localizar(clientes, venda.getClienteId(), Cliente::getId);
        if (cliente == null) {
            throw new IllegalArgumentException("O cliente da venda não está cadastrado.");
        }
        List<Contrato> contratos = lerContratos(workbook);
        if (venda.getContratoId() != null) {
            Contrato contrato = localizar(contratos, venda.getContratoId(), Contrato::getId);
            if (contrato == null) throw new IllegalArgumentException("O contrato da venda não está cadastrado.");
            if (contrato.getClienteId() != cliente.getId()) {
                throw new IllegalArgumentException("O contrato pertence a outro cliente.");
            }
        }
        Map<Integer, Produto> produtos = new LinkedHashMap<>();
        for (Produto produto : lerProdutos(workbook)) produtos.put(produto.getId(), produto);
        for (ItemVenda item : venda.getItens()) {
            if (!produtos.containsKey(item.getProdutoId())) {
                throw new IllegalArgumentException("Produto do item não está cadastrado: "
                    + item.getProdutoId());
            }
        }
        List<Venda> vendasExistentes = lerVendas(workbook);
        Set<Integer> idsDaVenda = new HashSet<>();
        venda.getItens().forEach(item -> idsDaVenda.add(item.getId()));
        boolean itemDeOutraVenda = vendasExistentes.stream().filter(v -> v.getId() != venda.getId())
            .flatMap(v -> v.getItens().stream()).anyMatch(item -> idsDaVenda.contains(item.getId()));
        if (itemDeOutraVenda) {
            throw new IllegalArgumentException("O ID do item pertence a outra venda.");
        }
        Venda anterior = localizar(vendasExistentes, venda.getId(), Venda::getId);
        if (anterior != null) {
            if (anterior.getEstado() == EstadoVenda.CONFIRMADA) {
                throw new IllegalArgumentException("Venda confirmada não pode ser sobrescrita.");
            }
            if (anterior.getClienteId() != venda.getClienteId()
                    || anterior.getVendedorId() != venda.getVendedorId()
                    || !Objects.equals(anterior.getContratoId(), venda.getContratoId())
                    || !anterior.getCriadaEm().equals(venda.getCriadaEm())) {
                throw new IllegalArgumentException("A identidade do rascunho não pode ser alterada.");
            }
        }
        Sheet vendas = obterAba(workbook, VENDAS, COLUNAS_VENDAS);
        escreverRegistro(vendas, venda.getId(), new Object[] {
            venda.getId(), venda.getClienteId(), venda.getVendedorId(),
            venda.getContratoId() == null ? "" : venda.getContratoId(),
            venda.getCriadaEm().toString(),
            venda.getConfirmadaEm() == null ? "" : venda.getConfirmadaEm().toString(),
            venda.getEstado().name(), venda.getTotal().toPlainString()
        });

        Sheet itens = prepararAbaItens(workbook);
        removerItensDaVenda(itens, venda.getId());
        for (ItemVenda item : venda.getItens()) {
            escreverRegistro(itens, item.getId(), new Object[] {
                item.getId(), venda.getId(), item.getProdutoId(),
                item.getQuantidade().toPlainString(), textoOuVazio(item.getCodigoProduto()),
                textoOuVazio(item.getNomeProduto()), textoOuVazio(item.getCategoria()),
                textoOuVazio(item.getUnidade()), decimalOuVazio(item.getPrecoUnitario()),
                decimalOuVazio(item.getSubtotal()), item.getStatus().name(),
                decimalOuVazio(item.getComissao())
            });
        }
    }

    private List<Cliente> lerClientes(Workbook workbook) {
        Sheet sheet = workbook.getSheet(CLIENTES);
        if (sheet == null) return List.of();
        validarCabecalho(sheet, COLUNAS_CLIENTES);
        List<Cliente> resultado = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        Set<String> identificacoes = new HashSet<>();
        for (Row row : registros(sheet)) {
            int id = lerInteiro(row, 0, "ID do cliente");
            String identificacao = lerTexto(row, 1, "IDENTIFICACAO");
            Cliente cliente = new Cliente(id, identificacao, lerTexto(row, 2, "NOME"),
                lerBooleano(row, 3, "ATIVO"));
            if (!ids.add(id) || !identificacoes.add(identificacao.toLowerCase(Locale.ROOT))) {
                throw registroInvalido(sheet, row, "ID ou identificação de cliente duplicados");
            }
            resultado.add(cliente);
        }
        return resultado;
    }

    private List<Produto> lerProdutos(Workbook workbook) {
        Sheet sheet = workbook.getSheet(PRODUTOS);
        if (sheet == null) return List.of();
        validarCabecalho(sheet, COLUNAS_PRODUTOS);
        List<Produto> resultado = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        Set<String> codigos = new HashSet<>();
        for (Row row : registros(sheet)) {
            int id = lerInteiro(row, 0, "ID do produto");
            String codigo = lerTexto(row, 1, "CODIGO");
            Produto produto = new Produto(id, codigo, lerTexto(row, 2, "NOME"),
                lerTexto(row, 3, "CATEGORIA"), lerDecimal(row, 4, "PRECO"),
                lerTexto(row, 5, "UNIDADE"), lerBooleano(row, 6, "PERMITE_FRACAO"),
                lerBooleano(row, 7, "ATIVO"));
            if (!ids.add(id) || !codigos.add(codigo.toLowerCase(Locale.ROOT))) {
                throw registroInvalido(sheet, row, "ID ou código de produto duplicados");
            }
            resultado.add(produto);
        }
        return resultado;
    }

    private List<Contrato> lerContratos(Workbook workbook) {
        Sheet sheet = workbook.getSheet(CONTRATOS);
        if (sheet == null) return List.of();
        boolean antigo = temCabecalhoAntigoDeContratos(sheet);
        if (!antigo) validarCabecalho(sheet, COLUNAS_CONTRATOS);
        List<Contrato> resultado = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        Set<Contrato.Chave> chaves = new HashSet<>();
        var formatador = new org.apache.poi.ss.usermodel.DataFormatter(Locale.ROOT);
        for (Row row : registros(sheet)) {
            int id = lerInteiro(row, 0, "ID do contrato");
            Cell celula = row.getCell(1);
            String numero = celula != null && celula.getCellType() == CellType.NUMERIC
                ? lp2.processamento.NormalizadorContrato.normalizarCelula(celula, formatador)
                : lerTexto(row, 1, "NUMERO");
            String empresaId = antigo ? "" : lerTexto(row, 2, "EMPRESA_ID");
            int colunaCliente = antigo ? 2 : 3;
            Contrato contrato = Contrato.restaurar(id, empresaId, numero,
                lerInteiro(row, colunaCliente, "CLIENTE_ID"),
                lerBooleano(row, colunaCliente + 1, "ATIVO"));
            if (!ids.add(id) || !chaves.add(contrato.chave())) {
                throw registroInvalido(sheet, row, "ID ou combinação de empresa e número duplicados");
            }
            resultado.add(contrato);
        }
        return resultado;
    }

    private static boolean temCabecalhoAntigoDeContratos(Sheet sheet) {
        Row header = sheet.getRow(0);
        if (header == null || header.getLastCellNum() != COLUNAS_CONTRATOS_ANTIGAS.size()) {
            return false;
        }
        validarCabecalho(sheet, COLUNAS_CONTRATOS_ANTIGAS);
        return true;
    }

    private List<Venda> lerVendas(Workbook workbook) {
        Sheet salesSheet = workbook.getSheet(VENDAS);
        if (salesSheet == null) {
            if (!lerItens(workbook).isEmpty()) {
                throw new PersistenciaVendasException("Há itens vinculados a vendas inexistentes na aba "
                    + ITENS + ".");
            }
            return List.of();
        }
        validarCabecalho(salesSheet, COLUNAS_VENDAS);
        Map<Integer, List<ItemVenda>> itensPorVenda = lerItens(workbook);
        List<Venda> resultado = new ArrayList<>();
        Set<Integer> ids = new HashSet<>();
        for (Row row : registros(salesSheet)) {
            int id = lerInteiro(row, 0, "ID da venda");
            int clienteId = lerInteiro(row, 1, "CLIENTE_ID");
            int vendedorId = lerInteiro(row, 2, "VENDEDOR_ID");
            Integer contratoId = lerInteiroOpcional(row, 3, "CONTRATO_ID");
            java.time.LocalDateTime criadaEm = data(row, 4, "CRIADA_EM");
            String confirmadaTexto = lerTexto(row, 5, "CONFIRMADA_EM");
            java.time.LocalDateTime confirmadaEm = confirmadaTexto.isEmpty()
                ? null : data(row, 5, "CONFIRMADA_EM");
            EstadoVenda estado;
            try {
                estado = EstadoVenda.valueOf(lerTexto(row, 6, "ESTADO"));
            } catch (IllegalArgumentException e) {
                throw registroInvalido(salesSheet, row, "estado de venda desconhecido");
            }
            BigDecimal total = lerDecimal(row, 7, "TOTAL");
            List<ItemVenda> itens = itensPorVenda.remove(id);
            if (itens == null) itens = List.of();
            if (!ids.add(id)) throw registroInvalido(salesSheet, row, "ID de venda duplicado");
            resultado.add(Venda.restaurar(id, clienteId, vendedorId, contratoId, criadaEm,
                confirmadaEm, estado, itens, total));
        }
        if (!itensPorVenda.isEmpty()) {
            throw new PersistenciaVendasException("Há itens vinculados a vendas inexistentes na aba " + ITENS + ".");
        }
        return resultado;
    }

    private Map<Integer, DadosVendaExportacao> lerMetadadosExportacao(Workbook workbook) {
        Sheet sheet = workbook.getSheet(METADADOS_EXPORTACAO);
        if (sheet == null) return Map.of();
        validarCabecalho(sheet, COLUNAS_METADADOS_EXPORTACAO);
        Map<Integer, DadosVendaExportacao> resultado = new LinkedHashMap<>();
        for (Row row : registros(sheet)) {
            int vendaId = lerInteiro(row, 0, "VENDA_ID");
            try {
                DadosVendaExportacao metadados = new DadosVendaExportacao(
                    lerTexto(row, 1, "EMPRESA"), lerTexto(row, 2, "TIPO_VENDA"));
                if (resultado.putIfAbsent(vendaId, metadados) != null) {
                    throw registroInvalido(sheet, row, "VENDA_ID duplicado");
                }
            } catch (IllegalArgumentException e) {
                throw registroInvalido(sheet, row, "empresa ou tipo de venda inválido", e);
            }
        }
        return resultado;
    }

    private Map<Integer, List<ItemVenda>> lerItens(Workbook workbook) {
        Sheet sheet = workbook.getSheet(ITENS);
        if (sheet == null) return new LinkedHashMap<>();
        boolean antiga = validarCabecalhoItens(sheet);
        Map<Integer, List<ItemVenda>> resultado = new LinkedHashMap<>();
        Set<Integer> ids = new HashSet<>();
        for (Row row : registros(sheet)) {
            int itemId = lerInteiro(row, 0, "ID do item");
            int vendaId = lerInteiro(row, 1, "VENDA_ID");
            int produtoId = lerInteiro(row, 2, "PRODUTO_ID");
            BigDecimal quantidade = lerDecimal(row, 3, "QUANTIDADE");
            String codigo = lerTexto(row, 4, "CODIGO_PRODUTO");
            String nome = lerTexto(row, 5, "NOME_PRODUTO");
            String categoria = lerTexto(row, 6, "CATEGORIA");
            String unidade = lerTexto(row, 7, "UNIDADE");
            String precoTexto = lerTexto(row, 8, "PRECO_UNITARIO");
            String subtotalTexto = lerTexto(row, 9, "SUBTOTAL");
            BigDecimal preco = precoTexto.isEmpty() ? null : decimal(precoTexto, row, "PRECO_UNITARIO");
            BigDecimal subtotal = subtotalTexto.isEmpty() ? null : decimal(subtotalTexto, row, "SUBTOTAL");
            if ((preco == null) != (subtotal == null)
                    || (preco == null) != codigo.isEmpty()
                    || (preco == null) != nome.isEmpty()
                    || (preco == null) != categoria.isEmpty()) {
                throw registroInvalido(sheet, row, "fotografia comercial incompleta");
            }
            if (!ids.add(itemId)) throw registroInvalido(sheet, row, "ID de item duplicado");
            resultado.computeIfAbsent(vendaId, ignorado -> new ArrayList<>()).add(
                ItemVenda.restaurar(itemId, produtoId, quantidade,
                    preco == null ? null : codigo, preco == null ? null : nome,
                    preco == null ? null : categoria, preco == null ? null : unidade,
                    preco, subtotal, antiga ? StatusVenda.CADASTRADA : lerStatusItem(row),
                    antiga ? null : lerComissaoItem(row)));
        }
        return resultado;
    }

    private static final String REVISOES = "REVISOES_CONTRATOS";
    private static final List<String> COLUNAS_REVISOES = List.of("id", "contrato_id", "solicitante_id",
        "perfil", "criada_em", "campo", "anterior", "proposto", "revisor_id", "perfil_revisor",
        "decidida_em", "resultado", "motivo");

    List<SolicitacaoAlteracao> listarSolicitacoes() {
        return ler("solicitações", this::lerSolicitacoes);
    }

    void gravarRevisoes(List<Contrato> contratos, List<SolicitacaoAlteracao> solicitacoes) {
        gravarRevisoes(contratos, solicitacoes, List.of());
    }

    void gravarRevisoes(List<Contrato> contratos, List<SolicitacaoAlteracao> solicitacoes,
                        List<RegistroHistorico> eventos) {
        gravarImportacao(contratos, solicitacoes, eventos, List.of(), Map.of());
    }

    void gravarImportacao(List<Contrato> contratos, List<SolicitacaoAlteracao> solicitacoes,
                          List<RegistroHistorico> eventos, List<RegistroCadastroImportado> cadastros,
                          Map<Integer, String> origens) {
        if (contratos.isEmpty() && solicitacoes.isEmpty() && eventos.isEmpty() && origens.isEmpty()) return;
        alterar("gravar revisão de contratos", workbook -> {
            contratos.forEach(contrato -> salvarContrato(workbook, contrato));
            escreverHistorico(workbook, eventos);
            if (!origens.isEmpty()) {
                Map<Integer, String> existentes = lerOrigensContratos(workbook);
                Sheet aba = obterAba(workbook, ORIGENS, COLUNAS_ORIGENS);
                origens.forEach((id, empresa) -> {
                    if (existentes.containsKey(id)) throw new IllegalArgumentException("Origem já registrada.");
                    escreverRegistro(aba, id, new Object[] {id, empresa});
                });
            }
            if (!cadastros.isEmpty()) {
                Sheet aba = obterAba(workbook, CADASTROS_IMPORTADOS, COLUNAS_CADASTROS_IMPORTADOS);
                for (RegistroCadastroImportado cadastro : cadastros) {
                    escreverRegistro(aba, cadastro.contratoId(), new Object[] {
                        cadastro.contratoId(), cadastro.numero(), cadastro.clienteId(), cadastro.ativo(),
                        cadastro.arquivo(), cadastro.layout(), cadastro.responsavelId(), cadastro.perfil(),
                        cadastro.dataHora().toString()
                    });
                }
            }
            if (solicitacoes.isEmpty()) return;
            Sheet aba = obterAba(workbook, REVISOES, COLUNAS_REVISOES);
            for (SolicitacaoAlteracao pedido : solicitacoes) {
                DecisaoAlteracao d = pedido.decisao();
                escreverRegistro(aba, pedido.id(), new Object[] {
                    pedido.id(), pedido.contratoId(), pedido.solicitanteId(), pedido.perfil(),
                    pedido.criadaEm().toString(), pedido.campo().name(), pedido.anterior(), pedido.proposto(),
                    d == null ? "" : d.responsavelId(), d == null ? "" : d.perfil(),
                    d == null ? "" : d.decididaEm().toString(), pedido.status().name(), d == null ? "" : d.motivo()
                });
            }
        });
    }

    private static final String APURACOES = "APURACOES_FECHADAS";
    private static final List<String> COLUNAS_APURACOES = List.of("apuracao_id", "inicio", "fim", "fechada_em",
        "responsavel_id", "perfil", "tipo", "operacao_id", "item_id", "vendedor_id", "descricao",
        "calculada", "elegivel", "apurada");

    List<ApuracaoFechada> listarApuracoesFechadas() {
        return ler("apurações fechadas", this::lerApuracoesFechadas);
    }

    void registrarApuracaoFechada(ApuracaoFechada apuracao) {
        java.util.Objects.requireNonNull(apuracao);
        alterar("registrar apuração fechada", workbook -> {
            List<ApuracaoFechada> anteriores = lerApuracoesFechadas(workbook);
            if (anteriores.stream().anyMatch(a -> a.id().equals(apuracao.id()))) {
                throw new PersistenciaVendasException("A apuração fechada já existe.");
            }
            Set<List<Object>> apurados = new HashSet<>();
            anteriores.forEach(a -> a.linhas().forEach(l -> apurados.add(ApuracaoFechada.chave(l))));
            for (ApuracaoFechada.Linha linha : apuracao.linhas()) {
                if (apurados.contains(ApuracaoFechada.chave(linha))) {
                    throw new PersistenciaVendasException("Operação " + linha.operacaoId()
                        + (linha.itemId() == null ? "" : " item " + linha.itemId()) + " já consta em outra apuração fechada.");
                }
            }
            Sheet aba = obterAba(workbook, APURACOES, COLUNAS_APURACOES);
            for (ApuracaoFechada.Linha linha : apuracao.linhas()) {
                Row row = aba.createRow(aba.getLastRowNum() + 1);
                row.createCell(0).setCellValue(apuracao.id().toString());
                row.createCell(1).setCellValue(apuracao.inicio().toString());
                row.createCell(2).setCellValue(apuracao.fim().toString());
                row.createCell(3).setCellValue(apuracao.fechadaEm().toString());
                row.createCell(4).setCellValue(apuracao.responsavelId());
                row.createCell(5).setCellValue(apuracao.perfil());
                row.createCell(6).setCellValue(linha.tipo().name());
                row.createCell(7).setCellValue(linha.operacaoId());
                if (linha.itemId() != null) row.createCell(8).setCellValue(linha.itemId());
                row.createCell(9).setCellValue(linha.vendedorId());
                row.createCell(10).setCellValue(linha.descricao());
                row.createCell(11).setCellValue(decimalOuVazio(linha.calculada()));
                row.createCell(12).setCellValue(decimalOuVazio(linha.elegivel()));
                row.createCell(13).setCellValue(linha.apurada().toPlainString());
            }
        });
    }

    private record DadosApuracao(java.time.LocalDate inicio, java.time.LocalDate fim,
                                java.time.LocalDateTime fechadaEm, int responsavelId, String perfil) {}

    private List<ApuracaoFechada> lerApuracoesFechadas(Workbook workbook) {
        Sheet aba = workbook.getSheet(APURACOES);
        if (aba == null) return List.of();
        validarCabecalho(aba, COLUNAS_APURACOES);
        Map<java.util.UUID, DadosApuracao> dados = new LinkedHashMap<>();
        Map<java.util.UUID, List<ApuracaoFechada.Linha>> linhas = new LinkedHashMap<>();
        for (Row row : registros(aba)) {
            var id = java.util.UUID.fromString(lerTexto(row, 0, "apuracao_id"));
            var cabecalho = new DadosApuracao(java.time.LocalDate.parse(lerTexto(row, 1, "inicio")),
                java.time.LocalDate.parse(lerTexto(row, 2, "fim")), data(row, 3, "fechada_em"),
                lerInteiro(row, 4, "responsavel_id"), lerTexto(row, 5, "perfil"));
            DadosApuracao anterior = dados.putIfAbsent(id, cabecalho);
            if (anterior != null && !anterior.equals(cabecalho)) {
                throw registroInvalido(aba, row, "Dados inconsistentes para a apuração fechada.");
            }
            linhas.computeIfAbsent(id, chave -> new ArrayList<>()).add(new ApuracaoFechada.Linha(
                ApuracaoFechada.Tipo.valueOf(lerTexto(row, 6, "tipo")), lerInteiro(row, 7, "operacao_id"),
                lerInteiroOpcional(row, 8, "item_id"), lerInteiro(row, 9, "vendedor_id"),
                lerTexto(row, 10, "descricao"), lerDecimalOpcional(row, 11, "calculada"),
                lerDecimalOpcional(row, 12, "elegivel"), lerDecimal(row, 13, "apurada")));
        }
        return dados.entrySet().stream().map(e -> new ApuracaoFechada(e.getKey(), e.getValue().inicio(),
            e.getValue().fim(), e.getValue().fechadaEm(), e.getValue().responsavelId(), e.getValue().perfil(),
            linhas.get(e.getKey()))).toList();
    }

    private static BigDecimal lerDecimalOpcional(Row row, int coluna, String campo) {
        String valor = lerTexto(row, coluna, campo);
        return valor.isEmpty() ? null : decimal(valor, row, campo);
    }

    private static final String TABELA_COMISSOES = "TABELA_COMISSOES";
    private static final List<String> COLUNAS_TABELA_COMISSOES = List.of("id", "grupo", "chave", "modalidade",
        "base", "valor", "inicio", "fim");

    /** Sem a aba TABELA_COMISSOES, vale a tabela padrão com os valores confirmados. */
    TabelaComissoes listarTabelaComissoes() {
        return ler("tabela de comissões", this::lerTabelaComissoes);
    }

    /** Lê, transforma e regrava a tabela na mesma transação de escrita. */
    TabelaComissoes atualizarTabelaComissoes(java.util.function.UnaryOperator<TabelaComissoes> alteracao) {
        Object[] resultado = new Object[1];
        alterar("atualizar tabela de comissões", workbook -> {
            TabelaComissoes nova = Objects.requireNonNull(alteracao.apply(lerTabelaComissoes(workbook)));
            int indice = workbook.getSheetIndex(TABELA_COMISSOES);
            if (indice >= 0) workbook.removeSheetAt(indice);
            Sheet aba = obterAba(workbook, TABELA_COMISSOES, COLUNAS_TABELA_COMISSOES);
            for (ParametrizacaoComissao p : nova.linhas()) {
                Row row = aba.createRow(aba.getLastRowNum() + 1);
                row.createCell(0).setCellValue(p.getId());
                row.createCell(1).setCellValue(p.getGrupo().name());
                row.createCell(2).setCellValue(p.getChave());
                row.createCell(3).setCellValue(p.getModalidade());
                row.createCell(4).setCellValue(p.getBase().name());
                row.createCell(5).setCellValue(p.getValor().toPlainString());
                row.createCell(6).setCellValue(p.getInicio().toString());
                row.createCell(7).setCellValue(p.getFim() == null ? "" : p.getFim().toString());
            }
            resultado[0] = nova;
        });
        return (TabelaComissoes) resultado[0];
    }

    private TabelaComissoes lerTabelaComissoes(Workbook workbook) {
        Sheet aba = workbook.getSheet(TABELA_COMISSOES);
        if (aba == null) return TabelaComissoes.padrao();
        validarCabecalho(aba, COLUNAS_TABELA_COMISSOES);
        List<ParametrizacaoComissao> linhas = new ArrayList<>();
        for (Row row : registros(aba)) {
            try {
                String fim = lerTexto(row, 7, "fim");
                linhas.add(new ParametrizacaoComissao(lerTexto(row, 0, "id"),
                    ParametrizacaoComissao.Grupo.valueOf(lerTexto(row, 1, "grupo")), lerTexto(row, 2, "chave"),
                    lerTexto(row, 3, "modalidade"), ParametrizacaoComissao.Base.valueOf(lerTexto(row, 4, "base")),
                    lerDecimal(row, 5, "valor"), java.time.LocalDate.parse(lerTexto(row, 6, "inicio")),
                    fim.isEmpty() ? null : java.time.LocalDate.parse(fim)));
            } catch (IllegalArgumentException | java.time.DateTimeException e) {
                throw registroInvalido(aba, row, e.getMessage(), e);
            }
        }
        try {
            return new TabelaComissoes(linhas);
        } catch (IllegalArgumentException e) {
            throw new PersistenciaVendasException("Aba " + TABELA_COMISSOES + " inválida: " + e.getMessage(), e);
        }
    }

    private static final String VINCULOS_ITENS = "VINCULOS_ITENS_EXTERNOS";
    private static final List<String> COLUNAS_VINCULOS = List.of("ORIGEM", "EMPRESA", "CONTRATO_ID",
        "ITEM_EXTERNO_ID", "ITEM_ID", "RESPONSAVEL_ID", "PERFIL", "DATA_HORA", "ARQUIVO", "MOTIVO");

    List<VinculoItemExterno> listarVinculosItensExternos() {
        return ler("vínculos externos de itens", this::lerVinculosItensExternos);
    }

    void gravarVinculosItensExternos(List<VinculoItemExterno> vinculos) {
        if (vinculos.isEmpty()) return;
        alterar("conciliar identificadores externos", workbook -> {
            Sheet aba = obterAba(workbook, VINCULOS_ITENS, COLUNAS_VINCULOS);
            for (VinculoItemExterno vinculo : vinculos) {
                var chave = vinculo.chave();
                Row linha = aba.createRow(aba.getLastRowNum() + 1);
                Object[] valores = {chave.origem(), chave.empresa(), chave.contratoId(), chave.identificador(),
                    vinculo.itemId(), vinculo.responsavelId(), vinculo.perfil(), vinculo.dataHora().toString(),
                    vinculo.arquivo(), vinculo.motivo()};
                for (int coluna = 0; coluna < valores.length; coluna++) {
                    Cell celula = linha.createCell(coluna);
                    if (valores[coluna] instanceof Integer numero) celula.setCellValue(numero);
                    else celula.setCellValue(valores[coluna].toString());
                }
            }
        });
    }

    private List<VinculoItemExterno> lerVinculosItensExternos(Workbook workbook) {
        Sheet aba = workbook.getSheet(VINCULOS_ITENS);
        if (aba == null) return List.of();
        validarCabecalho(aba, COLUNAS_VINCULOS);
        List<VinculoItemExterno> vinculos = new ArrayList<>();
        for (Row linha : registros(aba)) {
            try {
                var chave = new VinculoItemExterno.Chave(lerTexto(linha, 0, "ORIGEM"),
                    lerTexto(linha, 1, "EMPRESA"), lerInteiro(linha, 2, "CONTRATO_ID"),
                    lerTexto(linha, 3, "ITEM_EXTERNO_ID"));
                var vinculo = new VinculoItemExterno(chave, lerInteiro(linha, 4, "ITEM_ID"),
                    lerInteiro(linha, 5, "RESPONSAVEL_ID"), lerTexto(linha, 6, "PERFIL"),
                    data(linha, 7, "DATA_HORA"), lerTexto(linha, 8, "ARQUIVO"),
                    lerTexto(linha, 9, "MOTIVO"));
                if (vinculos.stream().anyMatch(v -> v.chave().equals(chave)
                        || v.chave().mesmoEscopo(chave) && v.itemId() == vinculo.itemId())) {
                    throw new IllegalArgumentException("Vínculo externo duplicado ou conflitante.");
                }
                vinculos.add(vinculo);
            } catch (IllegalArgumentException e) {
                throw registroInvalido(aba, linha, "Vínculo externo inválido: " + e.getMessage());
            }
        }
        return vinculos;
    }

    private static final String ORIGENS = "ORIGENS_CONTRATOS";
    private static final List<String> COLUNAS_ORIGENS = List.of("contrato_id", "empresa");

    Map<Integer, String> listarOrigensContratos() {
        return ler("origens de contratos", this::lerOrigensContratos);
    }

    private Map<Integer, String> lerOrigensContratos(Workbook workbook) {
        Sheet aba = workbook.getSheet(ORIGENS);
        if (aba == null) return Map.of();
        validarCabecalho(aba, COLUNAS_ORIGENS);
        Map<Integer, String> origens = new LinkedHashMap<>();
        for (Row linha : registros(aba)) {
            int id = lerInteiro(linha, 0, "contrato_id");
            String empresa = lerTexto(linha, 1, "empresa");
            if (!List.of("RDT", "VNA").contains(empresa) || origens.putIfAbsent(id, empresa) != null) {
                throw registroInvalido(aba, linha, "Origem de contrato inválida ou duplicada.");
            }
        }
        return Map.copyOf(origens);
    }

    private static final String CADASTROS_IMPORTADOS = "CADASTROS_IMPORTADOS";
    private static final List<String> COLUNAS_CADASTROS_IMPORTADOS = List.of("contrato_id", "numero",
        "cliente_id", "ativo", "arquivo", "layout", "responsavel_id", "perfil", "data_hora");

    List<RegistroCadastroImportado> listarCadastrosImportados() {
        return ler("cadastros importados", this::lerCadastrosImportados);
    }

    private List<RegistroCadastroImportado> lerCadastrosImportados(Workbook workbook) {
        Sheet aba = workbook.getSheet(CADASTROS_IMPORTADOS);
        if (aba == null) return List.of();
        validarCabecalho(aba, COLUNAS_CADASTROS_IMPORTADOS);
        Map<Integer, RegistroCadastroImportado> cadastros = new LinkedHashMap<>();
        for (Row linha : registros(aba)) {
            var cadastro = new RegistroCadastroImportado(lerInteiro(linha, 0, "contrato_id"),
                lerTexto(linha, 1, "numero"), lerInteiro(linha, 2, "cliente_id"),
                lerBooleano(linha, 3, "ativo"), lerTexto(linha, 4, "arquivo"), lerTexto(linha, 5, "layout"),
                lerInteiro(linha, 6, "responsavel_id"), lerTexto(linha, 7, "perfil"), data(linha, 8, "data_hora"));
            if (cadastros.putIfAbsent(cadastro.contratoId(), cadastro) != null) {
                throw registroInvalido(aba, linha, "Cadastro importado duplicado.");
            }
        }
        return List.copyOf(cadastros.values());
    }

    private List<SolicitacaoAlteracao> lerSolicitacoes(Workbook workbook) {
        Sheet aba = workbook.getSheet(REVISOES);
        if (aba == null) return List.of();
        validarCabecalho(aba, COLUNAS_REVISOES);
        Map<Integer, SolicitacaoAlteracao> solicitacoes = new LinkedHashMap<>();
        for (Row linha : registros(aba)) {
            int id = lerInteiro(linha, 0, "id");
            int solicitante = lerInteiro(linha, 2, "solicitante_id");
            StatusSolicitacao status = StatusSolicitacao.valueOf(lerTexto(linha, 11, "resultado"));
            DecisaoAlteracao decisao = null;
            if (status != StatusSolicitacao.PENDENTE) {
                int revisor = lerInteiro(linha, 8, "revisor_id");
                String perfil = lerTexto(linha, 9, "perfil_revisor");
                if (revisor == solicitante || !List.of("Administrador", "Apoio").contains(perfil)) {
                    throw registroInvalido(aba, linha, "Revisor inválido.");
                }
                decisao = new DecisaoAlteracao(id, revisor, perfil, data(linha, 10, "decidida_em"),
                    status, Validador.textoObrigatorio(lerTexto(linha, 12, "motivo"), "Motivo"));
            }
            var solicitacao = new SolicitacaoAlteracao(id, lerInteiro(linha, 1, "contrato_id"), solicitante,
                lerTexto(linha, 3, "perfil"), data(linha, 4, "criada_em"),
                SolicitacaoAlteracao.Campo.valueOf(lerTexto(linha, 5, "campo")),
                lerTexto(linha, 6, "anterior"), lerTexto(linha, 7, "proposto"), decisao);
            if (solicitacoes.putIfAbsent(id, solicitacao) != null) {
                throw registroInvalido(aba, linha, "Solicitação repetida.");
            }
        }
        return List.copyOf(solicitacoes.values());
    }

    private static final String MUDANCAS = "MUDANCAS_TECNOLOGIA";
    private static final List<String> COLUNAS_MUDANCAS = List.of("id", "vendedor_id", "estado",
        "data_hora", "responsavel_id", "perfil", "motivo");

    void registrarMudanca(MudancaTecnologia mudanca, Usuario autor, String motivo) {
        alterar("registrar Mudança de Tecnologia", workbook -> {
            Sheet aba = obterAba(workbook, MUDANCAS, COLUNAS_MUDANCAS);
            Row linha = aba.createRow(aba.getLastRowNum() + 1);
            linha.createCell(0).setCellValue(mudanca.getId());
            linha.createCell(1).setCellValue(mudanca.getVendedorId());
            linha.createCell(2).setCellValue(mudanca.getStatus().name());
            var momento = mudanca.getStatus() == StatusVenda.CADASTRADA
                ? mudanca.getCadastradaEm() : java.time.LocalDateTime.now();
            linha.createCell(3).setCellValue(momento.toString());
            linha.createCell(4).setCellValue(autor.getId());
            linha.createCell(5).setCellValue(autor.getClass().getSimpleName());
            linha.createCell(6).setCellValue(motivo);
        });
    }

    List<MudancaTecnologia> listarMudancas() {
        return ler("Mudanças de Tecnologia", this::lerMudancas);
    }

    private List<MudancaTecnologia> lerMudancas(Workbook workbook) {
        Sheet aba = workbook.getSheet(MUDANCAS);
        if (aba == null) return List.of();
        validarCabecalho(aba, COLUNAS_MUDANCAS);
        Map<Integer, MudancaTecnologia> mudancas = new LinkedHashMap<>();
        for (Row linha : registros(aba)) {
            int id = lerInteiro(linha, 0, "id");
            int vendedor = lerInteiro(linha, 1, "vendedor_id");
            StatusVenda estado = StatusVenda.valueOf(lerTexto(linha, 2, "estado"));
            var momento = data(linha, 3, "data_hora");
            lerInteiro(linha, 4, "responsavel_id");
            Validador.textoObrigatorio(lerTexto(linha, 5, "perfil"), "Perfil");
            Validador.textoObrigatorio(lerTexto(linha, 6, "motivo"), "Motivo");
            MudancaTecnologia anterior = mudancas.get(id);
            boolean cadastro = anterior == null && estado == StatusVenda.CADASTRADA;
            boolean cancelamento = anterior != null && anterior.getStatus() == StatusVenda.CADASTRADA
                && estado == StatusVenda.CANCELADA && anterior.getVendedorId() == vendedor;
            if (!cadastro && !cancelamento) {
                throw registroInvalido(aba, linha, "Operação ou estado de Mudança de Tecnologia inválido.");
            }
            mudancas.put(id, new MudancaTecnologia(id, vendedor,
                cadastro ? momento : anterior.getCadastradaEm(), estado));
        }
        return List.copyOf(mudancas.values());
    }

    private static final String HISTORICO = "HISTORICO_ITENS";
    private static final List<String> COLUNAS_HISTORICO = List.of("contrato_id", "item_id",
        "origem_id", "grupo", "anterior", "novo", "data_hora", "responsavel_id", "perfil", "motivo");

    List<RegistroHistorico> listarHistorico(int contratoId) {
        return ler("histórico", workbook -> lerHistorico(workbook).stream()
            .filter(evento -> evento.contratoId() == contratoId).toList());
    }

    List<RegistroHistorico> listarHistoricoCompleto() {
        return ler("histórico", this::lerHistorico);
    }

    List<RegistroHistorico> atualizarHistorico(int contratoId,
            java.util.function.BiFunction<List<Venda>, List<RegistroHistorico>, List<RegistroHistorico>> operacao) {
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            List<RegistroHistorico> novos = List.copyOf(operacao.apply(
                listarVendas(), listarHistorico(contratoId)));
            alterar("registrar transição", workbook -> escreverHistorico(workbook, novos));
            return novos;
        }
    }

    private static void escreverHistorico(Workbook workbook, List<RegistroHistorico> eventos) {
        if (eventos.isEmpty()) return;
        Sheet aba = obterAba(workbook, HISTORICO, COLUNAS_HISTORICO);
        for (RegistroHistorico evento : eventos) {
            Row linha = aba.createRow(aba.getLastRowNum() + 1);
            linha.createCell(0).setCellValue(evento.contratoId());
            linha.createCell(1).setCellValue(evento.itemId());
            linha.createCell(2).setCellValue(evento.origemId());
            linha.createCell(3).setCellValue(evento.grupo() == null ? "" : evento.grupo().toString());
            linha.createCell(4).setCellValue(evento.anterior() == null ? "" : evento.anterior().name());
            linha.createCell(5).setCellValue(evento.novo().name());
            linha.createCell(6).setCellValue(evento.dataHora().toString());
            linha.createCell(7).setCellValue(evento.responsavelId());
            linha.createCell(8).setCellValue(evento.perfil());
            linha.createCell(9).setCellValue(evento.motivo());
        }
    }

    private List<RegistroHistorico> lerHistorico(Workbook workbook) {
        Sheet aba = workbook.getSheet(HISTORICO);
        if (aba == null) return List.of();
        validarCabecalho(aba, COLUNAS_HISTORICO);
        List<RegistroHistorico> eventos = new java.util.ArrayList<>();
        Map<Integer, StatusVenda> estados = new LinkedHashMap<>();
        Map<Integer, StatusVenda> estadosOriginais = new LinkedHashMap<>();
        lerItens(workbook).values().forEach(itens -> itens.forEach(item ->
            estadosOriginais.put(item.getId(), item.getStatus())));
        for (Row linha : registros(aba)) {
            String grupo = lerTexto(linha, 3, "grupo");
            String anterior = lerTexto(linha, 4, "anterior");
            RegistroHistorico evento = new RegistroHistorico(
                lerInteiro(linha, 0, "contrato_id"), lerInteiro(linha, 1, "item_id"),
                lerInteiro(linha, 2, "origem_id"), grupo.isBlank() ? null : java.util.UUID.fromString(grupo),
                anterior.isBlank() ? null : StatusVenda.valueOf(anterior),
                StatusVenda.valueOf(lerTexto(linha, 5, "novo")), data(linha, 6, "data_hora"),
                lerInteiro(linha, 7, "responsavel_id"), lerTexto(linha, 8, "perfil"), lerTexto(linha, 9, "motivo"));
            boolean inicial = evento.anterior() == null;
            boolean valido = inicial
                ? !estados.containsKey(evento.itemId()) && evento.origemId() == evento.itemId()
                    && (evento.novo() == StatusVenda.CANCELADA) == (evento.grupo() != null)
                : estados.getOrDefault(evento.itemId(), estadosOriginais.get(evento.itemId())) == evento.anterior()
                    && evento.anterior().permite(evento.novo())
                    && ((evento.novo() == StatusVenda.CADASTRADA || evento.novo() == StatusVenda.CANCELADA)
                        == (evento.grupo() != null));
            if (!valido) {
                throw registroInvalido(aba, linha, "Sequência de estados do item inválida.");
            }
            estados.put(evento.itemId(), evento.novo());
            eventos.add(evento);
        }
        return eventos;
    }

    private static boolean validarCabecalhoItens(Sheet sheet) {
        Row header = sheet.getRow(0);
        boolean antiga = header != null && header.getLastCellNum() == COLUNAS_ITENS_ANTIGAS.size();
        validarCabecalho(sheet, antiga ? COLUNAS_ITENS_ANTIGAS : COLUNAS_ITENS);
        return antiga;
    }

    private static Sheet prepararAbaItens(Workbook workbook) {
        Sheet sheet = workbook.getSheet(ITENS);
        if (sheet == null) return obterAba(workbook, ITENS, COLUNAS_ITENS);
        if (validarCabecalhoItens(sheet)) {
            List<Row> itensAntigos = registros(sheet);
            Row header = sheet.getRow(0);
            for (int coluna = COLUNA_STATUS_ITEM; coluna < COLUNAS_ITENS.size(); coluna++) {
                header.createCell(coluna).setCellValue(COLUNAS_ITENS.get(coluna));
            }
            for (Row row : itensAntigos) {
                row.createCell(COLUNA_STATUS_ITEM).setCellValue(StatusVenda.CADASTRADA.name());
            }
        }
        return sheet;
    }

    private static StatusVenda lerStatusItem(Row row) {
        try {
            return StatusVenda.valueOf(lerTexto(row, COLUNA_STATUS_ITEM, "STATUS"));
        } catch (IllegalArgumentException e) {
            throw registroInvalido(row.getSheet(), row, "estado do item inválido");
        }
    }

    private static BigDecimal lerComissaoItem(Row row) {
        String valor = lerTexto(row, COLUNA_COMISSAO_ITEM, "COMISSAO");
        return valor.isEmpty() ? null : decimal(valor, row, "COMISSAO");
    }

    private void alterar(String operacao, Consumer<Workbook> alteracao) {
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            byte[] anterior = null;
            try {
                anterior = Files.notExists(arquivo, LinkOption.NOFOLLOW_LINKS)
                    ? null : Files.readAllBytes(arquivo);
                try (Workbook workbook = abrir(anterior)) {
                    alteracao.accept(workbook);
                    byte[] versaoAnterior = anterior;
                    PlanilhasIO.salvarComBackup(workbook, arquivo, versaoAnterior,
                        this::validarAbasComerciais);
                }
            } catch (IOException | RuntimeException e) {
                if (e instanceof PersistenciaVendasException falha) throw falha;
                throw new PersistenciaVendasException(
                    "Não foi possível " + operacao + " na base comercial " + arquivo + ".", e);
            }
        }
    }

    private static final String PAGAMENTOS = "PAGAMENTOS_COMISSOES";
    private static final List<String> COLUNAS_PAGAMENTOS = List.of("id", "tipo", "operacao_id", "item_id",
        "vendedor_id", "valor", "data_hora", "responsavel_id", "perfil", "motivo", "estorna_id");

    List<PagamentoComissao> listarPagamentos() {
        return ler("pagamentos de comissão", workbook -> {
            validarAbasComerciais(workbook);
            return lerPagamentos(workbook);
        });
    }

    void registrarPagamento(PagamentoComissao pagamento) {
        alterar("registrar pagamento de comissão", workbook -> {
            validarAbasComerciais(workbook);
            Sheet aba = obterAba(workbook, PAGAMENTOS, COLUNAS_PAGAMENTOS);
            Row linha = aba.createRow(aba.getLastRowNum() + 1);
            Object[] valores = {pagamento.id().toString(), pagamento.tipo().name(), pagamento.operacaoId(),
                pagamento.itemId() == null ? "" : pagamento.itemId(), pagamento.vendedorId(), pagamento.valor().toPlainString(),
                pagamento.dataHora().toString(), pagamento.responsavelId(), pagamento.perfil(), pagamento.motivo(),
                pagamento.estornaId() == null ? "" : pagamento.estornaId().toString()};
            for (int indice = 0; indice < valores.length; indice++) {
                if (valores[indice] instanceof Integer numero) linha.createCell(indice).setCellValue(numero);
                else linha.createCell(indice).setCellValue(valores[indice].toString());
            }
        });
    }

    private List<PagamentoComissao> lerPagamentos(Workbook workbook) {
        Sheet aba = workbook.getSheet(PAGAMENTOS);
        if (aba == null) return List.of();
        validarCabecalho(aba, COLUNAS_PAGAMENTOS);
        Map<java.util.UUID, PagamentoComissao> eventos = new LinkedHashMap<>();
        Map<String, PagamentoComissao> pagos = new LinkedHashMap<>();
        Set<java.util.UUID> estornados = new HashSet<>();
        for (Row linha : registros(aba)) {
            String estorna = lerTexto(linha, 10, "estorna_id");
            var registro = new PagamentoComissao(java.util.UUID.fromString(lerTexto(linha, 0, "id")),
                ApuracaoFechada.Tipo.valueOf(lerTexto(linha, 1, "tipo")), lerInteiro(linha, 2, "operacao_id"),
                lerInteiroOpcional(linha, 3, "item_id"), lerInteiro(linha, 4, "vendedor_id"),
                decimal(lerTexto(linha, 5, "valor"), linha, "valor"), data(linha, 6, "data_hora"),
                lerInteiro(linha, 7, "responsavel_id"), lerTexto(linha, 8, "perfil"), lerTexto(linha, 9, "motivo"),
                estorna.isEmpty() ? null : java.util.UUID.fromString(estorna));
            if (eventos.containsKey(registro.id()) || !List.of("Vendedor", "Apoio", "Administrador").contains(registro.perfil())) {
                throw registroInvalido(aba, linha, "Pagamento repetido ou perfil inválido.");
            }
            if (registro.estornaId() == null) {
                if (pagos.putIfAbsent(registro.chave(), registro) != null) throw registroInvalido(aba, linha, "Comissão já paga.");
            } else {
                PagamentoComissao original = eventos.get(registro.estornaId());
                if (original == null || original.estornaId() != null || !original.chave().equals(registro.chave())
                        || original.vendedorId() != registro.vendedorId() || !original.valor().equals(registro.valor())
                        || !registro.perfil().equals("Administrador") || !estornados.add(original.id())) {
                    throw registroInvalido(aba, linha, "Estorno inválido.");
                }
                pagos.remove(registro.chave());
            }
            eventos.put(registro.id(), registro);
        }
        return List.copyOf(eventos.values());
    }

    private void validarAbasComerciais(Workbook workbook) {
        lerMudancas(workbook);
        lerApuracoesFechadas(workbook);
        lerTabelaComissoes(workbook);
        Map<Integer, Cliente> clientes = new LinkedHashMap<>();
        for (Cliente cliente : lerClientes(workbook)) clientes.put(cliente.getId(), cliente);
        Map<Integer, Produto> produtos = new LinkedHashMap<>();
        for (Produto produto : lerProdutos(workbook)) produtos.put(produto.getId(), produto);
        Map<Integer, Contrato> contratos = new LinkedHashMap<>();
        for (Contrato contrato : lerContratos(workbook)) {
            if (!clientes.containsKey(contrato.getClienteId())) {
                throw new PersistenciaVendasException("Contrato " + contrato.getId()
                    + " referencia cliente inexistente.");
            }
            contratos.put(contrato.getId(), contrato);
        }
        if (!contratos.keySet().containsAll(lerOrigensContratos(workbook).keySet())) {
            throw new PersistenciaVendasException("Origem referencia contrato inexistente.");
        }
        for (RegistroCadastroImportado cadastro : lerCadastrosImportados(workbook)) {
            if (!contratos.containsKey(cadastro.contratoId()) || !clientes.containsKey(cadastro.clienteId())) {
                throw new PersistenciaVendasException("Cadastro importado referencia contrato ou cliente inexistente.");
            }
        }
        for (SolicitacaoAlteracao pedido : lerSolicitacoes(workbook)) {
            if (!contratos.containsKey(pedido.contratoId())) {
                throw new PersistenciaVendasException("Solicitação referencia contrato inexistente.");
            }
        }
        Map<Integer, Venda> vendas = new LinkedHashMap<>();
        for (Venda venda : lerVendas(workbook)) {
            if (!clientes.containsKey(venda.getClienteId())) {
                throw new PersistenciaVendasException("Venda " + venda.getId()
                    + " referencia cliente inexistente.");
            }
            if (venda.getContratoId() != null) {
                Contrato contrato = contratos.get(venda.getContratoId());
                if (contrato == null || contrato.getClienteId() != venda.getClienteId()) {
                    throw new PersistenciaVendasException("Venda " + venda.getId()
                        + " possui contrato inexistente ou de outro cliente.");
                }
            }
            for (ItemVenda item : venda.getItens()) {
                if (!produtos.containsKey(item.getProdutoId())) {
                    throw new PersistenciaVendasException("Item " + item.getId()
                        + " referencia produto inexistente.");
                }
            }
            vendas.put(venda.getId(), venda);
        }
        for (VinculoItemExterno vinculo : lerVinculosItensExternos(workbook)) {
            Contrato contrato = contratos.get(vinculo.chave().contratoId());
            boolean itemConfirmado = vendas.values().stream().anyMatch(v -> v.getEstado() == EstadoVenda.CONFIRMADA
                && Integer.valueOf(vinculo.chave().contratoId()).equals(v.getContratoId())
                && v.getItens().stream().anyMatch(i -> i.getId() == vinculo.itemId()));
            if (contrato == null || !contrato.getEmpresaId().equalsIgnoreCase(vinculo.chave().empresa())
                    || !itemConfirmado) {
                throw new PersistenciaVendasException("Vínculo externo referencia empresa, contrato ou item inválido.");
            }
        }
        Map<Integer, Integer> contratoPorItem = new LinkedHashMap<>();
        for (PagamentoComissao pagamento : lerPagamentos(workbook)) {
            boolean vinculado;
            if (pagamento.tipo() == ApuracaoFechada.Tipo.VENDA) {
                Venda venda = vendas.get(pagamento.operacaoId());
                vinculado = venda != null && venda.getEstado() == EstadoVenda.CONFIRMADA
                    && venda.getVendedorId() == pagamento.vendedorId()
                    && venda.getItens().stream().anyMatch(item -> Integer.valueOf(item.getId()).equals(pagamento.itemId()));
            } else {
                vinculado = lerMudancas(workbook).stream().anyMatch(mudanca -> mudanca.getId() == pagamento.operacaoId()
                    && mudanca.getVendedorId() == pagamento.vendedorId());
            }
            if (!vinculado) throw new PersistenciaVendasException("Pagamento referencia operação, item ou vendedor inexistente.");
        }
        for (Venda venda : vendas.values()) {
            if (venda.getEstado() == EstadoVenda.CONFIRMADA && venda.getContratoId() != null) {
                for (ItemVenda item : venda.getItens()) contratoPorItem.put(item.getId(), venda.getContratoId());
            }
        }
        for (RegistroHistorico evento : lerHistorico(workbook)) {
            Integer contratoId = evento.contratoId();
            if (!contratoId.equals(contratoPorItem.get(evento.itemId()))
                    || !contratoId.equals(contratoPorItem.get(evento.origemId()))) {
                throw new PersistenciaVendasException("Histórico referencia item fora do contrato.");
            }
        }
        for (Integer vendaId : lerMetadadosExportacao(workbook).keySet()) {
            if (!vendas.containsKey(vendaId)) {
                throw new PersistenciaVendasException("Metadados de exportação referenciam venda inexistente: "
                    + vendaId + ".");
            }
        }
    }

    private <T> T ler(String operacao, Function<Workbook, T> leitura) {
        if (Files.notExists(arquivo, LinkOption.NOFOLLOW_LINKS)) {
            try (Workbook workbook = new XSSFWorkbook()) {
                return leitura.apply(workbook);
            } catch (IOException | RuntimeException e) {
                throw new PersistenciaVendasException("Não foi possível ler " + operacao + ".", e);
            }
        }
        try (InputStream entrada = Files.newInputStream(arquivo);
             Workbook workbook = WorkbookFactory.create(entrada)) {
            return leitura.apply(workbook);
        } catch (IOException | RuntimeException e) {
            if (e instanceof PersistenciaVendasException falha) throw falha;
            throw new PersistenciaVendasException(
                "Não foi possível ler " + operacao + " na base comercial " + arquivo + ".", e);
        }
    }

    private Workbook abrir(byte[] conteudo) throws IOException {
        if (conteudo == null) return new XSSFWorkbook();
        try (InputStream entrada = new ByteArrayInputStream(conteudo)) {
            return WorkbookFactory.create(entrada);
        }
    }

    private static int proximoId(int maiorId) {
        if (maiorId == Integer.MAX_VALUE) {
            throw new PersistenciaVendasException("Não há IDs disponíveis para a entidade.");
        }
        return maiorId + 1;
    }

    private static <T> T localizar(List<T> valores, int id, ToIntFunction<T> identificador) {
        return valores.stream().filter(valor -> identificador.applyAsInt(valor) == id)
            .findFirst().orElse(null);
    }

    private static Sheet obterAba(Workbook workbook, String nome, List<String> colunas) {
        Sheet sheet = workbook.getSheet(nome);
        if (sheet == null) {
            sheet = workbook.createSheet(nome);
            Row header = sheet.createRow(0);
            for (int i = 0; i < colunas.size(); i++) header.createCell(i).setCellValue(colunas.get(i));
        } else {
            validarCabecalho(sheet, colunas);
        }
        return sheet;
    }

    private static void validarCabecalho(Sheet sheet, List<String> esperado) {
        Row header = sheet.getRow(0);
        if (header == null || header.getLastCellNum() != esperado.size()) {
            throw new PersistenciaVendasException("Cabeçalho incompatível na aba " + sheet.getSheetName() + ".");
        }
        for (int i = 0; i < esperado.size(); i++) {
            if (!esperado.get(i).equals(lerTexto(header, i, esperado.get(i)))) {
                throw new PersistenciaVendasException("Coluna esperada " + esperado.get(i)
                    + " na aba " + sheet.getSheetName() + ".");
            }
        }
    }

    private static List<Row> registros(Sheet sheet) {
        List<Row> resultado = new ArrayList<>();
        for (int i = 1; i <= sheet.getLastRowNum(); i++) {
            Row row = sheet.getRow(i);
            if (row == null || linhaVazia(row)) continue;
            if (row.getLastCellNum() > sheet.getRow(0).getLastCellNum()) {
                throw registroInvalido(sheet, row, "colunas extras");
            }
            resultado.add(row);
        }
        return resultado;
    }

    private static void escreverRegistro(Sheet sheet, int id, Object[] valores) {
        Row registro = null;
        for (Row row : registros(sheet)) {
            if (lerInteiro(row, 0, "ID") == id) {
                registro = row;
                break;
            }
        }
        if (registro == null) registro = sheet.createRow(sheet.getLastRowNum() + 1);
        for (int i = 0; i < valores.length; i++) {
            Cell cell = registro.getCell(i, CREATE_NULL_AS_BLANK);
            Object valor = valores[i];
            if (valor instanceof Number numero) cell.setCellValue(numero.doubleValue());
            else if (valor instanceof Boolean booleano) cell.setCellValue(booleano);
            else if (valor != null) cell.setCellValue(valor.toString());
            else cell.setBlank();
        }
    }

    private static void removerItensDaVenda(Sheet sheet, int vendaId) {
        List<Integer> indices = new ArrayList<>();
        for (Row row : registros(sheet)) {
            if (lerInteiro(row, 1, "VENDA_ID") == vendaId) indices.add(row.getRowNum());
        }
        for (int i = indices.size() - 1; i >= 0; i--) {
            int indice = indices.get(i);
            Row linha = sheet.getRow(indice);
            if (linha != null) sheet.removeRow(linha);
            if (indice < sheet.getLastRowNum()) sheet.shiftRows(indice + 1, sheet.getLastRowNum(), -1);
        }
    }

    private static int lerInteiro(Row row, int coluna, String campo) {
        Cell cell = row.getCell(coluna);
        if (cell == null || cell.getCellType() != CellType.NUMERIC) {
            throw registroInvalido(row.getSheet(), row, campo + " deve ser numérico");
        }
        double valor = cell.getNumericCellValue();
        if (!Double.isFinite(valor) || valor < 1 || valor > Integer.MAX_VALUE || valor != Math.rint(valor)) {
            throw registroInvalido(row.getSheet(), row, campo + " deve ser inteiro positivo");
        }
        return (int) valor;
    }

    private static Integer lerInteiroOpcional(Row row, int coluna, String campo) {
        Cell cell = row.getCell(coluna);
        if (cell == null || cell.getCellType() == CellType.BLANK) return null;
        if (cell.getCellType() == CellType.STRING && cell.getStringCellValue().isEmpty()) return null;
        return lerInteiro(row, coluna, campo);
    }

    private static String lerTexto(Row row, int coluna, String campo) {
        Cell cell = row.getCell(coluna);
        if (cell == null || cell.getCellType() == CellType.BLANK) return "";
        if (cell.getCellType() != CellType.STRING) {
            throw registroInvalido(row.getSheet(), row, campo + " deve ser texto");
        }
        String valor = cell.getStringCellValue();
        if (!valor.equals(valor.trim())) {
            throw registroInvalido(row.getSheet(), row, campo + " contém espaços externos");
        }
        return valor;
    }

    private static boolean lerBooleano(Row row, int coluna, String campo) {
        Cell cell = row.getCell(coluna);
        if (cell == null) {
            throw registroInvalido(row.getSheet(), row, campo + " deve ser booleano");
        }
        CellType tipo = cell.getCellType();
        if (tipo == CellType.FORMULA) tipo = cell.getCachedFormulaResultType();
        if (tipo != CellType.BOOLEAN) {
            throw registroInvalido(row.getSheet(), row, campo + " deve ser booleano");
        }
        return cell.getBooleanCellValue();
    }

    private static BigDecimal lerDecimal(Row row, int coluna, String campo) {
        return decimal(lerTexto(row, coluna, campo), row, campo);
    }

    private static BigDecimal decimal(String valor, Row row, String campo) {
        try {
            return new BigDecimal(valor);
        } catch (NumberFormatException e) {
            throw registroInvalido(row.getSheet(), row, campo + " deve ser decimal", e);
        }
    }

    private static java.time.LocalDateTime data(Row row, int coluna, String campo) {
        try {
            return java.time.LocalDateTime.parse(lerTexto(row, coluna, campo));
        } catch (java.time.format.DateTimeParseException e) {
            throw registroInvalido(row.getSheet(), row, campo + " deve usar data ISO", e);
        }
    }

    private static boolean linhaVazia(Row row) {
        for (Cell cell : row) {
            if (cell.getCellType() != CellType.BLANK
                    && !(cell.getCellType() == CellType.STRING && cell.getStringCellValue().isEmpty())) {
                return false;
            }
        }
        return true;
    }

    private static PersistenciaVendasException registroInvalido(Sheet sheet, Row row, String motivo) {
        return new PersistenciaVendasException("Registro inválido na aba " + sheet.getSheetName()
            + ", linha " + (row.getRowNum() + 1) + ": " + motivo + ".");
    }

    private static PersistenciaVendasException registroInvalido(
            Sheet sheet, Row row, String motivo, Throwable causa) {
        return new PersistenciaVendasException("Registro inválido na aba " + sheet.getSheetName()
            + ", linha " + (row.getRowNum() + 1) + ": " + motivo + ".", causa);
    }

    private static String textoOuVazio(String texto) {
        return texto == null ? "" : texto;
    }

    private static String decimalOuVazio(BigDecimal valor) {
        return valor == null ? "" : valor.toPlainString();
    }
}
