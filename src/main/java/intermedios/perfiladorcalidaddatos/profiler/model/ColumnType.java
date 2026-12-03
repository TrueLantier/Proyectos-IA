package intermedios.perfiladorcalidaddatos.profiler.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Tipos de columna. Cada constante sabe convertir texto a su valor tipado:
 * es un enum con un cuerpo propio por constante (cada una implementa parse a su manera).
 */
public enum ColumnType {

    STRING {
        @Override
        public Object parse(String text) {
            return text;
        }
    },

    INTEGER {
        @Override
        public Object parse(String text) throws ValueFormatException {
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException e) {
                throw new ValueFormatException("'" + text + "' no es un entero válido", e);
            }
        }
    },

    DECIMAL {
        @Override
        public Object parse(String text) throws ValueFormatException {
            try {
                // new BigDecimal(String) es exacto; no pasa por double.
                // Acepta notación científica ("1E3"): decisión consciente, ver sección 8.
                return new BigDecimal(text);
            } catch (NumberFormatException e) {
                throw new ValueFormatException("'" + text + "' no es un decimal válido", e);
            }
        }
    },

    DATE {
        @Override
        public Object parse(String text) throws ValueFormatException {
            try {
                // ISO_LOCAL_DATE es estricto: rechaza 2023-02-30.
                return LocalDate.parse(text);
            } catch (DateTimeParseException e) {
                throw new ValueFormatException("'" + text + "' no es una fecha válida (formato AAAA-MM-DD)", e);
            }
        }
    };

    /** Convierte un texto no vacío y ya recortado a su valor tipado (Long, BigDecimal, LocalDate o String). */
    public abstract Object parse(String text) throws ValueFormatException;

    public boolean isNumeric() {
        return this == INTEGER || this == DECIMAL;
    }

    /**
     * Compara dos valores del MISMO tipo. Long, BigDecimal y LocalDate son Comparable.
     * El cast es seguro porque el esquema garantiza que ambos valores provienen de la misma columna o de
     * columnas del mismo tipo. Nota: BigDecimal.compareTo ignora la escala (1.0 y 1.00 son "iguales"),
     * justo lo que queremos para rangos.
     */
    @SuppressWarnings("unchecked")
    public int compare(Object a, Object b) {
        return ((Comparable<Object>) a).compareTo(b);
    }
}
