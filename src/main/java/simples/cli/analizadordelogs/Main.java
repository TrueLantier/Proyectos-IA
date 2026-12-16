package simples.cli.analizadordelogs;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Map;

public class Main {
    private static final Path RUTA = Path.of("src/main/java/simples/cli/analizadordelogs/app.log");

    static void main(String[] args) {

        try {
            LogStats stats = new LogAnalyzer().analyze(RUTA);
            printReport(stats);
        } catch (NoSuchFileException e) {
            System.err.println("No existe el archivo: " + RUTA.toAbsolutePath());
        } catch (IOException e) {
            System.err.println("No se pudo leer '" + RUTA + "': " + e);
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
