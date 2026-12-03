package intermedios.perfiladorcalidaddatos.profiler.rules;

import intermedios.perfiladorcalidaddatos.profiler.model.IssueKind;
import java.util.Optional;
import java.util.regex.Pattern;

/** El valor completo debe encajar con una expresión regular (matches(), no find()). */
public final class PatternRule implements FieldRule {

    private final Pattern pattern; // se compila UNA vez al leer el esquema, no por registro

    public PatternRule(Pattern pattern) {
        this.pattern = pattern;
    }

    @Override
    public IssueKind kind() {
        return IssueKind.PATTERN_MISMATCH;
    }

    @Override
    public Optional<String> violation(Object value) {
        if (pattern.matcher(value.toString()).matches()) {
            return Optional.empty();
        }
        return Optional.of("'" + value + "' no cumple el patrón " + pattern.pattern());
    }
}
