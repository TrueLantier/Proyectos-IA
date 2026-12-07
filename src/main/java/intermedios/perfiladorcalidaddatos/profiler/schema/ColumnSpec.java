package intermedios.perfiladorcalidaddatos.profiler.schema;

import intermedios.perfiladorcalidaddatos.profiler.model.ColumnType;
import intermedios.perfiladorcalidaddatos.profiler.rules.FieldRule;
import java.util.List;

public record ColumnSpec(String name, ColumnType type, boolean required, boolean unique, List<FieldRule> rules) {

    public ColumnSpec {
        rules = List.copyOf(rules); // copia defensiva: el record queda realmente inmutable
    }
}
