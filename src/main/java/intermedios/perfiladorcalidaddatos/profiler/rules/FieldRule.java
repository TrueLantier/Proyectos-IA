package intermedios.perfiladorcalidaddatos.profiler.rules;

import intermedios.perfiladorcalidaddatos.profiler.model.IssueKind;
import java.util.Optional;

/** Regla sobre el valor tipado de UNA columna. Solo se invoca con valores no nulos y ya convertidos. */
public interface FieldRule {

    IssueKind kind();

    /** @return un mensaje si el valor viola la regla; vacío si la cumple. */
    Optional<String> violation(Object value);
}
