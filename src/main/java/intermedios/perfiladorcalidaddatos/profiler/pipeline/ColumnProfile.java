package intermedios.perfiladorcalidaddatos.profiler.pipeline;

import intermedios.perfiladorcalidaddatos.profiler.model.ColumnType;
import intermedios.perfiladorcalidaddatos.profiler.schema.ColumnSpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Estadísticas de una columna, calculadas en una sola pasada. Describe los datos TAL COMO SON: un saldo de -50
 * (válido como número, inválido para el negocio) sí entra en el mínimo; así el perfil revela el problema.
 */
public final class ColumnProfile {

    /** Tope de memoria para contar distintos: más allá, el conteo pasa a ser "al menos N". */
    private static final int MAX_TRACKED_DISTINCT = 10_000;

    private final ColumnSpec spec;
    private final Set<String> distinctValues = new HashSet<>();
    private boolean distinctSaturated;
    private long nullCount;
    private long invalidCount;
    private long typedCount;
    private Object min;
    private Object max;
    private BigDecimal sum = BigDecimal.ZERO;

    public ColumnProfile(ColumnSpec spec) {
        this.spec = spec;
    }

    /**
     * @param raw   texto recortado ("" si vacío)
     * @param typed valor convertido, o null si estaba vacío o no se pudo convertir
     */
    public void record(String raw, Object typed) {
        if (raw.isEmpty()) {
            nullCount++;
            return;
        }
        trackDistinct(raw);
        if (typed == null) {
            invalidCount++;
            return;
        }
        typedCount++;

        ColumnType type = spec.type();
        if (type != ColumnType.STRING) {
            if (min == null || type.compare(typed, min) < 0) {
                min = typed;
            }
            if (max == null || type.compare(typed, max) > 0) {
                max = typed;
            }
        }
        if (type.isNumeric()) {
            sum = sum.add(toBigDecimal(typed));
        }
    }

    private void trackDistinct(String raw) {
        if (distinctValues.size() < MAX_TRACKED_DISTINCT) {
            distinctValues.add(raw);
        } else if (!distinctValues.contains(raw)) {
            distinctSaturated = true; // hay al menos un valor distinto que ya no podemos contar
        }
    }

    private static BigDecimal toBigDecimal(Object number) {
        if (number instanceof BigDecimal) {
            return (BigDecimal) number;
        }
        return BigDecimal.valueOf(((Long) number).longValue());
    }

    public String name() {
        return spec.name();
    }

    public ColumnType type() {
        return spec.type();
    }

    public long nullCount() {
        return nullCount;
    }

    public long invalidCount() {
        return invalidCount;
    }

    public int distinctCount() {
        return distinctValues.size();
    }

    public boolean isDistinctSaturated() {
        return distinctSaturated;
    }

    public Optional<Object> min() {
        return Optional.ofNullable(min);
    }

    public Optional<Object> max() {
        return Optional.ofNullable(max);
    }

    /**
     * Media de los valores numéricos. divide() EXIGE escala y modo de redondeo: sin ellos, 1/3 lanzaría
     * ArithmeticException (expansión decimal no terminante).
     */
    public Optional<BigDecimal> mean() {
        if (!spec.type().isNumeric() || typedCount == 0) {
            return Optional.empty();
        }
        return Optional.of(sum.divide(BigDecimal.valueOf(typedCount), 4, RoundingMode.HALF_UP));
    }
}
