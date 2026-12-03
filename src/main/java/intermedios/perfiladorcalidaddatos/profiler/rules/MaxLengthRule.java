package intermedios.perfiladorcalidaddatos.profiler.rules;

import intermedios.perfiladorcalidaddatos.profiler.model.IssueKind;
import java.util.Optional;

public final class MaxLengthRule implements FieldRule {

    private final int maxLength;

    public MaxLengthRule(int maxLength) {
        this.maxLength = maxLength;
    }

    @Override
    public IssueKind kind() {
        return IssueKind.TOO_LONG;
    }

    @Override
    public Optional<String> violation(Object value) {
        int length = value.toString().length();
        if (length > maxLength) {
            return Optional.of("longitud " + length + " supera el máximo de " + maxLength);
        }
        return Optional.empty();
    }
}
