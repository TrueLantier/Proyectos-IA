## 1. DESCRIPCIÓN

**GymManager** es una aplicación de consola para gestionar un gimnasio: altas y bajas de socios, renovación de membresías (mensual, trimestral o anual) y registro de asistencias, que solo se permite con la membresía vigente. Todo se guarda en PostgreSQL (Docker) con **dos implementaciones intercambiables de la misma capa de persistencia, JDBC puro y JPA/Hibernate**, para que compares ambos enfoques con el mismo dominio.

Estilo: sin lambdas ni streams, solo bucles clásicos, para que el foco quede en la persistencia. No se define ninguna clase genérica. Solo se consumen `List<Socio>` y `Map<String,String>`, que JDBC y JPA hacen inevitables.

## 2. REQUISITOS FUNCIONALES

- **RF1.** Dar de alta un socio (nombre, email único, plan). Las fechas de alta y vencimiento se calculan.
- **RF2.** Consultar un socio por id y listar todos.
- **RF3.** Renovar membresía: si sigue vigente, se extiende desde su vencimiento. Si ya venció, desde hoy.
- **RF4.** Registrar asistencia, solo si la membresía está vigente.
- **RF5.** Ver el historial de asistencias de un socio, la más reciente primero.
- **RF6.** Listar los socios con membresía vencida.
- **RF7.** Dar de baja un socio, lo que borra también sus asistencias.
- **RF8 (persistencia).** El comportamiento es idéntico con JDBC y con JPA, y se elige por argumento (`jdbc` o `jpa`).

**Requisitos técnicos:**
- Consultas con `PreparedStatement`.
- Recursos cerrados con try-with-resources.
- Una excepción propia no comprobada para errores de BD.
- Esquema creado por script SQL (`IF NOT EXISTS`) y Hibernate en modo `validate`.

## 3. PISTA DE ARQUITECTURA (sin código)

Intenta ponerle nombre a cada pieza y dibujar las flechas de dependencia antes de seguir leyendo:

- **Datos del negocio.** Hay dos conceptos con relación entre ellos, más un valor que solo admite tres opciones. ¿Cuál de los dos lleva la clave foránea? ¿Quién debería saber si una membresía está vigente?
- **Un contrato de persistencia** que dice *qué* se puede guardar y consultar, sin decir *cómo*. Si mañana cambias JDBC por JPA, ¿qué clases NO deberían enterarse?
- **Dos traducciones** de ese contrato a tecnología concreta. ¿Cuántas clases salen en total, y por qué?
- **Una pieza de reglas de negocio** ("solo entra quien tiene membresía vigente"). ¿Debe saber SQL? ¿Debe saber con cuál de las dos implementaciones habla?
- **Infraestructura compartida:** configuración de conexión, creación del esquema y el acceso a la fábrica de `EntityManager`. ¿Por qué la fábrica se crea una sola vez?
- **Una excepción propia.** ¿Por qué conviene que sea *unchecked*?
- **Un punto de entrada** que ensambla todo. ¿Quién decide qué implementación se usa?

## 4. CÓDIGO COMPLETO

**Preparar la BD** (ajusta el nombre de tu contenedor y usuario administrador):

```bash
docker exec -it <tu_contenedor> psql -U postgres \
  -c "CREATE USER gym WITH PASSWORD 'gym';" \
  -c "CREATE DATABASE gimnasio OWNER gym;"
```

**Estructura:**

```
gimnasio/
├── pom.xml
└── src/main
    ├── resources/META-INF/persistence.xml
    └── java/com/gym
        ├── app/Main.java
        ├── config/ConfigBD.java
        ├── modelo/{PlanMembresia, Socio, Asistencia}.java
        ├── repositorio/{SocioRepositorio, AsistenciaRepositorio, ErrorPersistenciaException}.java
        ├── repositorio/jdbc/{ConexionBD, EsquemaBD, SocioRepositorioJdbc, AsistenciaRepositorioJdbc}.java
        ├── repositorio/jpa/{JpaUtil, SocioRepositorioJpa, AsistenciaRepositorioJpa}.java
        └── servicio/GimnasioServicio.java
```

