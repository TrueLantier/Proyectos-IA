# 1. Presentación del proyecto

**Nombre:** DataProfiler, perfilador de calidad de datos para CSV

**Descripción:** una herramienta de línea de comandos que lee un CSV junto con un archivo de esquema (columnas, tipos y reglas) y produce un informe. El informe indica cuántos registros son válidos y qué problemas tiene el resto, clasificados por categoría con ejemplos y número de línea. También incluye un perfil estadístico por columna.

**Problema que resuelve:** antes de cargar un CSV en un sistema (o de fiarte de él) necesitas saber qué tan sucio está. Hay filas rotas, campos vacíos obligatorios, fechas imposibles, montos fuera de rango y duplicados. Un `split(",")` y un par de `if` no escalan ni distinguen las causas.

**Objetivo de aprendizaje (exploración):** ver cómo se estructura un proceso por etapas, cómo se separan los errores de formato de los de negocio, y cómo se tolera la suciedad sin abortar.

**Conceptos y tecnologías:**
- NIO (`Path`, `Files`)
- `Stream` como fuente perezosa de líneas
- `HashMap` / `HashSet`
- Excepciones (fatales frente a recuperables)
- `BigDecimal`
- Reglas como objetos
- Perfilado de datos

**Complejidad:** baja-media. Sin dependencias externas, solo JDK 17+.

**Por qué merece estudiarse:** es un patrón real (validación en tubería con acumulación de hallazgos) en un tamaño que se lee entero. Casi cada decisión tiene una alternativa defendible, y las encontrarás señaladas.

**Nota de estilo:** el código no usa lambdas con flecha. Los pocos usos de streams van con referencias a métodos (`String::trim`, `Long::sum`), que son simplemente un nombre de método pasado como valor.

---

# 2. Requisitos

## Funcionales

- **RF1.** Recibe la ruta de un CSV y la de un esquema, y opcionalmente un delimitador (`,` por defecto) y cuántos ejemplos mostrar por tipo de problema.
- **RF2.** El esquema declara por columna: nombre, tipo (`STRING`, `INTEGER`, `DECIMAL`, `DATE`) y opciones (`required`, `unique`, `min`, `max`, `max_length`, `scale`, `allowed`, `pattern`). También admite reglas entre columnas (`@compare a >= b`).
- **RF3.** La primera línea del CSV es la cabecera. Las columnas se emparejan por nombre (sin distinguir mayúsculas), no por posición. Las columnas del archivo ausentes del esquema se ignoran, pero se informan.
- **RF4.** Cada registro se valida y se acumulan **todos** sus problemas, no solo el primero.
- **RF5.** Los problemas se clasifican en cuatro categorías:
    - **Formato:** fila mal formada, tipo incorrecto, patrón.
    - **Completitud:** obligatorio vacío.
    - **Negocio:** rango, valor no permitido, longitud, decimales, incoherencia entre campos.
    - **Duplicidad:** clave o fila repetida.
- **RF6.** Informe final con:
    - resumen de registros;
    - conteo por categoría y por tipo;
    - ejemplos con número de línea;
    - perfil por columna (nulos, inválidos, distintos, mínimo, máximo y media numérica con `BigDecimal`).
- **RF7.** Código de salida: `0` sin problemas, `1` con problemas, `2` error fatal.

## No funcionales

- **RNF1.** Memoria independiente del número de filas en lo posible. Lo que sí crece (claves únicas, filas vistas) debe estar identificado y documentado.
- **RNF2.** Una fila corrupta nunca aborta el análisis. Solo los errores de archivo o esquema lo hacen.
- **RNF3.** Sin JDBC, bases de datos, frameworks, interfaces gráficas ni ETL.
- **RNF4.** Las reglas son extensibles sin tocar el motor.

## Casos límite que debe contemplar

- BOM UTF-8 al inicio.
- Líneas en blanco.
- Campos entre comillas con el delimitador dentro (`"Marta, la Grande"`).
- Comillas escapadas (`""`) y comillas sin cerrar.
- Columnas de más o de menos, y delimitador final (`a,b,`).
- Espacios alrededor de los valores.
- Fechas imposibles (`2023-02-30`).
- Decimales con demasiada precisión y notación científica (`1E3`).
- Valores con distinta capitalización.
- Archivo vacío, cabecera sin una columna del esquema, cabecera con columnas repetidas.
- Bytes que no son UTF-8 válido a mitad de archivo.

---

# 3. Análisis socrático

Léelas todas antes de pasar al diseño. Las respuestas razonadas están justo debajo.

1. Un cliente te entrega un CSV de 8 GB y 40 millones de filas, y tu JVM tiene 512 MB de heap. ¿Cómo lees el archivo? ¿Qué información **tendrás que** mantener en memoria mientras avanzas y cuál podrías acotar o descartar?

2. Piensa en `"Marta, la Grande"` y en `8,"Hugo "El Rápido" Vega",x`. ¿Basta `line.split(",")`? ¿Qué reglas mínimas necesita un lector CSV para decidir si una fila está bien formada? ¿Qué más puede ir mal *antes* de la primera fila (primer carácter del archivo, cabecera)?

3. Una fila tiene `abc` en la columna numérica `id`, un saldo de `-50` y una fecha de baja anterior a la de alta. Si tu validador se detiene en el primer error de la fila, ¿qué le dices al usuario? ¿Qué ventajas tiene acumular todos los problemas y qué decisiones te obliga a tomar (por ejemplo, ¿validar el rango de un saldo que ni siquiera se pudo convertir a número?)?

4. «No es un número», «es un número negativo donde el negocio exige positivos» y «el email no tiene arroba» son tres tipos de problema. ¿Los tratarías igual en el informe? ¿Quién debe actuar ante cada uno (quien exporta el archivo, o quien define las reglas del negocio)? ¿Cambia eso en qué etapa del proceso los detectas?

5. Las reglas de validación cambian cada mes y las pide gente que no programa. ¿Dónde las pondrías: `if` dentro del código, objetos regla en Java, o un archivo de configuración? ¿Qué ganas y qué pierdes con cada opción, y cómo harías para añadir un tipo de regla nuevo sin modificar el motor?

6. Las filas 3 y 6 son idénticas, y además comparten `id`. ¿Cuántos problemas reportas? ¿Cómo decides que dos filas son «la misma»: `1` frente a `01`, `ACTIVO` frente a `activo`, espacios sobrantes? ¿Qué estructura de datos usas y cuánta memoria cuesta con 40 millones de filas?

7. Sumas montos con `double`: `0.1 + 0.2`. ¿Qué tipo usas para dinero y por qué? Si calculas la media de 3 valores con ese tipo, ¿qué puede fallar al dividir? ¿Y qué hace `new BigDecimal("1E3")` con los decimales?

8. En un archivo con el 30 % de las filas malas, ¿lanzarías una excepción por cada valor inválido? ¿Qué problemas deberían detener la ejecución y cuáles no? ¿Qué pasa con un byte inválido en la línea 5 000 000 si lees con `Files.lines`?

## Respuestas razonadas

**R1: lectura y memoria.** Se lee en *streaming* con `Files.lines`, que entrega las líneas de forma perezosa; nunca se carga el archivo entero. Es inevitable mantener el estado de las cuentas y los perfiles (acotado por columnas), y el estado de duplicados (crece con las filas únicas). Lo acotable: las muestras de errores (máximo N por tipo) y los valores distintos del perfil (tope de 10 000). Alternativas: `readAllLines` (simple, pero O(archivo) en memoria, inviable aquí); un `BufferedReader` clásico (equivalente en memoria, con más ceremonia); detección de duplicados por ordenación externa (memoria acotada, mucho más complejo).

**R2: parseo CSV.** `split` falla con delimitadores dentro de comillas y no detecta comillas sin cerrar. Se usa una pequeña máquina de estados con tres reglas: dentro de comillas todo es literal, `""` es una comilla escapada y, tras la comilla de cierre, solo puede venir delimitador o fin de línea. Antes de las filas: quitar el BOM, validar la cabecera y emparejar columnas por nombre. Alternativa: una biblioteca CSV (opencsv, Commons CSV), que sería lo razonable en producción. Aquí se escribe a mano porque el parseo es parte de lo que se quiere estudiar.

**R3: acumular frente a fail-fast.** Se acumula. Al usuario le sirve más un informe completo que un ciclo de «corrijo, reintento, otro error». El coste es decidir qué se salta: si un campo no se puede convertir a su tipo, se omiten sus reglas de negocio (no se puede comparar `abc` con un mínimo), pero se siguen validando los demás campos. Alternativa fail-fast: más simple y más rápida en el caso feliz, pero informa peor.

**R4: formato frente a negocio.** Se separan en categorías distintas, aunque en el código siguen una etapa natural: primero «¿se puede interpretar?» y luego «¿tiene sentido?». El formato lo corrige quien exporta el archivo; el negocio lo decide quien conoce el dominio. Es una decisión de diseño, no una verdad: un patrón de email podría ser negocio para otro equipo.

**R5: dónde viven las reglas.** Objetos regla pequeños (`FieldRule`, `RecordRule`) configurados desde un archivo de esquema declarativo. Añadir una regla = una clase nueva más una línea en el parser, sin tocar las etapas. Con `if` en el código es lo más rápido de escribir pero obliga a recompilar para cada cambio. Un DSL o motor de reglas completo es potente, pero excesivo aquí.

**R6: duplicados.** Se comparan los valores *textuales recortados* en el orden del esquema, usando `List<String>` como clave de un `HashMap<List<String>, Long>` (la línea de la primera aparición). Así `1` y `01` no son iguales, y tampoco `ACTIVO` y `activo`. Es una decisión explícita y barata de cambiar. Si una fila duplicada repite también una clave única, se informa solo `DUPLICATE_ROW` (una causa, un problema). El coste es O(filas únicas) de memoria. Alternativas: guardar un hash SHA-256 por fila (memoria fija por fila, con colisión despreciable) u ordenación externa.

