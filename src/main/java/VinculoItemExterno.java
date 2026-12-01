import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Objects;

record VinculoItemExterno(Chave chave, int itemId, int responsavelId, String perfil,
                          LocalDateTime dataHora, String arquivo, String motivo) {
    VinculoItemExterno {
        Objects.requireNonNull(chave);
        Validador.inteiroPositivo(itemId, "ITEM_ID");
        Validador.inteiroPositivo(responsavelId, "Responsável");
        Objects.requireNonNull(dataHora);
        arquivo = Validador.textoObrigatorio(arquivo, "Arquivo");
        motivo = Validador.textoObrigatorio(motivo, "Motivo");
        if (!"Apoio".equals(perfil) && !"Administrador".equals(perfil)) {
            throw new IllegalArgumentException("Perfil sem autorização para conciliar itens.");
        }
    }

    record Chave(String origem, String empresa, int contratoId, String identificador) {
        Chave {
            origem = Validador.textoObrigatorio(origem, "ORIGEM_ITEM").toUpperCase(Locale.ROOT);
            empresa = Validador.textoObrigatorio(empresa, "EMPRESA_ID").toUpperCase(Locale.ROOT);
            Validador.inteiroPositivo(contratoId, "Contrato");
            identificador = Validador.textoObrigatorio(identificador, "ITEM_EXTERNO_ID");
        }

        boolean mesmoEscopo(Chave outra) {
            return contratoId == outra.contratoId && empresa.equals(outra.empresa) && origem.equals(outra.origem);
        }
    }
}

