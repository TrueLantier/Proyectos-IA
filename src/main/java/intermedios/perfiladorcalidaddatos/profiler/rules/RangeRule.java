package intermedios.perfiladorcalidaddatos.profiler.rules;

import intermedios.perfiladorcalidaddatos.profiler.model.ColumnType;
import intermedios.perfiladorcalidaddatos.profiler.model.IssueKind;
import java.util.Optional;

/** Mínimo y/o máximo (inclusivos) para INTEGER, DECIMAL o DATE. Cualquiera de los dos límites puede ser null. */
public final class RangeRule implements FieldRule {

    private final ColumnType type;
    private final Object min;
    private final Object max;

    public RangeRule(ColumnType type, Object min, Object max) {
        this.type = type;
        this.min = min;
        this.max = max;
    }

    @Override
    public IssueKind kind() {
        return IssueKind.OUT_OF_RANGE;
    }

    @Override
    public Optional<String> violation(Object value) {
        if (min != null && type.compare(value, min) < 0) {
            return Optional.of(value + " es menor que el mínimo " + min);
        }
        if (max != null && type.compare(value, max) > 0) {
            return Optional.of(value + " es mayor que el máximo " + max);
        }
        return Optional.empty();
    }
}
