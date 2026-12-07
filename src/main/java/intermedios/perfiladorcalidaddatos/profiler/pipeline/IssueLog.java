package intermedios.perfiladorcalidaddatos.profiler.pipeline;

import intermedios.perfiladorcalidaddatos.profiler.model.Issue;
import intermedios.perfiladorcalidaddatos.profiler.model.IssueCategory;
import intermedios.perfiladorcalidaddatos.profiler.model.IssueKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Acumula hallazgos con memoria ACOTADA: cuenta todos, pero solo guarda unas pocas muestras por tipo.
 * Un archivo con 10 millones de filas malas no puede costar 10 millones de objetos Issue en el heap.
 */
public final class IssueLog {

    private final int maxSamplesPerKind;
    private final Map<IssueKind, Long> counts = new EnumMap<>(IssueKind.class);
    private final Map<IssueKind, List<Issue>> samples = new EnumMap<>(IssueKind.class);
    private long total;

    public IssueLog(int maxSamplesPerKind) {
        this.maxSamplesPerKind = maxSamplesPerKind;
    }

    public void add(Issue issue) {
        total++;
        counts.merge(issue.kind(), 1L, Long::sum);

        List<Issue> kept = samples.get(issue.kind());
        if (kept == null) {
            kept = new ArrayList<>();
            samples.put(issue.kind(), kept);
        }
        if (kept.size() < maxSamplesPerKind) {
            kept.add(issue);
        }
    }

    public long total() {
        return total;
    }

    public long countOf(IssueKind kind) {
        return counts.getOrDefault(kind, 0L);
    }

    public Map<IssueCategory, Long> countsByCategory() {
        Map<IssueCategory, Long> result = new EnumMap<>(IssueCategory.class);
        for (Map.Entry<IssueKind, Long> entry : counts.entrySet()) {
            result.merge(entry.getKey().category(), entry.getValue(), Long::sum);
        }
        return result;
    }

    /** Tipos de hallazgo de más a menos frecuente (empates en orden de declaración, porque sorted() es estable). */
    public List<Map.Entry<IssueKind, Long>> kindsByFrequency() {
        return counts.entrySet().stream()
                .sorted(Map.Entry.<IssueKind, Long>comparingByValue().reversed())
                .toList();
    }

    public List<Issue> samplesOf(IssueKind kind) {
        List<Issue> kept = samples.get(kind);
        return kept == null ? List.of() : Collections.unmodifiableList(kept);
    }
}
