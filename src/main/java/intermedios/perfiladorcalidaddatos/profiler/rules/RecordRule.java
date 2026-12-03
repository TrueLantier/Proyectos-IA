package intermedios.perfiladorcalidaddatos.profiler.rules;

import intermedios.perfiladorcalidaddatos.profiler.model.IssueKind;
import java.util.Optional;

/** Regla que mira varias columnas del mismo registro a la vez. */
public interface RecordRule {

    IssueKind kind();

    /** Texto para la columna del hallazgo, p. ej. "fecha_baja,fecha_alta". */
    String columnsLabel();

    /** @param typedValues valores tipados en orden del esquema; null donde estaba vacío o no se pudo convertir */
    Optional<String> violation(Object[] typedValues);
}
