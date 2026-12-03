package intermedios.perfiladorcalidaddatos.profiler.model;

/** Error recuperable: un valor concreto no puede convertirse a su tipo. Nunca aborta el análisis. */
public class ValueFormatException extends Exception {

    public ValueFormatException(String message) {
        super(message);
    }

    public ValueFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}
