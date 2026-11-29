package lp2.processamento;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Une os analíticos recém-gerados em dados/exportacao/vendas.xlsx. */
public final class ConsolidadorVendas {
    private static final String ABA_REGISTROS_SISTEMA = "CADASTROS_SISTEMA";

    public Path consolidar(List<Path> arquivos, Path destino) throws IOException {
        if (arquivos.isEmpty()) return null;
        TabelaDados registrosSistema = lerRegistrosSistema(destino);
        TabelaDados consolidada = null;
        for (Path arquivo : arquivos) {
            TabelaDados origem = PlanilhasIO.ler(arquivo, "Analítico");
            if (consolidada == null) consolidada = new TabelaDados(origem.colunas());
            for (String coluna : origem.colunas()) consolidada.adicionarColuna(coluna, null);
            for (Map<String, Object> linha : origem.linhas()) consolidada.adicionarLinha(linha);
        }
        adicionarRegistrosSistema(consolidada, registrosSistema);
        PlanilhasIO.salvarAnalitico(consolidada, destino, registrosSistema);
        return destino;
    }

    private static TabelaDados lerRegistrosSistema(Path destino) throws IOException {
        if (Files.notExists(destino)) return null;
        return PlanilhasIO.lerTodasAbas(destino).get(ABA_REGISTROS_SISTEMA);
    }

    private static void adicionarRegistrosSistema(TabelaDados consolidada,
                                                   TabelaDados registrosSistema) {
        if (registrosSistema == null) return;
        for (String coluna : registrosSistema.colunas()) {
            if (!coluna.equals("ID_VENDA") && !coluna.equals("ID_ITEM")) {
                consolidada.adicionarColuna(coluna, null);
            }
        }
        for (Map<String, Object> registro : registrosSistema.linhas()) {
            Map<String, Object> linha = new LinkedHashMap<>();
            for (String coluna : consolidada.colunas()) {
                if (!coluna.equals("ID_VENDA") && !coluna.equals("ID_ITEM")) {
                    linha.put(coluna, registro.get(coluna));
                }
            }
            consolidada.adicionarLinha(linha);
        }
    }
}