**R7: dinero.** `BigDecimal`. `double` no representa exactamente 0.1. Al dividir, `BigDecimal.divide(x)` sin escala lanza `ArithmeticException` si el resultado no termina (1/3), así que hay que indicar escala y modo de redondeo. Además `new BigDecimal("1E3")` es válido, con escala −3: hay que decidir si se acepta, y `stripTrailingZeros()` permite medir los decimales reales.

**R8: excepciones.** Fatales (aborta): esquema inválido, archivo ilegible o vacío, cabecera incompatible y bytes no decodificables. Recuperables: cualquier problema de una fila. Estos últimos se convierten en **datos** (`Issue`), no en excepciones que cruzan etapas. Internamente, la conversión de tipos sí usa excepciones (`ValueFormatException`) porque el parseo de JDK ya las lanza, pero se capturan en la frontera y se transforman en `Issue`. Con `Files.lines`, un byte inválido produce una `UncheckedIOException` perezosa (a mitad de la iteración); hay que capturarla.

---

# 4. Diseño y arquitectura

## Estructura de paquetes

```
dataprofiler/
├── data/
│   ├── clientes.csv
│   └── esquema.txt
└── src/com/example/profiler/
    ├── Main.java                     CLI, cableado, códigos de salida
    ├── model/                        vocabulario del dominio
    │   ├── ColumnType.java           tipos + conversión + comparación
    │   ├── Issue.java                un hallazgo (línea, columna, tipo, mensaje)
    │   ├── IssueKind.java            tipos de hallazgo (cada uno con su categoría)
    │   ├── IssueCategory.java        FORMATO / COMPLETITUD / NEGOCIO / DUPLICIDAD
    │   ├── ProfilerException.java    error fatal
    │   └── ValueFormatException.java  error recuperable de un valor
    ├── csv/
    │   ├── CsvLineParser.java        máquina de estados de una línea
    │   └── MalformedCsvException.java
    ├── rules/
    │   ├── FieldRule.java            interfaz: regla sobre un valor tipado
    │   ├── RangeRule, AllowedValuesRule, PatternRule, MaxLengthRule, MaxScaleRule
    │   ├── RecordRule.java           interfaz: regla sobre el registro completo
    │   └── CompareColumnsRule.java
    ├── schema/
    │   ├── ColumnSpec.java, Schema.java
    │   └── SchemaParser.java         lee el archivo de esquema
    ├── pipeline/
    │   ├── RecordStage.java          interfaz de etapa
    │   ├── RecordContext.java        el "paquete" que viaja por las etapas
    │   ├── HeaderMapping.java        cabecera del archivo → columnas del esquema
    │   ├── StructureStage, ConversionStage, RuleStage, UniquenessStage, ProfileStage
    │   ├── ColumnProfile.java, IssueLog.java, ProfileResult.java
    │   └── CsvProfiler.java          lee el archivo y hace pasar cada línea por las etapas
    └── report/
        └── ReportRenderer.java       ProfileResult → texto
```

## Flujo general

```
 Files.lines ──► [línea] ─► RecordContext
                               │
        ┌──────────────────────┴────────────────────────┐
        ▼                                               │
 1 StructureStage   comillas, nº de columnas ──fallo──► STOP (MALFORMED_ROW)
        ▼
 2 ConversionStage  vacío/obligatorio, texto → Long|BigDecimal|LocalDate
        ▼                                         (FORMATO / COMPLETITUD)
 3 RuleStage        reglas de campo y entre campos   (NEGOCIO + PATRÓN)
        ▼
 4 UniquenessStage  fila repetida / clave repetida   (DUPLICIDAD) [con estado]
        ▼
 5 ProfileStage     actualiza estadísticas por columna            [con estado]
        ▼
 CsvProfiler: issues ─► IssueLog (conteos + muestras acotadas)
 Fin del archivo ─► ProfileResult ─► ReportRenderer ─► stdout
```

## Responsabilidades y dependencias

- **`model`** no depende de nada. Es el vocabulario compartido.
- **`rules`** depende de `model`. Cada regla responde a una sola pregunta: ¿este valor la cumple?
- **`schema`** depende de `model` y `rules`. Traduce el archivo de esquema a objetos.
- **`pipeline`** depende de todo lo anterior. Orquesta.
- **`report`** solo conoce el resultado final, así que se puede probar sin archivos.
- **`Main`** solo cablea y traduce excepciones a códigos de salida.

## Justificación

La ficha pide tubería y etapas, y ese es el centro del estudio, así que `RecordStage` es una abstracción con ventaja real: cada etapa tiene una responsabilidad, se prueba aislada, y el orden y el corte (`stop`) son visibles en un solo lugar. No hay otros patrones: sin fábricas, sin visitor, sin builder. Las reglas son interfaces porque el esquema crea combinaciones distintas por columna.

---

# 5. Implementación completa

**Requisitos:** JDK 17 o superior. Sin dependencias. Compilar con `javac`.

```bash
cd dataprofiler
mkdir -p out
javac -d out $(find src -name "*.java")
java -cp out com.example.profiler.Main data/clientes.csv data/esquema.txt
java -cp out com.example.profiler.Main data/clientes.csv data/esquema.txt --samples 5
echo $?     # 0 limpio, 1 con problemas, 2 error fatal
```

## Datos de ejemplo

### `data/esquema.txt`

```
# columna    | tipo    | opciones (separadas por espacios)
id           | INTEGER | required unique min=1
nombre       | STRING  | required max_length=20
email        | STRING  | pattern=^[^@\s]+@[^@\s]+\.[A-Za-z]{2,}$
fecha_alta   | DATE    | required
fecha_baja   | DATE    |
saldo        | DECIMAL | min=0 max=100000 scale=2
estado       | STRING  | required allowed=ACTIVO,INACTIVO,SUSPENDIDO

@compare fecha_baja >= fecha_alta
```

### `data/clientes.csv`

```
id,nombre,email,fecha_alta,fecha_baja,saldo,estado,notas
1,Ana Pérez,ana@mail.com,2023-01-15,,1500.50,ACTIVO,vip
2,Luis Gómez,luis@mail.com,2022-06-01,2024-03-01,0,INACTIVO,
3,"Marta, la Grande",marta@mail,2023-02-30,,200.999,ACTIVO,
4,,pedro@mail.com,2023-05-10,,-50,ACTIVO,
2,Luis Gómez,luis@mail.com,2022-06-01,2024-03-01,0,INACTIVO,
5,Sofía Ruiz,sofia@mail.com,2023-07-01,2023-01-01,10.5,ACTIVO,
1,Carlos Díaz,carlos@mail.com,2024-01-10,,300,ACTIVO,
abc,Elena Mora,elena@mail.com,2023-09-09,,50,PENDIENTE,
7,Julia,julia@mail.com,2023-10-10

8,"Hugo "El Rápido" Vega",hugo@mail.com,2023-11-11,,75.00,SUSPENDIDO,
9,Nombre larguísimo que supera el límite,nl@mail.com,2023-12-12,,5,ACTIVO,
10,Rosa León,rosa@mail.com,2024-02-01,,1E3,ACTIVO,
11,Iván Soto,ivan@mail.com,2024-03-03,,99999.99,activo,
```

## Paquete `model`

### `model/ProfilerException.java`

```java
package com.example.profiler.model;

/** Error fatal: la ejecución no puede continuar (esquema inválido, cabecera incompatible, fallo de E/S). */
public class ProfilerException extends Exception {

    public ProfilerException(String message) {
        super(message);
    }

    public ProfilerException(String message, Throwable cause) {
        super(message, cause);
    }
}
```

### `model/ValueFormatException.java`

```java
package com.example.profiler.model;

/** Error recuperable: un valor concreto no puede convertirse a su tipo. Nunca aborta el análisis. */
public class ValueFormatException extends Exception {

    public ValueFormatException(String message) {
        super(message);
    }

    public ValueFormatException(String message, Throwable cause) {
        super(message, cause);
    }
}
```

### `model/ColumnType.java`

```java
package com.example.profiler.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Tipos de columna. Cada constante sabe convertir texto a su valor tipado:
 * es un enum con un cuerpo propio por constante (cada una implementa parse a su manera).
 */
public enum ColumnType {

    STRING {
        @Override
        public Object parse(String text) {
            return text;
        }
    },

    INTEGER {
        @Override
        public Object parse(String text) throws ValueFormatException {
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException e) {
                throw new ValueFormatException("'" + text + "' no es un entero válido", e);
            }
        }
    },

    DECIMAL {
        @Override
        public Object parse(String text) throws ValueFormatException {
            try {
                // new BigDecimal(String) es exacto; no pasa por double.
                // Acepta notación científica ("1E3"): decisión consciente, ver sección 8.
                return new BigDecimal(text);
            } catch (NumberFormatException e) {
                throw new ValueFormatException("'" + text + "' no es un decimal válido", e);
            }
        }
    },

    DATE {
        @Override
        public Object parse(String text) throws ValueFormatException {
            try {
                // ISO_LOCAL_DATE es estricto: rechaza 2023-02-30.
                return LocalDate.parse(text);
            } catch (DateTimeParseException e) {
                throw new ValueFormatException("'" + text + "' no es una fecha válida (formato AAAA-MM-DD)", e);
            }
        }
    };

    /** Convierte un texto no vacío y ya recortado a su valor tipado (Long, BigDecimal, LocalDate o String). */
    public abstract Object parse(String text) throws ValueFormatException;

    public boolean isNumeric() {
        return this == INTEGER || this == DECIMAL;
    }

    /**
     * Compara dos valores del MISMO tipo. Long, BigDecimal y LocalDate son Comparable.
     * El cast es seguro porque el esquema garantiza que ambos valores provienen de la misma columna o de
     * columnas del mismo tipo. Nota: BigDecimal.compareTo ignora la escala (1.0 y 1.00 son "iguales"),
     * justo lo que queremos para rangos.
     */
    @SuppressWarnings("unchecked")
    public int compare(Object a, Object b) {
        return ((Comparable<Object>) a).compareTo(b);
    }
}
```

### `model/IssueCategory.java`

