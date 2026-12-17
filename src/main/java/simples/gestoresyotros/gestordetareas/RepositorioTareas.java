package simples.gestoresyotros.gestordetareas;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public class RepositorioTareas {

    private final Path archivo;

    public RepositorioTareas(String rutaArchivo) {
        this.archivo = Paths.get(rutaArchivo);
    }

    public List<Tarea> cargar() throws IOException {
        List<Tarea> tareas = new ArrayList<>();

        if (!Files.exists(archivo)) {
            return tareas; // primera ejecución: no es un error
        }

        // try-with-resources: el lector se cierra solo, incluso si hay excepción.
        // Charset explícito: sin él dependerías de la configuración de la máquina.
        try (BufferedReader lector = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
            String linea;
            int numeroLinea = 0;
            while ((linea = lector.readLine()) != null) {
                numeroLinea++;
                if (linea.trim().isEmpty()) {
                    continue;
                }
                try {
                    tareas.add(Tarea.desdeLinea(linea));
                } catch (IllegalArgumentException e) {
                    // Limitación conocida: la línea corrupta se omite y, al guardar,
                    // desaparecerá del archivo. Ver "Por qué no se hizo de otra forma".
                    System.err.println("Línea " + numeroLinea + " ignorada: " + e.getMessage());
                }
            }
        }
        return tareas;
    }

    public void guardar(List<Tarea> tareas) throws IOException {
        // Escribimos a un temporal y luego renombramos. Si el programa muere a mitad de
        // escritura, tareas.txt sigue intacto (escribir directo lo dejaría truncado).
        Path temporal = Paths.get(archivo.toString() + ".tmp");

        try (BufferedWriter escritor = Files.newBufferedWriter(temporal, StandardCharsets.UTF_8)) {
            for (int i = 0; i < tareas.size(); i++) {
                escritor.write(tareas.get(i).aLinea());
                escritor.newLine(); // separador de línea correcto según el SO
            }
        }

        Files.move(temporal, archivo, StandardCopyOption.ATOMIC_MOVE);
    }
}
