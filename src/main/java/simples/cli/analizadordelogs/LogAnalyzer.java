package simples.cli.analizadordelogs;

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