```java
package com.example.profiler.model;

public enum IssueCategory {
    FORMAT("Formato"),
    COMPLETENESS("Completitud"),
    BUSINESS("Negocio"),
    DUPLICATION("Duplicidad");

    private final String label;

    IssueCategory(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
```

### `model/IssueKind.java`

```java
package com.example.profiler.model;

import static com.example.profiler.model.IssueCategory.BUSINESS;
import static com.example.profiler.model.IssueCategory.COMPLETENESS;
import static com.example.profiler.model.IssueCategory.DUPLICATION;
import static com.example.profiler.model.IssueCategory.FORMAT;

/**
 * Tipos de hallazgo. Cada uno declara su categoría: aquí vive la frontera entre
 * "error de formato" y "error de negocio". Es una decisión de diseño, no una verdad universal.
 */
public enum IssueKind {
    MALFORMED_ROW(FORMAT, "Fila mal formada"),
    TYPE_MISMATCH(FORMAT, "Valor con tipo incorrecto"),
    PATTERN_MISMATCH(FORMAT, "No cumple el patrón"),
    EMPTY_REQUIRED(COMPLETENESS, "Campo obligatorio vacío"),
    OUT_OF_RANGE(BUSINESS, "Fuera de rango"),
    NOT_ALLOWED(BUSINESS, "Valor no permitido"),
    TOO_LONG(BUSINESS, "Excede la longitud máxima"),
    EXCESS_SCALE(BUSINESS, "Demasiados decimales"),
    INCONSISTENT_FIELDS(BUSINESS, "Campos incoherentes entre sí"),
    DUPLICATE_KEY(DUPLICATION, "Clave duplicada"),
    DUPLICATE_ROW(DUPLICATION, "Fila duplicada");

    private final IssueCategory category;
    private final String label;

    IssueKind(IssueCategory category, String label) {
        this.category = category;
        this.label = label;
    }

    public IssueCategory category() {
        return category;
    }

    public String label() {
        return label;
    }
}
```

### `model/Issue.java`

```java
package com.example.profiler.model;

import java.util.Objects;

/**
 * Un hallazgo sobre un registro. Es un record: una clase inmutable con constructor, getters
 * (line(), column(), ...), equals, hashCode y toString generados.
 *
 * @param column nombre de la columna, o null si el problema afecta a la fila completa
 */
public record Issue(long line, String column, IssueKind kind, String message) {

    public Issue {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(message, "message");
    }

    public String describe() {
        String where = column == null ? "" : " [" + column + "]";
        return "línea " + line + where + ": " + message;
    }
}
```

## Paquete `csv`

### `csv/MalformedCsvException.java`

```java
package com.example.profiler.csv;

/** Una línea no respeta la sintaxis CSV (por ejemplo, comillas sin cerrar). */
public class MalformedCsvException extends Exception {

    public MalformedCsvException(String message) {
        super(message);
    }
}
```

### `csv/CsvLineParser.java`

```java
package com.example.profiler.csv;

import java.util.ArrayList;
import java.util.List;

/**
 * Parser de UNA línea CSV. Reglas:
 *  - un campo que empieza con comilla es "entrecomillado": dentro, todo es literal y "" es una comilla;
 *  - tras la comilla de cierre solo puede venir el delimitador o el fin de línea;
 *  - una comilla en medio de un campo sin entrecomillar se trata como carácter normal (decisión permisiva).
 * No soporta campos entrecomillados con saltos de línea (ver sección 8).
 */
public final class CsvLineParser {

    private static final char QUOTE = '"';

    private CsvLineParser() {
    }

    public static List<String> parse(String line, char delimiter) throws MalformedCsvException {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);

            if (inQuotes) {
                if (c != QUOTE) {
                    current.append(c);
                } else if (i + 1 < line.length() && line.charAt(i + 1) == QUOTE) {
                    current.append(QUOTE); // comilla escapada: "" produce una comilla
                    i++;                   // saltamos la segunda comilla ya consumida
                } else {
                    inQuotes = false;
                    boolean endOfLine = i + 1 == line.length();
                    if (!endOfLine && line.charAt(i + 1) != delimiter) {
                        throw new MalformedCsvException(
                                "texto inesperado tras las comillas de cierre (columna " + (fields.size() + 1) + ")");
                    }
                }
            } else if (c == delimiter) {
                fields.add(current.toString());
                current.setLength(0);
            } else if (c == QUOTE && current.length() == 0) {
                inQuotes = true;
            } else {
                current.append(c);
            }
        }

        if (inQuotes) {
            throw new MalformedCsvException("comillas sin cerrar");
        }
        fields.add(current.toString()); // el último campo no termina en delimitador
        return fields;
    }
}
```

## Paquete `rules`

### `rules/FieldRule.java`

```java
package com.example.profiler.rules;

import com.example.profiler.model.IssueKind;
import java.util.Optional;

/** Regla sobre el valor tipado de UNA columna. Solo se invoca con valores no nulos y ya convertidos. */
public interface FieldRule {

    IssueKind kind();

    /** @return un mensaje si el valor viola la regla; vacío si la cumple. */
    Optional<String> violation(Object value);
}
```

### `rules/RangeRule.java`

```java
package com.example.profiler.rules;

import com.example.profiler.model.ColumnType;
import com.example.profiler.model.IssueKind;
import java.util.Optional;

/** Mínimo y/o máximo (inclusivos) para INTEGER, DECIMAL o DATE. Cualquiera de los dos límites puede ser null. */
public final class RangeRule implements FieldRule {

    private final ColumnType type;
    private final Object min;
    private final Object max;

    public RangeRule(ColumnType type, Object min, Object max) {
        this.type = type;
        this.min = min;
        this.max = max;
    }

    @Override
    public IssueKind kind() {
        return IssueKind.OUT_OF_RANGE;
    }

    @Override
    public Optional<String> violation(Object value) {
        if (min != null && type.compare(value, min) < 0) {
            return Optional.of(value + " es menor que el mínimo " + min);
        }
        if (max != null && type.compare(value, max) > 0) {
            return Optional.of(value + " es mayor que el máximo " + max);
        }
        return Optional.empty();
    }
}
```

### `rules/AllowedValuesRule.java`

```java
package com.example.profiler.rules;

import com.example.profiler.model.IssueKind;
import java.util.Collections;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/** El valor debe pertenecer a un conjunto cerrado (sensible a mayúsculas). */
public final class AllowedValuesRule implements FieldRule {

    // HashSet: contains() es O(1) de media, que es lo que se ejecuta por cada registro.
    private final Set<String> allowed;

    public AllowedValuesRule(Set<String> allowed) {
        this.allowed = Collections.unmodifiableSet(new HashSet<>(allowed));
    }

    @Override
    public IssueKind kind() {
        return IssueKind.NOT_ALLOWED;
    }

    @Override
    public Optional<String> violation(Object value) {
        if (allowed.contains(value.toString())) {
            return Optional.empty();
        }
        // TreeSet solo para mostrar los valores ordenados en el mensaje.
        return Optional.of("'" + value + "' no está entre los valores permitidos " + new TreeSet<>(allowed));
    }
}
```

### `rules/PatternRule.java`

```java
package com.example.profiler.rules;

import com.example.profiler.model.IssueKind;
import java.util.Optional;
import java.util.regex.Pattern;

/** El valor completo debe encajar con una expresión regular (matches(), no find()). */
public final class PatternRule implements FieldRule {

    private final Pattern pattern; // se compila UNA vez al leer el esquema, no por registro

    public PatternRule(Pattern pattern) {
        this.pattern = pattern;
    }

    @Override
    public IssueKind kind() {
        return IssueKind.PATTERN_MISMATCH;
    }

    @Override
    public Optional<String> violation(Object value) {
        if (pattern.matcher(value.toString()).matches()) {
            return Optional.empty();
        }
        return Optional.of("'" + value + "' no cumple el patrón " + pattern.pattern());
    }
}
```

### `rules/MaxLengthRule.java`

```java
package com.example.profiler.rules;

import com.example.profiler.model.IssueKind;
import java.util.Optional;

public final class MaxLengthRule implements FieldRule {

    private final int maxLength;

    public MaxLengthRule(int maxLength) {
        this.maxLength = maxLength;
    }

    @Override
    public IssueKind kind() {
        return IssueKind.TOO_LONG;
    }

    @Override
    public Optional<String> violation(Object value) {
        int length = value.toString().length();
        if (length > maxLength) {
            return Optional.of("longitud " + length + " supera el máximo de " + maxLength);
        }
        return Optional.empty();
    }
}
```

### `rules/MaxScaleRule.java`

```java
package com.example.profiler.rules;

import com.example.profiler.model.IssueKind;
import java.math.BigDecimal;
import java.util.Optional;

/** Número máximo de decimales de un DECIMAL (típico en importes). El esquema solo la asigna a columnas DECIMAL. */
public final class MaxScaleRule implements FieldRule {

    private final int maxScale;

    public MaxScaleRule(int maxScale) {
        this.maxScale = maxScale;
    }

    @Override
    public IssueKind kind() {
        return IssueKind.EXCESS_SCALE;
    }

    @Override
    public Optional<String> violation(Object value) {
        BigDecimal number = (BigDecimal) value;
        // stripTrailingZeros: "10.500" tiene escala 3 pero solo 1 decimal significativo.
        int significantScale = number.stripTrailingZeros().scale();
        if (significantScale > maxScale) {
            return Optional.of(number.toPlainString() + " tiene " + significantScale
                    + " decimales; el máximo es " + maxScale);
        }
        return Optional.empty();
    }
}
```

### `rules/RecordRule.java`

```java
package com.example.profiler.rules;

import com.example.profiler.model.IssueKind;
import java.util.Optional;

/** Regla que mira varias columnas del mismo registro a la vez. */
public interface RecordRule {

    IssueKind kind();

    /** Texto para la columna del hallazgo, p. ej. "fecha_baja,fecha_alta". */
    String columnsLabel();

    /** @param typedValues valores tipados en orden del esquema; null donde estaba vacío o no se pudo convertir */
    Optional<String> violation(Object[] typedValues);
}
```

### `rules/CompareColumnsRule.java`

