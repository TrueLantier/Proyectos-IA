package intermedios.perfiladorcalidaddatos;

import intermedios.perfiladorcalidaddatos.profiler.model.ProfilerException;
import intermedios.perfiladorcalidaddatos.profiler.pipeline.CsvProfiler;
import intermedios.perfiladorcalidaddatos.profiler.pipeline.ProfileResult;
import intermedios.perfiladorcalidaddatos.profiler.report.ReportRenderer;
import intermedios.perfiladorcalidaddatos.profiler.schema.Schema;
import intermedios.perfiladorcalidaddatos.profiler.schema.SchemaParser;
import java.nio.file.Path;

/** Punto de entrada. Solo cablea piezas y traduce resultados y errores a códigos de salida. */
public final class Main {

    private static final int EXIT_OK = 0;
    private static final int EXIT_ISSUES_FOUND = 1;
    private static final int EXIT_FATAL = 2;

    private Main() {
    }

    public static void main(String[] args) {
        System.exit(run(args));
    }

    static int run(String[] args) {
        if (args.length < 2) {
            System.err.println("Uso: Main <datos.csv> <esquema.txt> [--delimiter <c|tab>] [--samples <n>]");
            return EXIT_FATAL;
        }

        Path csvFile = Path.of(args[0]);
        Path schemaFile = Path.of(args[1]);
        char delimiter = ',';
        int samples = 3;

        try {
            for (int i = 2; i < args.length; i++) {
                boolean hasValue = i + 1 < args.length;
                if (args[i].equals("--delimiter") && hasValue) {
                    i++;
                    delimiter = parseDelimiter(args[i]);
                } else if (args[i].equals("--samples") && hasValue) {
                    i++;
                    samples = Math.max(0, Integer.parseInt(args[i]));
                } else {
                    throw new ProfilerException("Argumento no reconocido o sin valor: " + args[i]);
                }
            }

            Schema schema = SchemaParser.parse(schemaFile);
            ProfileResult result = new CsvProfiler(schema, delimiter, samples).profile(csvFile);
            System.out.print(ReportRenderer.render(result));
            return result.issues().total() == 0 ? EXIT_OK : EXIT_ISSUES_FOUND;

        } catch (ProfilerException e) {
            System.err.println("ERROR: " + e.getMessage());
            return EXIT_FATAL;
        } catch (NumberFormatException e) {
            System.err.println("ERROR: --samples requiere un número entero");
            return EXIT_FATAL;
        }
    }

    private static char parseDelimiter(String text) throws ProfilerException {
        if (text.equals("tab")) {
            return '\t';
        }
        if (text.length() != 1 || text.charAt(0) == '"') {
            throw new ProfilerException(
                    "El delimitador debe ser un único carácter distinto de comillas (o la palabra 'tab'): " + text);
        }
        return text.charAt(0);
    }
}