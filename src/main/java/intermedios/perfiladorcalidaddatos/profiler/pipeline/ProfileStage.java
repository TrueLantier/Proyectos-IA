package intermedios.perfiladorcalidaddatos.profiler.pipeline;

import intermedios.perfiladorcalidaddatos.profiler.schema.Schema;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Etapa 5 (CON ESTADO): alimenta el perfil de cada columna. Solo ve registros estructuralmente válidos. */
public final class ProfileStage implements RecordStage {

    private final List<ColumnProfile> profiles = new ArrayList<>();

    public ProfileStage(Schema schema) {
        for (int i = 0; i < schema.size(); i++) {
            profiles.add(new ColumnProfile(schema.column(i)));
        }
    }

    @Override
    public void process(RecordContext context) {
        for (int i = 0; i < profiles.size(); i++) {
            profiles.get(i).record(context.raw(i), context.typed(i));
        }
    }

    public List<ColumnProfile> profiles() {
        return Collections.unmodifiableList(profiles);
    }
}