```java
package com.example.profiler.rules;

import com.example.profiler.model.ColumnType;
import com.example.profiler.model.IssueKind;
import java.util.Optional;

/** Exige una relación de orden entre dos columnas del mismo tipo, p. ej. fecha_baja >= fecha_alta. */
public final class CompareColumnsRule implements RecordRule {

    public enum Operator {
        LT("<"), LE("<="), GT(">"), GE(">=");

        private final String symbol;

        Operator(String symbol) {
            this.symbol = symbol;
        }

        public String symbol() {
            return symbol;
        }

        /** @return el operador, o null si el símbolo no existe */
        public static Operator fromSymbol(String text) {
            for (Operator operator : values()) {
                if (operator.symbol.equals(text)) {
                    return operator;
                }
            }
            return null;
        }

        boolean holds(int comparison) {
            switch (this) {
                case LT:
                    return comparison < 0;
                case LE:
                    return comparison <= 0;
                case GT:
                    return comparison > 0;
                default:
                    return comparison >= 0;
            }
        }
    }

    private final ColumnType type;
    private final int leftIndex;
    private final int rightIndex;
    private final String leftName;
    private final String rightName;
    private final Operator operator;

    public CompareColumnsRule(ColumnType type, int leftIndex, int rightIndex,
                              String leftName, String rightName, Operator operator) {
        this.type = type;
        this.leftIndex = leftIndex;
        this.rightIndex = rightIndex;
        this.leftName = leftName;
        this.rightName = rightName;
        this.operator = operator;
    }

    @Override
    public IssueKind kind() {
        return IssueKind.INCONSISTENT_FIELDS;
    }

    @Override
    public String columnsLabel() {
        return leftName + "," + rightName;
    }

    @Override
    public Optional<String> violation(Object[] typedValues) {
        Object left = typedValues[leftIndex];
        Object right = typedValues[rightIndex];
        if (left == null || right == null) {
            return Optional.empty(); // nada que comparar: el vacío o el formato ya se reportó en su etapa
        }
        if (operator.holds(type.compare(left, right))) {
            return Optional.empty();
        }
        return Optional.of("se esperaba " + leftName + " " + operator.symbol() + " " + rightName
                + " pero es " + left + " frente a " + right);
    }
}
```

## Paquete `schema`

### `schema/ColumnSpec.java`

```java
package com.example.profiler.schema;

import com.example.profiler.model.ColumnType;
import com.example.profiler.rules.FieldRule;
import java.util.List;

public record ColumnSpec(String name, ColumnType type, boolean required, boolean unique, List<FieldRule> rules) {

    public ColumnSpec {
        rules = List.copyOf(rules); // copia defensiva: el record queda realmente inmutable
    }
}
```

### `schema/Schema.java`

```java
package com.example.profiler.schema;

import com.example.profiler.rules.RecordRule;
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
```

### `schema/SchemaParser.java`

```java
package com.example.profiler.schema;

import com.example.profiler.model.ColumnType;
import com.example.profiler.model.ProfilerException;
import com.example.profiler.model.ValueFormatException;
import com.example.profiler.rules.AllowedValuesRule;
import com.example.profiler.rules.CompareColumnsRule;
import com.example.profiler.rules.FieldRule;
import com.example.profiler.rules.MaxLengthRule;
import com.example.profiler.rules.MaxScaleRule;
import com.example.profiler.rules.PatternRule;
import com.example.profiler.rules.RangeRule;
import com.example.profiler.rules.RecordRule;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

/**
 * Lee el archivo de esquema. Cualquier error aquí es FATAL (ProfilerException): si las reglas están mal
 * escritas, analizar los datos con ellas no tiene sentido.
 *
 * Formato de cada línea de columna:   nombre | TIPO | opcion opcion opcion=valor ...
 * Directiva entre columnas:           @compare columnaA <|<=|>|>= columnaB
 * Las opciones se separan por espacios, por lo que un 'pattern' no puede contener espacios.
 */
public final class SchemaParser {

    private record Directive(int lineNumber, String text) {
    }

    private SchemaParser() {
    }

    public static Schema parse(Path file) throws ProfilerException {
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ProfilerException("No se pudo leer el esquema " + file + ": " + e.getMessage(), e);
        }
        return parse(lines);
    }

    public static Schema parse(List<String> lines) throws ProfilerException {
        List<ColumnSpec> columns = new ArrayList<>();
        Map<String, Integer> indexByName = new HashMap<>();
        List<Directive> directives = new ArrayList<>();

        for (int i = 0; i < lines.size(); i++) {
            int lineNumber = i + 1;
            String line = lines.get(i).trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.startsWith("@")) {
                // Las directivas se resuelven al final, cuando ya existen todas las columnas.
                directives.add(new Directive(lineNumber, line));
                continue;
            }
            ColumnSpec column = parseColumn(line, lineNumber);
            String key = column.name().toLowerCase(Locale.ROOT);
            if (indexByName.containsKey(key)) {
                throw error(lineNumber, "columna repetida '" + column.name() + "'");
            }
            indexByName.put(key, columns.size());
            columns.add(column);
        }

        if (columns.isEmpty()) {
            throw new ProfilerException("El esquema no define ninguna columna");
        }

        List<RecordRule> recordRules = new ArrayList<>();
        for (Directive directive : directives) {
            recordRules.add(parseDirective(directive, columns, indexByName));
        }
        return new Schema(columns, recordRules);
    }

    private static ColumnSpec parseColumn(String line, int lineNumber) throws ProfilerException {
        // límite 3: el tercer trozo conserva cualquier '|' (útil dentro de una expresión regular)
        String[] parts = line.split("\\|", 3);
        if (parts.length < 2 || parts[0].trim().isEmpty()) {
            throw error(lineNumber, "se esperaba 'nombre | TIPO | opciones'");
        }
        String name = parts[0].trim();
        ColumnType type = parseType(parts[1].trim(), lineNumber);
        String options = parts.length == 3 ? parts[2].trim() : "";

        boolean required = false;
        boolean unique = false;
        Object min = null;
        Object max = null;
        List<FieldRule> rules = new ArrayList<>();

        if (!options.isEmpty()) {
            for (String option : options.split("\\s+")) {
                String key = option;
                String value = "";
                int equals = option.indexOf('=');
                if (equals >= 0) {
                    key = option.substring(0, equals);
                    value = option.substring(equals + 1);
                }
                boolean isFlag = key.equals("required") || key.equals("unique");
                if (!isFlag && value.isEmpty()) {
                    throw error(lineNumber, "la opción '" + key + "' necesita un valor (" + key + "=...)");
                }

                switch (key) {
                    case "required":
                        required = true;
                        break;
                    case "unique":
                        unique = true;
                        break;
                    case "min":
                        min = parseBound(type, key, value, lineNumber);
                        break;
                    case "max":
                        max = parseBound(type, key, value, lineNumber);
                        break;
                    case "max_length":
                        requireType(type, ColumnType.STRING, key, lineNumber);
                        rules.add(new MaxLengthRule(parseNonNegativeInt(key, value, lineNumber)));
                        break;
                    case "scale":
                        requireType(type, ColumnType.DECIMAL, key, lineNumber);
                        rules.add(new MaxScaleRule(parseNonNegativeInt(key, value, lineNumber)));
                        break;
                    case "allowed":
                        rules.add(new AllowedValuesRule(parseAllowed(value)));
                        break;
                    case "pattern":
                        rules.add(new PatternRule(compilePattern(value, lineNumber)));
                        break;
                    default:
                        throw error(lineNumber, "opción desconocida '" + key + "'");
                }
            }
        }

        if (min != null || max != null) {
            rules.add(new RangeRule(type, min, max));
        }
        return new ColumnSpec(name, type, required, unique, rules);
    }

    private static RecordRule parseDirective(Directive directive, List<ColumnSpec> columns,
                                             Map<String, Integer> indexByName) throws ProfilerException {
        int line = directive.lineNumber();
        String[] tokens = directive.text().split("\\s+");
        if (tokens.length != 4 || !tokens[0].equals("@compare")) {
            throw error(line, "directiva no reconocida; formato: @compare columnaA <|<=|>|>= columnaB");
        }
        Integer left = indexByName.get(tokens[1].toLowerCase(Locale.ROOT));
        Integer right = indexByName.get(tokens[3].toLowerCase(Locale.ROOT));
        if (left == null || right == null) {
            throw error(line, "@compare menciona una columna inexistente");
        }
        ColumnSpec leftColumn = columns.get(left);
        ColumnSpec rightColumn = columns.get(right);
        if (leftColumn.type() != rightColumn.type() || leftColumn.type() == ColumnType.STRING) {
            throw error(line, "@compare exige dos columnas del mismo tipo INTEGER, DECIMAL o DATE");
        }
        CompareColumnsRule.Operator operator = CompareColumnsRule.Operator.fromSymbol(tokens[2]);
        if (operator == null) {
            throw error(line, "operador desconocido '" + tokens[2] + "' (use <, <=, > o >=)");
        }
        return new CompareColumnsRule(leftColumn.type(), left, right,
                leftColumn.name(), rightColumn.name(), operator);
    }

    private static ColumnType parseType(String text, int line) throws ProfilerException {
        try {
            return ColumnType.valueOf(text.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw error(line, "tipo desconocido '" + text + "' (use STRING, INTEGER, DECIMAL o DATE)");
        }
    }

    private static Object parseBound(ColumnType type, String key, String value, int line) throws ProfilerException {
        if (type == ColumnType.STRING) {
            throw error(line, "'" + key + "' solo aplica a columnas INTEGER, DECIMAL o DATE");
        }
        try {
            return type.parse(value);
        } catch (ValueFormatException e) {
            throw error(line, "valor inválido para '" + key + "': " + e.getMessage());
        }
    }

    private static void requireType(ColumnType actual, ColumnType expected, String option, int line)
            throws ProfilerException {
        if (actual != expected) {
            throw error(line, "la opción '" + option + "' solo aplica a columnas " + expected);
        }
    }

    private static int parseNonNegativeInt(String key, String value, int line) throws ProfilerException {
        int number;
        try {
            number = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw error(line, "'" + key + "' requiere un entero, recibió '" + value + "'");
        }
        if (number < 0) {
            throw error(line, "'" + key + "' no puede ser negativo");
        }
        return number;
    }

    private static Set<String> parseAllowed(String value) {
        // Referencias a método (String::trim, HashSet::new): se pasa el nombre del método como valor.
        Set<String> allowed = Arrays.stream(value.split(","))
                .map(String::trim)
                .collect(Collectors.toCollection(HashSet::new));
        allowed.remove(""); // por si hubo comas dobles o final
        return allowed;
    }

    private static Pattern compilePattern(String value, int line) throws ProfilerException {
        try {
            return Pattern.compile(value);
        } catch (PatternSyntaxException e) {
            throw error(line, "expresión regular inválida: " + e.getDescription());
        }
    }

    private static ProfilerException error(int line, String message) {
        return new ProfilerException("Esquema, línea " + line + ": " + message);
    }
}
```

