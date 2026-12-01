import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class ServicoVendas {
    private final RepositorioVendasExcel vendas;
    private final RepositorioUsuariosExcel usuarios;
    private final ServicoAutorizacao autorizacao;
    private final ExportadorVenda exportador;

    public ServicoVendas(RepositorioVendasExcel vendas, RepositorioUsuariosExcel usuarios) {
        this(vendas, usuarios, null);
    }

    public ServicoVendas(RepositorioVendasExcel vendas, RepositorioUsuariosExcel usuarios,
                         Path arquivoExportacao) {
        this.vendas = Objects.requireNonNull(vendas);
        this.usuarios = Objects.requireNonNull(usuarios);
        this.autorizacao = new ServicoAutorizacao(usuarios);
        this.exportador = arquivoExportacao == null ? null : new ExportadorVenda(arquivoExportacao);
    }

    public Cliente cadastrarCliente(Usuario solicitante, String identificacao, String nome) {
        Usuario autorizado = exigirRegistrador(solicitante);
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            String identificacaoValidada = Validador.textoObrigatorio(identificacao, "Identificação do cliente");
            if (vendas.listarClientes().stream().anyMatch(cliente ->
                    cliente.getIdentificacao().equalsIgnoreCase(identificacaoValidada))) {
                throw new IllegalArgumentException("A identificação do cliente já está cadastrada.");
            }
            Cliente cliente = new Cliente(vendas.proximoIdCliente(), identificacaoValidada, nome, true);
            vendas.salvar(cliente);
            return cliente;
        }
    }

    public Produto cadastrarProduto(Usuario solicitante, String codigo, String nome, String categoria,
                                    BigDecimal preco, String unidade, boolean permiteFracao) {
        exigirAdministradorCatalogo(solicitante);
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            String codigoValidado = Validador.textoObrigatorio(codigo, "Código do produto");
            if (vendas.listarProdutos().stream().anyMatch(produto ->
                    produto.getCodigo().equalsIgnoreCase(codigoValidado))) {
                throw new IllegalArgumentException("O código do produto já está cadastrado.");
            }
            Produto produto = new Produto(vendas.proximoIdProduto(), codigoValidado, nome, categoria,
                preco, unidade, permiteFracao, true);
            vendas.salvar(produto);
            return produto;
        }
    }

    public Contrato cadastrarContrato(Usuario solicitante, int clienteId, String numero) {
        return cadastrarContrato(solicitante, clienteId, "", numero);
    }

    public Contrato cadastrarContrato(Usuario solicitante, int clienteId, String empresaId, String numero) {
        exigirRegistrador(solicitante);
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            Cliente cliente = vendas.listarClientes().stream()
                .filter(c -> c.getId() == clienteId && c.isAtivo())
                .findFirst().orElseThrow(() -> new IllegalArgumentException(
                    "Cliente inexistente ou inativo."));
            Contrato contrato = Contrato.restaurar(vendas.proximoIdContrato(), empresaId == null ? "" : empresaId.trim(),
                numero, cliente.getId(), true);
            if (vendas.listarContratos().stream().anyMatch(c -> c.chaveGlobal().equals(contrato.chaveGlobal()))) {
                throw new IllegalArgumentException("O número do contrato já existe. Encaminhe o conflito para revisão.");
            }
            vendas.salvar(contrato);
            return contrato;
        }
    }

    public Venda criarRascunho(Usuario solicitante, int clienteId, String numeroContrato,
                               List<ItemSolicitado> itensSolicitados) {
        return criarRascunho(solicitante, clienteId, null, numeroContrato, itensSolicitados, null);
    }

    public Venda criarRascunho(Usuario solicitante, int clienteId, String numeroContrato,
                               List<ItemSolicitado> itensSolicitados, String empresa,
                               boolean nova) {
        return criarRascunho(solicitante, clienteId, null, numeroContrato, itensSolicitados,
            DadosVendaExportacao.criar(empresa, nova));
    }

    public Venda criarRascunho(Usuario solicitante, int clienteId, String empresaId,
                               String numeroContrato, List<ItemSolicitado> itensSolicitados) {
        return criarRascunho(solicitante, clienteId, empresaId, numeroContrato, itensSolicitados, null);
    }

    public Venda criarRascunho(Usuario solicitante, int clienteId, String empresaId,
                               String numeroContrato, List<ItemSolicitado> itensSolicitados,
                               String empresaExportacao, boolean nova) {
        return criarRascunho(solicitante, clienteId, empresaId, numeroContrato, itensSolicitados,
            DadosVendaExportacao.criar(empresaExportacao, nova));
    }

    private Venda criarRascunho(Usuario solicitante, int clienteId, String empresaId, String numeroContrato,
                                List<ItemSolicitado> itensSolicitados,
                                DadosVendaExportacao metadados) {
        Usuario autorizado = exigirRegistrador(solicitante);
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            Cliente cliente = vendas.listarClientes().stream()
                .filter(c -> c.getId() == clienteId && c.isAtivo())
                .findFirst().orElseThrow(() -> new IllegalArgumentException(
                    "Cliente inexistente ou inativo."));
            Integer contratoId = resolverContrato(empresaId, numeroContrato, cliente.getId());
            if (itensSolicitados == null || itensSolicitados.isEmpty()) {
                throw new IllegalArgumentException("A venda deve conter ao menos um item.");
            }

            Map<Integer, Produto> produtosAtivos = new LinkedHashMap<>();
            for (Produto produto : vendas.listarProdutos()) {
                if (produto.isAtivo()) produtosAtivos.put(produto.getId(), produto);
            }
            List<ItemVenda> itens = new ArrayList<>();
            int proximoIdItem = vendas.proximoIdItem();
            for (ItemSolicitado solicitado : itensSolicitados) {
                if (solicitado == null) throw new IllegalArgumentException("Item da venda inválido.");
                Produto produto = produtosAtivos.get(solicitado.produtoId());
                ItemVenda item = ItemVenda.rascunho(proximoIdItem++, solicitado.produtoId(),
                    solicitado.quantidade());
                item.confirmar(produto);
                itens.add(item);
            }

            Venda venda = Venda.rascunho(vendas.proximoIdVenda(), cliente.getId(),
                autorizado.getId(), contratoId, LocalDateTime.now(), itens);
            if (metadados == null) vendas.salvar(venda);
            else vendas.salvar(venda, metadados);
            return venda;
        }
    }

    public Venda confirmar(Usuario solicitante, int vendaId) {
        Usuario autorizado = exigirRegistrador(solicitante);
        synchronized (RepositorioUsuariosExcel.BLOQUEIO_ESCRITA) {
            Venda rascunho = vendas.listarVendas().stream()
                .filter(venda -> venda.getId() == vendaId)
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Venda não encontrada."));
            if (autorizado instanceof Vendedor && rascunho.getVendedorId() != autorizado.getId()) {
                throw new IllegalArgumentException("Vendedor só pode confirmar as próprias vendas.");
            }
            validarClienteContratoAtivos(rascunho);
            Map<Integer, Produto> produtosAtivos = new LinkedHashMap<>();
            for (Produto produto : vendas.listarProdutos()) {
                if (produto.isAtivo()) produtosAtivos.put(produto.getId(), produto);
            }
            Venda confirmada = rascunho.confirmar(produtosAtivos, LocalDateTime.now());
            vendas.salvar(confirmada);
            exportar(confirmada);
            return confirmada;
        }
    }

    public void sincronizarVendasExportacao() {
        if (exportador == null) return;
        Map<Integer, DadosVendaExportacao> metadados = vendas.listarMetadadosExportacao();
        if (metadados.isEmpty()) return;

        Map<Integer, Cliente> clientes = new LinkedHashMap<>();
        for (Cliente cliente : vendas.listarClientes()) clientes.put(cliente.getId(), cliente);
        Map<Integer, Contrato> contratos = new LinkedHashMap<>();
        for (Contrato contrato : vendas.listarContratos()) contratos.put(contrato.getId(), contrato);
        Map<Integer, Usuario> usuariosPorId = new LinkedHashMap<>();
        try {
            for (Usuario usuario : usuarios.listar()) usuariosPorId.put(usuario.getId(), usuario);
        } catch (PersistenciaUsuariosException e) {
            throw new PersistenciaVendasException(
                "Não foi possível carregar os vendedores para sincronizar as vendas.", e);
        }
        for (Venda venda : vendas.listarVendas()) {
            if (venda.getEstado() == EstadoVenda.CONFIRMADA
                    && metadados.containsKey(venda.getId())) {
                exportar(venda, clientes, contratos, usuariosPorId, metadados.get(venda.getId()));
            }
        }
    }

    private void exportar(Venda venda) {
        if (exportador == null) return;
        Map<Integer, DadosVendaExportacao> metadados = vendas.listarMetadadosExportacao();
        DadosVendaExportacao dados = metadados.get(venda.getId());
        if (dados == null) return;

        Map<Integer, Cliente> clientes = new LinkedHashMap<>();
        for (Cliente cliente : vendas.listarClientes()) clientes.put(cliente.getId(), cliente);
        Map<Integer, Contrato> contratos = new LinkedHashMap<>();
        for (Contrato contrato : vendas.listarContratos()) contratos.put(contrato.getId(), contrato);
        Map<Integer, Usuario> usuariosPorId = new LinkedHashMap<>();
        try {
            for (Usuario usuario : usuarios.listar()) usuariosPorId.put(usuario.getId(), usuario);
        } catch (PersistenciaUsuariosException e) {
            throw new PersistenciaVendasException("Venda " + venda.getId()
                + " confirmada na base geral, mas não foi possível carregar o vendedor para exportação.", e);
        }
        exportar(venda, clientes, contratos, usuariosPorId, dados);
    }

    private void exportar(Venda venda, Map<Integer, Cliente> clientes,
                          Map<Integer, Contrato> contratos, Map<Integer, Usuario> usuariosPorId,
                          DadosVendaExportacao metadados) {
        Cliente cliente = clientes.get(venda.getClienteId());
        Usuario vendedor = usuariosPorId.get(venda.getVendedorId());
        String numeroContrato = venda.getContratoId() == null
            ? "" : contratos.get(venda.getContratoId()).getNumero();
        if (cliente == null || vendedor == null) {
            throw new PersistenciaVendasException("Venda " + venda.getId()
                + " confirmada, mas faltam dados do cliente ou vendedor para exportação.");
        }
        try {
            exportador.registrar(venda, cliente, numeroContrato, vendedor.getNome(), metadados);
        } catch (IOException e) {
            throw new PersistenciaVendasException("Venda " + venda.getId()
                + " foi confirmada na base geral, mas não foi sincronizada em vendas.xlsx.", e);
        } catch (IllegalArgumentException e) {
            throw new PersistenciaVendasException("Venda " + venda.getId()
                + " foi confirmada na base geral, mas não foi sincronizada em vendas.xlsx: "
                + e.getMessage(), e);
        }
    }

    public List<Cliente> listarClientesAtivos(Usuario solicitante) {
        exigirRegistrador(solicitante);
        return vendas.listarClientes().stream().filter(Cliente::isAtivo).toList();
    }

    public List<Produto> listarProdutosAtivos(Usuario solicitante) {
        exigirRegistrador(solicitante);
        return vendas.listarProdutos().stream().filter(Produto::isAtivo).toList();
    }

    public List<Venda> listarVendas(Usuario solicitante) {
        Usuario autorizado = autorizacao.exigirContaAtiva(solicitante);
        List<Venda> existentes = vendas.listarVendas();
        if (autorizado instanceof Administrador || autorizado instanceof Apoio) return existentes;
        return existentes.stream().filter(venda -> venda.getVendedorId() == autorizado.getId()).toList();
    }

    Map<Integer, Integer> contarItensPorContrato(List<? extends VendaComercial> vendasVisiveis) {
        Map<Integer, Integer> itensPorContrato = new LinkedHashMap<>();
        for (VendaComercial venda : vendasVisiveis) {
            if (venda.getContratoId() != null) {
                itensPorContrato.merge(venda.getContratoId(), venda.getItens().size(), Integer::sum);
            }
        }
        return itensPorContrato;
    }

    List<ResumoProduto> resumirProdutosRepetidos(List<Venda> vendasVisiveis) {
        Map<ProdutoNoContrato, List<ItemVenda>> grupos = new LinkedHashMap<>();
        for (Venda venda : vendasVisiveis) {
            if (venda.getContratoId() == null) continue;
            for (ItemVenda item : venda.getItens()) {
                var chave = new ProdutoNoContrato(venda.getContratoId(), item.getProdutoId());
                grupos.computeIfAbsent(chave, ignorado -> new ArrayList<>()).add(item);
            }
        }

        Map<Integer, String> codigos = new LinkedHashMap<>();
        for (Produto produto : vendas.listarProdutos()) {
            codigos.put(produto.getId(), produto.getCodigo());
        }

        List<ResumoProduto> resumos = new ArrayList<>();
        for (var grupo : grupos.entrySet()) {
            List<ItemVenda> itens = grupo.getValue();
            if (itens.size() < 2) continue;
            ProdutoNoContrato chave = grupo.getKey();
            BigDecimal quantidade = itens.stream().map(ItemVenda::getQuantidade)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            String codigo = codigos.getOrDefault(chave.produtoId(), "Produto " + chave.produtoId());
            resumos.add(new ResumoProduto(chave.contratoId(), codigo, itens.size(), quantidade));
        }
        return resumos;
    }

    private record ProdutoNoContrato(int contratoId, int produtoId) {}

    record ResumoProduto(int contratoId, String codigoProduto, int itens, BigDecimal quantidade) {}

    private Integer resolverContrato(String empresaId, String numero, int clienteId) {
        if (numero == null || numero.isBlank()) return null;
        String chave = Contrato.chaveGlobal(numero);
        List<Contrato> encontrados = vendas.listarContratos().stream()
            .filter(c -> c.chaveGlobal().equals(chave))
            .toList();
        if (encontrados.isEmpty()) throw new IllegalArgumentException("Contrato não cadastrado. Deixe em branco para venda sem contrato.");
        if (encontrados.size() > 1) {
            throw new IllegalArgumentException("Número do contrato ambíguo. Encaminhe o conflito para revisão.");
        }
        Contrato contrato = encontrados.getFirst();
        if (empresaId != null && !contrato.getEmpresaId().equalsIgnoreCase(empresaId.strip())) {
            throw new IllegalArgumentException("O contrato pertence a outra empresa. Encaminhe o conflito para revisão.");
        }
        if (!contrato.isAtivo()) throw new IllegalArgumentException("Contrato inativo.");
        if (contrato.getClienteId() != clienteId) {
            throw new IllegalArgumentException("O contrato pertence a outro cliente.");
        }
        return contrato.getId();
    }

    private void validarClienteContratoAtivos(Venda venda) {
        Cliente cliente = vendas.listarClientes().stream()
            .filter(c -> c.getId() == venda.getClienteId())
            .findFirst().orElseThrow(() -> new IllegalArgumentException("Cliente da venda não encontrado."));
        if (!cliente.isAtivo()) throw new IllegalArgumentException("Cliente da venda está inativo.");
        if (venda.getContratoId() != null) {
            Contrato contrato = vendas.listarContratos().stream()
                .filter(c -> c.getId() == venda.getContratoId())
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Contrato da venda não encontrado."));
            if (!contrato.isAtivo() || contrato.getClienteId() != cliente.getId()) {
                throw new IllegalArgumentException("Contrato inativo ou vinculado a outro cliente.");
            }
        }
    }

    private Usuario exigirRegistrador(Usuario solicitante) {
        Usuario usuario = autorizacao.exigirContaAtiva(solicitante);
        if (!(usuario instanceof Vendedor) && !(usuario instanceof Administrador)) {
            throw new IllegalArgumentException("Somente vendedor ou administrador pode operar vendas.");
        }
        return usuario;
    }

    private Usuario exigirAdministradorCatalogo(Usuario solicitante) {
        Usuario usuario = autorizacao.exigirContaAtiva(solicitante);
        if (!(usuario instanceof Administrador) || !usuario.podeGerenciarCatalogo()) {
            throw new IllegalArgumentException("Apenas um administrador ativo pode cadastrar produtos.");
        }
        return usuario;
    }

    public record ItemSolicitado(int produtoId, BigDecimal quantidade) {
        public ItemSolicitado {
            Validador.inteiroPositivo(produtoId, "ID do produto");
            if (quantidade == null || quantidade.signum() <= 0) {
                throw new IllegalArgumentException("A quantidade deve ser positiva.");
            }
        }
    }
}
