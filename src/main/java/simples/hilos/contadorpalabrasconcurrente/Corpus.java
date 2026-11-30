package simples.hilos.contadorpalabrasconcurrente;

/** Genera datos de prueba en memoria. */
public class Corpus {

    private static final String[] BASE = {
            "El perro corre por el parque y el gato duerme en el sofa.",
            "Java es un lenguaje de programacion; Java es muy usado en backend.",
            "Los hilos permiten hacer varias tareas a la vez, pero hay que sincronizar.",
            "El gato y el perro son amigos, aunque el gato no lo admite.",
            "Programar con hilos es dificil: las condiciones de carrera aparecen sin avisar.",
            "En el parque hay un perro, un gato y un programador de Java."
    };

    /** Repite los textos base para tener suficiente trabajo que repartir. */
    public static String[] cargar(int repeticiones) {
        String[] resultado = new String[BASE.length * repeticiones];
        for (int i = 0; i < resultado.length; i++) {
            resultado[i] = BASE[i % BASE.length];
        }
        return resultado;
    }
}
