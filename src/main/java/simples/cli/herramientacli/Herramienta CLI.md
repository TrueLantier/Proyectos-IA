Asumo que el foco es **colecciones + IO**, que es el ejemplo que dejaste. Por eso el código no usa lambdas ni streams, no define generics propios y solo lee archivos, no los escribe.

## 1. DESCRIPCIÓN

`minigrep` es una herramienta de línea de comandos con dos subcomandos: `grep` filtra las líneas que contienen un texto, y `wc` cuenta líneas, palabras y caracteres. Ambos leen uno o varios archivos y respetan las convenciones de Unix: salida por `stdout`, errores por `stderr` y códigos de salida significativos.

## 2. REQUISITOS FUNCIONALES

- `grep [-i] [-n] [-v] [-c] patron archivo...`
  - `-i` ignora mayúsculas, `-n` muestra el número de línea, `-v` invierte la selección y `-c` solo imprime cuántas líneas coinciden.
  - Con varios archivos, cada línea lleva el prefijo `archivo:`.
  - Código de salida: `0` si hubo coincidencias, `1` si no, `2` si hubo error.
- `wc [-l] [-w] [-c] archivo...`
  - Sin flags muestra las tres cifras.
  - Con varios archivos añade una fila `total`.
  - Las columnas van alineadas.
- Un archivo inexistente o ilegible no aborta el programa: se reporta por `stderr` y se sigue con los demás.
- `--` marca el fin de las opciones, para buscar patrones que empiecen por `-`.
- Un comando desconocido o sin argumentos imprime el uso y sale con código `2`.

## 3. PISTA DE ARQUITECTURA

La solución tiene **7 tipos** (1 interfaz y 6 clases). Antes de bajar al código, intenta responder estas preguntas y esbozar el esquema:

1. ¿Cómo eliges el comando según `args[0]` **sin** un `if/else` que crezca con cada comando nuevo? ¿Qué colección te sirve para eso?
2. `grep` y `wc` aceptan flags distintos pero el parseo es idéntico. ¿Dónde vive para no duplicarlo?
3. ¿Qué pieza aislarías en `grep` para que, si mañana quieres regex, no toques el recorrido de archivos?
4. `wc` produce tres números **por archivo** y además un total. ¿Qué estructura los agrupa mejor que tres `int` sueltos?
5. ¿Cómo comunicas "todo bien / sin resultados / error" al sistema operativo?

Dibuja tu propuesta y compárala con la mía.

## 4. CÓDIGO COMPLETO

Estructura:
```
src/minigrep/
  Main.java  Command.java  ParsedArgs.java
  LineMatcher.java  GrepCommand.java
  FileCounts.java  WcCommand.java
```

**Main.java**
```java
package minigrep;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class Main {

    public static void main(String[] args) {
        // Registro de comandos: nombre -> implementacion.
        // Añadir un comando nuevo es una linea aqui, sin tocar el resto.
        // TreeMap mantiene las claves ordenadas, util para el mensaje de ayuda.
        Map<String, Command> commands = new TreeMap<>();
        commands.put("grep", new GrepCommand());
        commands.put("wc", new WcCommand());

        if (args.length == 0) {
            System.err.println("uso: minigrep <comando> [opciones] ...");
            System.err.println("comandos disponibles: " + commands.keySet());
            System.exit(2);
        }

        Command command = commands.get(args[0]);
        if (command == null) {
            System.err.println("comando desconocido: " + args[0]);
            System.err.println("comandos disponibles: " + commands.keySet());
            System.exit(2);
        }

        // Todo menos el nombre del comando. Es una vista, no una copia.
        List<String> rest = Arrays.asList(args).subList(1, args.length);

        // System.exit solo se llama aqui, en el borde del programa.
        // Los comandos devuelven el codigo; asi son faciles de probar.
        System.exit(command.run(rest));
    }
}
```