**pom.xml**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>
    <groupId>com.gym</groupId>
    <artifactId>gimnasio</artifactId>
    <version>1.0-SNAPSHOT</version>

    <properties>
        <maven.compiler.release>17</maven.compiler.release>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
    </properties>

    <dependencies>
        <!-- Driver JDBC de PostgreSQL: lo usan AMBAS implementaciones -->
        <dependency>
            <groupId>org.postgresql</groupId>
            <artifactId>postgresql</artifactId>
            <version>42.7.3</version>
        </dependency>
        <!-- Hibernate = proveedor JPA (trae jakarta.persistence) -->
        <dependency>
            <groupId>org.hibernate.orm</groupId>
            <artifactId>hibernate-core</artifactId>
            <version>6.4.4.Final</version>
        </dependency>
    </dependencies>
</project>
```

**src/main/resources/META-INF/persistence.xml**

```xml
<?xml version="1.0" encoding="UTF-8"?>
<persistence xmlns="https://jakarta.ee/xml/ns/persistence"
             xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
             xsi:schemaLocation="https://jakarta.ee/xml/ns/persistence https://jakarta.ee/xml/ns/persistence/persistence_3_0.xsd"
             version="3.0">
    <persistence-unit name="gimnasioPU" transaction-type="RESOURCE_LOCAL">
        <class>com.gym.modelo.Socio</class>
        <class>com.gym.modelo.Asistencia</class>
        <properties>
            <!-- url, usuario y clave los inyecta JpaUtil desde ConfigBD (una sola fuente) -->
            <!-- validate: Hibernate NO crea tablas, solo comprueba que coinciden con las entidades -->
            <property name="hibernate.hbm2ddl.auto" value="validate"/>
            <property name="hibernate.show_sql" value="true"/>
        </properties>
    </persistence-unit>
</persistence>
```

**config/ConfigBD.java**

```java
package com.gym.config;

/** Parametros de conexion. Se pueden sobrescribir con variables de entorno. */
public final class ConfigBD {

    public static final String URL = valor("GYM_DB_URL", "jdbc:postgresql://localhost:5432/gimnasio");
    public static final String USUARIO = valor("GYM_DB_USER", "gym");
    public static final String CLAVE = valor("GYM_DB_PASS", "gym");

    private ConfigBD() { }

    private static String valor(String variable, String porDefecto) {
        String v = System.getenv(variable);
        return (v == null || v.isBlank()) ? porDefecto : v;
    }
}
```

**modelo/PlanMembresia.java**

```java
package com.gym.modelo;

public enum PlanMembresia {
    MENSUAL(1), TRIMESTRAL(3), ANUAL(12);

    private final int meses;

    PlanMembresia(int meses) { this.meses = meses; }

    public int getMeses() { return meses; }
}
```

**modelo/Socio.java**

```java
package com.gym.modelo;

import jakarta.persistence.*;
import java.time.LocalDate;