## Paquete `pipeline`

### `pipeline/RecordStage.java`

```java
package com.example.profiler.pipeline;

/**
 * Una etapa de la tubería. Recibe el contexto de UN registro, lo enriquece (valores tipados, hallazgos)
 * y puede pedir que se detenga el recorrido con context.stop().
 */
public interface RecordStage {

    void process(RecordContext context);
}
```

### `pipeline/RecordContext.java`

```java
package com.example.profiler.pipeline;

import com.example.profiler.model.Issue;
import com.example.profiler.model.IssueKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Estado de UN registro mientras atraviesa las etapas: lo que cada etapa produce, la siguiente lo consume.
 * Es mutable a propósito: crear un objeto nuevo por etapa para millones de filas sería puro coste.
 * Se crea y se descarta por registro, así que la mutabilidad no se comparte entre registros.
 */
public final class RecordContext {

    private final long lineNumber;
    private final String line;
    private final List<Issue> issues = new ArrayList<>();
    private String[] rawValues = new String[0];   // en orden del esquema, ya recortados; "" si vacío
    private Object[] typedValues = new Object[0]; // null si estaba vacío o no se pudo convertir
    private boolean stopped;

    public RecordContext(long lineNumber, String line) {
        this.lineNumber = lineNumber;
        this.line = line;
    }

    public long lineNumber() {
        return lineNumber;
    }

    public String line() {
        return line;
    }

    public void setRawValues(String[] values) {
        this.rawValues = values;
        this.typedValues = new Object[values.length];
    }

    public String[] rawValues() {
        return rawValues;
    }

    public String raw(int schemaIndex) {
        return rawValues[schemaIndex];
    }

    public Object typed(int schemaIndex) {
        return typedValues[schemaIndex];
    }

    public void setTyped(int schemaIndex, Object value) {
        typedValues[schemaIndex] = value;
    }

    /** Se expone el array para las reglas entre columnas; ninguna debe modificarlo. */
    public Object[] typedValues() {
        return typedValues;
    }

    /** @param column null si el problema afecta a la fila completa */
    public void addIssue(String column, IssueKind kind, String message) {
        issues.add(new Issue(lineNumber, column, kind, message));
    }

    public List<Issue> issues() {
        return Collections.unmodifiableList(issues);
    }

    public boolean hasIssues() {
        return !issues.isEmpty();
    }

    public void stop() {
        stopped = true;
    }

    public boolean isStopped() {
        return stopped;
    }
}
```

### `pipeline/HeaderMapping.java`

```java
package com.example.profiler.pipeline;

import com.example.profiler.model.ProfilerException;
import com.example.profiler.schema.Schema;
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
```

### `pipeline/StructureStage.java`

```java
package com.example.profiler.pipeline;

import com.example.profiler.csv.CsvLineParser;
import com.example.profiler.csv.MalformedCsvException;
import com.example.profiler.model.IssueKind;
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
```

### `pipeline/ConversionStage.java`

```java
package com.example.profiler.pipeline;

import com.example.profiler.model.IssueKind;
import com.example.profiler.model.ValueFormatException;
import com.example.profiler.schema.ColumnSpec;
import com.example.profiler.schema.Schema;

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
```

### `pipeline/RuleStage.java`

```java
package com.example.profiler.pipeline;

import com.example.profiler.rules.FieldRule;
import com.example.profiler.rules.RecordRule;
import com.example.profiler.schema.ColumnSpec;
import com.example.profiler.schema.Schema;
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
```

### `pipeline/UniquenessStage.java`

```java
package com.example.profiler.pipeline;

import com.example.profiler.model.IssueKind;
import com.example.profiler.schema.Schema;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Etapa 4 (CON ESTADO): duplicidad. Es la única etapa cuyo resultado para un registro depende de los
 * registros anteriores. Memoria: O(filas distintas) + O(claves distintas por columna única).
 */
public final class UniquenessStage implements RecordStage {

    private final Schema schema;

    // Fila completa -> línea de su primera aparición. List<String> funciona como clave porque List define
    // equals/hashCode por contenido; un String[] NO (compara identidad) y rompería el HashMap.
    private final Map<List<String>, Long> firstLineByRow = new HashMap<>();

    // Índice de columna única -> (valor -> línea de su primera aparición)
    private final Map<Integer, Map<String, Long>> firstLineByKey = new HashMap<>();

    public UniquenessStage(Schema schema) {
        this.schema = schema;
        for (int i = 0; i < schema.size(); i++) {
            if (schema.column(i).unique()) {
                firstLineByKey.put(i, new HashMap<>());
            }
        }
    }

    @Override
    public void process(RecordContext context) {
        // copyOf: la clave debe ser inmutable; si el array original cambiara, la clave se corrompería
        List<String> row = List.copyOf(Arrays.asList(context.rawValues()));

        Long previousRowLine = firstLineByRow.putIfAbsent(row, context.lineNumber());
        if (previousRowLine != null) {
            context.addIssue(null, IssueKind.DUPLICATE_ROW, "idéntica a la línea " + previousRowLine);
            return; // una fila repetida repite también sus claves: una causa, un solo hallazgo
        }

        for (Map.Entry<Integer, Map<String, Long>> entry : firstLineByKey.entrySet()) {
            int column = entry.getKey();
            String value = context.raw(column);
            if (value.isEmpty()) {
                continue; // los vacíos no cuentan como duplicados entre sí (criterio SQL: NULL <> NULL)
            }
            Long previousLine = entry.getValue().putIfAbsent(value, context.lineNumber());
            if (previousLine != null) {
                context.addIssue(schema.column(column).name(), IssueKind.DUPLICATE_KEY,
                        "'" + value + "' ya apareció en la línea " + previousLine);
            }
        }
    }
}
```

### `pipeline/ColumnProfile.java`

```java
package com.example.profiler.pipeline;

import com.example.profiler.model.ColumnType;
import com.example.profiler.schema.ColumnSpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * Estadísticas de una columna, calculadas en una sola pasada. Describe los datos TAL COMO SON: un saldo de -50
 * (válido como número, inválido para el negocio) sí entra en el mínimo; así el perfil revela el problema.
 */
public final class ColumnProfile {

    /** Tope de memoria para contar distintos: más allá, el conteo pasa a ser "al menos N". */
    private static final int MAX_TRACKED_DISTINCT = 10_000;

    private final ColumnSpec spec;
    private final Set<String> distinctValues = new HashSet<>();
    private boolean distinctSaturated;
    private long nullCount;
    private long invalidCount;
    private long typedCount;
    private Object min;
    private Object max;
    private BigDecimal sum = BigDecimal.ZERO;

    public ColumnProfile(ColumnSpec spec) {
        this.spec = spec;
    }

    /**
     * @param raw   texto recortado ("" si vacío)
     * @param typed valor convertido, o null si estaba vacío o no se pudo convertir
     */
    public void record(String raw, Object typed) {
        if (raw.isEmpty()) {
            nullCount++;
            return;
        }
        trackDistinct(raw);
        if (typed == null) {
            invalidCount++;
            return;
        }
        typedCount++;

        ColumnType type = spec.type();
        if (type != ColumnType.STRING) {
            if (min == null || type.compare(typed, min) < 0) {
                min = typed;
            }
            if (max == null || type.compare(typed, max) > 0) {
                max = typed;
            }
        }
        if (type.isNumeric()) {
            sum = sum.add(toBigDecimal(typed));
        }
    }

    private void trackDistinct(String raw) {
        if (distinctValues.size() < MAX_TRACKED_DISTINCT) {
            distinctValues.add(raw);
        } else if (!distinctValues.contains(raw)) {
            distinctSaturated = true; // hay al menos un valor distinto que ya no podemos contar
        }
    }

    private static BigDecimal toBigDecimal(Object number) {
        if (number instanceof BigDecimal) {
            return (BigDecimal) number;
        }
        return BigDecimal.valueOf(((Long) number).longValue());
    }

    public String name() {
        return spec.name();
    }

    public ColumnType type() {
        return spec.type();
    }

    public long nullCount() {
        return nullCount;
    }

    public long invalidCount() {
        return invalidCount;
    }

    public int distinctCount() {
        return distinctValues.size();
    }

    public boolean isDistinctSaturated() {
        return distinctSaturated;
    }

    public Optional<Object> min() {
        return Optional.ofNullable(min);
    }

    public Optional<Object> max() {
        return Optional.ofNullable(max);
    }

    /**
     * Media de los valores numéricos. divide() EXIGE escala y modo de redondeo: sin ellos, 1/3 lanzaría
     * ArithmeticException (expansión decimal no terminante).
     */
    public Optional<BigDecimal> mean() {
        if (!spec.type().isNumeric() || typedCount == 0) {
            return Optional.empty();
        }
        return Optional.of(sum.divide(BigDecimal.valueOf(typedCount), 4, RoundingMode.HALF_UP));
    }
}
```

### `pipeline/ProfileStage.java`

```java
package com.example.profiler.pipeline;

import com.example.profiler.schema.Schema;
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
```

### `pipeline/IssueLog.java`