**Command.java**
```java
package minigrep;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.util.List;

/** Contrato comun: recibe sus argumentos y devuelve el codigo de salida. */
interface Command {

    int run(List<String> args);

    /** Formato unico para errores de archivo, compartido por todos los comandos. */
    static void reportFileError(String commandName, String fileName, IOException e) {
        // NoSuchFileException.getMessage() solo devuelve la ruta: poco util.
        String reason = (e instanceof NoSuchFileException)
                ? "no existe el archivo"
                : e.getMessage();
        System.err.println(commandName + ": " + fileName + ": " + reason);
    }
}
```

**ParsedArgs.java**
```java
package minigrep;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Separa los argumentos en flags (-i, -n...) y posicionales (patron, archivos). */
final class ParsedArgs {

    private final Set<Character> flags = new LinkedHashSet<>();
    private final List<String> positionals = new ArrayList<>();

    private ParsedArgs() { }

    /**
     * @param allowedFlags caracteres validos para el comando, p. ej. "invc"
     * @throws IllegalArgumentException si aparece un flag no permitido
     */
    static ParsedArgs parse(List<String> args, String allowedFlags) {
        ParsedArgs parsed = new ParsedArgs();
        boolean optionsEnded = false;

        for (String arg : args) {
            if (!optionsEnded && arg.equals("--")) {
                optionsEnded = true;                 // lo que siga es posicional
            } else if (!optionsEnded && arg.length() > 1 && arg.startsWith("-")) {
                // Soporta flags agrupados: "-in" equivale a "-i -n"
                for (int i = 1; i < arg.length(); i++) {
                    char flag = arg.charAt(i);
                    if (allowedFlags.indexOf(flag) < 0) {
                        throw new IllegalArgumentException("opcion desconocida: -" + flag);
                    }
                    parsed.flags.add(flag);
                }
            } else {
                parsed.positionals.add(arg);
            }
        }
        return parsed;
    }

    boolean has(char flag) {
        return flags.contains(flag);
    }

    /** Vista de solo lectura: quien llama no puede alterar nuestro estado interno. */
    List<String> positionals() {
        return Collections.unmodifiableList(positionals);
    }
}
```

**LineMatcher.java**
```java
package minigrep;

import java.util.Locale;

/**
 * Decide si una linea coincide con el patron.
 * Es la unica pieza que sabe COMO se compara: aislarla permite cambiar
 * la estrategia (p. ej. regex) sin tocar el recorrido de archivos.
 */
final class LineMatcher {

    private final String needle;
    private final boolean ignoreCase;

    LineMatcher(String pattern, boolean ignoreCase) {
        this.ignoreCase = ignoreCase;
        // Se normaliza una sola vez, no por cada linea.
        this.needle = ignoreCase ? pattern.toLowerCase(Locale.ROOT) : pattern;
    }

    boolean matches(String line) {
        // Locale.ROOT evita sorpresas segun el idioma del sistema (p. ej. la "i" turca).
        String haystack = ignoreCase ? line.toLowerCase(Locale.ROOT) : line;
        return haystack.contains(needle);
    }
}
```