// Las anotaciones JPA son inertes para JDBC: la misma clase sirve a ambas implementaciones.
@Entity
@Table(name = "socio")
public class Socio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // el id lo genera PostgreSQL (BIGSERIAL)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(nullable = false, unique = true, length = 120)
    private String email;

    @Enumerated(EnumType.STRING) // guarda "MENSUAL", no el ordinal: seguro si reordenas el enum
    @Column(nullable = false, length = 20)
    private PlanMembresia plan;

    @Column(name = "fecha_alta", nullable = false)
    private LocalDate fechaAlta;

    @Column(name = "fecha_vencimiento", nullable = false)
    private LocalDate fechaVencimiento;

    /** Constructor vacio: obligatorio para JPA y util para mapear filas en JDBC. */
    public Socio() { }

    public Socio(String nombre, String email, PlanMembresia plan) {
        this.nombre = nombre;
        this.email = email;
        this.plan = plan;
        this.fechaAlta = LocalDate.now();
        this.fechaVencimiento = fechaAlta.plusMonths(plan.getMeses());
    }

    // ---- Logica de dominio: vive en la entidad, no en el repositorio ----

    public boolean membresiaVigente() {
        return !fechaVencimiento.isBefore(LocalDate.now());
    }

    /** Si sigue vigente se extiende desde el vencimiento; si no, desde hoy. */
    public void renovar(PlanMembresia nuevoPlan) {
        LocalDate base = membresiaVigente() ? fechaVencimiento : LocalDate.now();
        this.plan = nuevoPlan;
        this.fechaVencimiento = base.plusMonths(nuevoPlan.getMeses());
    }

    // ---- Getters y setters ----
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public PlanMembresia getPlan() { return plan; }
    public void setPlan(PlanMembresia plan) { this.plan = plan; }
    public LocalDate getFechaAlta() { return fechaAlta; }
    public void setFechaAlta(LocalDate fechaAlta) { this.fechaAlta = fechaAlta; }
    public LocalDate getFechaVencimiento() { return fechaVencimiento; }
    public void setFechaVencimiento(LocalDate f) { this.fechaVencimiento = f; }

    @Override
    public String toString() {
        return "Socio{id=" + id + ", " + nombre + ", " + email + ", plan=" + plan
                + ", vence=" + fechaVencimiento + "}";
    }
}
```

**modelo/Asistencia.java**

```java
package com.gym.modelo;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "asistencia")
public class Asistencia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Muchas asistencias -> un socio. LAZY: no se carga el socio hasta que se pide.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "socio_id", nullable = false)
    private Socio socio;

    @Column(name = "fecha_hora", nullable = false)
    private LocalDateTime fechaHora;

    public Asistencia() { }

    public Asistencia(Socio socio) {
        this.socio = socio;
        this.fechaHora = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Socio getSocio() { return socio; }
    public void setSocio(Socio socio) { this.socio = socio; }
    public LocalDateTime getFechaHora() { return fechaHora; }
    public void setFechaHora(LocalDateTime fechaHora) { this.fechaHora = fechaHora; }

    @Override
    public String toString() {
        // No tocamos 'socio' aqui: con LAZY podria disparar una carga fuera de sesion.
        return "Asistencia{id=" + id + ", fechaHora=" + fechaHora + "}";
    }
}
```

**repositorio/ErrorPersistenciaException.java**

```java
package com.gym.repositorio;

/** Envuelve SQLException / PersistenceException. Es unchecked para no ensuciar las firmas. */
public class ErrorPersistenciaException extends RuntimeException {
    public ErrorPersistenciaException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
```

**repositorio/SocioRepositorio.java**

```java
package com.gym.repositorio;

import com.gym.modelo.Socio;
import java.util.List;

/** Contrato de persistencia: el servicio solo conoce esto, nunca JDBC ni JPA. */
public interface SocioRepositorio {

    /** Inserta el socio y deja asignado su id. */
    void guardar(Socio socio);

    /** @return el socio, o null si no existe */
    Socio buscarPorId(long id);

    /** @return el socio, o null si no existe */
    Socio buscarPorEmail(String email);

    /** @return todos los socios ordenados por nombre */
    List<Socio> listarTodos();

    void actualizar(Socio socio);

    /** Borra el socio (y sus asistencias, por ON DELETE CASCADE). */
    void eliminar(long id);
}
```

**repositorio/AsistenciaRepositorio.java**

```java
package com.gym.repositorio;

import com.gym.modelo.Asistencia;
import com.gym.modelo.Socio;
import java.util.List;

public interface AsistenciaRepositorio {

    /** Inserta la asistencia (el socio ya debe existir) y deja asignado su id. */
    void registrar(Asistencia asistencia);

    /** @return asistencias del socio, la mas reciente primero */
    List<Asistencia> listarPorSocio(Socio socio);
}
```

**repositorio/jdbc/ConexionBD.java**

```java
package com.gym.repositorio.jdbc;

import com.gym.config.ConfigBD;
import com.gym.repositorio.ErrorPersistenciaException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class ConexionBD {

    private ConexionBD() { }

    /** Abre una conexion NUEVA en cada llamada; quien la pide debe cerrarla. */
    public static Connection obtener() {
        try {
            return DriverManager.getConnection(ConfigBD.URL, ConfigBD.USUARIO, ConfigBD.CLAVE);
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("No se pudo conectar a PostgreSQL", e);
        }
    }
}
```

**repositorio/jdbc/EsquemaBD.java**

```java
package com.gym.repositorio.jdbc;

import com.gym.repositorio.ErrorPersistenciaException;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/** Fuente de verdad del esquema. Hibernate solo lo valida (hbm2ddl=validate). */
public final class EsquemaBD {

    private static final String CREAR_SOCIO = """
            CREATE TABLE IF NOT EXISTS socio (
                id BIGSERIAL PRIMARY KEY,
                nombre VARCHAR(100) NOT NULL,
                email VARCHAR(120) NOT NULL UNIQUE,
                plan VARCHAR(20) NOT NULL,
                fecha_alta DATE NOT NULL,
                fecha_vencimiento DATE NOT NULL
            )
            """;

