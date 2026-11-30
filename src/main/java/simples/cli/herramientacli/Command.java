package simples.cli.herramientacli;

import java.io.IOException;
import java.nio.file.NoSuchFileException;
import java.util.List;

/** Contrato comun: recibe sus argumentos y devuelve el codigo de salida. */
interface Command {

    int run(List<String> args);

    /** Formato unico para errores de archivo, compartido por todos los comandos. */
    static void reportFileError(String commandName, String fileName, IOException e) {
        // NoSuchFileException.getMessage() solo devuelve la ruta: poco util.
        String reason = (e instanceof NoSuchFileException)
                ? "no existe el archivo"
                : e.getMessage();
        System.err.println(commandName + ": " + fileName + ": " + reason);
    }
}
