package intermedios.perfiladorcalidaddatos.profiler.csv;

/** Una línea no respeta la sintaxis CSV (por ejemplo, comillas sin cerrar). */
public class MalformedCsvException extends Exception {

    public MalformedCsvException(String message) {
        super(message);
    }
}