    private static final String CREAR_ASISTENCIA = """
            CREATE TABLE IF NOT EXISTS asistencia (
                id BIGSERIAL PRIMARY KEY,
                socio_id BIGINT NOT NULL REFERENCES socio(id) ON DELETE CASCADE,
                fecha_hora TIMESTAMP NOT NULL
            )
            """;

    private EsquemaBD() { }

    public static void crear() {
        try (Connection con = ConexionBD.obtener();
             Statement st = con.createStatement()) {
            st.execute(CREAR_SOCIO);       // primero socio: asistencia depende de ella
            st.execute(CREAR_ASISTENCIA);
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("No se pudo crear el esquema", e);
        }
    }
}
```

**repositorio/jdbc/SocioRepositorioJdbc.java**

```java
package com.gym.repositorio.jdbc;

import com.gym.modelo.PlanMembresia;
import com.gym.modelo.Socio;
import com.gym.repositorio.ErrorPersistenciaException;
import com.gym.repositorio.SocioRepositorio;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class SocioRepositorioJdbc implements SocioRepositorio {

    private static final String INSERT =
            "INSERT INTO socio (nombre, email, plan, fecha_alta, fecha_vencimiento) VALUES (?, ?, ?, ?, ?)";
    private static final String SELECT_POR_ID = "SELECT * FROM socio WHERE id = ?";
    private static final String SELECT_POR_EMAIL = "SELECT * FROM socio WHERE email = ?";
    private static final String SELECT_TODOS = "SELECT * FROM socio ORDER BY nombre";
    private static final String UPDATE =
            "UPDATE socio SET nombre = ?, email = ?, plan = ?, fecha_alta = ?, fecha_vencimiento = ? WHERE id = ?";
    private static final String DELETE = "DELETE FROM socio WHERE id = ?";

    @Override
    public void guardar(Socio socio) {
        try (Connection con = ConexionBD.obtener();
             PreparedStatement ps = con.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
            rellenar(ps, socio);
            ps.executeUpdate();
            // Recuperamos el id que genero PostgreSQL
            try (ResultSet claves = ps.getGeneratedKeys()) {
                if (claves.next()) {
                    socio.setId(claves.getLong("id"));
                }
            }
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al guardar el socio", e);
        }
    }

    @Override
    public Socio buscarPorId(long id) {
        try (Connection con = ConexionBD.obtener();
             PreparedStatement ps = con.prepareStatement(SELECT_POR_ID)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al buscar el socio " + id, e);
        }
    }

    @Override
    public Socio buscarPorEmail(String email) {
        try (Connection con = ConexionBD.obtener();
             PreparedStatement ps = con.prepareStatement(SELECT_POR_EMAIL)) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapear(rs) : null;
            }
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al buscar por email", e);
        }
    }

    @Override
    public List<Socio> listarTodos() {
        List<Socio> lista = new ArrayList<>();
        try (Connection con = ConexionBD.obtener();
             PreparedStatement ps = con.prepareStatement(SELECT_TODOS);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                lista.add(mapear(rs));
            }
            return lista;
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al listar socios", e);
        }
    }

    @Override
    public void actualizar(Socio socio) {
        try (Connection con = ConexionBD.obtener();
             PreparedStatement ps = con.prepareStatement(UPDATE)) {
            rellenar(ps, socio);
            ps.setLong(6, socio.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al actualizar el socio", e);
        }
    }

    @Override
    public void eliminar(long id) {
        try (Connection con = ConexionBD.obtener();
             PreparedStatement ps = con.prepareStatement(DELETE)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al eliminar el socio " + id, e);
        }
    }

    /** Parametros comunes a INSERT y UPDATE (posiciones 1 a 5). */
    private void rellenar(PreparedStatement ps, Socio s) throws SQLException {
        ps.setString(1, s.getNombre());
        ps.setString(2, s.getEmail());
        ps.setString(3, s.getPlan().name());
        ps.setDate(4, Date.valueOf(s.getFechaAlta()));
        ps.setDate(5, Date.valueOf(s.getFechaVencimiento()));
    }

    /** Convierte la fila actual del ResultSet en un Socio (el "ORM manual"). */
    private Socio mapear(ResultSet rs) throws SQLException {
        Socio s = new Socio();
        s.setId(rs.getLong("id"));
        s.setNombre(rs.getString("nombre"));
        s.setEmail(rs.getString("email"));
        s.setPlan(PlanMembresia.valueOf(rs.getString("plan")));
        s.setFechaAlta(rs.getDate("fecha_alta").toLocalDate());
        s.setFechaVencimiento(rs.getDate("fecha_vencimiento").toLocalDate());
        return s;
    }
}
```

**repositorio/jdbc/AsistenciaRepositorioJdbc.java**

```java
package com.gym.repositorio.jdbc;

