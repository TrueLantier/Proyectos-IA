package simples.cli.herramientacli;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class Main {

    public static void main(String[] args) {
        // Registro de comandos: nombre -> implementacion.
        // Añadir un comando nuevo es una linea aqui, sin tocar el resto.
        // TreeMap mantiene las claves ordenadas, util para el mensaje de ayuda.
        Map<String, Command> commands = new TreeMap<>();
        commands.put("grep", new GrepCommand());
        commands.put("wc", new WcCommand());

        if (args.length == 0) {
            System.err.println("uso: minigrep <comando> [opciones] ...");
            System.err.println("comandos disponibles: " + commands.keySet());
            System.exit(2);
        }

        Command command = commands.get(args[0]);
        if (command == null) {
            System.err.println("comando desconocido: " + args[0]);
            System.err.println("comandos disponibles: " + commands.keySet());
            System.exit(2);
        }

        // Todo menos el nombre del comando. Es una vista, no una copia.
        List<String> rest = Arrays.asList(args).subList(1, args.length);

        // System.exit solo se llama aqui, en el borde del programa.
        // Los comandos devuelven el codigo; asi son faciles de probar.
        System.exit(command.run(rest));
    }
}
