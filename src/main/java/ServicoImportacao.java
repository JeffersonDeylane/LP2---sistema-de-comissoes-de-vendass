import java.io.IOException;
import java.math.BigDecimal;
import java.util.LinkedHashSet;
import java.util.Set;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.List;
import java.util.Locale;

import lp2.processamento.NormalizadorContrato;
import lp2.processamento.PlanilhasIO;
import lp2.processamento.TabelaDados;
import lp2.processamento.TratadorAnalitico;

public final class ServicoImportacao {
    private final ServicoAutorizacao autorizacao;
    private final RepositorioVendasExcel repositorio;

    public ServicoImportacao(RepositorioUsuariosExcel usuarios) {
        autorizacao = new ServicoAutorizacao(usuarios);
        repositorio = new RepositorioVendasExcel(usuarios.caminhoBase());
    }

    public LoteImportacao importar(Path arquivo, Usuario responsavel) {
        return importar(arquivo, responsavel, false);
    }

    public LoteImportacao importar(Path arquivo, Usuario responsavel, boolean cargaInicial) {
        autorizacao.exigirContaAtiva(responsavel);
        if (cargaInicial) autorizacao.exigirResponsavelPorCancelamentoOuReativacao(responsavel);
        String nome = Validador.textoObrigatorio(arquivo.getFileName().toString(), "Nome do arquivo");
        TabelaDados tabela;
        try {
            tabela = PlanilhasIO.ler(arquivo, "CONTRATOS", "Analítico");
        } catch (IOException e) {
            throw new PersistenciaVendasException("Não foi possível abrir o arquivo de contratos.", e);
        }
        if (!tabela.cabecalhosRepetidos().isEmpty()) {
            throw new IllegalArgumentException("Cabeçalhos repetidos: " + tabela.cabecalhosRepetidos());
        }
        if (tabela.temColuna("MOTIVO_VINCULO")) {
            synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
                return conciliarItens(tabela, autorizacao.exigirContaAtiva(responsavel), nome);
            }
        }
        boolean padrao = tabela.colunas().containsAll(List.of("NUMERO", "CLIENTE_ID", "ATIVO"));
        if (!padrao) {
            if (tabela.temColuna("NUMERO")) {
                throw new IllegalArgumentException("Informe as colunas NUMERO, CLIENTE_ID e ATIVO.");
            }
            new TratadorAnalitico().tratarParaRevisao(tabela, nome);
            if (!tabela.temColuna("IdCliente") && !tabela.temColuna("CLIENTE_ID")) {
                throw new IllegalArgumentException("Informe IdCliente ou CLIENTE_ID no analítico.");
            }
        }
        String layout = padrao ? "CONTRATOS" : TratadorAnalitico.empresaOrigem(nome);
        if (tabela.temColuna("STATUS") && tabela.temColuna("Status")) {
            throw new IllegalArgumentException("Informe apenas uma coluna de estado.");
        }
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            Usuario conta = autorizacao.exigirContaAtiva(responsavel);
            if (cargaInicial) autorizacao.exigirResponsavelPorCancelamentoOuReativacao(conta);
            List<String> pendencias = new ArrayList<>();
            List<Contrato> contratos = repositorio.listarContratos();
            var vinculos = tabela.temColuna("ITEM_EXTERNO_ID") ? repositorio.listarVinculosItensExternos()
                : List.<VinculoItemExterno>of();
            var propostas = agruparLinhas(tabela, padrao, nome, repositorio.listarClientes(), pendencias,
                contratos, vinculos, cargaInicial);
            List<Venda> vendas = repositorio.listarVendas();
            Map<Integer, Set<String>> empresas = empresasConhecidas(vendas);
            Map<Integer, String> origensNovas = new LinkedHashMap<>();
            Map<Integer, String> origensGravadas = repositorio.listarOrigensContratos();
            List<SolicitacaoAlteracao> pedidos = new ArrayList<>(repositorio.listarSolicitacoes());
            int maiorId = contratos.stream().mapToInt(Contrato::getId).max().orElse(0);
            List<Contrato> novos = new ArrayList<>();
            List<RegistroCadastroImportado> cadastros = new ArrayList<>();
            List<RegistroHistorico> eventos = new ArrayList<>();
            List<SolicitacaoAlteracao> divergencias = new ArrayList<>();
            LocalDateTime agora = LocalDateTime.now();
            for (ContratoImportado proposta : propostas.values()) {
                List<Contrato> encontrados = contratos.stream()
                    .filter(c -> c.chaveGlobal().equals(Contrato.chaveGlobal(proposta.numero())))
                    .toList();
                if (encontrados.size() > 1) {
                    pendencias.add("Contrato " + proposta.numero() + ": número ambíguo após normalização.");
                    continue;
                }
                Contrato existente = encontrados.isEmpty() ? null : encontrados.getFirst();
                if (existente != null) exigirEscopo(conta, existente.getId());
                Set<String> codigos = new LinkedHashSet<>(proposta.codigosEmpresa());
                if (existente != null && !existente.getEmpresaId().isBlank()) {
                    codigos.add(existente.getEmpresaId().toUpperCase(Locale.ROOT));
                }
                if (codigos.size() > 1) {
                    pendencias.add("Contrato " + proposta.numero() + ": conflito entre empresas " + codigos + ".");
                    continue;
                }
                if (existente != null && existente.getEmpresaId().isBlank() && !proposta.codigosEmpresa().isEmpty()) {
                    pendencias.add("Contrato " + proposta.numero() + ": confirme o EMPRESA_ID do contrato legado.");
                    continue;
                }
                Set<String> empresasContrato = new LinkedHashSet<>(proposta.empresas());
                if (existente != null) {
                    empresasContrato.addAll(empresas.getOrDefault(existente.getId(), Set.of()));
                    if (List.of("RDT", "VNA").contains(existente.getEmpresaId().toUpperCase(Locale.ROOT))) {
                        empresasContrato.add(existente.getEmpresaId().toUpperCase(Locale.ROOT));
                    }
                }
                if (empresasContrato.size() > 1) {
                    pendencias.add("Contrato " + proposta.numero() + ": conflito entre empresas " + empresasContrato + ".");
                    continue;
                }
                if (existente == null) {
                    if (!proposta.estados().isEmpty() || !proposta.comissoes().isEmpty()) {
                        pendencias.add("Contrato " + proposta.numero() + ": sem contrato e item confirmado para vincular valores ou estados.");
                        continue;
                    }
                    maiorId = Math.incrementExact(maiorId);
                    boolean ativo = proposta.ativo() == null || proposta.ativo();
                    String codigoEmpresa = proposta.codigosEmpresa().stream().findFirst().orElse("");
                    novos.add(Contrato.restaurar(maiorId, codigoEmpresa, proposta.numero(), proposta.clienteId(), ativo));
                    cadastros.add(new RegistroCadastroImportado(maiorId, proposta.numero(), proposta.clienteId(),
                        ativo, nome, layout, conta.getId(), conta.getClass().getSimpleName(), agora));
                    if (!proposta.empresas().isEmpty()) origensNovas.put(maiorId, proposta.empresas().iterator().next());
                    continue;
                }
                Contrato contrato = existente;
                if (contrato.getClienteId() == proposta.clienteId() && !proposta.empresas().isEmpty()
                        && !origensGravadas.containsKey(contrato.getId())) {
                    origensNovas.put(contrato.getId(), proposta.empresas().iterator().next());
                }
                adicionarDivergencia(contrato, SolicitacaoAlteracao.Campo.CLIENTE_ID,
                    Integer.toString(proposta.clienteId()), conta, pedidos, divergencias);
                if (proposta.ativo() != null) {
                    adicionarDivergencia(contrato, SolicitacaoAlteracao.Campo.ATIVO,
                        proposta.ativo().toString(), conta, pedidos, divergencias);
                }
                if (contrato.getClienteId() != proposta.clienteId()
                        && (!proposta.estados().isEmpty() || !proposta.comissoes().isEmpty())) {
                    pendencias.add("Contrato " + proposta.numero() + ": confirme o titular antes de importar dados de itens.");
                    continue;
                }
                if (!proposta.estados().isEmpty()) {
                    prepararEstados(contrato, proposta.estados(), cargaInicial, conta, nome, agora,
                        pedidos, divergencias, eventos, pendencias, vendas);
                }
                prepararComissoes(contrato, proposta.comissoes(), conta, pedidos, divergencias, pendencias, vendas);
            }
            repositorio.gravarImportacao(novos, divergencias, eventos, cadastros, origensNovas);
            return new LoteImportacao(nome, agora, cadastros, eventos.size(), divergencias, pendencias);
        }
    }

    private LoteImportacao conciliarItens(TabelaDados tabela, Usuario conta, String arquivo) {
        autorizacao.exigirResponsavelPorCancelamentoOuReativacao(conta);
        List<String> colunas = List.of("NUMERO", "CLIENTE_ID", "EMPRESA_ID", "ORIGEM_ITEM",
            "ITEM_EXTERNO_ID", "ITEM_ID", "MOTIVO_VINCULO");
        if (!tabela.colunas().containsAll(colunas)
                || List.of("STATUS", "Status", "COMISSAO", "ATIVO", "Valor").stream().anyMatch(tabela::temColuna)) {
            throw new IllegalArgumentException("Use um arquivo exclusivo de conciliação com as colunas " + colunas + ".");
        }
        var contratos = repositorio.listarContratos();
        var vendas = repositorio.listarVendas();
        var empresas = empresasConhecidas(vendas);
        var existentes = new ArrayList<>(repositorio.listarVinculosItensExternos());
        List<VinculoItemExterno> novos = new ArrayList<>();
        LocalDateTime agora = LocalDateTime.now();
        for (var linha : tabela.linhas()) {
            String numero = NormalizadorContrato.normalizar(linha.get("NUMERO"));
            var encontrados = contratos.stream().filter(c -> c.chaveGlobal().equals(Contrato.chaveGlobal(numero))).toList();
            int clienteId = Integer.parseInt(NormalizadorContrato.normalizar(linha.get("CLIENTE_ID")));
            String empresa = TabelaDados.texto(linha.get("EMPRESA_ID"));
            if (encontrados.size() != 1 || encontrados.getFirst().getClienteId() != clienteId
                    || !encontrados.getFirst().getEmpresaId().equalsIgnoreCase(empresa)) {
                throw new IllegalArgumentException("Conciliação exige contrato inequívoco, empresa e cliente conferidos: " + numero);
            }
            Contrato contrato = encontrados.getFirst();
            Set<String> parceiras = new LinkedHashSet<>(empresas.getOrDefault(contrato.getId(), Set.of()));
            String parceira = empresaArquivo(arquivo);
            if (!parceira.isEmpty()) parceiras.add(parceira);
            if (List.of("RDT", "VNA").contains(empresa.toUpperCase(Locale.ROOT))) {
                parceiras.add(empresa.toUpperCase(Locale.ROOT));
            }
            if (parceiras.size() > 1) throw new IllegalArgumentException("Empresas conflitantes no contrato " + numero + ".");
            int itemId = Integer.parseInt(NormalizadorContrato.normalizar(linha.get("ITEM_ID")));
            if (!itemVinculado(vendas, contrato.getId(), itemId, conta)) {
                throw new IllegalArgumentException("ITEM_ID fora das vendas confirmadas do contrato " + numero + ".");
            }
            var chave = new VinculoItemExterno.Chave(TabelaDados.texto(linha.get("ORIGEM_ITEM")), empresa,
                contrato.getId(), TabelaDados.texto(linha.get("ITEM_EXTERNO_ID")));
            var vinculo = new VinculoItemExterno(chave, itemId, conta.getId(), conta.getClass().getSimpleName(),
                agora, arquivo, TabelaDados.texto(linha.get("MOTIVO_VINCULO")));
            for (VinculoItemExterno anterior : existentes) {
                if (anterior.chave().mesmoEscopo(chave) && (anterior.chave().equals(chave) != (anterior.itemId() == itemId))) {
                    throw new IllegalArgumentException("Vínculo externo conflitante no contrato " + numero + ".");
                }
            }
            if (existentes.stream().noneMatch(anterior -> anterior.chave().equals(chave))) {
                existentes.add(vinculo);
                novos.add(vinculo);
            }
        }
        repositorio.gravarVinculosItensExternos(novos);
        return new LoteImportacao(arquivo, agora, List.of(), 0, List.of(), List.of(), novos.size());
    }

    private static Integer resolverItemExterno(Map<String, Object> linha, List<Contrato> contratos, String numero,
                                               List<VinculoItemExterno> vinculos, String externo) {
        String empresa = TabelaDados.texto(linha.get("EMPRESA_ID"));
        String origem = TabelaDados.texto(linha.get("ORIGEM_ITEM"));
        if (empresa.isEmpty() || origem.isEmpty()) return null;
        var encontrados = contratos.stream().filter(c -> c.chaveGlobal().equals(Contrato.chaveGlobal(numero))).toList();
        if (encontrados.size() != 1 || !encontrados.getFirst().getEmpresaId().equalsIgnoreCase(empresa)) return null;
        var chave = new VinculoItemExterno.Chave(origem, empresa, encontrados.getFirst().getId(), externo);
        return vinculos.stream().filter(v -> v.chave().equals(chave)).map(VinculoItemExterno::itemId)
            .findFirst().orElse(null);
    }


    private record ContratoImportado(String numero, int clienteId, Boolean ativo, Set<String> empresas,
                                     Set<String> codigosEmpresa, Map<Integer, StatusVenda> estados, Map<Integer, ComissaoImportada> comissoes) {}

    private Map<Integer, Set<String>> empresasConhecidas(List<Venda> vendas) {
        Map<Integer, Set<String>> empresas = new LinkedHashMap<>();
        repositorio.listarOrigensContratos().forEach((id, empresa) ->
            empresas.computeIfAbsent(id, chave -> new LinkedHashSet<>()).add(empresa));
        for (RegistroCadastroImportado cadastro : repositorio.listarCadastrosImportados()) {
            String origem = empresaArquivo(cadastro.arquivo());
            if (!origem.isEmpty()) empresas.computeIfAbsent(cadastro.contratoId(), chave -> new LinkedHashSet<>()).add(origem);
        }
        var metadados = repositorio.listarMetadadosExportacao();
        for (Venda venda : vendas) {
            DadosVendaExportacao dados = metadados.get(venda.getId());
            if (venda.getContratoId() != null && dados != null) {
                empresas.computeIfAbsent(venda.getContratoId(), chave -> new LinkedHashSet<>()).add(dados.empresa());
            }
        }
        return empresas;
    }

    private static String empresaArquivo(String nome) {
        String id = nome.toUpperCase(Locale.ROOT).replaceFirst("\\.(XLSX|XLS|CSV)$", "");
        for (String empresa : List.of("RDT", "VNA")) {
            if (id.equals(empresa) || id.matches(empresa + " - ANALITICO \\d{2}\\.\\d{2}")) return empresa;
        }
        return "";
    }

    private static Map<String, ContratoImportado> agruparLinhas(TabelaDados tabela, boolean padrao, String arquivo,
                                                               List<Cliente> clientes, List<String> pendencias,
                                                               List<Contrato> contratos, List<VinculoItemExterno> vinculos,
                                                               boolean cargaInicial) {
        Map<String, ContratoImportado> propostas = new LinkedHashMap<>();
        Set<String> bloqueados = new LinkedHashSet<>();
        int registro = 0;
        String colunaEstado = tabela.temColuna("STATUS") ? "STATUS" : "Status";
        for (var linha : tabela.linhas()) {
            registro++;
            String numero = NormalizadorContrato.normalizar(linha.get(padrao ? "NUMERO" : "Contrato"));
            if (numero.isEmpty()) {
                pendencias.add("Registro " + registro + ": número do contrato ausente.");
                continue;
            }
            String chave = Contrato.chaveGlobal(numero);
            int clienteId;
            try {
                clienteId = clienteImportado(linha, clientes, padrao);
            } catch (IllegalArgumentException e) {
                pendencias.add("Contrato " + numero + ": vínculo de cliente ausente, ambíguo ou inválido.");
                bloqueados.add(chave);
                continue;
            }
            String ativoInformado = TabelaDados.texto(linha.get("ATIVO"));
            Boolean ativo = padrao || !ativoInformado.isEmpty() ? validarAtivo(ativoInformado) : null;
            String estado = TabelaDados.texto(linha.get(colunaEstado));
            Object valor = linha.get("COMISSAO");
            if (!padrao && TabelaDados.texto(valor).isEmpty() && TabelaDados.texto(linha.get("ID_ITEM")).isEmpty()
                    && TabelaDados.texto(linha.get("ID_VENDA")).isEmpty()) {
                valor = linha.get("Valor");
                if (!TabelaDados.texto(valor).isEmpty()
                        && List.of("VIRTUA", "CHIP", "TV", "FONE").stream()
                            .filter(tipo -> TabelaDados.inteiro(linha.get(tipo)) > 0).count() > 1) {
                    pendencias.add("Contrato " + numero + ": pacote exige COMISSAO explícita por ITEM_ID.");
                    valor = null;
                }
            }
            boolean temComissao = !TabelaDados.texto(valor).isEmpty();
            var proposta = propostas.computeIfAbsent(chave,
                k -> new ContratoImportado(numero, clienteId, ativo, new LinkedHashSet<>(),
                    new LinkedHashSet<>(), new LinkedHashMap<>(), new LinkedHashMap<>()));
            String codigo = TabelaDados.texto(linha.get("EMPRESA_ID")).toUpperCase(Locale.ROOT);
            if (!codigo.isEmpty()) {
                proposta.codigosEmpresa().add(codigo);
                if (List.of("RDT", "VNA").contains(codigo)) proposta.empresas().add(codigo);
            }
            for (String coluna : List.of("EMPRESA", "Empresa")) {
                String empresa = TabelaDados.texto(linha.get(coluna)).toUpperCase(Locale.ROOT);
                if (List.of("RDT", "VNA").contains(empresa)) proposta.empresas().add(empresa);
            }
            String origem = empresaArquivo(arquivo);
            if (!origem.isEmpty()) proposta.empresas().add(origem);
            if (proposta.empresas().size() > 1 || proposta.codigosEmpresa().size() > 1) continue;
            if (proposta.clienteId() != clienteId || !java.util.Objects.equals(proposta.ativo(), ativo)) {
                pendencias.add("Contrato " + numero + ": linhas com clientes ou dados de cadastro conflitantes.");
                bloqueados.add(chave);
                continue;
            }
            StatusVenda conhecido = estado.isEmpty() ? null : lerEstado(estado);
            String externo = TabelaDados.texto(linha.get("ITEM_EXTERNO_ID"));
            String interno = NormalizadorContrato.normalizar(linha.get("ITEM_ID"));
            if (conhecido == null && cargaInicial) {
                pendencias.add("Contrato " + numero + ": STATUS explícito ausente; nenhuma carga de estado para esta linha.");
            }
            if (conhecido == null && !temComissao) continue;
            Integer item;
            if (!externo.isEmpty()) {
                item = resolverItemExterno(linha, contratos, numero, vinculos, externo);
                if (item == null || !interno.isEmpty() && !interno.equals(item.toString())) {
                    pendencias.add("Contrato " + numero + ": vínculo externo ausente ou incompatível com ITEM_ID.");
                    bloqueados.add(chave);
                    continue;
                }
            } else {
                try {
                    item = Validador.inteiroPositivo(Integer.parseInt(interno), "ITEM_ID");
                } catch (IllegalArgumentException e) {
                    if (conhecido != null) {
                        throw new IllegalArgumentException("Estado histórico do contrato " + numero
                            + " exige ITEM_ID válido da base.", e);
                    }
                    pendencias.add("Contrato " + numero + ": ITEM_ID válido exigido para importar estado ou comissão.");
                    continue;
                }
            }

            if (conhecido != null) {
                StatusVenda anterior = proposta.estados().putIfAbsent(item, conhecido);
                if (anterior != null && anterior != conhecido) {
                    throw new IllegalArgumentException("Estados conflitantes para o item " + item + ".");
                }
            }
            if (temComissao) {
                String mensalidade = TabelaDados.texto(linha.get("MENSALIDADE"));
                ComissaoImportada comissao;
                try {
                    comissao = new ComissaoImportada(item, lerDinheiro(TabelaDados.texto(valor)),
                        mensalidade.isEmpty() ? null : lerDinheiro(mensalidade), arquivo);
                } catch (IllegalArgumentException | ArithmeticException e) {
                    pendencias.add("Contrato " + numero + ", item " + item + ": valor monetário inválido.");
                    bloqueados.add(chave);
                    continue;
                }
                var anterior = proposta.comissoes().putIfAbsent(item, comissao);
                if (anterior != null && !anterior.equals(comissao)) {
                    pendencias.add("Contrato " + numero + ", item " + item + ": comissões conflitantes no lote.");
                    bloqueados.add(chave);
                }
            }
        }
        bloqueados.forEach(propostas::remove);
        return propostas;
    }

    private static BigDecimal lerDinheiro(String valor) {
        String texto = valor.replaceFirst("^R\\$\\s*", "").strip();
        if (texto.matches("\\d{1,3}(\\.\\d{3})+,\\d{1,2}")) texto = texto.replace(".", "");
        if (!texto.matches("\\d+([.,]\\d{1,2})?")) throw new IllegalArgumentException("Valor monetário inválido.");
        return new BigDecimal(texto.replace(',', '.'));
    }

    private static int clienteImportado(Map<String, Object> linha, List<Cliente> clientes, boolean padrao) {
        String local = NormalizadorContrato.normalizar(linha.get("CLIENTE_ID"));
        if (padrao || !local.isEmpty()) {
            int id = Integer.parseInt(local);
            if (clientes.stream().anyMatch(c -> c.getId() == id && c.isAtivo())) return id;
            throw new IllegalArgumentException("CLIENTE_ID inexistente ou inativo: " + id);
        }
        String externo = NormalizadorContrato.normalizar(linha.get("IdCliente"));
        String nome = TabelaDados.texto(linha.get("Cliente"));
        if (externo.isEmpty() || nome.isEmpty()) {
            throw new IllegalArgumentException("Informe CLIENTE_ID ou IdCliente com o nome do Cliente.");
        }
        List<Cliente> encontrados = clientes.stream().filter(c -> c.isAtivo()
            && NormalizadorContrato.normalizar(c.getIdentificacao()).equalsIgnoreCase(externo)
            && c.getNome().equalsIgnoreCase(nome)).toList();
        if (encontrados.size() != 1) {
            throw new IllegalArgumentException("Cliente externo sem correspondência única. Informe CLIENTE_ID.");
        }
        return encontrados.getFirst().getId();
    }

    private static StatusVenda lerEstado(String valor) {
        try {
            return StatusVenda.valueOf(valor.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Estado histórico desconhecido: " + valor);
        }
    }

    private void adicionarDivergencia(Contrato contrato, SolicitacaoAlteracao.Campo campo, String valor,
                                      Usuario conta, List<SolicitacaoAlteracao> pedidos,
                                      List<SolicitacaoAlteracao> divergencias) {
        SolicitacaoAlteracao pedido = preparar(contrato, campo, atual(contrato, campo), valor, conta, pedidos);
        if (pedido != null) divergencias.add(pedido);
    }

    private void prepararEstados(Contrato contrato, Map<Integer, StatusVenda> estados, boolean cargaInicial,
                                 Usuario conta, String nome, LocalDateTime agora,
                                 List<SolicitacaoAlteracao> pedidos, List<SolicitacaoAlteracao> divergencias,
                                 List<RegistroHistorico> eventos, List<String> pendencias, List<Venda> vendas) {
        List<RegistroHistorico> historico = repositorio.listarHistorico(contrato.getId());
        String origem = "Carga inicial de " + nome;
        for (var entrada : estados.entrySet()) {
            int item = entrada.getKey();
            StatusVenda proposto = entrada.getValue();
            if (!itemVinculado(vendas, contrato.getId(), item, conta)) {
                pendencias.add("Contrato " + contrato.getNumero() + ": ITEM_ID fora do contrato ou do escopo: " + item);
                continue;
            }
            List<RegistroHistorico> anteriores = historico.stream().filter(e -> e.itemId() == item).toList();
            StatusVenda inicial = statusOriginal(vendas, contrato.getId(), item);
            if (cargaInicial && anteriores.isEmpty() && inicial == StatusVenda.CADASTRADA) {
                UUID grupo = proposto == StatusVenda.CANCELADA ? UUID.randomUUID() : null;
                eventos.add(new RegistroHistorico(contrato.getId(), item, item, grupo, null, proposto, agora,
                    conta.getId(), conta.getClass().getSimpleName(), origem));
                continue;
            }
            if (!anteriores.isEmpty() && anteriores.getFirst().anterior() == null
                    && anteriores.getFirst().novo() == proposto && anteriores.getFirst().motivo().equals(origem)) {
                continue;
            }
            StatusVenda atual = anteriores.isEmpty() ? inicial : anteriores.getLast().novo();
            if (atual == proposto) continue;
            var pedido = preparar(contrato, SolicitacaoAlteracao.Campo.ESTADO_ITEM,
                versaoEstado(anteriores, inicial), item + ":" + proposto + ":" + nome, conta, pedidos);
            if (pedido != null) divergencias.add(pedido);
        }
    }

    private void prepararComissoes(Contrato contrato, Map<Integer, ComissaoImportada> entradas, Usuario conta,
                                   List<SolicitacaoAlteracao> pedidos, List<SolicitacaoAlteracao> divergencias,
                                   List<String> pendencias, List<Venda> vendas) {
        for (ComissaoImportada entrada : entradas.values()) {
            if (!itemVinculado(vendas, contrato.getId(), entrada.itemId(), conta)) {
                pendencias.add("Contrato " + contrato.getNumero() + ": comissão sem vínculo inequívoco com ITEM_ID "
                    + entrada.itemId() + ".");
                continue;
            }
            if (pedidos.stream().anyMatch(p -> p.contratoId() == contrato.getId()
                    && p.campo() == SolicitacaoAlteracao.Campo.COMISSAO_ITEM
                    && p.proposto().equals(entrada.proposta()))) continue;
            var aprovada = ComissaoImportada.aprovada(pedidos, contrato.getId(), entrada.itemId());
            if (aprovada.isPresent()) {
                ComissaoImportada atual = ComissaoImportada.ler(aprovada.get().proposto());
                if (atual.valor().equals(entrada.valor())
                        && java.util.Objects.equals(atual.mensalidade(), entrada.mensalidade())) continue;
            }
            var pedido = preparar(contrato, SolicitacaoAlteracao.Campo.COMISSAO_ITEM,
                ComissaoImportada.anterior(aprovada), entrada.proposta(), conta, pedidos);
            if (pedido != null) divergencias.add(pedido);
        }
    }

    private static boolean itemVinculado(List<Venda> vendas, int contratoId, int itemId, Usuario conta) {
        return vendas.stream().filter(v -> v.getEstado() == EstadoVenda.CONFIRMADA
                && Integer.valueOf(contratoId).equals(v.getContratoId())
                && (!(conta instanceof Vendedor) || v.getVendedorId() == conta.getId()))
            .flatMap(v -> v.getItens().stream()).filter(i -> i.getId() == itemId).limit(2).count() == 1;
    }

    private static StatusVenda statusOriginal(List<Venda> vendas, int contratoId, int itemId) {
        return vendas.stream().filter(v -> Integer.valueOf(contratoId).equals(v.getContratoId()))
            .flatMap(v -> v.getItens().stream()).filter(i -> i.getId() == itemId)
            .map(ItemVenda::getStatus).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Item não encontrado no contrato."));
    }

    private static String versaoEstado(List<RegistroHistorico> eventos, StatusVenda inicial) {
        StatusVenda estado = eventos.isEmpty() ? inicial : eventos.getLast().novo();
        return estado + ":" + eventos.size();
    }

    public List<RegistroCadastroImportado> consultarCadastros(int contratoId, Usuario autor) {
        autorizacao.exigirResponsavelPorCancelamentoOuReativacao(autor);
        return repositorio.listarCadastrosImportados().stream()
            .filter(cadastro -> cadastro.contratoId() == contratoId).toList();
    }

    public List<SolicitacaoAlteracao> consultarComissoes(int contratoId, Usuario autor) {
        autorizacao.exigirResponsavelPorCancelamentoOuReativacao(autor);
        return repositorio.listarSolicitacoes().stream()
            .filter(p -> p.contratoId() == contratoId && p.campo() == SolicitacaoAlteracao.Campo.COMISSAO_ITEM)
            .toList();
    }

    public SolicitacaoAlteracao solicitar(int contratoId, SolicitacaoAlteracao.Campo campo, String valor,
                                         Usuario autor) {
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            Usuario conta = autorizacao.exigirContaAtiva(autor);
            exigirEscopo(conta, contratoId);
            Contrato contrato = contrato(contratoId);
            if (campo == null) throw new IllegalArgumentException("Informe o campo.");
            String valorValidado = Validador.textoObrigatorio(valor, "Valor proposto");
            List<SolicitacaoAlteracao> pedidos = new ArrayList<>(repositorio.listarSolicitacoes());
            String proposto = switch (campo) {
                case CLIENTE_ID -> Integer.toString(validarCliente(valorValidado));
                case ATIVO -> Boolean.toString(validarAtivo(valorValidado));
                case REATIVACAO_ITEM -> Integer.toString(Integer.parseInt(valorValidado));
                case ESTADO_ITEM, COMISSAO_ITEM -> throw new IllegalArgumentException("Este campo deve vir da importação.");
            };
            String anterior = campo == SolicitacaoAlteracao.Campo.REATIVACAO_ITEM
                ? grupoCancelado(contratoId, Integer.parseInt(proposto), conta) : atual(contrato, campo);
            SolicitacaoAlteracao pedido = preparar(contrato, campo, anterior, proposto, conta, pedidos);
            if (pedido == null) throw new IllegalArgumentException("Valor atual ou solicitação já registrada.");
            repositorio.gravarRevisoes(List.of(), List.of(pedido));
            return pedido;
        }
    }

    public List<SolicitacaoAlteracao> listar(Usuario autor) {
        Usuario conta = autorizacao.exigirContaAtiva(autor);
        return repositorio.listarSolicitacoes().stream()
            .filter(p -> !(conta instanceof Vendedor) || p.solicitanteId() == conta.getId()).toList();
    }

    public DecisaoAlteracao revisar(int pedidoId, Usuario revisor, boolean aprovar, String motivo) {
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            Usuario conta = autorizacao.exigirContaAtiva(revisor);
            if (!conta.podeAprovarAlteracoes()) throw new IllegalArgumentException("Revisão exige Apoio ou ADM.");
            List<SolicitacaoAlteracao> pedidos = repositorio.listarSolicitacoes();
            SolicitacaoAlteracao pedido = pedidos.stream()
                .filter(p -> p.id() == pedidoId && p.status() == StatusSolicitacao.PENDENTE)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Solicitação pendente inexistente."));
            if (pedido.solicitanteId() == conta.getId()) {
                throw new IllegalArgumentException("A revisão exige solicitação de outro usuário.");
            }
            Contrato contrato = contrato(pedido.contratoId());
            List<Contrato> alterados = List.of();
            List<RegistroHistorico> eventos = List.of();
            String justificativa = Validador.textoObrigatorio(motivo, "Motivo");
            if (aprovar && pedido.campo() == SolicitacaoAlteracao.Campo.REATIVACAO_ITEM) {
                eventos = ServicoCancelamento.prepararTransicao(contrato.getId(), Integer.parseInt(pedido.proposto()),
                    StatusVenda.CADASTRADA, conta, "Solicitação " + pedido.id() + ": " + justificativa,
                    java.util.UUID.fromString(pedido.anterior()), repositorio.listarVendas(),
                    repositorio.listarHistorico(contrato.getId()));
            } else if (aprovar && pedido.campo() == SolicitacaoAlteracao.Campo.ESTADO_ITEM) {
                String[] proposta = pedido.proposto().split(":", 3);
                if (proposta.length < 2) throw new IllegalArgumentException("Proposta de estado inválida.");
                int item = Integer.parseInt(proposta[0]);
                StatusVenda destino = lerEstado(proposta[1]);
                String origem = proposta.length == 3 ? " (arquivo " + proposta[2] + ")" : "";
                List<RegistroHistorico> historico = repositorio.listarHistorico(contrato.getId());
                List<Venda> vendas = repositorio.listarVendas();
                if (!versaoEstado(historico.stream().filter(e -> e.itemId() == item).toList(),
                        statusOriginal(vendas, contrato.getId(), item))
                        .equals(pedido.anterior())) {
                    throw new IllegalArgumentException("O item mudou após o pedido. Importe novamente.");
                }
                eventos = ServicoCancelamento.prepararTransicao(contrato.getId(), item, destino, conta,
                    "Solicitação " + pedido.id() + ": " + justificativa + origem,
                    destino == StatusVenda.CANCELADA ? UUID.randomUUID() : null, repositorio.listarVendas(), historico);
            } else if (aprovar && pedido.campo() == SolicitacaoAlteracao.Campo.COMISSAO_ITEM) {
                var comissao = ComissaoImportada.ler(pedido.proposto());
                var aprovada = ComissaoImportada.aprovada(pedidos, contrato.getId(), comissao.itemId());
                if (!ComissaoImportada.anterior(aprovada).equals(pedido.anterior())
                        || !itemVinculado(repositorio.listarVendas(), contrato.getId(), comissao.itemId(), conta)) {
                    throw new IllegalArgumentException("A comissão aprovada ou o vínculo mudou após o pedido.");
                }
            } else if (aprovar) {
                if (!atual(contrato, pedido.campo()).equals(pedido.anterior())) {
                    throw new IllegalArgumentException("O campo mudou após o pedido. Registre nova solicitação.");
                }
                int cliente = contrato.getClienteId();
                boolean ativo = contrato.isAtivo();
                switch (pedido.campo()) {
                    case CLIENTE_ID -> {
                        cliente = validarCliente(pedido.proposto());
                        if (repositorio.listarVendas().stream()
                                .anyMatch(v -> Integer.valueOf(contrato.getId()).equals(v.getContratoId()))) {
                            throw new IllegalArgumentException("O contrato possui vendas vinculadas ao cliente atual.");
                        }
                    }
                    case ATIVO -> ativo = validarAtivo(pedido.proposto());
                }
                alterados = List.of(Contrato.restaurar(contrato.getId(), contrato.getEmpresaId(), contrato.getNumero(), cliente, ativo));
            }
            var decisao = new DecisaoAlteracao(pedido.id(), conta.getId(), conta.getClass().getSimpleName(),
                LocalDateTime.now(), aprovar ? StatusSolicitacao.APROVADA : StatusSolicitacao.RECUSADA,
                justificativa);
            repositorio.gravarRevisoes(alterados, List.of(new SolicitacaoAlteracao(pedido.id(),
                pedido.contratoId(), pedido.solicitanteId(), pedido.perfil(), pedido.criadaEm(),
                pedido.campo(), pedido.anterior(), pedido.proposto(), decisao)), eventos);
            return decisao;
        }
    }

    private SolicitacaoAlteracao preparar(Contrato contrato, SolicitacaoAlteracao.Campo campo,
                                         String anterior, String proposto, Usuario conta,
                                         List<SolicitacaoAlteracao> pedidos) {
        if (anterior.equals(proposto) || pedidos.stream().anyMatch(p -> p.contratoId() == contrato.getId()
                && p.campo() == campo && p.anterior().equals(anterior)
                && (campo == SolicitacaoAlteracao.Campo.ESTADO_ITEM
                    ? java.util.Arrays.equals(java.util.Arrays.copyOf(p.proposto().split(":", 3), 2),
                        java.util.Arrays.copyOf(proposto.split(":", 3), 2))
                    : p.proposto().equals(proposto))
                && p.status() != StatusSolicitacao.APROVADA)) {
            return null;
        }
        int id = Math.incrementExact(pedidos.stream().mapToInt(SolicitacaoAlteracao::id).max().orElse(0));
        var pedido = new SolicitacaoAlteracao(id, contrato.getId(), conta.getId(), conta.getClass().getSimpleName(),
            LocalDateTime.now(), campo, anterior, proposto, null);
        pedidos.add(pedido);
        return pedido;
    }

    private String grupoCancelado(int contratoId, int itemId, Usuario conta) {
        if (conta instanceof Vendedor && repositorio.listarVendas().stream().noneMatch(v ->
                Integer.valueOf(contratoId).equals(v.getContratoId()) && v.getVendedorId() == conta.getId()
                    && v.getItens().stream().anyMatch(item -> item.getId() == itemId))) {
            throw new IllegalArgumentException("Item fora do escopo do vendedor.");
        }
        return repositorio.listarHistorico(contratoId).reversed().stream()
            .filter(evento -> evento.itemId() == itemId).findFirst()
            .filter(evento -> evento.novo() == StatusVenda.CANCELADA)
            .map(evento -> evento.grupo().toString())
            .orElseThrow(() -> new IllegalArgumentException("Item cancelado não encontrado."));
    }

    private void exigirEscopo(Usuario conta, int contratoId) {
        if (conta instanceof Vendedor && repositorio.listarVendas().stream().noneMatch(v ->
                Integer.valueOf(contratoId).equals(v.getContratoId()) && v.getVendedorId() == conta.getId())) {
            throw new IllegalArgumentException("Contrato fora do escopo do vendedor.");
        }
    }

    private Contrato contrato(int id) {
        List<Contrato> contratos = repositorio.listarContratos();
        Contrato contrato = contratos.stream().filter(c -> c.getId() == id)
            .findFirst().orElseThrow(() -> new IllegalArgumentException("Contrato inexistente."));
        if (contratos.stream().anyMatch(c -> c.getId() != id && c.chaveGlobal().equals(contrato.chaveGlobal()))) {
            throw new IllegalArgumentException("Número do contrato ambíguo. Encaminhe o conflito para revisão.");
        }
        return contrato;
    }

    private int validarCliente(String valor) {
        int id = Integer.parseInt(valor.strip());
        if (repositorio.listarClientes().stream().noneMatch(c -> c.getId() == id && c.isAtivo())) {
            throw new IllegalArgumentException("Cliente inexistente ou inativo: " + id);
        }
        return id;
    }

    private static boolean validarAtivo(String valor) {
        return switch (valor.strip().toLowerCase(Locale.ROOT)) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new IllegalArgumentException("ATIVO deve ser true ou false.");
        };
    }

    private static String atual(Contrato contrato, SolicitacaoAlteracao.Campo campo) {
        return switch (campo) {
            case CLIENTE_ID -> Integer.toString(contrato.getClienteId());
            case ATIVO -> Boolean.toString(contrato.isAtivo());
            case REATIVACAO_ITEM, ESTADO_ITEM, COMISSAO_ITEM -> throw new IllegalArgumentException("Informe o estado do item.");
        };
    }
}
