package intermedios.perfiladorcalidaddatos.profiler.model;

/** Error fatal: la ejecución no puede continuar (esquema inválido, cabecera incompatible, fallo de E/S). */
public class ProfilerException extends Exception {

    public ProfilerException(String message) {
        super(message);
    }

    public ProfilerException(String message, Throwable cause) {
        super(message, cause);
    }
}
