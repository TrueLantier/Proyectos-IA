package intermedios.perfiladorcalidaddatos.profiler.rules;

import intermedios.perfiladorcalidaddatos.profiler.model.ColumnType;
import intermedios.perfiladorcalidaddatos.profiler.model.IssueKind;
import java.util.Optional;

/** Exige una relación de orden entre dos columnas del mismo tipo, p. ej. fecha_baja >= fecha_alta. */
public final class CompareColumnsRule implements RecordRule {

    public enum Operator {
        LT("<"), LE("<="), GT(">"), GE(">=");

        private final String symbol;

        Operator(String symbol) {
            this.symbol = symbol;
        }

        public String symbol() {
            return symbol;
        }

        /** @return el operador, o null si el símbolo no existe */
        public static Operator fromSymbol(String text) {
            for (Operator operator : values()) {
                if (operator.symbol.equals(text)) {
                    return operator;
                }
            }
            return null;
        }

        boolean holds(int comparison) {
            switch (this) {
                case LT:
                    return comparison < 0;
                case LE:
                    return comparison <= 0;
                case GT:
                    return comparison > 0;
                default:
                    return comparison >= 0;
            }
        }
    }

    private final ColumnType type;
    private final int leftIndex;
    private final int rightIndex;
    private final String leftName;
    private final String rightName;
    private final Operator operator;

    public CompareColumnsRule(ColumnType type, int leftIndex, int rightIndex,
                              String leftName, String rightName, Operator operator) {
        this.type = type;
        this.leftIndex = leftIndex;
        this.rightIndex = rightIndex;
        this.leftName = leftName;
        this.rightName = rightName;
        this.operator = operator;
    }

    @Override
    public IssueKind kind() {
        return IssueKind.INCONSISTENT_FIELDS;
    }

    @Override
    public String columnsLabel() {
        return leftName + "," + rightName;
    }

    @Override
    public Optional<String> violation(Object[] typedValues) {
        Object left = typedValues[leftIndex];
        Object right = typedValues[rightIndex];
        if (left == null || right == null) {
            return Optional.empty(); // nada que comparar: el vacío o el formato ya se reportó en su etapa
        }
        if (operator.holds(type.compare(left, right))) {
            return Optional.empty();
        }
        return Optional.of("se esperaba " + leftName + " " + operator.symbol() + " " + rightName
                + " pero es " + left + " frente a " + right);
    }
}
