package intermedios.perfiladorcalidaddatos.profiler.pipeline;

/**
 * Una etapa de la tubería. Recibe el contexto de UN registro, lo enriquece (valores tipados, hallazgos)
 * y puede pedir que se detenga el recorrido con context.stop().
 */
public interface RecordStage {

    void process(RecordContext context);
}
