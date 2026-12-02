package intermedios.motorclasificacióntorneos.standings.model;

import java.util.Objects;

/** Partido ya jugado. Es un hecho inmutable: no sabe nada de puntos ni de clasificaciones. */
public record Match(Team home, Team away, int homeGoals, int awayGoals) {

    public Match {
        Objects.requireNonNull(home, "home");
        Objects.requireNonNull(away, "away");
        if (home.equals(away)) {
            throw new IllegalArgumentException(
                    "Un equipo no puede jugar contra si mismo: " + home.name());
        }
        if (homeGoals < 0 || awayGoals < 0) {
            throw new IllegalArgumentException("Los goles no pueden ser negativos");
        }
    }

    public int goalsFor(Team team) {
        if (team.equals(home)) {
            return homeGoals;
        }
        if (team.equals(away)) {
            return awayGoals;
        }
        throw notInvolved(team);
    }

    public int goalsAgainst(Team team) {
        if (team.equals(home)) {
            return awayGoals;
        }
        if (team.equals(away)) {
            return homeGoals;
        }
        throw notInvolved(team);
    }

    public Outcome outcomeFor(Team team) {
        // Integer.compare evita la resta (a - b), que podria desbordar.
        int comparison = Integer.compare(goalsFor(team), goalsAgainst(team));
        if (comparison > 0) {
            return Outcome.WIN;
        }
        if (comparison < 0) {
            return Outcome.LOSS;
        }
        return Outcome.DRAW;
    }

    private IllegalArgumentException notInvolved(Team team) {
        return new IllegalArgumentException(
                "El equipo " + team.name() + " no participo en este partido");
    }
}
