package intermedios.motorclasificacióntorneos.standings.model;

/** Cuantos puntos vale cada resultado. Es una regla del torneo, no del partido. */
public record ScoringSystem(int win, int draw, int loss) {

    /** Sistema habitual del futbol: 3 / 1 / 0. */
    public static final ScoringSystem THREE_POINTS = new ScoringSystem(3, 1, 0);

    public ScoringSystem {
        // Ganar nunca puede valer menos que empatar, ni empatar menos que perder.
        if (win < draw || draw < loss) {
            throw new IllegalArgumentException("Se exige win >= draw >= loss");
        }
    }

    public int pointsFor(Outcome outcome) {
        return switch (outcome) {
            case WIN -> win;
            case DRAW -> draw;
            case LOSS -> loss;
        };
    }
}
