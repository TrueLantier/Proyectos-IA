package intermedios.perfiladorcalidaddatos.profiler.model;

import static intermedios.perfiladorcalidaddatos.profiler.model.IssueCategory.BUSINESS;
import static intermedios.perfiladorcalidaddatos.profiler.model.IssueCategory.COMPLETENESS;
import static intermedios.perfiladorcalidaddatos.profiler.model.IssueCategory.DUPLICATION;
import static intermedios.perfiladorcalidaddatos.profiler.model.IssueCategory.FORMAT;

/**
 * Tipos de hallazgo. Cada uno declara su categoría: aquí vive la frontera entre
 * "error de formato" y "error de negocio". Es una decisión de diseño, no una verdad universal.
 */
public enum IssueKind {
    MALFORMED_ROW(FORMAT, "Fila mal formada"),
    TYPE_MISMATCH(FORMAT, "Valor con tipo incorrecto"),
    PATTERN_MISMATCH(FORMAT, "No cumple el patrón"),
    EMPTY_REQUIRED(COMPLETENESS, "Campo obligatorio vacío"),
    OUT_OF_RANGE(BUSINESS, "Fuera de rango"),
    NOT_ALLOWED(BUSINESS, "Valor no permitido"),
    TOO_LONG(BUSINESS, "Excede la longitud máxima"),
    EXCESS_SCALE(BUSINESS, "Demasiados decimales"),
    INCONSISTENT_FIELDS(BUSINESS, "Campos incoherentes entre sí"),
    DUPLICATE_KEY(DUPLICATION, "Clave duplicada"),
    DUPLICATE_ROW(DUPLICATION, "Fila duplicada");

    private final IssueCategory category;
    private final String label;

    IssueKind(IssueCategory category, String label) {
        this.category = category;
        this.label = label;
    }

    public IssueCategory category() {
        return category;
    }

    public String label() {
        return label;
    }
}
