package intermedios.perfiladorcalidaddatos.profiler.schema;

import intermedios.perfiladorcalidaddatos.profiler.model.ColumnType;
import intermedios.perfiladorcalidaddatos.profiler.model.ProfilerException;
import intermedios.perfiladorcalidaddatos.profiler.model.ValueFormatException;
import intermedios.perfiladorcalidaddatos.profiler.rules.AllowedValuesRule;
import intermedios.perfiladorcalidaddatos.profiler.rules.CompareColumnsRule;
import intermedios.perfiladorcalidaddatos.profiler.rules.FieldRule;
import intermedios.perfiladorcalidaddatos.profiler.rules.MaxLengthRule;
import intermedios.perfiladorcalidaddatos.profiler.rules.MaxScaleRule;
import intermedios.perfiladorcalidaddatos.profiler.rules.PatternRule;
import intermedios.perfiladorcalidaddatos.profiler.rules.RangeRule;
import intermedios.perfiladorcalidaddatos.profiler.rules.RecordRule;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

/**
 * Lee el archivo de esquema. Cualquier error aquí es FATAL (ProfilerException): si las reglas están mal
 * escritas, analizar los datos con ellas no tiene sentido.
 *
 * Formato de cada línea de columna:   nombre | TIPO | opcion opcion opcion=valor ...
 * Directiva entre columnas:           @compare columnaA <|<=|>|>= columnaB
 * Las opciones se separan por espacios, por lo que un 'pattern' no puede contener espacios.
 */
public final class SchemaParser {

    private record Directive(int lineNumber, String text) {
    }

    private SchemaParser() {
    }

