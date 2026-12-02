package intermedios.motorclasificacióntorneos.standings.engine;

import intermedios.motorclasificacióntorneos.standings.model.TeamStats;

/** Una fila de la tabla final. Equipos que las reglas no distinguen comparten posicion. */
public record StandingsRow(int position, TeamStats stats) {
}