import com.gym.modelo.Asistencia;
import com.gym.modelo.Socio;
import com.gym.repositorio.AsistenciaRepositorio;
import com.gym.repositorio.ErrorPersistenciaException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class AsistenciaRepositorioJdbc implements AsistenciaRepositorio {

    private static final String INSERT = "INSERT INTO asistencia (socio_id, fecha_hora) VALUES (?, ?)";
    private static final String SELECT_POR_SOCIO =
            "SELECT id, fecha_hora FROM asistencia WHERE socio_id = ? ORDER BY fecha_hora DESC";

    @Override
    public void registrar(Asistencia asistencia) {
        try (Connection con = ConexionBD.obtener();
             PreparedStatement ps = con.prepareStatement(INSERT, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, asistencia.getSocio().getId());
            ps.setTimestamp(2, Timestamp.valueOf(asistencia.getFechaHora()));
            ps.executeUpdate();
            try (ResultSet claves = ps.getGeneratedKeys()) {
                if (claves.next()) {
                    asistencia.setId(claves.getLong("id"));
                }
            }
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al registrar la asistencia", e);
        }
    }

    @Override
    public List<Asistencia> listarPorSocio(Socio socio) {
        List<Asistencia> lista = new ArrayList<>();
        try (Connection con = ConexionBD.obtener();
             PreparedStatement ps = con.prepareStatement(SELECT_POR_SOCIO)) {
            ps.setLong(1, socio.getId());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Asistencia a = new Asistencia();
                    a.setId(rs.getLong("id"));
                    a.setFechaHora(rs.getTimestamp("fecha_hora").toLocalDateTime());
                    a.setSocio(socio); // ya lo tenemos: no hace falta otro SELECT
                    lista.add(a);
                }
            }
            return lista;
        } catch (SQLException e) {
            throw new ErrorPersistenciaException("Error al listar asistencias", e);
        }
    }
}
```

**repositorio/jpa/JpaUtil.java**

```java
package com.gym.repositorio.jpa;

import com.gym.config.ConfigBD;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import java.util.HashMap;
import java.util.Map;

public final class JpaUtil {

    // La fabrica es CARA de crear (lee mapeos, valida esquema): una sola por aplicacion.
    // El EntityManager es BARATO: uno por operacion.
    private static EntityManagerFactory fabrica;

    private JpaUtil() { }

    public static synchronized EntityManager crearEntityManager() {
        if (fabrica == null) {
            Map<String, String> props = new HashMap<>();
            props.put("jakarta.persistence.jdbc.url", ConfigBD.URL);
            props.put("jakarta.persistence.jdbc.user", ConfigBD.USUARIO);
            props.put("jakarta.persistence.jdbc.password", ConfigBD.CLAVE);
            fabrica = Persistence.createEntityManagerFactory("gimnasioPU", props);
        }
        return fabrica.createEntityManager();
    }

    public static void rollbackSiActiva(EntityManager em) {
        if (em.getTransaction().isActive()) {
            em.getTransaction().rollback();
        }
    }

    public static synchronized void cerrar() {
        if (fabrica != null) {
            fabrica.close();
            fabrica = null;
        }
    }
}
```

**repositorio/jpa/SocioRepositorioJpa.java**

```java
package com.gym.repositorio.jpa;

import com.gym.modelo.Socio;
import com.gym.repositorio.ErrorPersistenciaException;
import com.gym.repositorio.SocioRepositorio;
import jakarta.persistence.EntityManager;
import java.util.List;

public class SocioRepositorioJpa implements SocioRepositorio {