**GrepCommand.java**
```java
package minigrep;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

final class GrepCommand implements Command {

    private static final String USAGE =
            "uso: grep [-i] [-n] [-v] [-c] [--] patron archivo...";

    @Override
    public int run(List<String> args) {
        ParsedArgs parsed;
        try {
            parsed = ParsedArgs.parse(args, "invc");
        } catch (IllegalArgumentException e) {
            System.err.println("grep: " + e.getMessage());
            System.err.println(USAGE);
            return 2;
        }

        List<String> positionals = parsed.positionals();
        if (positionals.size() < 2) {          // minimo: patron + 1 archivo
            System.err.println(USAGE);
            return 2;
        }

        LineMatcher matcher = new LineMatcher(positionals.get(0), parsed.has('i'));
        List<String> files = positionals.subList(1, positionals.size());
        boolean showFileName = files.size() > 1;

        boolean anyMatch = false;
        boolean hadError = false;

        for (String fileName : files) {
            try {
                if (grepFile(fileName, matcher, parsed, showFileName) > 0) {
                    anyMatch = true;
                }
            } catch (IOException e) {
                // Un archivo malo no detiene a los demas.
                Command.reportFileError("grep", fileName, e);
                hadError = true;
            }
        }

        if (hadError) return 2;
        return anyMatch ? 0 : 1;
    }

    /** Procesa un archivo y devuelve cuantas lineas fueron seleccionadas. */
    private int grepFile(String fileName, LineMatcher matcher,
                         ParsedArgs flags, boolean showFileName) throws IOException {
        boolean invert = flags.has('v');
        boolean countOnly = flags.has('c');
        boolean showLineNumbers = flags.has('n');

        int matchCount = 0;
        int lineNumber = 0;

        // try-with-resources: el reader se cierra solo, incluso si hay excepcion.
        // Se lee linea a linea: memoria constante sin importar el tamano del archivo.
        try (BufferedReader reader = Files.newBufferedReader(Paths.get(fileName))) {
            String line;
            while ((line = reader.readLine()) != null) {
                lineNumber++;

                // -v invierte: "coincide" y "invert" deben DIFERIR para seleccionar.
                boolean selected = matcher.matches(line) != invert;
                if (!selected) {
                    continue;
                }

                matchCount++;
                if (!countOnly) {
                    StringBuilder out = new StringBuilder();
                    if (showFileName) out.append(fileName).append(':');
                    if (showLineNumbers) out.append(lineNumber).append(':');
                    out.append(line);
                    System.out.println(out);
                }
            }
        }

        if (countOnly) {
            System.out.println((showFileName ? fileName + ":" : "") + matchCount);
        }
        return matchCount;
    }
}
```

**FileCounts.java**
```java
package minigrep;

/** Contadores de un archivo (o del total). Agrupa tres numeros que viajan juntos. */
final class FileCounts {

    private final String name;
    private long lines;
    private long words;
    private long chars;

    FileCounts(String name) {
        this.name = name;
    }

    void addLine() { lines++; }
    void addWord() { words++; }
    void addChar() { chars++; }

    void add(FileCounts other) {
        lines += other.lines;
        words += other.words;
        chars += other.chars;
    }

    String getName() { return name; }
    long getLines() { return lines; }
    long getWords() { return words; }
    long getChars() { return chars; }
}
```

**WcCommand.java**
```java
package minigrep;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

final class WcCommand implements Command {

    private static final String USAGE = "uso: wc [-l] [-w] [-c] archivo...";

    @Override
    public int run(List<String> args) {
        ParsedArgs parsed;
        try {
            parsed = ParsedArgs.parse(args, "lwc");
        } catch (IllegalArgumentException e) {
            System.err.println("wc: " + e.getMessage());
            System.err.println(USAGE);
            return 2;
        }

        List<String> files = parsed.positionals();
        if (files.isEmpty()) {
            System.err.println(USAGE);
            return 2;
        }

        // Sin ningun flag se muestran las tres columnas.
        boolean noFlags = !parsed.has('l') && !parsed.has('w') && !parsed.has('c');
        boolean showLines = noFlags || parsed.has('l');
        boolean showWords = noFlags || parsed.has('w');
        boolean showChars = noFlags || parsed.has('c');

        // Lista (no Map<nombre, conteo>): si el usuario repite un archivo,
        // un Map pisaria la entrada y el resultado no coincidiria con lo pedido.
        List<FileCounts> results = new ArrayList<>();
        FileCounts total = new FileCounts("total");
        boolean hadError = false;

        for (String fileName : files) {
            try {
                FileCounts counts = countFile(fileName);
                results.add(counts);
                total.add(counts);
            } catch (IOException e) {
                Command.reportFileError("wc", fileName, e);
                hadError = true;
            }
        }

        // Cada caracter es >= 1 palabra y >= 1 salto de linea, asi que el total
        // de caracteres es siempre el numero mas largo: define el ancho de columna.
        int width = String.valueOf(total.getChars()).length();

        for (FileCounts counts : results) {
            printRow(counts, showLines, showWords, showChars, width);
        }
        if (files.size() > 1) {
            printRow(total, showLines, showWords, showChars, width);
        }

        return hadError ? 1 : 0;
    }

    /**
     * Maquina de estados de dos estados (dentro/fuera de palabra).
     * Se lee caracter a caracter porque readLine() descarta el '\n'
     * y wc necesita contarlo.
     */
    private FileCounts countFile(String fileName) throws IOException {
        FileCounts counts = new FileCounts(fileName);
        boolean inWord = false;

        try (BufferedReader reader = Files.newBufferedReader(Paths.get(fileName))) {
            int c;                                   // int, no char: read() devuelve -1 al final
            while ((c = reader.read()) != -1) {
                counts.addChar();
                if (c == '\n') {
                    counts.addLine();
                }
                if (Character.isWhitespace(c)) {
                    inWord = false;
                } else if (!inWord) {                // transicion espacio -> letra = palabra nueva
                    inWord = true;
                    counts.addWord();
                }
            }
        }
        return counts;
    }

    private void printRow(FileCounts counts, boolean showLines, boolean showWords,
                          boolean showChars, int width) {
        List<String> columns = new ArrayList<>();
        if (showLines) columns.add(pad(counts.getLines(), width));
        if (showWords) columns.add(pad(counts.getWords(), width));
        if (showChars) columns.add(pad(counts.getChars(), width));
        columns.add(counts.getName());
        System.out.println(String.join(" ", columns));
    }

    private String pad(long value, int width) {
        return String.format("%" + width + "d", value);   // alinea a la derecha
    }
}
```