```java
package com.example.profiler.pipeline;

import com.example.profiler.model.Issue;
import com.example.profiler.model.IssueCategory;
import com.example.profiler.model.IssueKind;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Acumula hallazgos con memoria ACOTADA: cuenta todos, pero solo guarda unas pocas muestras por tipo.
 * Un archivo con 10 millones de filas malas no puede costar 10 millones de objetos Issue en el heap.
 */
public final class IssueLog {

    private final int maxSamplesPerKind;
    private final Map<IssueKind, Long> counts = new EnumMap<>(IssueKind.class);
    private final Map<IssueKind, List<Issue>> samples = new EnumMap<>(IssueKind.class);
    private long total;

    public IssueLog(int maxSamplesPerKind) {
        this.maxSamplesPerKind = maxSamplesPerKind;
    }

    public void add(Issue issue) {
        total++;
        counts.merge(issue.kind(), 1L, Long::sum);

        List<Issue> kept = samples.get(issue.kind());
        if (kept == null) {
            kept = new ArrayList<>();
            samples.put(issue.kind(), kept);
        }
        if (kept.size() < maxSamplesPerKind) {
            kept.add(issue);
        }
    }

    public long total() {
        return total;
    }

    public long countOf(IssueKind kind) {
        return counts.getOrDefault(kind, 0L);
    }

    public Map<IssueCategory, Long> countsByCategory() {
        Map<IssueCategory, Long> result = new EnumMap<>(IssueCategory.class);
        for (Map.Entry<IssueKind, Long> entry : counts.entrySet()) {
            result.merge(entry.getKey().category(), entry.getValue(), Long::sum);
        }
        return result;
    }

    /** Tipos de hallazgo de más a menos frecuente (empates en orden de declaración, porque sorted() es estable). */
    public List<Map.Entry<IssueKind, Long>> kindsByFrequency() {
        return counts.entrySet().stream()
                .sorted(Map.Entry.<IssueKind, Long>comparingByValue().reversed())
                .toList();
    }

    public List<Issue> samplesOf(IssueKind kind) {
        List<Issue> kept = samples.get(kind);
        return kept == null ? List.of() : Collections.unmodifiableList(kept);
    }
}
```

### `pipeline/ProfileResult.java`

```java
package com.example.profiler.pipeline;

import java.nio.file.Path;
import java.util.List;

/** Resultado completo del análisis, listo para presentar. */
public record ProfileResult(Path file,
                            long recordCount,
                            long blankLineCount,
                            long invalidRecordCount,
                            List<String> ignoredColumns,
                            IssueLog issues,
                            List<ColumnProfile> columns) {

    public long validRecordCount() {
        return recordCount - invalidRecordCount;
    }
}
```

### `pipeline/CsvProfiler.java`

```java
package com.example.profiler.pipeline;

import com.example.profiler.csv.CsvLineParser;
import com.example.profiler.csv.MalformedCsvException;
import com.example.profiler.model.Issue;
import com.example.profiler.model.ProfilerException;
import com.example.profiler.schema.Schema;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Stream;

/** Lee el archivo línea a línea y hace pasar cada registro por la tubería de etapas. */
public final class CsvProfiler {

    private static final String UTF8_BOM = "\uFEFF";

    private final Schema schema;
    private final char delimiter;
    private final int maxSamplesPerKind;

    public CsvProfiler(Schema schema, char delimiter, int maxSamplesPerKind) {
        this.schema = schema;
        this.delimiter = delimiter;
        this.maxSamplesPerKind = maxSamplesPerKind;
    }

    public ProfileResult profile(Path csvFile) throws ProfilerException {
        IssueLog issueLog = new IssueLog(maxSamplesPerKind);
        long recordCount = 0;
        long blankLines = 0;
        long invalidRecords = 0;

        // Files.lines devuelve un Stream PEREZOSO que mantiene el archivo abierto: hay que cerrarlo
        // (try-with-resources). Se recorre con un Iterator para poder lanzar excepciones comprobadas.
        try (Stream<String> lines = Files.lines(csvFile, StandardCharsets.UTF_8)) {
            Iterator<String> iterator = lines.iterator();
            if (!iterator.hasNext()) {
                throw new ProfilerException("El archivo está vacío: " + csvFile);
            }

            HeaderMapping mapping = readHeader(iterator.next());
            ProfileStage profileStage = new ProfileStage(schema);
            List<RecordStage> stages = List.of(
                    new StructureStage(delimiter, mapping),
                    new ConversionStage(schema),
                    new RuleStage(schema),
                    new UniquenessStage(schema),
                    profileStage);

            long lineNumber = 1; // la cabecera fue la línea 1
            while (iterator.hasNext()) {
                String line = iterator.next();
                lineNumber++;

                if (line.isBlank()) {
                    blankLines++;
                    continue;
                }
                recordCount++;

                RecordContext context = new RecordContext(lineNumber, line);
                for (RecordStage stage : stages) {
                    stage.process(context);
                    if (context.isStopped()) {
                        break;
                    }
                }

                if (context.hasIssues()) {
                    invalidRecords++;
                    for (Issue issue : context.issues()) {
                        issueLog.add(issue);
                    }
                }
            }

            return new ProfileResult(csvFile, recordCount, blankLines, invalidRecords,
                    mapping.ignoredColumns(), issueLog, profileStage.profiles());

        } catch (UncheckedIOException e) {
            // Un byte que no es UTF-8 válido explota DURANTE la iteración, no al abrir el archivo.
            throw new ProfilerException("Error leyendo " + csvFile + " (¿no es UTF-8?): "
                    + e.getCause().getMessage(), e.getCause());
        } catch (IOException e) {
            throw new ProfilerException("No se pudo abrir " + csvFile + ": " + e.getMessage(), e);
        }
    }

    private HeaderMapping readHeader(String headerLine) throws ProfilerException {
        // Files.lines no elimina el BOM: sin esto, la primera columna se llamaría "\uFEFFid".
        String cleaned = headerLine.startsWith(UTF8_BOM) ? headerLine.substring(1) : headerLine;
        try {
            return HeaderMapping.resolve(CsvLineParser.parse(cleaned, delimiter), schema);
        } catch (MalformedCsvException e) {
            throw new ProfilerException("Cabecera mal formada: " + e.getMessage(), e);
        }
    }
}
```

## Paquete `report`

### `report/ReportRenderer.java`

```java
package com.example.profiler.report;

import com.example.profiler.model.Issue;
import com.example.profiler.model.IssueCategory;
import com.example.profiler.model.IssueKind;
import com.example.profiler.pipeline.ColumnProfile;
import com.example.profiler.pipeline.IssueLog;
import com.example.profiler.pipeline.ProfileResult;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Convierte un ProfileResult en texto. Función pura: no imprime ni toca archivos, se puede probar sola. */
public final class ReportRenderer {

    private ReportRenderer() {
    }

    public static String render(ProfileResult result) {
        StringBuilder out = new StringBuilder();
        out.append("PERFIL DE CALIDAD DE DATOS\n");
        out.append("Archivo: ").append(result.file()).append("\n\n");
        appendSummary(out, result);
        appendByCategory(out, result.issues());
        appendByKind(out, result.issues());
        appendSamples(out, result.issues());
        appendColumns(out, result.columns());
        return out.toString();
    }

    private static void appendSummary(StringBuilder out, ProfileResult r) {
        out.append("RESUMEN\n");
        summaryLine(out, "Registros leídos:", String.valueOf(r.recordCount()));
        summaryLine(out, "Registros válidos:",
                r.validRecordCount() + " (" + percent(r.validRecordCount(), r.recordCount()) + ")");
        summaryLine(out, "Registros con problemas:",
                r.invalidRecordCount() + " (" + percent(r.invalidRecordCount(), r.recordCount()) + ")");
        summaryLine(out, "Líneas en blanco omitidas:", String.valueOf(r.blankLineCount()));
        summaryLine(out, "Problemas detectados:", String.valueOf(r.issues().total()));
        if (!r.ignoredColumns().isEmpty()) {
            summaryLine(out, "Columnas ignoradas:", String.join(", ", r.ignoredColumns()));
        }
        out.append('\n');
    }

    private static void summaryLine(StringBuilder out, String label, String value) {
        out.append(String.format("  %-27s %s\n", label, value));
    }

    private static void appendByCategory(StringBuilder out, IssueLog log) {
        out.append("PROBLEMAS POR CATEGORÍA\n");
        Map<IssueCategory, Long> byCategory = log.countsByCategory();
        for (IssueCategory category : IssueCategory.values()) {
            out.append(String.format("  %-14s %d\n", category.label(), byCategory.getOrDefault(category, 0L)));
        }
        out.append('\n');
    }

    private static void appendByKind(StringBuilder out, IssueLog log) {
        out.append("PROBLEMAS POR TIPO\n");
        if (log.total() == 0) {
            out.append("  (ninguno)\n");
        }
        for (Map.Entry<IssueKind, Long> entry : log.kindsByFrequency()) {
            IssueKind kind = entry.getKey();
            out.append(String.format("  %-30s %-14s %d\n",
                    kind.label(), "[" + kind.category().label() + "]", entry.getValue()));
        }
        out.append('\n');
    }

    private static void appendSamples(StringBuilder out, IssueLog log) {
        out.append("EJEMPLOS\n");
        for (IssueKind kind : IssueKind.values()) {
            List<Issue> samples = log.samplesOf(kind);
            if (samples.isEmpty()) {
                continue;
            }
            out.append("  ").append(kind.label()).append(" (").append(log.countOf(kind)).append(")\n");
            for (Issue issue : samples) {
                out.append("    - ").append(issue.describe()).append('\n');
            }
            long hidden = log.countOf(kind) - samples.size();
            if (hidden > 0) {
                out.append("    ... y ").append(hidden).append(" más\n");
            }
        }
        out.append('\n');
    }

    private static void appendColumns(StringBuilder out, List<ColumnProfile> columns) {
        out.append("PERFIL DE COLUMNAS\n");
        out.append(String.format("  %-14s %-8s %7s %9s %9s %12s %12s %12s\n",
                "columna", "tipo", "nulos", "inválidos", "distintos", "mínimo", "máximo", "media"));
        for (ColumnProfile column : columns) {
            String distinct = column.distinctCount() + (column.isDistinctSaturated() ? "+" : "");
            out.append(String.format("  %-14.14s %-8s %7d %9d %9s %12s %12s %12s\n",
                    column.name(), column.type(), column.nullCount(), column.invalidCount(), distinct,
                    column.min().map(ReportRenderer::display).orElse("-"),
                    column.max().map(ReportRenderer::display).orElse("-"),
                    column.mean().map(ReportRenderer::display).orElse("-")));
        }
    }

    private static String display(Object value) {
        // toPlainString evita que 1E+3 salga en notación científica en el informe
        return value instanceof BigDecimal ? ((BigDecimal) value).toPlainString() : value.toString();
    }

    private static String percent(long part, long whole) {
        if (whole == 0) {
            return "0.0%";
        }
        // Locale.ROOT: fuerza el punto decimal sin importar la configuración regional de la máquina
        return String.format(Locale.ROOT, "%.1f%%", 100.0 * part / whole);
    }
}
```

