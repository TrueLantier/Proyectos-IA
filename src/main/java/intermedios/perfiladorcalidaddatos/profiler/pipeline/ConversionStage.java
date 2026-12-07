package intermedios.perfiladorcalidaddatos.profiler.pipeline;

import intermedios.perfiladorcalidaddatos.profiler.model.IssueKind;
import intermedios.perfiladorcalidaddatos.profiler.model.ValueFormatException;
import intermedios.perfiladorcalidaddatos.profiler.schema.ColumnSpec;
import intermedios.perfiladorcalidaddatos.profiler.schema.Schema;

/**
 * Etapa 2: completitud y tipos. Vacío + obligatorio => EMPTY_REQUIRED. Texto no convertible => TYPE_MISMATCH.
 * NO se detiene ante un fallo: sigue con las demás columnas para acumular todos los problemas.
 */
public final class ConversionStage implements RecordStage {

    private final Schema schema;

    public ConversionStage(Schema schema) {
        this.schema = schema;
    }

    @Override
    public void process(RecordContext context) {
        for (int i = 0; i < schema.size(); i++) {
            ColumnSpec column = schema.column(i);
            String raw = context.raw(i);

            if (raw.isEmpty()) {
                if (column.required()) {
                    context.addIssue(column.name(), IssueKind.EMPTY_REQUIRED, "el campo es obligatorio y está vacío");
                }
                continue; // un vacío opcional es null: legítimo, no hay nada que convertir
            }

            try {
                context.setTyped(i, column.type().parse(raw));
            } catch (ValueFormatException e) {
                context.addIssue(column.name(), IssueKind.TYPE_MISMATCH, e.getMessage());
                // el valor tipado queda en null: las etapas siguientes lo saltan
            }
        }
    }
}
