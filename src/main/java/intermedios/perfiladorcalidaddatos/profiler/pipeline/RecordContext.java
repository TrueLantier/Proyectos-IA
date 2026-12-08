package intermedios.perfiladorcalidaddatos.profiler.pipeline;

import intermedios.perfiladorcalidaddatos.profiler.model.Issue;
import intermedios.perfiladorcalidaddatos.profiler.model.IssueKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Estado de UN registro mientras atraviesa las etapas: lo que cada etapa produce, la siguiente lo consume.
 * Es mutable a propósito: crear un objeto nuevo por etapa para millones de filas sería puro coste.
 * Se crea y se descarta por registro, así que la mutabilidad no se comparte entre registros.
 */
public final class RecordContext {

    private final long lineNumber;
    private final String line;
    private final List<Issue> issues = new ArrayList<>();
    private String[] rawValues = new String[0];   // en orden del esquema, ya recortados; "" si vacío
    private Object[] typedValues = new Object[0]; // null si estaba vacío o no se pudo convertir
    private boolean stopped;

    public RecordContext(long lineNumber, String line) {
        this.lineNumber = lineNumber;
        this.line = line;
    }

    public long lineNumber() {
        return lineNumber;
    }

    public String line() {
        return line;
    }

    public void setRawValues(String[] values) {
        this.rawValues = values;
        this.typedValues = new Object[values.length];
    }

    public String[] rawValues() {
        return rawValues;
    }

    public String raw(int schemaIndex) {
        return rawValues[schemaIndex];
    }

    public Object typed(int schemaIndex) {
        return typedValues[schemaIndex];
    }

    public void setTyped(int schemaIndex, Object value) {
        typedValues[schemaIndex] = value;
    }

    /** Se expone el array para las reglas entre columnas; ninguna debe modificarlo. */
    public Object[] typedValues() {
        return typedValues;
    }

    /** @param column null si el problema afecta a la fila completa */
    public void addIssue(String column, IssueKind kind, String message) {
        issues.add(new Issue(lineNumber, column, kind, message));
    }

    public List<Issue> issues() {
        return Collections.unmodifiableList(issues);
    }

    public boolean hasIssues() {
        return !issues.isEmpty();
    }

    public void stop() {
        stopped = true;
    }

    public boolean isStopped() {
        return stopped;
    }
}
