# Motor de clasificación de torneos

## 1. Presentación del proyecto

**Nombre:** `tournament-standings`

**Descripción:** Librería en Java 17 que calcula la tabla de posiciones de un torneo de todos contra todos a partir de una lista de partidos. El sistema de puntuación y los criterios de ordenamiento son configurables.

**Problema que resuelve:** Dadas las reglas de un torneo, por ejemplo "3 puntos por victoria; desempata la diferencia de goles; luego los goles a favor", producir la clasificación. La misma lista de partidos debe poder producir tablas distintas según las reglas.

**Objetivo de aprendizaje:** Profundización. Ya conoces `Comparator` y las colecciones. Aquí verás cómo construir un ordenamiento compuesto y configurable, y qué contratos debe respetar.

**Conceptos y tecnologías:**
- POO con `record` y `enum`
- Collections (`LinkedHashMap`, `List`)
- `Comparator` compuesto
- Streams
- Lambdas y referencias a métodos

Solo usa el JDK.

**Complejidad:** baja-media.

**Por qué estudiarlo:** Una tabla de posiciones parece trivial hasta que aparecen tres preguntas:
1. ¿Qué significa "ordenar por varios criterios"?
2. ¿Qué pasa cuando las reglas no separan a dos equipos?
3. ¿Dónde vive la regla: en el equipo o fuera de él?

Esas decisiones se repiten en rankings de ventas, leaderboards o motores de búsqueda.

---

## 2. Requisitos

**Funcionales**
- RF1. Registrar un conjunto de equipos participantes.
- RF2. Representar partidos jugados: equipo local, visitante y goles de cada uno.
- RF3. Calcular por equipo: jugados, ganados, empatados, perdidos, goles a favor, goles en contra, diferencia de goles y puntos.
- RF4. Permitir configurar los puntos por victoria, empate y derrota.
- RF5. Permitir configurar una lista ordenada de criterios de clasificación, cada uno ascendente o descendente.
- RF6. Producir una tabla con la posición de cada equipo.
- RF7. Definir un comportamiento explícito y determinista cuando las reglas no distinguen a dos o más equipos.

**No funcionales**
- RNF1. Solo JDK 17, sin bases de datos, interfaces gráficas, redes ni frameworks.
- RNF2. Las reglas de clasificación no deben depender de las entidades del dominio, y viceversa.
- RNF3. Resultados reproducibles: mismos datos y reglas, misma tabla.
- RNF4. Datos inválidos deben fallar pronto y con mensajes claros.
- RNF5. Tiempo razonable: agregación lineal en partidos y ordenamiento O(n log n) en equipos.

**Casos límite**
- Torneo sin partidos.
- Equipo inscrito que no ha jugado.
- Partido de un equipo contra sí mismo.
- Goles negativos.
- Partido con un equipo no inscrito.
- Equipo inscrito dos veces.
- Equipos empatados en todos los criterios.
- Nombres que solo difieren en mayúsculas.
- Conjunto de criterios vacío o con criterios repetidos.

---

## 3. Análisis socrático

1. **Responsabilidades.** "3 puntos por victoria" y "desempatar por diferencia de goles" son dos reglas. ¿En qué clase vive cada una? Si mañana el torneo pasa a puntuar 2-1-0, ¿cuántas clases deberían cambiar? ¿Y si cambia el orden de desempate?

2. **Estado.** ¿Un `Team` debería tener campos mutables `points` y `goalsFor` que se actualizan con cada partido, o conviene calcularlos desde la lista de partidos? Compara consistencia, facilidad de prueba y coste.

3. **Comparación lexicográfica.** Tres equipos tienen (puntos, DG, GF): X = (10, +2, 8), Y = (10, +5, 6), Z = (9, +9, 20). Ordénalos con "puntos, DG, GF" y luego con "GF, puntos, DG". ¿Por qué el orden de los criterios cambia el resultado? ¿Cómo combinarías N criterios sin anidar `if`?

4. **Contrato de `Comparator`.**
    - (a) Un compañero escribe `return b.points() - a.points();`. ¿Cuándo falla?
    - (b) Otro escribe `if (a.points() == b.points()) return 1;` para "evitar empates". ¿Qué propiedad del contrato rompe y qué consecuencias podría tener `List.sort`?

