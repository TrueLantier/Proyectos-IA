package simples.cli.analizadordelogs;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

// Solo sabe convertir texto -> LogEntry. No toca archivos ni imprime nada,
// por eso es fácil de probar con strings sueltos.
public class LogParser {

    private static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    // Formato esperado: 2026-11-08 09:02:40 [ERROR] PaymentService - mensaje
    // Lanza IllegalArgumentException si la línea no cumple el formato.
    public LogEntry parseLine(String line) {
        int levelStart = line.indexOf('[');
        int levelEnd = line.indexOf(']');
        if (levelStart == -1 || levelEnd < levelStart) {
            throw new IllegalArgumentException("Falta el nivel entre corchetes");
        }

        String timestampText = line.substring(0, levelStart).trim();
        String levelText = line.substring(levelStart + 1, levelEnd).trim();
        String rest = line.substring(levelEnd + 1).trim();

        int separator = rest.indexOf(" - ");
        if (separator == -1) {
            throw new IllegalArgumentException("Falta el separador ' - ' entre componente y mensaje");
        }
        String component = rest.substring(0, separator).trim();
        String message = rest.substring(separator + 3).trim();
        if (component.isEmpty()) {
            throw new IllegalArgumentException("Componente vacio");
        }

        LocalDateTime timestamp;
        try {
            timestamp = LocalDateTime.parse(timestampText, FORMAT);
        } catch (DateTimeParseException e) {
            // DateTimeParseException no es un IllegalArgumentException:
            // la traducimos para que quien llame maneje un solo tipo de error.
            throw new IllegalArgumentException("Fecha invalida: '" + timestampText + "'", e);
        }

        // valueOf lanza IllegalArgumentException si el nivel no existe (ej. FATAL).
        Level level = Level.valueOf(levelText.toUpperCase());

        return new LogEntry(timestamp, level, component, message);
    }
}
