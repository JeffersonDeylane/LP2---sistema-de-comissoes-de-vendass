package lp2.processamento;

import java.math.BigDecimal;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;

public final class NormalizadorContrato {
    private NormalizadorContrato() {}
    /** Remove somente o sufixo artificial .0, sem perder zeros à esquerda. */
    public static String normalizar(Object valor) {
        if (valor == null) return "";
        String s = valor instanceof Number ? new BigDecimal(valor.toString()).stripTrailingZeros().toPlainString() : valor.toString().trim();
        return s.trim().replaceFirst("^(\\d+)\\.0+$", "$1");
    }

    public static String normalizarCelula(Cell celula, DataFormatter formatador) {
        if (celula == null) return "";
        CellType tipo = celula.getCellType() == CellType.FORMULA
            ? celula.getCachedFormulaResultType() : celula.getCellType();
        if (tipo == CellType.NUMERIC) {
            var estilo = celula.getCellStyle();
            String exibido = formatador.formatRawCellContents(celula.getNumericCellValue(),
                estilo.getDataFormat(), estilo.getDataFormatString());
            if (exibido.matches("0[0-9]+")) return exibido;
            return normalizar(celula.getNumericCellValue());
        }
        if (tipo == CellType.STRING) return normalizar(celula.getStringCellValue());
        return normalizar(formatador.formatCellValue(celula));
    }
    /** Repete o tratamento sequencial dos prefixos feito pelo Python. */
    public static String normalizarChip(Object valor) {
        String s = normalizar(valor);
        for (String p : new String[]{"9700", "136", "9500", "63700", "9070", "68200", "2914", "4800", "94700"}) {
            if (s.startsWith(p)) s = s.substring(p.length());
        }
        return s;
    }
}