5. **Estabilidad y empates.** Dos equipos empatan en todos los criterios. ¿Cuál aparece primero en la tabla? ¿Depende del algoritmo de ordenamiento o de la colección de entrada (por ejemplo, un `HashSet` de equipos)? ¿Qué posiciones mostrarías: 1-2-3-4 o 1-2-2-4? ¿Por qué?

6. **Enfrentamiento directo.** Los equipos A, B y C terminan con los mismos puntos. A venció a B, B venció a C y C venció a A. ¿Puede expresarse "gana el que ganó el duelo directo" como un `Comparator<Team>`? ¿Qué propiedad matemática falla?

7. **Errores y validación.** Llega un partido cuyo visitante no está inscrito. ¿Lo ignoras, lo cuentas solo para el local o rechazas todo? ¿Dónde validarías cada invariante: en el constructor de `Match`, en el motor, o en ambos?

8. **Consistencia con `equals`.** Si el criterio final es "nombre alfabético sin distinguir mayúsculas", `"Real"` y `"real"` comparan como iguales, pero `equals` dice que son distintos. ¿Qué problema aparecería si ese comparator se usara en un `TreeMap<Team, ...>`? ¿Es un problema aquí?

### Respuestas razonadas

1. **Responsabilidades.** Se eligió separar tres cosas.
    - `ScoringSystem` conoce solo los puntos por resultado.
    - `Criterion` y `RankingRules` conocen solo cómo comparar estadísticas.
    - `Match` y `Team` son datos puros.

   Cambiar a 2-1-0 toca solo la construcción de `ScoringSystem`. Cambiar el desempate toca solo la construcción de `RankingRules`.

   Alternativa común: poner `getPoints()` y `compareTo` dentro de `Team`. Es más corto, pero fija un único orden en la entidad y mezcla datos con política.

2. **Estado.** Se eligió derivar las estadísticas desde los partidos, con objetos inmutables. La tabla es una función pura de la entrada, sin posibilidad de inconsistencias ni de olvidar actualizar un campo.

   Alternativa: mantener acumuladores mutables, más eficiente si se actualiza tras cada partido en vivo. A cambio, hay que proteger invariantes y es más difícil de probar.

3. **Lexicográfica.**
    - Con "puntos, DG, GF" el orden es Y, X, Z.
    - Con "GF, puntos, DG" es Z, X, Y.

   La comparación lexicográfica consulta el criterio *k+1* solo si todos los anteriores empataron. Por eso el orden importa y los criterios no conmutan. Se compone encadenando comparadores con `thenComparing`. Alternativas: un único `compare` con `if` anidados (rígido) o calcular una clave compuesta (por ejemplo una `List<Comparable>` por equipo), más flexible pero menos tipada.

4. **Contrato.**
    - (a) La resta puede desbordar con valores extremos y no es segura para enteros arbitrarios. Se usa `Integer.compare` o `Comparator.comparingInt`.
    - (b) Devolver 1 en empates rompe la antisimetría: `sgn(compare(a,b)) == -sgn(compare(b,a))`. Con listas pequeñas puede pasar desapercibido. Con listas mayores, el ordenamiento puede lanzar `IllegalArgumentException: Comparison method violates its general contract!` o producir orden incorrecto de forma intermitente.

5. **Empates.** Se eligió no forzar un desempate artificial y usar posiciones de competición (1-2-2-4): equipos que las reglas no distinguen comparten posición. El orden *visual* entre ellos sigue el orden de inscripción, porque el ordenamiento es estable y el mapa conserva el orden de inserción. Para un orden total, el usuario añade `TEAM_NAME` como último criterio.

   Alternativa: añadir siempre un desempate alfabético. Da tablas sin empates, pero oculta que las reglas no separaban a esos equipos. Con un `HashSet` el orden visual de los empatados no sería reproducible.

6. **Enfrentamiento directo.** No puede expresarse correctamente como `Comparator<Team>` independiente. En el ciclo A>B, B>C, C>A se rompe la **transitividad**: A<B y B<C no implica A<C. El resultado depende del algoritmo y del orden de entrada. Hace falta recalcular una mini-clasificación solo entre los empatados. Queda como extensión.

