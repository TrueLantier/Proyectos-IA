package intermedios.motorclasificacióntorneos.standings.app;

import intermedios.motorclasificacióntorneos.standings.engine.StandingsEngine;
import intermedios.motorclasificacióntorneos.standings.engine.StandingsRow;
import intermedios.motorclasificacióntorneos.standings.model.Match;
import intermedios.motorclasificacióntorneos.standings.model.ScoringSystem;
import intermedios.motorclasificacióntorneos.standings.model.Team;
import intermedios.motorclasificacióntorneos.standings.rules.Criterion;
import intermedios.motorclasificacióntorneos.standings.rules.RankingRules;

import java.util.List;

/** Demostracion: los mismos partidos, dos reglas de clasificacion distintas. */
public final class Main {

    public static void main(String[] args) {
        Team atlas = new Team("Atlas");
        Team boreal = new Team("Boreal");
        Team cumbre = new Team("Cumbre");
        Team delta = new Team("Delta");
        Team eclipse = new Team("Eclipse");

        List<Team> teams = List.of(atlas, boreal, cumbre, delta, eclipse);
        List<Match> matches = List.of(
                new Match(atlas, boreal, 2, 1),
                new Match(cumbre, delta, 1, 1),
                new Match(eclipse, atlas, 0, 0),
                new Match(boreal, cumbre, 2, 0),
                new Match(delta, eclipse, 1, 1),
                new Match(atlas, cumbre, 3, 1),
                new Match(boreal, delta, 1, 1),
                new Match(eclipse, boreal, 2, 1),
                new Match(delta, atlas, 2, 2),
                new Match(cumbre, eclipse, 1, 1));

        RankingRules classic = RankingRules.classic();
        RankingRules attackFirst = RankingRules.builder()
                .descending(Criterion.GOALS_FOR)
                .descending(Criterion.POINTS)
                .ascending(Criterion.TEAM_NAME)
                .build();

        printTable("Clasificacion clasica", classic,
                new StandingsEngine(ScoringSystem.THREE_POINTS, classic).compute(teams, matches));
        printTable("Premio al ataque", attackFirst,
                new StandingsEngine(ScoringSystem.THREE_POINTS, attackFirst).compute(teams, matches));

        try {
            new Match(atlas, atlas, 1, 0);
        } catch (IllegalArgumentException e) {
            System.out.println("Partido rechazado: " + e.getMessage());
        }
    }

    private static void printTable(String title, RankingRules rules, List<StandingsRow> rows) {
        System.out.println(title + "  [" + rules.describe() + "]");
        System.out.printf("%-4s %-10s %2s %2s %2s %2s %3s %3s %4s %4s%n",
                "Pos", "Equipo", "PJ", "G", "E", "P", "GF", "GC", "DG", "Pts");
        for (StandingsRow row : rows) {
            var s = row.stats();
            System.out.printf("%-4d %-10s %2d %2d %2d %2d %3d %3d %+4d %4d%n",
                    row.position(), s.team().name(), s.played(), s.wins(), s.draws(),
                    s.losses(), s.goalsFor(), s.goalsAgainst(), s.goalDifference(), s.points());
        }
        System.out.println();
    }
}
