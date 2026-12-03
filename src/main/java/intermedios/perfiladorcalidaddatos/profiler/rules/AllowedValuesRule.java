package intermedios.perfiladorcalidaddatos.profiler.rules;

import intermedios.perfiladorcalidaddatos.profiler.model.IssueKind;
import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/** El valor debe pertenecer a un conjunto cerrado (sensible a mayúsculas). */
public final class AllowedValuesRule implements FieldRule {

    // HashSet: contains() es O(1) de media, que es lo que se ejecuta por cada registro.
    private final Set<String> allowed;

    public AllowedValuesRule(Set<String> allowed) {
        this.allowed = Collections.unmodifiableSet(new HashSet<>(allowed));
    }

    @Override
    public IssueKind kind() {
        return IssueKind.NOT_ALLOWED;
    }

    @Override
    public Optional<String> violation(Object value) {
        if (allowed.contains(value.toString())) {
            return Optional.empty();
        }
        // TreeSet solo para mostrar los valores ordenados en el mensaje.
        return Optional.of("'" + value + "' no está entre los valores permitidos " + new TreeSet<>(allowed));
    }
}