7. **Validación.** Se eligió fallar pronto en dos niveles.
    - `Match`, `Team`, `ScoringSystem` y `TeamStats` validan sus invariantes propios.
    - El motor valida lo que depende del conjunto, como equipos inscritos y duplicados.

   Alternativas: ignorar partidos inválidos, que produce tablas silenciosamente falsas, o acumular errores y reportarlos todos juntos, que es mejor para cargas masivas.

8. **Consistencia con `equals`.** En un `TreeMap` o `TreeSet`, `compare == 0` significa "misma clave", así que `Team("Real")` y `Team("real")` colapsarían en una entrada. Aquí el comparator solo se usa para ordenar una lista, no como clave de una colección ordenada, así que no hay colisión. Es una decisión consciente y conviene saberlo.

---

## 4. Diseño y arquitectura

### Estructura de paquetes

```
com.example.standings
├── model     Team, Match, Outcome, ScoringSystem, TeamStats
├── rules     Criterion, RankingRules
├── engine    StandingsEngine, StandingsRow
└── app       Main (demostración)
```

Dependencias: `app → engine → rules → model`, sin ciclos. `model` no conoce a nadie.

### Componentes

| Componente | Responsabilidad |
|---|---|
| `Team` | Identidad de un equipo (nombre normalizado). |
| `Match` | Hecho inmutable: quién jugó, cuántos goles. Responde "¿cómo le fue a este equipo?". |
| `Outcome` | `WIN`, `DRAW`, `LOSS`, desde la perspectiva de un equipo. |
| `ScoringSystem` | Traduce un `Outcome` a puntos. |
| `TeamStats` | Estadísticas acumuladas e inmutables de un equipo, con suma. |
| `Criterion` | Catálogo de criterios: cada uno sabe comparar dos `TeamStats` en orden natural ascendente. |
| `RankingRules` | Lista ordenada de (criterio, dirección). Construye el comparador compuesto. |
| `StandingsEngine` | Orquesta: agrega, ordena y asigna posiciones. |
| `StandingsRow` | Una fila de la tabla: posición y estadísticas. |

### Flujo

```
List<Team> + List<Match> + ScoringSystem
              │
              ▼
   aggregate():  Match ──fromMatch──► TeamStats ──merge(plus)──► Map<Team, TeamStats>
              │
              ▼
   sorted( RankingRules.comparator() )      ◄── Criterion + Direction
              │
              ▼
   assignPositions()  ──►  List<StandingsRow>
```

### Justificación

- Un criterio es *una función de comparación sobre estadísticas*, no un método de `Team`. Por eso las reglas viven fuera de las entidades y se recombinan sin tocarlas.
- Todo es inmutable, así que el motor no tiene estado compartido que proteger.
- No hay interfaz `Strategy` propia: `Comparator` ya es esa abstracción. Crear otra sería duplicarla.

---

## 5. Implementación completa

**Requisitos:** JDK 17 o superior. Sin dependencias externas, sin base de datos y sin archivos de configuración.

**Compilar y ejecutar** (desde la raíz, con los archivos bajo `src/`):

```bash
mkdir -p out
javac -d out $(find src -name "*.java")
java -cp out com.example.standings.app.Main
```

### `src/com/example/standings/model/Team.java`

```java
package com.example.standings.model;

import java.util.Objects;

/** Identidad de un equipo. Dos equipos son el mismo si su nombre (sin espacios sobrantes) coincide. */
public record Team(String name) {

    public Team {
        Objects.requireNonNull(name, "name");
        name = name.strip();
        if (name.isEmpty()) {
            throw new IllegalArgumentException("El nombre del equipo no puede estar vacio");
        }
    }
}
```

### `src/com/example/standings/model/Outcome.java`

```java
package com.example.standings.model;

/** Resultado de un partido visto desde la perspectiva de un equipo concreto. */
public enum Outcome {
    WIN, DRAW, LOSS
}
```

### `src/com/example/standings/model/Match.java`

```java
package com.example.standings.model;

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
```

### `src/com/example/standings/model/ScoringSystem.java`

```java
package com.example.standings.model;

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
```

### `src/com/example/standings/model/TeamStats.java`

```java
package com.example.standings.model;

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
```

### `src/com/example/standings/rules/Criterion.java`

```java
package com.example.standings.rules;

import com.example.standings.model.TeamStats;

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
```

### `src/com/example/standings/rules/RankingRules.java`