    @Override
    public void guardar(Socio socio) {
        EntityManager em = JpaUtil.crearEntityManager();
        try {
            em.getTransaction().begin();
            em.persist(socio); // con IDENTITY el INSERT se ejecuta ya y el id queda asignado
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            JpaUtil.rollbackSiActiva(em);
            throw new ErrorPersistenciaException("Error al guardar el socio", e);
        } finally {
            em.close();
        }
    }

    @Override
    public Socio buscarPorId(long id) {
        EntityManager em = JpaUtil.crearEntityManager();
        try {
            return em.find(Socio.class, id); // devuelve null si no existe
        } finally {
            em.close();
        }
    }

    @Override
    public Socio buscarPorEmail(String email) {
        EntityManager em = JpaUtil.crearEntityManager();
        try {
            // JPQL: consulta sobre ENTIDADES (Socio, s.email), no sobre tablas/columnas
            List<Socio> resultado = em
                    .createQuery("SELECT s FROM Socio s WHERE s.email = :email", Socio.class)
                    .setParameter("email", email)
                    .getResultList();
            return resultado.isEmpty() ? null : resultado.get(0);
        } finally {
            em.close();
        }
    }

    @Override
    public List<Socio> listarTodos() {
        EntityManager em = JpaUtil.crearEntityManager();
        try {
            return em.createQuery("SELECT s FROM Socio s ORDER BY s.nombre", Socio.class)
                    .getResultList();
        } finally {
            em.close();
        }
    }

    @Override
    public void actualizar(Socio socio) {
        EntityManager em = JpaUtil.crearEntityManager();
        try {
            em.getTransaction().begin();
            em.merge(socio); // el socio llega "detached": merge copia su estado a una instancia gestionada
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            JpaUtil.rollbackSiActiva(em);
            throw new ErrorPersistenciaException("Error al actualizar el socio", e);
        } finally {
            em.close();
        }
    }

    @Override
    public void eliminar(long id) {
        EntityManager em = JpaUtil.crearEntityManager();
        try {
            em.getTransaction().begin();
            Socio socio = em.find(Socio.class, id); // remove exige una entidad gestionada
            if (socio != null) {
                em.remove(socio);
            }
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            JpaUtil.rollbackSiActiva(em);
            throw new ErrorPersistenciaException("Error al eliminar el socio " + id, e);
        } finally {
            em.close();
        }
    }
}
```

**repositorio/jpa/AsistenciaRepositorioJpa.java**

```java
package com.gym.repositorio.jpa;

import com.gym.modelo.Asistencia;
import com.gym.modelo.Socio;
import com.gym.repositorio.AsistenciaRepositorio;
import com.gym.repositorio.ErrorPersistenciaException;
import jakarta.persistence.EntityManager;
import java.util.List;

public class AsistenciaRepositorioJpa implements AsistenciaRepositorio {

    @Override
    public void registrar(Asistencia asistencia) {
        EntityManager em = JpaUtil.crearEntityManager();
        try {
            em.getTransaction().begin();
            // getReference da un "puntero" al socio SIN hacer SELECT: solo necesitamos su id para la FK
            Socio referencia = em.getReference(Socio.class, asistencia.getSocio().getId());
            asistencia.setSocio(referencia);
            em.persist(asistencia);
            em.getTransaction().commit();
        } catch (RuntimeException e) {
            JpaUtil.rollbackSiActiva(em);
            throw new ErrorPersistenciaException("Error al registrar la asistencia", e);
        } finally {
            em.close();
        }
    }

    @Override
    public List<Asistencia> listarPorSocio(Socio socio) {
        EntityManager em = JpaUtil.crearEntityManager();
        try {
            // JOIN FETCH trae el socio en la misma consulta. Sin el, con LAZY, hacer
            // a.getSocio().getNombre() fuera del EntityManager lanza LazyInitializationException.
            return em.createQuery(
                            "SELECT a FROM Asistencia a JOIN FETCH a.socio "
                                    + "WHERE a.socio.id = :socioId ORDER BY a.fechaHora DESC",
                            Asistencia.class)
                    .setParameter("socioId", socio.getId())
                    .getResultList();
        } finally {
            em.close();
        }
    }
}
```

**servicio/GimnasioServicio.java**

```java
package com.gym.servicio;

import com.gym.modelo.Asistencia;
import com.gym.modelo.PlanMembresia;
import com.gym.modelo.Socio;
import com.gym.repositorio.AsistenciaRepositorio;
import com.gym.repositorio.SocioRepositorio;
import java.util.ArrayList;
import java.util.List;

