package intermedios.perfiladorcalidaddatos.profiler.schema;

import intermedios.perfiladorcalidaddatos.profiler.rules.RecordRule;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Definición completa de los datos esperados. Inmutable una vez construido. */
public final class Schema {

    private final List<ColumnSpec> columns;
    private final List<RecordRule> recordRules;
    private final Map<String, Integer> indexByName = new HashMap<>();

    public Schema(List<ColumnSpec> columns, List<RecordRule> recordRules) {
        this.columns = List.copyOf(columns);
        this.recordRules = List.copyOf(recordRules);
        for (int i = 0; i < columns.size(); i++) {
            indexByName.put(columns.get(i).name().toLowerCase(Locale.ROOT), i);
        }
    }

    public int size() {
        return columns.size();
    }

    public ColumnSpec column(int index) {
        return columns.get(index);
    }

    public List<RecordRule> recordRules() {
        return recordRules;
    }

    /** @return la posición de la columna en el esquema (sin distinguir mayúsculas), o -1 si no existe */
    public int indexOf(String name) {
        Integer index = indexByName.get(name.toLowerCase(Locale.ROOT));
        return index == null ? -1 : index;
    }
}
