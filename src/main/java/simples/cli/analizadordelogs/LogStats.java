package simples.cli.analizadordelogs;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Acumula resultados. No sabe de dónde vienen las entradas.
public class LogStats {

    // EnumMap: mapa optimizado para claves enum, además mantiene el orden de declaración
    // del enum (DEBUG, INFO, WARN, ERROR) al imprimir.
    private final Map<Level, Integer> countByLevel = new EnumMap<>(Level.class);

    // HashMap: los componentes no son un conjunto cerrado, así que no podemos usar enum.
    private final Map<String, Integer> errorsByComponent = new HashMap<>();

    // ArrayList: necesitamos conservar el orden de aparición.
    private final List<LogEntry> errors = new ArrayList<>();

    private int validLines = 0;
    private int malformedLines = 0;

    public LogStats() {
        // Inicializamos todos los niveles en 0 para que el reporte muestre
        // también los niveles que no aparecieron.
        for (Level level : Level.values()) {
            countByLevel.put(level, 0);
        }
    }

    public void add(LogEntry entry) {
        validLines++;
        countByLevel.put(entry.getLevel(), countByLevel.get(entry.getLevel()) + 1);

        if (entry.getLevel() == Level.ERROR) {
            errors.add(entry);
            Integer current = errorsByComponent.get(entry.getComponent());
            if (current == null) {
                errorsByComponent.put(entry.getComponent(), 1);
            } else {
                errorsByComponent.put(entry.getComponent(), current + 1);
            }
        }
    }

    public void addMalformed() {
        malformedLines++;
    }

    // Una sola pasada por el mapa buscando el máximo.
    // Si hay empate, gana el primero que entregue el HashMap (orden no garantizado).
    // Devuelve null si no hubo errores.
    public String topErrorComponent() {
        String top = null;
        int max = 0;
        for (Map.Entry<String, Integer> entry : errorsByComponent.entrySet()) {
            if (entry.getValue() > max) {
                max = entry.getValue();
                top = entry.getKey();
            }
        }
        return top;
    }

    public int errorsOf(String component) {
        Integer count = errorsByComponent.get(component);
        return count == null ? 0 : count;
    }

    // Vistas de solo lectura: evitan que quien llame modifique nuestro estado interno.
    public Map<Level, Integer> getCountByLevel() { return Collections.unmodifiableMap(countByLevel); }
    public List<LogEntry> getErrors() { return Collections.unmodifiableList(errors); }
    public int getValidLines() { return validLines; }
    public int getMalformedLines() { return malformedLines; }
}
