package intermedios.motorclasificacióntorneos.standings.rules;

import intermedios.motorclasificacióntorneos.standings.model.TeamStats;
import java.util.Comparator;

/**
 * Catalogo de criterios de clasificacion. Cada uno define su orden NATURAL ascendente
 * (menor primero). La direccion se aplica aparte en RankingRules, de modo que un mismo
 * criterio sirve tanto para "mas es mejor" (puntos) como para "menos es mejor" (goles en contra).
 */
public enum Criterion {
    POINTS("Pts", Comparator.comparingInt(TeamStats::points)),
    WINS("G", Comparator.comparingInt(TeamStats::wins)),
    GOAL_DIFFERENCE("DG", Comparator.comparingInt(TeamStats::goalDifference)),
    GOALS_FOR("GF", Comparator.comparingInt(TeamStats::goalsFor)),
    GOALS_AGAINST("GC", Comparator.comparingInt(TeamStats::goalsAgainst)),
    // Lambda con parametro tipado: sin el tipo, el compilador no puede inferir TeamStats aqui.
    // Ojo: CASE_INSENSITIVE_ORDER no es sensible al idioma (acentos, enie).
    TEAM_NAME("Equipo", Comparator.comparing(
            (TeamStats stats) -> stats.team().name(), String.CASE_INSENSITIVE_ORDER));

    private final String label;
    private final Comparator<TeamStats> ascending;

    Criterion(String label, Comparator<TeamStats> ascending) {
        this.label = label;
        this.ascending = ascending;
    }

    public String label() {
        return label;
    }

    public Comparator<TeamStats> ascending() {
        return ascending;
    }
}
