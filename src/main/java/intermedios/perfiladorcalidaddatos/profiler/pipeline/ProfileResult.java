package intermedios.perfiladorcalidaddatos.profiler.pipeline;

import java.nio.file.Path;
import java.util.List;

/** Resultado completo del análisis, listo para presentar. */
public record ProfileResult(Path file,
                            long recordCount,
                            long blankLineCount,
                            long invalidRecordCount,
                            List<String> ignoredColumns,
                            IssueLog issues,
                            List<ColumnProfile> columns) {

    public long validRecordCount() {
        return recordCount - invalidRecordCount;
    }
}
