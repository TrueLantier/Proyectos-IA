# Mini proyecto: Analizador de logs

**Alcance:** colecciones (`List`, `Map`, `EnumMap`) + lectura de archivos (`BufferedReader`, `Files`, `try-with-resources`). Solo *uso* colecciones genéricas, no defino genéricos propios. No hay streams, lambdas ni escritura de archivos. Los bucles son `while` y `for-each` sobre colecciones.

---

## 1. DESCRIPCIÓN

Un programa de consola que lee un archivo de log con líneas como `2026-11-08 09:02:40 [ERROR] PaymentService - Timeout...`, interpreta cada línea y genera un reporte: cuántas entradas hay por nivel, qué componente falla más y la lista cronológica de errores. Las líneas corruptas se cuentan y se reportan, pero no tumban el programa.

## 2. REQUISITOS FUNCIONALES

- Recibir la ruta del archivo por argumento (por defecto `app.log`).
- Parsear cada línea en sus partes: fecha, nivel, componente y mensaje.
- Ignorar las líneas en blanco y contar las malformadas, informando el número de línea.
- Contar entradas por nivel (`DEBUG`, `INFO`, `WARN`, `ERROR`).
- Contar errores por componente e identificar el que más tiene.
- Listar los errores en orden de aparición.
- Si el archivo no existe o no se puede leer, mostrar un mensaje claro en vez de un stack trace.

## 3. PISTA DE ARQUITECTURA (intenta adivinar antes de bajar)

El diseño tiene **6 piezas**, cada una con una sola responsabilidad. Descríbelas con tus palabras y ponles nombre:

1. Algo que representa los **valores posibles** del nivel. ¿Por qué no un `String`?
2. Algo que representa **una línea ya interpretada**. ¿Debería poder cambiar después de crearse?
3. Algo que sabe convertir **un `String` en esa representación** y que *no* sabe nada de archivos. ¿Qué debería pasar cuando la línea está mal?
4. Algo que **acumula las estadísticas**. ¿Qué colección usarías para contar por nivel? ¿Y por componente? ¿Por qué no la misma?
5. Algo que **sabe leer el archivo línea a línea** y conecta las piezas 3 y 4. ¿Dónde debería capturarse una línea malformada: aquí o en el parser?
6. El **punto de entrada**, que solo maneja argumentos e imprime.

Pregunta clave para pensar: si mañana el log viniera de una red en vez de un archivo, ¿cuáles de las 6 piezas cambiarían?

---

## 4. CÓDIGO COMPLETO

Todos los archivos van en la misma carpeta (paquete por defecto, para simplificar).

**Level.java**
```java
// Enum: conjunto cerrado de valores. Evita errores de tipeo ("EROR") que con String
// solo detectarías en ejecución.
public enum Level {
    DEBUG, INFO, WARN, ERROR
}
```

**LogEntry.java**
```java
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
```

**LogParser.java**
```java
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
```

**LogStats.java**
```java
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
```

**LogAnalyzer.java**
```java
import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

// Conecta lectura de archivo + parser + estadísticas.
public class LogAnalyzer {

    private final LogParser parser = new LogParser();

    // throws IOException: no sabemos qué hacer con un archivo ilegible aquí,
    // así que se lo dejamos a quien nos llama (Main).
    public LogStats analyze(Path file) throws IOException {
        LogStats stats = new LogStats();

        // try-with-resources: el reader se cierra solo, incluso si ocurre una excepción.
        try (BufferedReader reader = Files.newBufferedReader(file)) {
            String line;
            int lineNumber = 0;

            // Leemos línea a línea: nunca tenemos el archivo completo en memoria.
            while ((line = reader.readLine()) != null) {
                lineNumber++;

                if (line.isBlank()) {
                    continue; // una línea vacía no es un error, simplemente se ignora
                }

                try {
                    stats.add(parser.parseLine(line));
                } catch (IllegalArgumentException e) {
                    // Una línea mala no debe detener el análisis del resto.
                    stats.addMalformed();
                    System.err.println("Linea " + lineNumber + " ignorada: " + e.getMessage());
                }
            }
        }
        return stats;
    }
}
```

