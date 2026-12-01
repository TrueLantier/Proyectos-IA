package simples.cli.herramientacli;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Separa los argumentos en flags (-i, -n...) y posicionales (patron, archivos). */
final class ParsedArgs {

    private final Set<Character> flags = new LinkedHashSet<>();
    private final List<String> positionals = new ArrayList<>();

    private ParsedArgs() { }

    /**
     * @param allowedFlags caracteres validos para el comando, p. ej. "invc"
     * @throws IllegalArgumentException si aparece un flag no permitido
     */
    static ParsedArgs parse(List<String> args, String allowedFlags) {
        ParsedArgs parsed = new ParsedArgs();
        boolean optionsEnded = false;

        for (String arg : args) {
            if (!optionsEnded && arg.equals("--")) {
                optionsEnded = true;                 // lo que siga es posicional
            } else if (!optionsEnded && arg.length() > 1 && arg.startsWith("-")) {
                // Soporta flags agrupados: "-in" equivale a "-i -n"
                for (int i = 1; i < arg.length(); i++) {
                    char flag = arg.charAt(i);
                    if (allowedFlags.indexOf(flag) < 0) {
                        throw new IllegalArgumentException("opcion desconocida: -" + flag);
                    }
                    parsed.flags.add(flag);
                }
            } else {
                parsed.positionals.add(arg);
            }
        }
        return parsed;
    }

    boolean has(char flag) {
        return flags.contains(flag);
    }

    /** Vista de solo lectura: quien llama no puede alterar nuestro estado interno. */
    List<String> positionals() {
        return Collections.unmodifiableList(positionals);
    }
}
