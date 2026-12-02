package intermedios.motorclasificacióntorneos.standings.rules;

import intermedios.motorclasificacióntorneos.standings.model.TeamStats;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Lista ORDENADA de criterios con su direccion. El primero manda; cada siguiente solo se
 * consulta si todos los anteriores empataron (comparacion lexicografica).
 * Es inmutable: se construye con el Builder o con un preset.
 */
public final class RankingRules {

    public enum Direction { ASCENDING, DESCENDING }

    public record Rule(Criterion criterion, Direction direction) {
        Comparator<TeamStats> comparator() {
            Comparator<TeamStats> base = criterion.ascending();
            return direction == Direction.ASCENDING ? base : base.reversed();
        }
    }

    private final List<Rule> rules;
    private final Comparator<TeamStats> comparator;

    private RankingRules(List<Rule> rules) {
        this.rules = List.copyOf(rules);
        // Encadena: c1.thenComparing(c2).thenComparing(c3)...
        this.comparator = this.rules.stream()
                .map(Rule::comparator)
                .reduce((first, second) -> first.thenComparing(second))
                .orElseThrow();
    }

    /** Reglas clasicas: puntos, diferencia de goles, goles a favor (todos descendentes). */
    public static RankingRules classic() {
        return builder()
                .descending(Criterion.POINTS)
                .descending(Criterion.GOAL_DIFFERENCE)
                .descending(Criterion.GOALS_FOR)
                .build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public Comparator<TeamStats> comparator() {
        return comparator;
    }

    public List<Rule> rules() {
        return rules;
    }

    public String describe() {
        return rules.stream()
                .map(rule -> rule.criterion().label() + " "
                        + (rule.direction() == Direction.DESCENDING ? "desc" : "asc"))
                .collect(Collectors.joining(" > "));
    }

    public static final class Builder {
        private final List<Rule> rules = new ArrayList<>();

        public Builder ascending(Criterion criterion) {
            return add(criterion, Direction.ASCENDING);
        }

        public Builder descending(Criterion criterion) {
            return add(criterion, Direction.DESCENDING);
        }

        private Builder add(Criterion criterion, Direction direction) {
            Objects.requireNonNull(criterion, "criterion");
            // Un criterio repetido nunca podria desempatar nada: es un error de configuracion.
            boolean repeated = rules.stream().anyMatch(rule -> rule.criterion() == criterion);
            if (repeated) {
                throw new IllegalArgumentException("Criterio repetido: " + criterion);
            }
            rules.add(new Rule(criterion, direction));
            return this;
        }

        public RankingRules build() {
            if (rules.isEmpty()) {
                throw new IllegalStateException("Se necesita al menos un criterio");
            }
            return new RankingRules(rules);
        }
    }
}
