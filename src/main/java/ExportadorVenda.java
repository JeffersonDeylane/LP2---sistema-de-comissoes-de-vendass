import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lp2.processamento.PlanilhasIO;
import lp2.processamento.TabelaDados;
import lp2.processamento.TratadorAnalitico;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

public final class ExportadorVenda {
    public static final String ABA_REGISTROS_SISTEMA = "CADASTROS_SISTEMA";
    private static final String ABA_ANALITICO = "Analítico";
    private static final List<String> COLUNAS_INTERNAS = List.of("ID_VENDA", "ID_ITEM");

    private final Path arquivo;

    public ExportadorVenda(Path arquivo) {
        if (arquivo == null) throw new IllegalArgumentException("O caminho de exportação é obrigatório.");
        this.arquivo = arquivo.toAbsolutePath().normalize();
    }

    public void registrar(Venda venda, Cliente cliente, String contrato, String vendedor,
                          DadosVendaExportacao metadados) throws IOException {
        if (venda == null || venda.getEstado() != EstadoVenda.CONFIRMADA) {
            throw new IllegalArgumentException("Somente vendas confirmadas podem ser exportadas.");
        }
        if (cliente == null || vendedor == null || metadados == null) {
            throw new IllegalArgumentException("Faltam dados obrigatórios para exportar a venda.");
        }

        TabelaDados entrada = new TabelaDados(List.of(
            "ID_ITEM", "Contrato", "Cliente", "Vendedor", "Valor", "TipoVenda",
            "DataInstalacao", "FormaPagamento", "Produtos", "Supervisor"));
        for (ItemVenda item : venda.getItens()) {
            Map<String, Object> linha = new LinkedHashMap<>();
            linha.put("ID_ITEM", item.getId());
            linha.put("Contrato", contrato == null ? "" : contrato);
            linha.put("Cliente", cliente.getNome());
            linha.put("Vendedor", vendedor);
            linha.put("Valor", item.getSubtotal());
            linha.put("TipoVenda", metadados.tipoVenda());
            linha.put("DataInstalacao", venda.getCriadaEm().toLocalDate());
            linha.put("FormaPagamento", "");
            linha.put("Produtos", item.getNomeProduto());
            linha.put("Supervisor", "");
            entrada.adicionarLinha(linha);
        }
        TabelaDados tratada = new TratadorAnalitico().tratar(
            entrada, metadados.empresa() + ".xlsx");
        adicionarAoArquivo(venda.getId(), tratada);
    }

    private void adicionarAoArquivo(int vendaId, TabelaDados linhas) throws IOException {
        byte[] versaoAnterior = Files.exists(arquivo) ? Files.readAllBytes(arquivo) : null;
        try (Workbook workbook = versaoAnterior == null
                ? new XSSFWorkbook()
                : WorkbookFactory.create(new ByteArrayInputStream(versaoAnterior))) {
            Sheet analiticoExistente = workbook.getSheet(ABA_ANALITICO);
            if (versaoAnterior != null && analiticoExistente == null) {
                throw new IOException("Aba " + ABA_ANALITICO + " não encontrada em " + arquivo);
            }

            TabelaDados analitico = analiticoExistente == null
                ? new TabelaDados(colunasRelatorio(linhas))
                : PlanilhasIO.ler(arquivo, ABA_ANALITICO);
            TabelaDados registros = workbook.getSheet(ABA_REGISTROS_SISTEMA) == null
                ? new TabelaDados(colunasRegistros(linhas))
                : PlanilhasIO.lerTodasAbas(arquivo).get(ABA_REGISTROS_SISTEMA);
            if (registros == null) {
                throw new IOException("Não foi possível ler a aba " + ABA_REGISTROS_SISTEMA + ".");
            }

            Set<String> chaves = lerChaves(registros);
            int adicionados = 0;
            for (Map<String, Object> linha : linhas.linhas()) {
                int itemId = TabelaDados.inteiro(linha.get("ID_ITEM"));
                String chave = vendaId + ":" + itemId;
                if (!chaves.add(chave)) continue;

                Map<String, Object> linhaRelatorio = removerColuna(linha, "ID_ITEM");
                adicionarLinhaAlinhada(analitico, linhaRelatorio);

                Map<String, Object> linhaRegistro = new LinkedHashMap<>();
                linhaRegistro.put("ID_VENDA", vendaId);
                linhaRegistro.put("ID_ITEM", itemId);
                linhaRegistro.putAll(linhaRelatorio);
                adicionarLinhaAlinhada(registros, linhaRegistro);
                adicionados++;
            }
            if (adicionados == 0) return;

            PlanilhasIO.escreverTabela(workbook, ABA_ANALITICO, analitico, true);
            PlanilhasIO.escreverTabela(workbook, ABA_REGISTROS_SISTEMA, registros, false);
            workbook.setSheetHidden(workbook.getSheetIndex(ABA_REGISTROS_SISTEMA), true);
            PlanilhasIO.salvarComBackup(workbook, arquivo, versaoAnterior, verificado -> {
                if (verificado.getSheet(ABA_ANALITICO) == null
                        || verificado.getSheet(ABA_REGISTROS_SISTEMA) == null
                        || !verificado.isSheetHidden(
                            verificado.getSheetIndex(ABA_REGISTROS_SISTEMA))) {
                    throw new IllegalArgumentException("A planilha exportada está incompleta.");
                }
            });
        }
    }

    private static Set<String> lerChaves(TabelaDados registros) throws IOException {
        if (!registros.temColuna("ID_VENDA") || !registros.temColuna("ID_ITEM")) {
            throw new IOException("Cabeçalho inválido na aba " + ABA_REGISTROS_SISTEMA + ".");
        }
        Set<String> resultado = new HashSet<>();
        for (Map<String, Object> linha : registros.linhas()) {
            resultado.add(TabelaDados.inteiro(linha.get("ID_VENDA")) + ":"
                + TabelaDados.inteiro(linha.get("ID_ITEM")));
        }
        return resultado;
    }

    private static List<String> colunasRelatorio(TabelaDados linhas) {
        List<String> resultado = new ArrayList<>(linhas.colunas());
        resultado.remove("ID_ITEM");
        return resultado;
    }

    private static List<String> colunasRegistros(TabelaDados linhas) {
        List<String> resultado = new ArrayList<>(COLUNAS_INTERNAS);
        resultado.addAll(colunasRelatorio(linhas));
        return resultado;
    }

    private static Map<String, Object> removerColuna(Map<String, Object> linha, String coluna) {
        Map<String, Object> resultado = new LinkedHashMap<>(linha);
        resultado.remove(coluna);
        return resultado;
    }

    private static void adicionarLinhaAlinhada(TabelaDados destino, Map<String, Object> valores) {
        for (String coluna : valores.keySet()) destino.adicionarColuna(coluna, null);
        Map<String, Object> alinhada = new LinkedHashMap<>();
        for (String coluna : destino.colunas()) alinhada.put(coluna, valores.get(coluna));
        destino.adicionarLinha(alinhada);
    }
}
