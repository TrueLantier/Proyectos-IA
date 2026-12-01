package simples.cli.analizadordelogs;

import java.time.LocalDateTime;

// Objeto inmutable: todos los campos son final y no hay setters.
// Una entrada de log es un hecho histórico, no debería modificarse.
public final class LogEntry {
    private final LocalDateTime timestamp;
    private final Level level;
    private final String component;
    private final String message;

    public LogEntry(LocalDateTime timestamp, Level level, String component, String message) {
        this.timestamp = timestamp;
        this.level = level;
        this.component = component;
        this.message = message;
    }

    public LocalDateTime getTimestamp() { return timestamp; }
    public Level getLevel() { return level; }
    public String getComponent() { return component; }
    public String getMessage() { return message; }

    @Override
    public String toString() {
        return timestamp + " [" + level + "] " + component + " - " + message;
    }
}