```java
package com.example.standings.rules;

import com.example.standings.model.TeamStats;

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
```

### `src/com/example/standings/engine/StandingsRow.java`

```java
package com.example.standings.engine;

import com.example.standings.model.TeamStats;

/** Una fila de la tabla final. Equipos que las reglas no distinguen comparten posicion. */
public record StandingsRow(int position, TeamStats stats) {
}
```

### `src/com/example/standings/engine/StandingsEngine.java`

```java
package com.example.standings.engine;

import com.example.standings.model.Match;
import com.example.standings.model.ScoringSystem;
import com.example.standings.model.Team;
import com.example.standings.model.TeamStats;
import com.example.standings.rules.RankingRules;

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
```

### `src/com/example/standings/app/Main.java`

```java
package com.example.standings.app;

import com.example.standings.engine.StandingsEngine;
import com.example.standings.engine.StandingsRow;
import com.example.standings.model.Match;
import com.example.standings.model.ScoringSystem;
import com.example.standings.model.Team;
import com.example.standings.rules.Criterion;
import com.example.standings.rules.RankingRules;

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
```

### Salida esperada

```
Clasificacion clasica  [Pts desc > DG desc > GF desc]
Pos  Equipo     PJ  G  E  P  GF  GC   DG  Pts
1    Atlas       4  2  2  0   7   4   +3    8
2    Eclipse     4  1  3  0   4   3   +1    6
3    Boreal      4  1  1  2   5   5   +0    4
3    Delta       4  0  4  0   5   5   +0    4
5    Cumbre      4  0  2  2   3   7   -4    2

Premio al ataque  [GF desc > Pts desc > Equipo asc]
Pos  Equipo     PJ  G  E  P  GF  GC   DG  Pts
1    Atlas       4  2  2  0   7   4   +3    8
2    Boreal      4  1  1  2   5   5   +0    4
3    Delta       4  0  4  0   5   5   +0    4
4    Eclipse     4  1  3  0   4   3   +1    6
5    Cumbre      4  0  2  2   3   7   -4    2

Partido rechazado: Un equipo no puede jugar contra si mismo: Atlas
```

---

## 6. Recorrido por el código

### Flujo principal

`compute(teams, matches)` hace tres cosas en orden:

1. **Agregar.** Se crea un `LinkedHashMap<Team, TeamStats>` con una fila vacía por equipo inscrito. Después, para cada partido se generan *dos* contribuciones, una por cada equipo, y se suman al mapa. Una sola pasada, O(M + n).
2. **Ordenar.** Se pide a `RankingRules` su comparador compuesto y se ordena con `stream().sorted(...)`.
3. **Numerar.** Se recorre la lista ordenada y se asigna la posición.

### Conceptos nuevos en este contexto

**Referencia a método (`TeamStats::plus`, `TeamStats::points`).** Es una forma corta de pasar un método como valor. `merge(team, nuevo, TeamStats::plus)` significa "si ya hay un valor para esta clave, combina el viejo y el nuevo llamando a `plus`". `Comparator.comparingInt(TeamStats::points)` significa "compara dos `TeamStats` extrayendo su `points()`".

**Lambda (`->`).** Una lambda es un método sin nombre escrito en el sitio donde se usa. La flecha separa *parámetros* de *cuerpo*:

```java
(first, second) -> first.thenComparing(second)
//  parámetros   ->  qué devuelve
```

Es equivalente a una clase anónima que implementa una interfaz con un solo método (aquí, `BinaryOperator`). En el proyecto aparecen en pocos sitios y todas se leen igual:
- `reduce((first, second) -> ...)` combina dos comparadores en uno.
- `anyMatch(rule -> rule.criterion() == criterion)` pregunta "¿alguna regla cumple esta condición?".
- `(TeamStats stats) -> stats.team().name()` extrae el nombre de un `TeamStats`.

El `->` de `case WIN -> win;` en `ScoringSystem` es otra cosa: sintaxis del `switch` moderno, no una lambda.

**Stream.** Una tubería de pasos sobre una colección: `stream()` la abre, `map`, `sorted` o `anyMatch` la transforman o la consultan, y una operación terminal (`toList()`, `reduce`, `collect`) produce el resultado. No modifica la colección original.

### Cómo se construye el comparador

