package simples.cli.analizadordelogs;

import java.time.LocalDateTime;

public record LogEntryRecord(LocalDateTime timestamp, Level level, String component, String message) {

    // Opcional: conserva el formato de salida anterior.
    // Sin esto, toString() daría: LogEntry[timestamp=..., level=ERROR, ...]
    @Override
    public String toString() {
        return timestamp + " [" + level + "] " + component + " - " + message;
    }
}