**Main.java**
```java
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;

public class Main {

    public static void main(String[] args) {
        Path file = Paths.get(args.length > 0 ? args[0] : "app.log");

        try {
            LogStats stats = new LogAnalyzer().analyze(file);
            printReport(stats);
        } catch (IOException e) {
            System.err.println("No se pudo leer '" + file + "': " + e.getMessage());
        }
    }

    private static void printReport(LogStats stats) {
        System.out.println("=== REPORTE DE LOG ===");
        System.out.println("Lineas validas:     " + stats.getValidLines());
        System.out.println("Lineas malformadas: " + stats.getMalformedLines());

        System.out.println("\nEntradas por nivel:");
        for (Map.Entry<Level, Integer> entry : stats.getCountByLevel().entrySet()) {
            System.out.printf("  %-6s %d%n", entry.getKey(), entry.getValue());
        }

        String top = stats.topErrorComponent();
        System.out.println("\nComponente con mas errores: "
                + (top == null ? "(ninguno)" : top + " (" + stats.errorsOf(top) + ")"));

        System.out.println("\nErrores en orden cronologico:");
        for (LogEntry error : stats.getErrors()) {
            System.out.println("  " + error);
        }
    }
}
```

**app.log** (archivo de prueba, con dos líneas rotas a propósito)
```
2026-11-08 09:00:01 [INFO] AuthService - Usuario angel inicio sesion
2026-11-08 09:00:05 [DEBUG] AuthService - Token generado
2026-11-08 09:01:12 [WARN] PaymentService - Respuesta lenta del proveedor (2300 ms)
2026-11-08 09:02:40 [ERROR] PaymentService - Timeout conectando con el proveedor
2026-11-08 09:03:02 [ERROR] DatabaseService - Conexion rechazada
esta linea esta rota
2026-11-08 09:03:30 [INFO] AuthService - Usuario maria inicio sesion
2026-11-08 09:04:10 [ERROR] PaymentService - Timeout conectando con el proveedor
2026-11-08 09:05:00 [FATAL] AuthService - Nivel desconocido
```

Compilar y ejecutar: `javac *.java && java Main app.log`

Salida esperada: 7 líneas válidas, 2 malformadas (líneas 6 y 9), INFO 2, DEBUG 1, WARN 1, ERROR 3, y `PaymentService (2)` como componente con más errores.

---

## 5. POR QUÉ NO SE HIZO DE OTRA FORMA

**a) `Files.readAllLines()` en vez de `BufferedReader` línea a línea.** Es más corto y para este ejemplo funcionaría. Lo descarté porque carga todo el archivo en memoria, y los logs reales pesan cientos de MB o GB. Procesar línea a línea mantiene el consumo de memoria constante. Es una diferencia de diseño, no de estilo.

**b) Expresión regular en vez de `indexOf` + `substring`.** Una sola regex haría el parseo en 3 líneas y un senior probablemente la usaría en producción. Aquí la descarté por dos razones: no enseña nada sobre colecciones/IO, y con `indexOf` cada paso que falla produce un mensaje de error específico ("falta el nivel", "falta el separador"), mientras que una regex que no hace match solo dice "no coincide". La contrapartida es que el código es más largo y más frágil si el formato cambia. Cuando domines regex, este es un buen ejercicio de refactor.

## 6. EXTENSIÓN SUGERIDA

**Ranking de los N componentes con más errores, ordenado de mayor a menor** (sin implementarlo, solo piénsalo):

- Un `HashMap` no tiene orden. ¿Qué estructura necesitas para poder ordenar, y qué sacarías del mapa para llenarla?
- Ordenar requiere decirle a Java *cómo comparar* dos elementos. ¿Qué interfaz lo expresa y qué tendrías que escribir?
- ¿Dónde encajaría en el diseño actual: dentro de `LogStats` o en una clase nueva? ¿Qué razón darías para cada opción?