/** Reglas de negocio. Solo conoce las INTERFACES de repositorio. */
public class GimnasioServicio {

    private final SocioRepositorio socios;
    private final AsistenciaRepositorio asistencias;

    // Inyeccion por constructor: quien crea el servicio decide JDBC o JPA
    public GimnasioServicio(SocioRepositorio socios, AsistenciaRepositorio asistencias) {
        this.socios = socios;
        this.asistencias = asistencias;
    }

    public Socio darDeAlta(String nombre, String email, PlanMembresia plan) {
        if (nombre == null || nombre.isBlank() || email == null || email.isBlank()) {
            throw new IllegalArgumentException("Nombre y email son obligatorios");
        }
        if (socios.buscarPorEmail(email) != null) {
            throw new IllegalArgumentException("Ya existe un socio con el email " + email);
        }
        Socio socio = new Socio(nombre, email, plan);
        socios.guardar(socio);
        return socio;
    }

    public Socio renovar(long socioId, PlanMembresia plan) {
        Socio socio = obtenerSocio(socioId);
        socio.renovar(plan);
        socios.actualizar(socio);
        return socio;
    }

    public Asistencia registrarAsistencia(long socioId) {
        Socio socio = obtenerSocio(socioId);
        if (!socio.membresiaVigente()) {
            throw new IllegalStateException("Membresia vencida el " + socio.getFechaVencimiento());
        }
        Asistencia asistencia = new Asistencia(socio);
        asistencias.registrar(asistencia);
        return asistencia;
    }

    public List<Asistencia> historial(long socioId) {
        return asistencias.listarPorSocio(obtenerSocio(socioId));
    }

    public List<Socio> listarSocios() {
        return socios.listarTodos();
    }

    public List<Socio> listarVencidos() {
        List<Socio> todos = socios.listarTodos();
        List<Socio> vencidos = new ArrayList<>();
        for (int i = 0; i < todos.size(); i++) {
            Socio s = todos.get(i);
            if (!s.membresiaVigente()) {
                vencidos.add(s);
            }
        }
        return vencidos;
    }

    public void darDeBaja(long socioId) {
        obtenerSocio(socioId); // falla si no existe
        socios.eliminar(socioId);
    }

    private Socio obtenerSocio(long id) {
        Socio socio = socios.buscarPorId(id);
        if (socio == null) {
            throw new IllegalArgumentException("No existe el socio con id " + id);
        }
        return socio;
    }
}
```

**app/Main.java**

```java
package com.gym.app;

import com.gym.modelo.Asistencia;
import com.gym.modelo.PlanMembresia;
import com.gym.modelo.Socio;
import com.gym.repositorio.AsistenciaRepositorio;
import com.gym.repositorio.SocioRepositorio;
import com.gym.repositorio.jdbc.AsistenciaRepositorioJdbc;
import com.gym.repositorio.jdbc.EsquemaBD;
import com.gym.repositorio.jdbc.SocioRepositorioJdbc;
import com.gym.repositorio.jpa.AsistenciaRepositorioJpa;
import com.gym.repositorio.jpa.JpaUtil;
import com.gym.repositorio.jpa.SocioRepositorioJpa;
import com.gym.servicio.GimnasioServicio;
import java.util.List;

public class Main {