## `Main.java`

```java
package com.example.profiler;

import com.example.profiler.model.ProfilerException;
import com.example.profiler.pipeline.CsvProfiler;
import com.example.profiler.pipeline.ProfileResult;
import com.example.profiler.report.ReportRenderer;
import com.example.profiler.schema.Schema;
import com.example.profiler.schema.SchemaParser;
import java.nio.file.Path;

/** Punto de entrada. Solo cablea piezas y traduce resultados y errores a códigos de salida. */
public final class Main {

    private static final int EXIT_OK = 0;
    private static final int EXIT_ISSUES_FOUND = 1;
    private static final int EXIT_FATAL = 2;

    private Main() {
    }

    public static void main(String[] args) {
        System.exit(run(args));
    }

    static int run(String[] args) {
        if (args.length < 2) {
            System.err.println("Uso: Main <datos.csv> <esquema.txt> [--delimiter <c|tab>] [--samples <n>]");
            return EXIT_FATAL;
        }

        Path csvFile = Path.of(args[0]);
        Path schemaFile = Path.of(args[1]);
        char delimiter = ',';
        int samples = 3;

        try {
            for (int i = 2; i < args.length; i++) {
                boolean hasValue = i + 1 < args.length;
                if (args[i].equals("--delimiter") && hasValue) {
                    i++;
                    delimiter = parseDelimiter(args[i]);
                } else if (args[i].equals("--samples") && hasValue) {
                    i++;
                    samples = Math.max(0, Integer.parseInt(args[i]));
                } else {
                    throw new ProfilerException("Argumento no reconocido o sin valor: " + args[i]);
                }
            }

            Schema schema = SchemaParser.parse(schemaFile);
            ProfileResult result = new CsvProfiler(schema, delimiter, samples).profile(csvFile);
            System.out.print(ReportRenderer.render(result));
            return result.issues().total() == 0 ? EXIT_OK : EXIT_ISSUES_FOUND;

        } catch (ProfilerException e) {
            System.err.println("ERROR: " + e.getMessage());
            return EXIT_FATAL;
        } catch (NumberFormatException e) {
            System.err.println("ERROR: --samples requiere un número entero");
            return EXIT_FATAL;
        }
    }

    private static char parseDelimiter(String text) throws ProfilerException {
        if (text.equals("tab")) {
            return '\t';
        }
        if (text.length() != 1 || text.charAt(0) == '"') {
            throw new ProfilerException(
                    "El delimitador debe ser un único carácter distinto de comillas (o la palabra 'tab'): " + text);
        }
        return text.charAt(0);
    }
}
```

## Salida esperada (fragmento orientativo)

Con los archivos de ejemplo, los números que debes obtener son estos. El espaciado exacto puede variar ligeramente.

```
RESUMEN
  Registros leídos:           13
  Registros válidos:          3 (23.1%)
  Registros con problemas:    10 (76.9%)
  Líneas en blanco omitidas:  1
  Problemas detectados:       14
  Columnas ignoradas:         notas

PROBLEMAS POR CATEGORÍA
  Formato        5
  Completitud    1
  Negocio        6
  Duplicidad     2
...
EJEMPLOS
  Fila mal formada (2)
    - línea 10: se esperaban 8 columnas y hay 4
    - línea 12: texto inesperado tras las comillas de cierre (columna 2)
...
PERFIL DE COLUMNAS
  columna        tipo       nulos inválidos distintos       mínimo       máximo        media
  id             INTEGER        0         1         9            1           11       4.8000
  saldo          DECIMAL        0         0        10          -50     99999.99    9365.1808
```

---

# 6. Recorrido por el código

## Flujo de la operación principal

`Main` lee los argumentos y construye el `Schema` con `SchemaParser`. Luego crea un `CsvProfiler` y llama a `profile(...)`.

1. **Abre el archivo y lee la cabecera.** `Files.lines` entrega un `Stream<String>` perezoso. `CsvProfiler` lo recorre con un `Iterator`. La primera línea va a `readHeader`: se quita el BOM, se parsea y `HeaderMapping.resolve` construye el mapa columna del esquema → posición en el archivo. Si falta una columna del esquema o hay nombres repetidos, se lanza `ProfilerException` y todo termina. Ese es el límite entre error **fatal** y error **de fila**.

2. **Cada línea posterior** se cuenta, se descarta si está en blanco y se envuelve en un `RecordContext`. Ese objeto lleva el número de línea, el texto, los valores en bruto, los tipados y la lista de hallazgos. Las etapas se ejecutan en orden y el bucle se corta si alguna llama a `context.stop()`.

3. **`StructureStage`** parsea la línea con `CsvLineParser`. Si hay comillas sin cerrar o el número de campos no coincide con la cabecera, registra `MALFORMED_ROW` y detiene el recorrido. Sin una fila bien formada, preguntar por tipos o duplicados carece de sentido. Si todo va bien, copia los valores **recortados** en el *orden del esquema*. A partir de aquí ninguna etapa vuelve a pensar en el orden de columnas del archivo.

4. **`ConversionStage`** recorre las columnas. Un vacío en una columna obligatoria es `EMPTY_REQUIRED`; un vacío opcional queda como `null`, que es legítimo. Si hay texto, `ColumnType.parse` lo convierte; si falla lanza `ValueFormatException`, que se captura en el acto y se transforma en un `TYPE_MISMATCH`. No se detiene: la columna siguiente se sigue procesando.

5. **`RuleStage`** aplica primero las reglas de cada columna y luego las que cruzan columnas. Salta los valores `null`. Eso evita preguntar si `abc` supera un máximo y deja claro que una fecha mal formada no genera además un falso «fecha_baja anterior a fecha_alta».

6. **`UniquenessStage`** consulta y actualiza dos `HashMap`. Primero comprueba si la fila entera ya existe; si sí, registra `DUPLICATE_ROW` y no mira las claves. Si no, revisa cada columna `unique` y registra `DUPLICATE_KEY` cuando el valor ya había aparecido. `putIfAbsent` hace en una sola operación «insertar si es nuevo, dime quién estaba».

7. **`ProfileStage`** alimenta las estadísticas por columna. Luego `CsvProfiler` vuelca los hallazgos del registro al `IssueLog`, que cuenta todos pero solo conserva unas pocas muestras por tipo.

8. Al terminar el archivo se arma el `ProfileResult`. `ReportRenderer` lo convierte en texto y `Main` lo imprime y decide el código de salida.

## Ejemplo: la línea 4

`3,"Marta, la Grande",marta@mail,2023-02-30,,200.999,ACTIVO,`

- La estructura es válida: el parser trata `"Marta, la Grande"` como un solo campo y hay 8 columnas (la última vacía, por la coma final).
- En la conversión, `2023-02-30` falla (`LocalDate.parse` es estricto) y genera `TYPE_MISMATCH`. `fecha_alta` queda `null`.
- En las reglas, el email no encaja con el patrón (`PATTERN_MISMATCH`), el saldo tiene 3 decimales (`EXCESS_SCALE`) y la regla `fecha_baja >= fecha_alta` se salta porque no hay nada que comparar.
- Resultado: **tres problemas en un registro**, cada uno con su columna y categoría.

## Decisiones fáciles de pasar por alto

- **`Files.lines` + `UncheckedIOException`.** La decodificación UTF-8 ocurre mientras iteras, no al abrir. Un byte inválido en la línea 5 000 000 lanza la excepción en `hasNext()`/`next()`, y por eso el `catch` está fuera del bucle.
- **Orden del esquema, no del archivo.** `HeaderMapping` traduce una sola vez. Es el motivo de que el orden de columnas del CSV no importe.
- **Claves de `HashMap` como `List<String>`.** Un `String[]` usaría igualdad por identidad, así que dos filas idénticas no coincidirían. `List` compara por contenido.
- **`BigDecimal.divide` con escala.** `sum.divide(n, 4, RoundingMode.HALF_UP)` evita la `ArithmeticException` de los cocientes no terminantes (1/3).
- **`stripTrailingZeros()` en la regla de decimales.** `10.500` tiene escala 3 pero solo un decimal significativo; sin esto se acusaría de «demasiados decimales» a valores correctos.
- **Muestras acotadas** en `IssueLog` y **tope de distintos** en `ColumnProfile`: el uso de memoria no crece con el número de errores.
- **La mutabilidad de `RecordContext`** es deliberada y local a un registro.
- **`typedValues()` expone el array interno.** Es un atajo pragmático: las reglas entre columnas necesitan leer varias posiciones y copiar el array por registro no compensa.

---

# 7. Decisiones técnicas y alternativas

## Decisión 1: tubería de etapas con contexto mutable

**Problema.** Aplicar a cada registro verificaciones de naturaleza distinta (sintaxis, tipos, negocio, duplicidad, estadísticas) con un orden y unas condiciones de corte claras.

**Solución.** Una interfaz `RecordStage` y un `RecordContext` que viaja por la lista de etapas. Dos etapas guardan estado entre registros (`UniquenessStage`, `ProfileStage`) y las demás son puras.

