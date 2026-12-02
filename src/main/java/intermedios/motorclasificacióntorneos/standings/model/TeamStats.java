package intermedios.motorclasificacióntorneos.standings.model;

import java.util.Objects;

/**
 * Estadisticas acumuladas de un equipo. Inmutable: "sumar" un partido produce un objeto nuevo.
 * Todo lo que no es un dato primitivo (como la diferencia de goles) se deriva, no se almacena.
 */
public record TeamStats(Team team, int played, int wins, int draws, int losses,
                        int goalsFor, int goalsAgainst, int points) {

    public TeamStats {
        Objects.requireNonNull(team, "team");
        if (wins + draws + losses != played) {
            throw new IllegalArgumentException("wins + draws + losses debe ser igual a played");
        }
    }

    public static TeamStats empty(Team team) {
        return new TeamStats(team, 0, 0, 0, 0, 0, 0, 0);
    }

    /** Aporte de UN partido a las estadisticas de UN equipo. */
    public static TeamStats fromMatch(Team team, Match match, ScoringSystem scoring) {
        Outcome outcome = match.outcomeFor(team);
        return new TeamStats(
                team,
                1,
                outcome == Outcome.WIN ? 1 : 0,
                outcome == Outcome.DRAW ? 1 : 0,
                outcome == Outcome.LOSS ? 1 : 0,
                match.goalsFor(team),
                match.goalsAgainst(team),
                scoring.pointsFor(outcome));
    }

    public TeamStats plus(TeamStats other) {
        if (!team.equals(other.team)) {
            throw new IllegalArgumentException(
                    "No se pueden sumar estadisticas de equipos distintos");
        }
        return new TeamStats(team,
                played + other.played,
                wins + other.wins,
                draws + other.draws,
                losses + other.losses,
                goalsFor + other.goalsFor,
                goalsAgainst + other.goalsAgainst,
                points + other.points);
    }

    public int goalDifference() {
        return goalsFor - goalsAgainst;
    }
}
