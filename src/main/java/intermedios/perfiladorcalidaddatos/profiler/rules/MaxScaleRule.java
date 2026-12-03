package intermedios.perfiladorcalidaddatos.profiler.rules;

import intermedios.perfiladorcalidaddatos.profiler.model.IssueKind;
import java.math.BigDecimal;
import java.util.Optional;

/** Número máximo de decimales de un DECIMAL (típico en importes). El esquema solo la asigna a columnas DECIMAL. */
public final class MaxScaleRule implements FieldRule {

    private final int maxScale;

    public MaxScaleRule(int maxScale) {
        this.maxScale = maxScale;
    }

    @Override
    public IssueKind kind() {
        return IssueKind.EXCESS_SCALE;
    }

    @Override
    public Optional<String> violation(Object value) {
        BigDecimal number = (BigDecimal) value;
        // stripTrailingZeros: "10.500" tiene escala 3 pero solo 1 decimal significativo.
        int significantScale = number.stripTrailingZeros().scale();
        if (significantScale > maxScale) {
            return Optional.of(number.toPlainString() + " tiene " + significantScale
                    + " decimales; el máximo es " + maxScale);
        }
        return Optional.empty();
    }
}