**Por qué.** Cada etapa responde a una pregunta. El orden es explícito en un solo lugar (`List.of(...)`) y el corte con `stop()` es la forma de decir «sin estructura, no hay nada más que mirar». Probar `RuleStage` solo exige construir un contexto.

**Alternativas.**
- *Un método gigante con `if` anidados.* Menos clases y lectura lineal, pero mezcla responsabilidades y el control de flujo se vuelve ilegible al crecer.
- *Etapas puras que devuelven contextos nuevos (estilo funcional).* Más seguras frente a efectos laterales, pero crear objetos por etapa y registro multiplica la presión sobre el recolector de basura.
- *Una cadena con `Stream.map/filter`.* Elegante, pero la acumulación de hallazgos (varios por fila) y el estado entre registros encajan mal.

**Cuándo cambiarla.** Si necesitas paralelizar, las etapas con estado serían el cuello de botella y habría que particionar o sincronizar. Si el pipeline fuera de solo dos pasos, la interfaz sobraría. Coste: O(1) por etapa y registro más lo que cada etapa haga (O(columnas)).

## Decisión 2: `Files.lines` + `Iterator`, no `forEach` ni `readAllLines`

**Problema.** Leer archivos grandes sin cargar todo y, a la vez, poder lanzar excepciones comprobadas y tratar la cabecera aparte.

**Solución.** Un `Stream<String>` perezoso con try-with-resources, recorrido con un `Iterator`. Se usa el stream como fuente perezosa, no como cadena de operaciones.

**Por qué.** Memoria O(1) respecto a las filas. Con `forEach` la cabecera no se puede separar de forma limpia y un `Consumer` no puede lanzar `ProfilerException` (comprobada), lo que obligaría a envolverla en una excepción sin comprobar.

**Alternativas.**
- *`Files.readAllLines`:* cómodo, O(archivo) en memoria. Perfecto para el esquema, inviable para los datos.
- *`BufferedReader.readLine()`:* misma memoria constante y control total; el `Stream` aporta poco aquí. Es una alternativa totalmente defendible.
- *`FileChannel` + `ByteBuffer`:* máximo rendimiento y control, a costa de gestionar tú la decodificación y los saltos de línea. Solo merece la pena con perfiles de rendimiento que lo exijan.

**Cuándo cambiarla.** Para ficheros que superen lo que un hilo puede procesar, hay que particionar por rangos de bytes, y ahí NIO de bajo nivel sí compensa. Coste: O(n) tiempo, O(1) memoria para la lectura.

## Decisión 3: los problemas de fila son datos (`Issue`), no excepciones

**Problema.** El 30 % de las filas pueden ser inválidas; no pueden costar un `throw` por problema ni abortar el análisis.

**Solución.** Dos niveles. Fatal = `ProfilerException` (comprobada, aborta). Por registro = `Issue` (valor ordinario), con las excepciones `ValueFormatException` y `MalformedCsvException` usadas únicamente en la **frontera de parseo** y capturadas de inmediato.

**Por qué.** Un `Issue` se acumula, se cuenta y se resume. Una excepción interrumpe el flujo y tiene un coste (construir la traza de pila) que, repetido millones de veces, se nota. Las excepciones tienen sentido donde el JDK ya las usa (`Long.parseLong`), pero no deben viajar entre etapas.

**Alternativas.**
- *Dejar que la excepción se propague y capturarla en `CsvProfiler`:* simple, pero solo se obtiene un error por fila (vuelve el fail-fast).
- *Validar sin excepciones (comprobar con una expresión regular antes de convertir):* evita el coste, pero duplicas la gramática de cada tipo.
- *Un tipo `Result<T>`/`Either`:* explícito, pero sin soporte nativo en Java queda verboso.

**Cuándo cambiarla.** Si el perfilado de rendimiento muestra que construir excepciones es el cuello de botella, la validación previa sin excepciones compensa. Coste: constante por valor; el coste de crear una traza lo evita la validación previa.

## Decisión 4: detección de duplicados con `HashMap<List<String>, Long>`

**Problema.** Detectar filas y claves repetidas en una sola pasada, indicando además *dónde* apareció la primera.

**Solución.** Un `HashMap` de «fila → primera línea» y otro por columna única de «valor → primera línea». Comparación sobre texto recortado y sensible a mayúsculas.

**Por qué.** `putIfAbsent` da inserción y detección en O(1) de media. Guardar la primera línea permite mensajes útiles («idéntica a la línea 3»).

**Alternativas.**
- *Huella SHA-256 por fila:* 32 bytes por fila con colisiones despreciables, pero pierdes la comparación exacta y dependes de la calidad del hash.
- *Ordenación externa + comparar vecinos:* memoria acotada, pero requiere dos pasadas y archivos temporales (complejidad real).
- *Filtro de Bloom:* memoria diminuta, pero con falsos positivos: sirve de pre-filtro, no de veredicto.
- *Comparar tipado en lugar de textual* (`1` = `01`, `ACTIVO` = `activo`): detecta más duplicados semánticos, a costa de mezclar la regla de duplicidad con las de formato.

**Cuándo cambiarla.** Cuando el número de filas distintas no quepa en heap: hash de 128 bits o estrategia externa. Coste: O(1) de media por fila; memoria O(filas distintas × tamaño de la fila).

---

# 8. Limitaciones y posibles mejoras

**Si aumentara la cantidad de datos.**
- La lectura escala, pero `UniquenessStage` guarda todas las filas y claves distintas. Con cientos de millones de filas, el heap se agota. Habría que pasar a huellas hash, ordenación externa o dividir el archivo por rangos de clave.
- `ColumnProfile` limita sus distintos a 10 000. Para columnas de alta cardinalidad el conteo es «al menos N»; un contador probabilístico (HyperLogLog) daría una estimación sin memoria lineal.

**Si creciera el número de usuarios o de ejecuciones.** Es una herramienta de lote de un solo hilo. Para varios archivos a la vez bastaría ejecutar procesos independientes. Paralelizar un único archivo exigiría repartir líneas y fusionar los estados de las etapas con memoria (duplicados, perfiles): trabajo no trivial.

**Si aparecieran nuevos requisitos.**
- *Campos entrecomillados con saltos de línea:* el diseño lee línea a línea, por lo que no los soporta. Habría que reescribir el lector como máquina de estados sobre caracteres, y se pierde la correspondencia línea = registro.
- *Formatos regionales* (`1.500,50`, `15/01/2023`): hoy solo se aceptan decimales con punto y fechas ISO. Requeriría opciones de formato por columna.
- *Notación científica en DECIMAL:* `1E3` se acepta como válido. Si el negocio no lo quiere, haría falta un patrón o una regla específica.
- *Duplicados «semánticos»* (sin distinguir mayúsculas o ceros a la izquierda): cambia el criterio de comparación.
- *Patrones con espacios:* el formato de esquema separa opciones por espacios, así que un `pattern` no puede contenerlos.
- *Tipos nuevos* (booleanos, enteros grandes, moneda): se añaden como constantes del enum, pero conviene revisar `compare` y los perfiles.

**Si se produjeran errores o fallos inesperados.**
- Una excepción no prevista dentro de una etapa (un bug) aborta todo el análisis con una traza. Es honesto, pero para producción convendría aislar el fallo por registro y contarlo como «error interno».
- Un byte no UTF-8 detiene el análisis (fatal). Alternativa: decodificar con sustitución de caracteres y reportar la línea afectada como problema de codificación.
- Las excepciones inesperadas de E/S a mitad de lectura (disco, red) son fatales sin reintento.

**Si cambiara el entorno.** La salida depende de la codificación de la consola (acentos). Habría que fijar la codificación del `PrintStream` o escribir el informe a archivo con `Files.writeString` y charset explícito. Se evitó `Locale` por defecto en los porcentajes, pero otros formatos podrían verse afectados.

**Partes del diseño que pedirían cambios primero:** `UniquenessStage` (memoria), `CsvLineParser` (multilínea y dialectos) y el formato de esquema (si crece, se vuelve un DSL propio y mantenerlo cuesta).

---

# 9. Extensiones y preguntas finales

## Extensión 1: archivo de rechazados

Escribir en un segundo archivo los registros con problemas, añadiendo columnas con la categoría y el motivo. Así quien exporta los datos recibe exactamente lo que debe corregir.

- **Componentes afectados:** `CsvProfiler` (necesitaría la línea original de cada registro con problemas), `Main` (nuevo argumento), y probablemente una nueva clase que escriba con `Files.newBufferedWriter`.
- **Pregunta:** el escritor necesita el texto original de cada línea y todos sus `Issue`. ¿Lo harías como una etapa más de la tubería, como un observador al final del bucle de `CsvProfiler`, o devolviendo los datos en `ProfileResult`? ¿Qué pasaría con la memoria en cada opción?

## Extensión 2: inferencia de esquema

Un modo `--infer` que lea una muestra y proponga un `esquema.txt`: tipo más probable por columna, `required` si no hay vacíos, `unique` si no hay repetidos.

- **Componentes afectados:** `ColumnType` (¿cuál es el tipo más específico que acepta todos los valores?), `ColumnProfile` (reutilizable), y un nuevo generador de texto de esquema.
- **Pregunta:** ¿cómo reutilizarías `ColumnProfile` y las conversiones sin que el modo normal cargue con código de inferencia? ¿Y qué harías cuando la muestra no es representativa (una columna que parece entera en las primeras 1000 filas pero no en las siguientes)?

## Preguntas de comprensión general

Para autoevaluarte después de leer el código; sin respuestas aquí.

1. Sigue la línea 8 (`1,Carlos Díaz,...`) por todas las etapas. ¿Qué etapa la marca, con qué estado previo y por qué no se reporta también como fila duplicada? ¿Qué cambiaría si la fila fuera idéntica a la línea 2?
2. ¿Por qué `MALFORMED_ROW` detiene el recorrido de la fila mientras `TYPE_MISMATCH` no? ¿Qué se perdería (o ganaría) si todas las etapas se detuvieran al primer problema?
3. Si recibieras un archivo de 200 millones de filas con claves casi todas distintas, ¿qué parte de la implementación fallaría primero, qué síntoma verías y qué decisión de diseño cambiarías para evitarlo?