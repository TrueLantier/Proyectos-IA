package simples.cli.herramientacli;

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
