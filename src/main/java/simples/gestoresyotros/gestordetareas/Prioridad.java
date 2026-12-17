package simples.gestoresyotros.gestordetareas;

import java.util.Locale;

public enum Prioridad {
    // OJO: ComparadorPorPrioridad depende de este orden (BAJA < MEDIA < ALTA).
    BAJA, MEDIA, ALTA;

    // Convierte texto del usuario ("alta", " Alta ") a enum. Devuelve null si no es válido.
    // Evito valueOf() + try/catch: una entrada inválida del usuario no es una situación excepcional.
    public static Prioridad desdeTexto(String texto) {
        if (texto == null) {
            return null;
        }
        String limpio = texto.trim().toUpperCase(Locale.ROOT);
        Prioridad[] todas = values();
        for (int i = 0; i < todas.length; i++) {
            if (todas[i].name().equals(limpio)) {
                return todas[i];
            }
        }
        return null;
    }
}
