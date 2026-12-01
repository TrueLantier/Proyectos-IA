package simples.hilos.simuladordecajeros;

/**
 * Dato inmutable que viaja por la cola. Es inmutable (todo final) a proposito:
 * pasa de un hilo a otro y asi nadie puede modificarlo a destiempo.
 */
public class Cliente {

    private final int id;
    private final int duracionAtencionMs;
    private final long llegadaMs; // instante en que se creo (entra a la cola)

    public Cliente(int id, int duracionAtencionMs) {
        this.id = id;
        this.duracionAtencionMs = duracionAtencionMs;
        this.llegadaMs = System.currentTimeMillis();
    }

    public int getId() {
        return id;
    }

    public int getDuracionAtencionMs() {
        return duracionAtencionMs;
    }

    public long getLlegadaMs() {
        return llegadaMs;
    }

    @Override
    public String toString() {
        return "Cliente #" + id;
    }
}
