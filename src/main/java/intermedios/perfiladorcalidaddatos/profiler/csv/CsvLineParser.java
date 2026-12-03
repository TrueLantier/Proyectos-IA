package intermedios.perfiladorcalidaddatos.profiler.csv;

import java.util.ArrayList;
import java.util.List;

/**
 * Parser de UNA línea CSV. Reglas:
 *  - un campo que empieza con comilla es "entrecomillado": dentro, todo es literal y "" es una comilla;
 *  - tras la comilla de cierre solo puede venir el delimitador o el fin de línea;
 *  - una comilla en medio de un campo sin entrecomillar se trata como carácter normal (decisión permisiva).
 * No soporta campos entrecomillados con saltos de línea (ver sección 8).
 */
public final class CsvLineParser {

    private static final char QUOTE = '"';

    private CsvLineParser() {
    }

    public static List<String> parse(String line, char delimiter) throws MalformedCsvException {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);

            if (inQuotes) {
                if (c != QUOTE) {
                    current.append(c);
                } else if (i + 1 < line.length() && line.charAt(i + 1) == QUOTE) {
                    current.append(QUOTE); // comilla escapada: "" produce una comilla
                    i++;                   // saltamos la segunda comilla ya consumida
                } else {
                    inQuotes = false;
                    boolean endOfLine = i + 1 == line.length();
                    if (!endOfLine && line.charAt(i + 1) != delimiter) {
                        throw new MalformedCsvException(
                                "texto inesperado tras las comillas de cierre (columna " + (fields.size() + 1) + ")");
                    }
                }
            } else if (c == delimiter) {
                fields.add(current.toString());
                current.setLength(0);
            } else if (c == QUOTE && current.length() == 0) {
                inQuotes = true;
            } else {
                current.append(c);
            }
        }

        if (inQuotes) {
            throw new MalformedCsvException("comillas sin cerrar");
        }
        fields.add(current.toString()); // el último campo no termina en delimitador
        return fields;
    }
}