    public static void main(String[] args) {
        String modo = (args.length > 0) ? args[0].toLowerCase() : "jdbc";

        // 1) El esquema se crea por JDBC ANTES de arrancar Hibernate (que solo lo valida)
        EsquemaBD.crear();

        // 2) Unico punto donde se decide la implementacion
        SocioRepositorio socios;
        AsistenciaRepositorio asistencias;
        if (modo.equals("jpa")) {
            socios = new SocioRepositorioJpa();
            asistencias = new AsistenciaRepositorioJpa();
        } else {
            socios = new SocioRepositorioJdbc();
            asistencias = new AsistenciaRepositorioJdbc();
        }
        GimnasioServicio gimnasio = new GimnasioServicio(socios, asistencias);

        System.out.println("=== Persistencia: " + modo.toUpperCase() + " ===");
        try {
            // Sufijo para que el demo se pueda ejecutar varias veces (email unico)
            String sufijo = String.valueOf(System.currentTimeMillis());

            Socio ana = gimnasio.darDeAlta("Ana Perez", "ana" + sufijo + "@mail.com", PlanMembresia.MENSUAL);
            Socio luis = gimnasio.darDeAlta("Luis Gomez", "luis" + sufijo + "@mail.com", PlanMembresia.ANUAL);
            System.out.println("Alta: " + ana);
            System.out.println("Alta: " + luis);

            gimnasio.registrarAsistencia(ana.getId());
            gimnasio.registrarAsistencia(ana.getId());
            System.out.println("Renovado: " + gimnasio.renovar(luis.getId(), PlanMembresia.TRIMESTRAL));

            List<Asistencia> historial = gimnasio.historial(ana.getId());
            System.out.println("Historial de Ana (" + historial.size() + " asistencias):");
            for (int i = 0; i < historial.size(); i++) {
                System.out.println("  " + historial.get(i));
            }

            List<Socio> todos = gimnasio.listarSocios();
            System.out.println("Socios registrados: " + todos.size());
            for (int i = 0; i < todos.size(); i++) {
                System.out.println("  " + todos.get(i));
            }
            System.out.println("Socios vencidos: " + gimnasio.listarVencidos().size());

            // Caso de error esperado
            try {
                gimnasio.registrarAsistencia(999999L);
            } catch (IllegalArgumentException e) {
                System.out.println("Error esperado: " + e.getMessage());
            }

            gimnasio.darDeBaja(luis.getId());
            System.out.println("Baja de Luis completada");
        } finally {
            if (modo.equals("jpa")) {
                JpaUtil.cerrar(); // libera el pool interno de Hibernate
            }
        }
    }
}
```

**Ejecutar** (o en IntelliJ, con el argumento en *Program arguments*):

```bash
mvn compile exec:java -Dexec.mainClass=com.gym.app.Main -Dexec.args="jdbc"
mvn compile exec:java -Dexec.mainClass=com.gym.app.Main -Dexec.args="jpa"
```

Si Hibernate se queja en `validate`, el mensaje te dice qué columna no coincide con la entidad. Con `show_sql` activo, compara el SQL que genera Hibernate con el que escribiste a mano en la versión JDBC.

## 5. POR QUÉ NO SE HIZO DE OTRA FORMA

1. **Spring Boot + Spring Data JPA.** Es lo que usarías en un proyecto real, pero con `JpaRepository` casi no escribes persistencia. Se esconden justo las cosas que aquí quieres practicar: `PreparedStatement`, transacciones manuales, ciclo de vida del `EntityManager`, `LazyInitializationException`. Primero entiendes la mecánica y luego agradeces el framework.
2. **Que Hibernate cree las tablas (`hbm2ddl.auto=update`).** Es cómodo, pero con dos implementaciones necesitas una única fuente de verdad del esquema, y que dependa de Hibernate rompería el modo JDBC. Además, `update` en producción es una mala práctica; lo habitual es Flyway o Liquibase, que es un paso natural después de este proyecto.

**Deuda conocida:**
- Los métodos de escritura JPA repiten el bloque begin/commit/rollback/close. Sin lambdas ni genéricos no se factoriza bien, y es justo lo que un framework resuelve con `@Transactional`.
- JDBC abre una conexión por operación en vez de usar un pool (HikariCP).
- Se devuelve `null` en vez de `Optional` para no introducir genéricos.

## 6. EXTENSIÓN SUGERIDA (no implementar, solo pensar)

**Clases grupales con cupo y reservas** (yoga, spinning...): una clase tiene un cupo máximo y un socio puede reservar plaza.

Preguntas para pensar cómo encajaría:
- ¿Qué relación tienen Socio y Clase? ¿Basta un `@ManyToMany` o necesitas una entidad intermedia `Reserva` con sus propios datos (fecha de reserva, estado)?
- ¿Dónde vive la regla "no reservar si el cupo está lleno"? ¿Y si dos socios reservan la última plaza a la vez, desde dos hilos o dos instancias de la aplicación? Piensa qué ve cada transacción al contar las reservas y cómo lo evitarías: bloqueo optimista (`@Version`), bloqueo pesimista (`SELECT ... FOR UPDATE`) o una restricción en la BD.
- ¿Tu interfaz de repositorio actual aguanta este cambio, o tendrías que modificar las dos implementaciones?
