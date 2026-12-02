package intermedios.motorclasificacióntorneos.standings.engine;

import intermedios.motorclasificacióntorneos.standings.model.Match;
import intermedios.motorclasificacióntorneos.standings.model.ScoringSystem;
import intermedios.motorclasificacióntorneos.standings.model.Team;
import intermedios.motorclasificacióntorneos.standings.model.TeamStats;
import intermedios.motorclasificacióntorneos.standings.rules.RankingRules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Calcula la clasificacion. No tiene estado mutable: cada llamada a compute() es una
 * funcion pura de (equipos, partidos), por lo que puede invocarse desde varios hilos.
 */
public final class StandingsEngine {

    private final ScoringSystem scoring;
    private final RankingRules rules;

    public StandingsEngine(ScoringSystem scoring, RankingRules rules) {
        this.scoring = Objects.requireNonNull(scoring, "scoring");
        this.rules = Objects.requireNonNull(rules, "rules");
    }

    public List<StandingsRow> compute(Collection<Team> teams, List<Match> matches) {
        Map<Team, TeamStats> statsByTeam = aggregate(teams, matches);
        Comparator<TeamStats> order = rules.comparator();

        // sorted() es ESTABLE en streams ordenados: los empatados conservan el orden de inscripcion.
        List<TeamStats> sorted = statsByTeam.values().stream().sorted(order).toList();
        return assignPositions(sorted, order);
    }

    private Map<Team, TeamStats> aggregate(Collection<Team> teams, List<Match> matches) {
        // LinkedHashMap: conserva el orden de inscripcion, base de un resultado reproducible.
        Map<Team, TeamStats> statsByTeam = new LinkedHashMap<>();
        for (Team team : teams) {
            if (statsByTeam.putIfAbsent(team, TeamStats.empty(team)) != null) {
                throw new IllegalArgumentException("Equipo inscrito dos veces: " + team.name());
            }
        }

        for (Match match : matches) {
            requireRegistered(statsByTeam, match.home());
            requireRegistered(statsByTeam, match.away());
            accumulate(statsByTeam, match.home(), match);
            accumulate(statsByTeam, match.away(), match);
        }
        return statsByTeam;
    }

    private void accumulate(Map<Team, TeamStats> statsByTeam, Team team, Match match) {
        // merge: si ya hay valor, combina con plus(); los equipos parten de empty(), asi que siempre hay.
        statsByTeam.merge(team, TeamStats.fromMatch(team, match, scoring), TeamStats::plus);
    }

    private void requireRegistered(Map<Team, TeamStats> statsByTeam, Team team) {
        if (!statsByTeam.containsKey(team)) {
            throw new IllegalArgumentException("Partido con equipo no inscrito: " + team.name());
        }
    }

    /**
     * Posiciones de competicion (1, 2, 2, 4): si el comparator dice 0 respecto al anterior,
     * se comparte su posicion; si no, la posicion es el indice + 1 (se "saltan" las intermedias).
     */
    private List<StandingsRow> assignPositions(List<TeamStats> sorted, Comparator<TeamStats> order) {
        List<StandingsRow> rows = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            TeamStats current = sorted.get(i);
            boolean tiedWithPrevious = i > 0 && order.compare(sorted.get(i - 1), current) == 0;
            int position = tiedWithPrevious ? rows.get(i - 1).position() : i + 1;
            rows.add(new StandingsRow(position, current));
        }
        return List.copyOf(rows);
    }
}
