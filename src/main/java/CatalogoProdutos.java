import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/** Lê o catálogo Excel; nunca modifica nem salva a planilha. */
public final class CatalogoProdutos {
    private static final Path ARQUIVO = Path.of("dados", "catalogo_produtos.xlsx");
    private static final Pattern PRECO_RS =
        Pattern.compile("R\\$\\s*(\\d{1,3}(?:\\.\\d{3})*,\\d{2}|\\d+(?:\\.\\d{2})?)");

    private CatalogoProdutos() { }

    public static Map<String, List<String>> listarProdutos() throws IOException {
        Map<String, List<String>> catalogo = new LinkedHashMap<>();
        DataFormatter formatador = new DataFormatter();

        try (InputStream entrada = Files.newInputStream(ARQUIVO);
             Workbook arquivo = new XSSFWorkbook(entrada)) {
            Sheet aba = arquivo.getSheet("CATALOGO");
            if (aba == null) {
                throw new IOException("Aba CATALOGO não encontrada em " + ARQUIVO);
            }
            for (int i = 1; i <= aba.getLastRowNum(); i++) {
                Row linha = aba.getRow(i);
                if (linha == null) continue;
                String tipo = formatador.formatCellValue(linha.getCell(0)).trim().toUpperCase();
                String produto = formatador.formatCellValue(linha.getCell(1)).trim();
                if (!tipo.isEmpty() && !produto.isEmpty()) {
                    catalogo.computeIfAbsent(tipo, k -> new ArrayList<>()).add(produto);
                }
            }
        }
        return catalogo;
    }

    /** Exibe opções e devolve escolhas em memória. Nada é gravado no Excel. */
    public static List<String> adicionarProduto(Scanner scanner) throws IOException {
        Map<String, List<String>> catalogo = listarProdutos();
        List<String> escolhas = new ArrayList<>();
        if (catalogo.isEmpty()) {
            System.out.println("Nenhum produto cadastrado na planilha.");
            return escolhas;
        }

        List<String> tipos = new ArrayList<>(catalogo.keySet());
        while (true) {
            System.out.println("\n===== TIPOS DE PRODUTO =====");
            for (int i = 0; i < tipos.size(); i++) {
                System.out.println((i + 1) + " - " + tipos.get(i));
            }
            System.out.println("0 - Finalizar");
            System.out.print("Escolha o tipo: ");
            int escolhaTipo = lerNumero(scanner);
            if (escolhaTipo == 0) break;
            if (escolhaTipo < 1 || escolhaTipo > tipos.size()) {
                System.out.println("Tipo inválido.");
                continue;
            }

            String tipo = tipos.get(escolhaTipo - 1);
            List<String> produtos = catalogo.get(tipo);
            System.out.println("\n===== " + tipo + " =====");
            for (int i = 0; i < produtos.size(); i++) {
                System.out.println((i + 1) + " - " + produtos.get(i));
            }
            System.out.println("0 - Voltar");
            System.out.print("Escolha o produto: ");
            int escolhaProduto = lerNumero(scanner);
            if (escolhaProduto == 0) continue;
            if (escolhaProduto < 1 || escolhaProduto > produtos.size()) {
                System.out.println("Produto inválido.");
                continue;
            }
            String selecionado = tipo + " -> " + produtos.get(escolhaProduto - 1);
            escolhas.add(selecionado);
            System.out.println("Selecionado: " + selecionado);
        }
        return escolhas;
    }

    public static int importarParaBase(Path arquivoBase) throws IOException {
        RepositorioVendasExcel repositorio = new RepositorioVendasExcel(arquivoBase);
        Map<String, List<String>> catalogo = listarProdutos();
        List<Produto> existentes = repositorio.listarProdutos();
        Set<String> nomesExistentes = new HashSet<>();
        Set<String> codigosExistentes = new HashSet<>();
        for (Produto produto : existentes) {
            nomesExistentes.add(produto.getNome().trim().toUpperCase());
            codigosExistentes.add(produto.getCodigo().trim().toUpperCase());
        }

        List<Produto> novos = new ArrayList<>();
        int proximoId = repositorio.proximoIdProduto();
        int indiceCodigo = 1;
        for (Map.Entry<String, List<String>> tipoProdutos : catalogo.entrySet()) {
            String categoria = tipoProdutos.getKey();
            for (String descricao : tipoProdutos.getValue()) {
                if (nomesExistentes.contains(descricao.trim().toUpperCase())) continue;
                BigDecimal preco = primeiroPreco(descricao);
                String codigo;
                do {
                    codigo = "CAT-" + String.format("%03d", indiceCodigo++);
                } while (codigosExistentes.contains(codigo));

                Produto produto = new Produto(
                    proximoId++, codigo, descricao.trim(), categoria,
                    preco, null, false, true);
                novos.add(produto);
                nomesExistentes.add(descricao.trim().toUpperCase());
                codigosExistentes.add(codigo);
            }
        }

        for (Produto produto : novos) {
            repositorio.salvar(produto);
        }
        return novos.size();
    }

    private static BigDecimal primeiroPreco(String descricao) {
        Matcher matcher = PRECO_RS.matcher(descricao);
        if (!matcher.find()) {
            throw new IllegalArgumentException(
                "Não foi possível encontrar o preço em R$ no produto: " + descricao);
        }
        String valor = matcher.group(1).replace(".", "").replace(",", ".");
        return new BigDecimal(valor);
    }

    public static void main(String[] args) {
        Path base = args.length == 0
            ? Path.of("dados", "BASE_GERAL.xlsx")
            : Path.of(args[0]);
        try {
            int quantidade = importarParaBase(base);
            System.out.println("Produtos importados: " + quantidade);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("Não foi possível importar o catálogo: " + e.getMessage());
        }
    }

    private static int lerNumero(Scanner scanner) {
        try {
            return Integer.parseInt(scanner.nextLine().trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
