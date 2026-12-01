package simples.cli.analizadordelogs;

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
