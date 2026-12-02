package intermedios.motorclasificacióntorneos.standings.model;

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
