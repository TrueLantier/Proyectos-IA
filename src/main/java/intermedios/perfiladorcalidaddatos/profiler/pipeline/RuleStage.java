package intermedios.perfiladorcalidaddatos.profiler.pipeline;

import intermedios.perfiladorcalidaddatos.profiler.rules.FieldRule;
import intermedios.perfiladorcalidaddatos.profiler.rules.RecordRule;
import intermedios.perfiladorcalidaddatos.profiler.schema.ColumnSpec;
import intermedios.perfiladorcalidaddatos.profiler.schema.Schema;
import java.util.Optional;

/**
 * Etapa 3: reglas de negocio. Primero las de un solo campo y luego las que cruzan columnas.
 * Solo se evalúan sobre valores ya convertidos: no tiene sentido preguntar si "abc" supera un máximo.
 */
public final class RuleStage implements RecordStage {

    private final Schema schema;

    public RuleStage(Schema schema) {
        this.schema = schema;
    }

    @Override
    public void process(RecordContext context) {
        checkFieldRules(context);
        checkRecordRules(context);
    }

    private void checkFieldRules(RecordContext context) {
        for (int i = 0; i < schema.size(); i++) {
            Object value = context.typed(i);
            if (value == null) {
                continue;
            }
            ColumnSpec column = schema.column(i);
            for (FieldRule rule : column.rules()) {
                Optional<String> violation = rule.violation(value);
                if (violation.isPresent()) {
                    context.addIssue(column.name(), rule.kind(), violation.get());
                }
            }
        }
    }

    private void checkRecordRules(RecordContext context) {
        for (RecordRule rule : schema.recordRules()) {
            Optional<String> violation = rule.violation(context.typedValues());
            if (violation.isPresent()) {
                context.addIssue(rule.columnsLabel(), rule.kind(), violation.get());
            }
        }
    }
}