`RankingRules` convierte cada `Rule` en un `Comparator<TeamStats>` (invirtiéndolo si es descendente) y los encadena con `reduce`. Para `Pts desc > DG desc > GF desc` el resultado equivale a:

```java
byPointsDesc.thenComparing(byGoalDiffDesc).thenComparing(byGoalsForDesc)
```

`thenComparing` solo consulta el siguiente comparador si el anterior devolvió 0. Eso es la comparación lexicográfica.

### Decisiones fáciles de pasar por alto

- **`assignPositions` usa el comparador para detectar empates**, no igualdad de campos. Los equipos están empatados exactamente cuando *las reglas configuradas* no los distinguen. En la salida clásica, Boreal y Delta comparten el puesto 3 porque coinciden en Pts, DG y GF, aunque tengan victorias distintas. Con otras reglas se separan, como se ve en la segunda tabla.
- **El orden visual entre empatados** (Boreal antes que Delta) viene de la estabilidad del ordenamiento y del `LinkedHashMap`. Si inscribes los equipos en otro orden, la posición compartida es la misma pero cambia quién se imprime primero.
- **`fromMatch` produce un `TeamStats` de un solo partido** y `plus` los suma. Así no hay contadores mutables, y la invariante `wins + draws + losses == played` se verifica en cada construcción.
- **Los equipos sin partidos** aparecen porque el mapa se inicializa con todos los inscritos, no solo con los que aparecen en `matches`.

### Errores y situaciones excepcionales

- Equipo repetido o equipo no inscrito: `IllegalArgumentException` en el motor, antes de modificar nada visible.
- Partido contra sí mismo, goles negativos, nombre vacío o puntuación incoherente: se rechazan en el constructor del propio objeto. Es imposible tener una instancia inválida.
- Reglas vacías o repetidas: se rechazan en `Builder`.

---

## 7. Decisiones técnicas y alternativas

### Decisión 1: criterios como `enum` + dirección, compuestos con `Comparator`

- **Problema:** Ordenar por varios criterios, configurables en orden y dirección.
- **Solución:** Un `enum Criterion` con comparadores ascendentes y una `Rule` que añade la dirección. `RankingRules` los encadena.
- **Por qué:** Es declarativa y ningún criterio duplica la lógica de dirección. Reutiliza `Comparator`, que ya tiene `reversed` y `thenComparing`.
- **Alternativas:**

| Alternativa | Ventajas | Desventajas |
|---|---|---|
| `compare` con `if` anidados | Simple para un caso fijo. | Rígida: cada configuración es código nuevo. |
| Interfaz propia `Criterion` | Los usuarios añaden criterios sin tocar el enum. | Más superficie de API; en este tamaño es una abstracción prematura. |
| Clave compuesta (`List<Comparable>` por equipo) | Muy flexible, fácil de serializar. | Pierde tipado, más asignaciones, errores en tiempo de ejecución. |

- **Cuándo cambiar:** Si los criterios deben registrarse dinámicamente (plugins) o necesitan contexto (enfrentamiento directo), el `enum` cerrado se queda corto.
- **Complejidad:** Cada comparación cuesta O(k), con k criterios. Ordenar es O(n log n · k), y con n y k pequeños es despreciable.

### Decisión 2: recalcular desde los partidos con objetos inmutables

- **Problema:** Obtener estadísticas por equipo sin que puedan quedar inconsistentes.
- **Solución:** Una función pura que agrega todos los partidos en una pasada con `merge`.
- **Por qué:** Es fácil de razonar y de probar, y es segura entre hilos. Cuesta O(M + n) tiempo y O(n) espacio.
- **Alternativas:**

| Alternativa | Ventajas | Desventajas |
|---|---|---|
| Acumuladores mutables en `Team` | Actualización incremental barata. | Estado compartido; hay que mantener invariantes. |
| Por equipo, filtrar partidos con un stream | Muy legible. | O(n · M); repite el recorrido por cada equipo. |

- **Cuándo cambiar:** Si hay clasificación *en vivo* con miles de partidos y consultas frecuentes, conviene actualización incremental.

### Decisión 3: posiciones de competición en vez de forzar un desempate

