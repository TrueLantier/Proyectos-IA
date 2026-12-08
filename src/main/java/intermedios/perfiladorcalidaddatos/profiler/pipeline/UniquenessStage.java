package intermedios.perfiladorcalidaddatos.profiler.pipeline;

import intermedios.perfiladorcalidaddatos.profiler.model.IssueKind;
import intermedios.perfiladorcalidaddatos.profiler.schema.Schema;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Etapa 4 (CON ESTADO): duplicidad. Es la única etapa cuyo resultado para un registro depende de los
 * registros anteriores. Memoria: O(filas distintas) + O(claves distintas por columna única).
 */
public final class UniquenessStage implements RecordStage {

    private final Schema schema;

    // Fila completa -> línea de su primera aparición. List<String> funciona como clave porque List define
    // equals/hashCode por contenido; un String[] NO (compara identidad) y rompería el HashMap.
    private final Map<List<String>, Long> firstLineByRow = new HashMap<>();

    // Índice de columna única -> (valor -> línea de su primera aparición)
    private final Map<Integer, Map<String, Long>> firstLineByKey = new HashMap<>();

    public UniquenessStage(Schema schema) {
        this.schema = schema;
        for (int i = 0; i < schema.size(); i++) {
            if (schema.column(i).unique()) {
                firstLineByKey.put(i, new HashMap<>());
            }
        }
    }

    @Override
    public void process(RecordContext context) {
        // copyOf: la clave debe ser inmutable; si el array original cambiara, la clave se corrompería
        List<String> row = List.copyOf(Arrays.asList(context.rawValues()));

        Long previousRowLine = firstLineByRow.putIfAbsent(row, context.lineNumber());
        if (previousRowLine != null) {
            context.addIssue(null, IssueKind.DUPLICATE_ROW, "idéntica a la línea " + previousRowLine);
            return; // una fila repetida repite también sus claves: una causa, un solo hallazgo
        }

        for (Map.Entry<Integer, Map<String, Long>> entry : firstLineByKey.entrySet()) {
            int column = entry.getKey();
            String value = context.raw(column);
            if (value.isEmpty()) {
                continue; // los vacíos no cuentan como duplicados entre sí (criterio SQL: NULL <> NULL)
            }
            Long previousLine = entry.getValue().putIfAbsent(value, context.lineNumber());
            if (previousLine != null) {
                context.addIssue(schema.column(column).name(), IssueKind.DUPLICATE_KEY,
                        "'" + value + "' ya apareció en la línea " + previousLine);
            }
        }
    }
}
