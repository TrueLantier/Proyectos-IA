package simples.cli.herramientacli;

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