- **Problema:** Qué hacer cuando las reglas no distinguen a dos equipos.
- **Solución:** Compartir posición (1, 2, 2, 4) y dejar que el usuario añada `TEAM_NAME` si quiere un orden total.
- **Por qué:** Refleja con honestidad lo que las reglas dicen y evita inventar un criterio que nadie definió.
- **Alternativas:**

| Alternativa | Ventajas | Desventajas |
|---|---|---|
| Desempate alfabético automático | Sin empates, tabla siempre "limpia". | Oculta una limitación de las reglas. |
| Numeración densa (1, 2, 2, 3) | Sin saltos. | No es la convención de la mayoría de deportes. |
| Numeración consecutiva (1, 2, 3, 4) | La más simple. | Otorga una ventaja arbitraria al primero de la lista. |

- **Cuándo cambiar:** Si el reglamento exige un único campeón (por ejemplo, final por desempate), la tabla debe ser un orden total.

---

## 8. Limitaciones y posibles mejoras

- **Más datos.** Cada llamada recalcula todo desde cero. Para cientos de equipos y miles de partidos es irrelevante. Para una tabla en vivo con consulta tras cada partido, se desperdicia trabajo y haría falta un modelo incremental. El ordenamiento O(n log n) rara vez es el cuello de botella; lo es la agregación repetida.
- **Más usuarios.** El motor no tiene estado mutable, así que varias llamadas concurrentes son seguras. El coste crece linealmente con el número de llamadas.
- **Nuevos requisitos.** Hay tres puntos de ruptura.
    - *Enfrentamiento directo:* no cabe en `Comparator<TeamStats>` estático (pregunta 6).
    - *Sanciones o descuentos de puntos:* encajarían en `TeamStats` o en un paso previo, pero no están previstos.
    - *Otros deportes* (sets, bonus de rugby): `Match` y `TeamStats` están acoplados a goles.
- **Datos incorrectos.** Se detectan equipos no inscritos, pero no se detecta el mismo partido cargado dos veces ni se valida que cada pareja juegue lo que dice el calendario. Es una decisión consciente: en copas hay partidos de desempate y repeticiones legítimas.
- **Entorno.** `String.CASE_INSENSITIVE_ORDER` no maneja bien acentos, ñ ni reglas de otros idiomas. Un `java.text.Collator` sería más correcto. Además, los `record` y el `switch` con flecha exigen Java 16-17 o superior.

---

## 9. Extensiones y preguntas finales

### Extensión 1: desempate por enfrentamiento directo

Cuando varios equipos empatan en puntos, se recalcula una mini-clasificación usando *solo* los partidos jugados entre ellos y se aplican los criterios sobre ese subconjunto.

- **Componentes afectados:** `Criterion` (este criterio necesita contexto: el grupo empatado y los partidos), `RankingRules` (su composición asume comparadores sin contexto) y `StandingsEngine` (tendría que ordenar por grupos, no de una sola vez).
- **Pregunta:** ¿Cómo integrarías criterios que dependen del grupo de empatados sin que el resto sigan siendo comparadores sencillos y sin hacer que un `Comparator` dependa de un estado mutable?

### Extensión 2: reglas desde texto

Leer las reglas desde una cadena como `"PTS:DESC,DG:DESC,GF:DESC"`, por ejemplo de un archivo de configuración.

- **Componentes afectados:** `Criterion` (buscar un criterio por código), `RankingRules` (nueva fábrica) y, posiblemente, una clase nueva para el análisis sintáctico.
- **Pregunta:** ¿Dónde colocarías el análisis del texto para que `RankingRules` no dependa del formato, y cómo informarías de errores (criterio desconocido, repetido, dirección inválida) indicando qué parte de la cadena falló?

### Preguntas de comprensión general

1. ¿Qué habría que cambiar, y qué problemas aparecerían, si `TeamStats` implementara `Comparable<TeamStats>` con el orden clásico en lugar de usar `RankingRules`?
2. En la tabla clásica, ¿qué línea concreta de `assignPositions` hace que Boreal y Delta compartan el puesto 3 y que Cumbre sea 5 en lugar de 4? ¿Qué cambiaría si en el mismo ordenamiento se inscribiera Delta antes que Boreal?
3. Si el torneo tuviera 20.000 partidos y se pidiera la tabla tras cada partido, ¿qué parte del diseño sería el cuello de botella y por qué no sería necesariamente un problema para un torneo real?