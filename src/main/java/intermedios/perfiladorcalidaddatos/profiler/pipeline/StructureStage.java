package intermedios.perfiladorcalidaddatos.profiler.pipeline;

import intermedios.perfiladorcalidaddatos.profiler.csv.CsvLineParser;
import intermedios.perfiladorcalidaddatos.profiler.csv.MalformedCsvException;
import intermedios.perfiladorcalidaddatos.profiler.model.IssueKind;
import java.util.List;

/**
 * Etapa 1: ¿la línea tiene forma de registro? Si no, no hay nada más que validar y se corta el recorrido.
 * Si sí, deja los valores recortados en el ORDEN DEL ESQUEMA para el resto de etapas.
 */
public final class StructureStage implements RecordStage {

    private final char delimiter;
    private final HeaderMapping mapping;

    public StructureStage(char delimiter, HeaderMapping mapping) {
        this.delimiter = delimiter;
        this.mapping = mapping;
    }

    @Override
    public void process(RecordContext context) {
        List<String> fields;
        try {
            fields = CsvLineParser.parse(context.line(), delimiter);
        } catch (MalformedCsvException e) {
            // Frontera: la excepción muere aquí y se convierte en un hallazgo (un dato).
            context.addIssue(null, IssueKind.MALFORMED_ROW, e.getMessage());
            context.stop();
            return;
        }

        if (fields.size() != mapping.fileWidth()) {
            context.addIssue(null, IssueKind.MALFORMED_ROW,
                    "se esperaban " + mapping.fileWidth() + " columnas y hay " + fields.size());
            context.stop();
            return;
        }

        String[] raw = new String[mapping.schemaSize()];
        for (int i = 0; i < raw.length; i++) {
            raw[i] = fields.get(mapping.fileIndex(i)).trim();
        }
        context.setRawValues(raw);
    }
}
