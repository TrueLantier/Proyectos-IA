package intermedios.perfiladorcalidaddatos.profiler.pipeline;

import intermedios.perfiladorcalidaddatos.profiler.model.ProfilerException;
import intermedios.perfiladorcalidaddatos.profiler.schema.Schema;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Relaciona la cabecera del archivo con el esquema. Las columnas se emparejan por NOMBRE, así que el orden
 * del archivo no importa y las columnas sobrantes se ignoran. Todo problema aquí es fatal.
 */
public final class HeaderMapping {

    private final int fileWidth;
    private final int[] fileIndexBySchemaIndex;
    private final List<String> ignoredColumns;

    private HeaderMapping(int fileWidth, int[] fileIndexBySchemaIndex, List<String> ignoredColumns) {
        this.fileWidth = fileWidth;
        this.fileIndexBySchemaIndex = fileIndexBySchemaIndex;
        this.ignoredColumns = ignoredColumns;
    }

    public static HeaderMapping resolve(List<String> headerFields, Schema schema) throws ProfilerException {
        Map<String, Integer> positionByName = new HashMap<>();
        for (int i = 0; i < headerFields.size(); i++) {
            String name = headerFields.get(i).trim();
            String key = name.toLowerCase(Locale.ROOT);
            if (positionByName.containsKey(key)) {
                throw new ProfilerException("La cabecera repite la columna '" + name + "'");
            }
            positionByName.put(key, i);
        }

        int[] mapping = new int[schema.size()];
        List<String> missing = new ArrayList<>();
        for (int i = 0; i < schema.size(); i++) {
            String schemaName = schema.column(i).name();
            Integer position = positionByName.get(schemaName.toLowerCase(Locale.ROOT));
            if (position == null) {
                missing.add(schemaName);
            } else {
                mapping[i] = position;
            }
        }
        if (!missing.isEmpty()) {
            throw new ProfilerException("Faltan en la cabecera del archivo las columnas del esquema: " + missing);
        }

        List<String> ignored = new ArrayList<>();
        for (String header : headerFields) {
            if (schema.indexOf(header.trim()) < 0) {
                ignored.add(header.trim());
            }
        }
        return new HeaderMapping(headerFields.size(), mapping, ignored);
    }

    public int fileWidth() {
        return fileWidth;
    }

    public int schemaSize() {
        return fileIndexBySchemaIndex.length;
    }

    public int fileIndex(int schemaIndex) {
        return fileIndexBySchemaIndex[schemaIndex];
    }

    public List<String> ignoredColumns() {
        return ignoredColumns;
    }
}
