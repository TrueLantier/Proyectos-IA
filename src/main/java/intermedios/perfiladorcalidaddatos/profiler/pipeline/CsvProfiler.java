package intermedios.perfiladorcalidaddatos.profiler.pipeline;

import intermedios.perfiladorcalidaddatos.profiler.csv.CsvLineParser;
import intermedios.perfiladorcalidaddatos.profiler.csv.MalformedCsvException;
import intermedios.perfiladorcalidaddatos.profiler.model.Issue;
import intermedios.perfiladorcalidaddatos.profiler.model.ProfilerException;
import intermedios.perfiladorcalidaddatos.profiler.schema.Schema;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Stream;

/** Lee el archivo línea a línea y hace pasar cada registro por la tubería de etapas. */
public final class CsvProfiler {

    private static final String UTF8_BOM = "\uFEFF";

    private final Schema schema;
    private final char delimiter;
    private final int maxSamplesPerKind;

    public CsvProfiler(Schema schema, char delimiter, int maxSamplesPerKind) {
        this.schema = schema;
        this.delimiter = delimiter;
        this.maxSamplesPerKind = maxSamplesPerKind;
    }

    public ProfileResult profile(Path csvFile) throws ProfilerException {
        IssueLog issueLog = new IssueLog(maxSamplesPerKind);
        long recordCount = 0;
        long blankLines = 0;
        long invalidRecords = 0;

        // Files.lines devuelve un Stream PEREZOSO que mantiene el archivo abierto: hay que cerrarlo
        // (try-with-resources). Se recorre con un Iterator para poder lanzar excepciones comprobadas.
        try (Stream<String> lines = Files.lines(csvFile, StandardCharsets.UTF_8)) {
            Iterator<String> iterator = lines.iterator();
            if (!iterator.hasNext()) {
                throw new ProfilerException("El archivo está vacío: " + csvFile);
            }

            HeaderMapping mapping = readHeader(iterator.next());
            ProfileStage profileStage = new ProfileStage(schema);
            List<RecordStage> stages = List.of(
                    new StructureStage(delimiter, mapping),
                    new ConversionStage(schema),
                    new RuleStage(schema),
                    new UniquenessStage(schema),
                    profileStage);

            long lineNumber = 1; // la cabecera fue la línea 1
            while (iterator.hasNext()) {
                String line = iterator.next();
                lineNumber++;

                if (line.isBlank()) {
                    blankLines++;
                    continue;
                }
                recordCount++;

                RecordContext context = new RecordContext(lineNumber, line);
                for (RecordStage stage : stages) {
                    stage.process(context);
                    if (context.isStopped()) {
                        break;
                    }
                }

                if (context.hasIssues()) {
                    invalidRecords++;
                    for (Issue issue : context.issues()) {
                        issueLog.add(issue);
                    }
                }
            }

            return new ProfileResult(csvFile, recordCount, blankLines, invalidRecords,
                    mapping.ignoredColumns(), issueLog, profileStage.profiles());

        } catch (UncheckedIOException e) {
            // Un byte que no es UTF-8 válido explota DURANTE la iteración, no al abrir el archivo.
            throw new ProfilerException("Error leyendo " + csvFile + " (¿no es UTF-8?): "
                    + e.getCause().getMessage(), e.getCause());
        } catch (IOException e) {
            throw new ProfilerException("No se pudo abrir " + csvFile + ": " + e.getMessage(), e);
        }
    }

    private HeaderMapping readHeader(String headerLine) throws ProfilerException {
        // Files.lines no elimina el BOM: sin esto, la primera columna se llamaría "\uFEFFid".
        String cleaned = headerLine.startsWith(UTF8_BOM) ? headerLine.substring(1) : headerLine;
        try {
            return HeaderMapping.resolve(CsvLineParser.parse(cleaned, delimiter), schema);
        } catch (MalformedCsvException e) {
            throw new ProfilerException("Cabecera mal formada: " + e.getMessage(), e);
        }
    }
}