    public static Schema parse(Path file) throws ProfilerException {
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ProfilerException("No se pudo leer el esquema " + file + ": " + e.getMessage(), e);
        }
        return parse(lines);
    }

    public static Schema parse(List<String> lines) throws ProfilerException {
        List<ColumnSpec> columns = new ArrayList<>();
        Map<String, Integer> indexByName = new HashMap<>();
        List<Directive> directives = new ArrayList<>();

        for (int i = 0; i < lines.size(); i++) {
            int lineNumber = i + 1;
            String line = lines.get(i).trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("@")) {
                // Las directivas se resuelven al final, cuando ya existen todas las columnas.
                directives.add(new Directive(lineNumber, line));
                continue;
            }
            ColumnSpec column = parseColumn(line, lineNumber);
            String key = column.name().toLowerCase(Locale.ROOT);
            if (indexByName.containsKey(key)) {
                throw error(lineNumber, "columna repetida '" + column.name() + "'");
            }
            indexByName.put(key, columns.size());
            columns.add(column);
        }

        if (columns.isEmpty()) {
            throw new ProfilerException("El esquema no define ninguna columna");
        }

        List<RecordRule> recordRules = new ArrayList<>();
        for (Directive directive : directives) {
            recordRules.add(parseDirective(directive, columns, indexByName));
        }
        return new Schema(columns, recordRules);
    }

    private static ColumnSpec parseColumn(String line, int lineNumber) throws ProfilerException {
        // límite 3: el tercer trozo conserva cualquier '|' (útil dentro de una expresión regular)
        String[] parts = line.split("\\|", 3);
        if (parts.length < 2 || parts[0].trim().isEmpty()) {
            throw error(lineNumber, "se esperaba 'nombre | TIPO | opciones'");
        }
        String name = parts[0].trim();
        ColumnType type = parseType(parts[1].trim(), lineNumber);
        String options = parts.length == 3 ? parts[2].trim() : "";

        boolean required = false;
        boolean unique = false;
        Object min = null;
        Object max = null;
        List<FieldRule> rules = new ArrayList<>();

        if (!options.isEmpty()) {
            for (String option : options.split("\\s+")) {
                String key = option;
                String value = "";
                int equals = option.indexOf('=');
                if (equals >= 0) {
                    key = option.substring(0, equals);
                    value = option.substring(equals + 1);
                }
                boolean isFlag = key.equals("required") || key.equals("unique");
                if (!isFlag && value.isEmpty()) {
                    throw error(lineNumber, "la opción '" + key + "' necesita un valor (" + key + "=...)");
                }

                switch (key) {
                    case "required":
                        required = true;
                        break;
                    case "unique":
                        unique = true;
                        break;
                    case "min":
                        min = parseBound(type, key, value, lineNumber);
                        break;
                    case "max":
                        max = parseBound(type, key, value, lineNumber);
                        break;
                    case "max_length":
                        requireType(type, ColumnType.STRING, key, lineNumber);
                        rules.add(new MaxLengthRule(parseNonNegativeInt(key, value, lineNumber)));
                        break;
                    case "scale":
                        requireType(type, ColumnType.DECIMAL, key, lineNumber);
                        rules.add(new MaxScaleRule(parseNonNegativeInt(key, value, lineNumber)));
                        break;
                    case "allowed":
                        rules.add(new AllowedValuesRule(parseAllowed(value)));
                        break;
                    case "pattern":
                        rules.add(new PatternRule(compilePattern(value, lineNumber)));
                        break;
                    default:
                        throw error(lineNumber, "opción desconocida '" + key + "'");
                }
            }
        }

        if (min != null || max != null) {
            rules.add(new RangeRule(type, min, max));
        }
        return new ColumnSpec(name, type, required, unique, rules);
    }

    private static RecordRule parseDirective(Directive directive, List<ColumnSpec> columns,
                                             Map<String, Integer> indexByName) throws ProfilerException {
        int line = directive.lineNumber();
        String[] tokens = directive.text().split("\\s+");
        if (tokens.length != 4 || !tokens[0].equals("@compare")) {
            throw error(line, "directiva no reconocida; formato: @compare columnaA <|<=|>|>= columnaB");
        }
        Integer left = indexByName.get(tokens[1].toLowerCase(Locale.ROOT));
        Integer right = indexByName.get(tokens[3].toLowerCase(Locale.ROOT));
        if (left == null || right == null) {
            throw error(line, "@compare menciona una columna inexistente");
        }
        ColumnSpec leftColumn = columns.get(left);
        ColumnSpec rightColumn = columns.get(right);
        if (leftColumn.type() != rightColumn.type() || leftColumn.type() == ColumnType.STRING) {
            throw error(line, "@compare exige dos columnas del mismo tipo INTEGER, DECIMAL o DATE");
        }
        CompareColumnsRule.Operator operator = CompareColumnsRule.Operator.fromSymbol(tokens[2]);
        if (operator == null) {
            throw error(line, "operador desconocido '" + tokens[2] + "' (use <, <=, > o >=)");
        }
        return new CompareColumnsRule(leftColumn.type(), left, right,
                leftColumn.name(), rightColumn.name(), operator);
    }

    private static ColumnType parseType(String text, int line) throws ProfilerException {
        try {
            return ColumnType.valueOf(text.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw error(line, "tipo desconocido '" + text + "' (use STRING, INTEGER, DECIMAL o DATE)");
        }
    }

    private static Object parseBound(ColumnType type, String key, String value, int line) throws ProfilerException {
        if (type == ColumnType.STRING) {
            throw error(line, "'" + key + "' solo aplica a columnas INTEGER, DECIMAL o DATE");
        }
        try {
            return type.parse(value);
        } catch (ValueFormatException e) {
            throw error(line, "valor inválido para '" + key + "': " + e.getMessage());
        }
    }

    private static void requireType(ColumnType actual, ColumnType expected, String option, int line)
            throws ProfilerException {
        if (actual != expected) {
            throw error(line, "la opción '" + option + "' solo aplica a columnas " + expected);
        }
    }

    private static int parseNonNegativeInt(String key, String value, int line) throws ProfilerException {
        int number;
        try {
            number = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw error(line, "'" + key + "' requiere un entero, recibió '" + value + "'");
        }
        if (number < 0) {
            throw error(line, "'" + key + "' no puede ser negativo");
        }
        return number;
    }

    private static Set<String> parseAllowed(String value) {
        // Referencias a método (String::trim, HashSet::new): se pasa el nombre del método como valor.
        Set<String> allowed = Arrays.stream(value.split(","))
                .map(String::trim)
                .collect(Collectors.toCollection(HashSet::new));
        allowed.remove(""); // por si hubo comas dobles o final
        return allowed;
    }

    private static Pattern compilePattern(String value, int line) throws ProfilerException {
        try {
            return Pattern.compile(value);
        } catch (PatternSyntaxException e) {
            throw error(line, "expresión regular inválida: " + e.getDescription());
        }
    }

    private static ProfilerException error(int line, String message) {
        return new ProfilerException("Esquema, línea " + line + ": " + message);
    }
}
