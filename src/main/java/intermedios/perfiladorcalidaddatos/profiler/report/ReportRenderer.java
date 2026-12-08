package intermedios.perfiladorcalidaddatos.profiler.report;

import intermedios.perfiladorcalidaddatos.profiler.model.Issue;
import intermedios.perfiladorcalidaddatos.profiler.model.IssueCategory;
import intermedios.perfiladorcalidaddatos.profiler.model.IssueKind;
import intermedios.perfiladorcalidaddatos.profiler.pipeline.ColumnProfile;
import intermedios.perfiladorcalidaddatos.profiler.pipeline.IssueLog;
import intermedios.perfiladorcalidaddatos.profiler.pipeline.ProfileResult;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Convierte un ProfileResult en texto. Función pura: no imprime ni toca archivos, se puede probar sola. */
public final class ReportRenderer {

    private ReportRenderer() {
    }

    public static String render(ProfileResult result) {
        StringBuilder out = new StringBuilder();
        out.append("PERFIL DE CALIDAD DE DATOS\n");
        out.append("Archivo: ").append(result.file()).append("\n\n");
        appendSummary(out, result);
        appendByCategory(out, result.issues());
        appendByKind(out, result.issues());
        appendSamples(out, result.issues());
        appendColumns(out, result.columns());
        return out.toString();
    }

    private static void appendSummary(StringBuilder out, ProfileResult r) {
        out.append("RESUMEN\n");
        summaryLine(out, "Registros leídos:", String.valueOf(r.recordCount()));
        summaryLine(out, "Registros válidos:",
                r.validRecordCount() + " (" + percent(r.validRecordCount(), r.recordCount()) + ")");
        summaryLine(out, "Registros con problemas:",
                r.invalidRecordCount() + " (" + percent(r.invalidRecordCount(), r.recordCount()) + ")");
        summaryLine(out, "Líneas en blanco omitidas:", String.valueOf(r.blankLineCount()));
        summaryLine(out, "Problemas detectados:", String.valueOf(r.issues().total()));
        if (!r.ignoredColumns().isEmpty()) {
            summaryLine(out, "Columnas ignoradas:", String.join(", ", r.ignoredColumns()));
        }
        out.append('\n');
    }

    private static void summaryLine(StringBuilder out, String label, String value) {
        out.append(String.format("  %-27s %s\n", label, value));
    }

    private static void appendByCategory(StringBuilder out, IssueLog log) {
        out.append("PROBLEMAS POR CATEGORÍA\n");
        Map<IssueCategory, Long> byCategory = log.countsByCategory();
        for (IssueCategory category : IssueCategory.values()) {
            out.append(String.format("  %-14s %d\n", category.label(), byCategory.getOrDefault(category, 0L)));
        }
        out.append('\n');
    }

    private static void appendByKind(StringBuilder out, IssueLog log) {
        out.append("PROBLEMAS POR TIPO\n");
        if (log.total() == 0) {
            out.append("  (ninguno)\n");
        }
        for (Map.Entry<IssueKind, Long> entry : log.kindsByFrequency()) {
            IssueKind kind = entry.getKey();
            out.append(String.format("  %-30s %-14s %d\n",
                    kind.label(), "[" + kind.category().label() + "]", entry.getValue()));
        }
        out.append('\n');
    }

    private static void appendSamples(StringBuilder out, IssueLog log) {
        out.append("EJEMPLOS\n");
        for (IssueKind kind : IssueKind.values()) {
            List<Issue> samples = log.samplesOf(kind);
            if (samples.isEmpty()) {
                continue;
            }
            out.append("  ").append(kind.label()).append(" (").append(log.countOf(kind)).append(")\n");
            for (Issue issue : samples) {
                out.append("    - ").append(issue.describe()).append('\n');
            }
            long hidden = log.countOf(kind) - samples.size();
            if (hidden > 0) {
                out.append("    ... y ").append(hidden).append(" más\n");
            }
        }
        out.append('\n');
    }

    private static void appendColumns(StringBuilder out, List<ColumnProfile> columns) {
        out.append("PERFIL DE COLUMNAS\n");
        out.append(String.format("  %-14s %-8s %7s %9s %9s %12s %12s %12s\n",
                "columna", "tipo", "nulos", "inválidos", "distintos", "mínimo", "máximo", "media"));
        for (ColumnProfile column : columns) {
            String distinct = column.distinctCount() + (column.isDistinctSaturated() ? "+" : "");
            out.append(String.format("  %-14.14s %-8s %7d %9d %9s %12s %12s %12s\n",
                    column.name(), column.type(), column.nullCount(), column.invalidCount(), distinct,
                    column.min().map(ReportRenderer::display).orElse("-"),
                    column.max().map(ReportRenderer::display).orElse("-"),
                    column.mean().map(ReportRenderer::display).orElse("-")));
        }
    }

    private static String display(Object value) {
        // toPlainString evita que 1E+3 salga en notación científica en el informe
        return value instanceof BigDecimal ? ((BigDecimal) value).toPlainString() : value.toString();
    }

    private static String percent(long part, long whole) {
        if (whole == 0) {
            return "0.0%";
        }
        // Locale.ROOT: fuerza el punto decimal sin importar la configuración regional de la máquina
        return String.format(Locale.ROOT, "%.1f%%", 100.0 * part / whole);
    }
}