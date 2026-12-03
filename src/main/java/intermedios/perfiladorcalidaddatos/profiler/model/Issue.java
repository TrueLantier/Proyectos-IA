package intermedios.perfiladorcalidaddatos.profiler.model;

import java.util.Objects;

/**
 * Un hallazgo sobre un registro. Es un record: una clase inmutable con constructor, getters
 * (line(), column(), ...), equals, hashCode y toString generados.
 *
 * @param column nombre de la columna, o null si el problema afecta a la fila completa
 */
public record Issue(long line, String column, IssueKind kind, String message) {

    public Issue {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(message, "message");
    }

    public String describe() {
        String where = column == null ? "" : " [" + column + "]";
        return "línea " + line + where + ": " + message;
    }
}