**Cómo probarlo**
```bash
javac -d out src/minigrep/*.java
printf 'Hola mundo\nadios MUNDO\nsin coincidencia\n' > a.txt
java -cp out minigrep.Main grep -in mundo a.txt
java -cp out minigrep.Main grep -c -v mundo a.txt a.txt
java -cp out minigrep.Main wc a.txt noexiste.txt ; echo "exit=$?"
```

**Límites conocidos:**
- Asume UTF-8. Un archivo binario o con otra codificación lanza `MalformedInputException`, y se reporta como error de ese archivo.
- `wc -c` cuenta caracteres (unidades UTF-16), no bytes como el `wc` real.
- No lee de `stdin`, así que no funciona en pipes (`cat x | minigrep grep ...`).
- Un directorio como argumento da error, no se recorre.

## 5. POR QUÉ NO SE HIZO DE OTRA FORMA

**Alternativa 1: `Files.readAllLines(path)` y luego iterar la lista.**
Es más corto y se ve más "limpio", pero carga el archivo entero en memoria. Con un log de varios GB, `grep` termina en `OutOfMemoryError`. `BufferedReader` procesa una línea cada vez con memoria constante. Para `wc` ni siquiera sirve, porque `readAllLines` descarta los saltos de línea que hay que contar. Para un archivo de 50 líneas da igual, pero la costumbre de leer en streaming es la que quieres tener.

**Alternativa 2: usar `Pattern`/`Matcher` (regex) desde el principio.**
El `grep` real es regex por defecto, así que parece lo natural. Lo descarté por dos razones. Con regex, un patrón del usuario como `a.b` o `[` cambia de significado o lanza `PatternSyntaxException`, y eso te obliga a manejar un error más que no aporta a colecciones + IO. Además, el `contains` literal deja el contrato de `LineMatcher` (`boolean matches(String)`) igual de válido para cuando quieras regex, que es justo lo que explora la extensión.

## 6. EXTENSIÓN SUGERIDA

**Búsqueda recursiva (`-r`)**: si algún argumento es un directorio, procesar todos los archivos que contiene, incluidos los subdirectorios.

Piensa, sin implementarlo todavía:
- ¿Dónde pondrías la expansión "directorio -> lista de archivos": dentro de `GrepCommand`, o en una pieza aparte que `wc` también pueda reutilizar?
- ¿Cambiaría la firma de `grepFile`? ¿Y la lógica de `showFileName`, que hoy depende de `files.size() > 1`?
- ¿Qué colección usarías para ir acumulando los archivos encontrados, y qué pasa si un enlace simbólico crea un ciclo?
- ¿Qué hay que decidir sobre el orden de salida para que sea predecible entre ejecuciones?

Si me mandas tu esquema del apartado 3 y tu respuesta a esas preguntas, te digo en qué acertaste y dónde yo habría tomado otra decisión.
