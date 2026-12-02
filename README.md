# Proyectos IA

> Una colección de proyectos en Java hechos con IA, pensada para **aprender leyendo código** y entender **por qué** se toman las decisiones de diseño y arquitectura, no solo qué hace cada línea.

<!-- Opcional: badges -->
![Java](https://img.shields.io/badge/Java-25-orange)
![Proyectos](https://img.shields.io/badge/proyectos-[15]-blue)

---

## Por qué existe este repositorio

Empezó como un proyecto personal con un objetivo concreto: **ganar práctica leyendo código ajeno** y comprender mejor las decisiones de arquitectura detrás de él. Escribir código se practica mucho; leerlo y cuestionarlo, bastante menos.

Cada proyecto fue generado con ayuda de IA y después **estudiado, analizado y documentado**. Lo valioso no es el código en sí, sino el análisis que lo acompaña.

## Cómo está organizado

El repositorio tiene dos niveles de proyectos:

| Nivel | Tamaño | Qué buscan |
|---|---|---|
| **Simples** | 4 a 8 clases | Practicar un tema concreto de Java y analizar las decisiones de diseño básicas |
| **Intermedios** | Más complejos (no necesariamente más clases) | Profundizar en decisiones de arquitectura y sus alternativas |

```
[NOMBRE-DEL-REPO]/
├── simples/
│   ├── [proyecto-1]/
│   ├── [proyecto-2]/
│   └── ...
├── intermedios/
│   ├── [proyecto-1]/
│   └── ...
└── README.md
```

## Proyectos simples

Pequeños y enfocados. Cada uno trabaja un tema de Java y termina con un análisis de sus decisiones de diseño.

| Proyecto | Tema principal | Qué se analiza |
|---|---|---|
| [Simulador de cajeros](simples/nombre) | Hilos | Ejemplo: Varios hilos acceden a una cola compartida. |
| [Contador de palabras concurrente](simples/nombre) | Hilos | Modificar un recurso compartido sin race conditions. |
| [Gym Manager](simples/nombre) | Persistencia | Llevar los datos de los usuarios. |
| [Analizador de logs](simples/nombre) | Herramienta CLI | Leer e interpretar archivos de logs, sacar métricas. |

**Temas cubiertos:** hilos y concurrencia (el más presente), persistencia, herramientas de línea de comandos y 
gestiones de datos (inventarios).

## Proyectos intermedios

Aquí el foco es la arquitectura. No siempre tienen muchas clases, pero cada decisión importante se discute con detalle: qué alternativas había, qué se ganó y qué se sacrificó.

| Proyecto | Descripción | Decisión de arquitectura más interesante |
|---|---|---|
| [Motor de clasificación de torneos](intermedios/nombre) | [una línea] | [ej. separación en capas, patrón elegido y por qué] |
| [Perfilador de calidad de datos](intermedios/nombre) | [una línea] | [...] |

## Cómo se leen los análisis (método socrático)

Cada README de proyecto sigue la misma dinámica: **primero te hace preguntas, luego te da las respuestas.**

Ejemplo del formato:

> **Pregunta:** ¿Por qué esta clase recibe la dependencia por constructor en vez de crearla internamente?
> *Piénsalo antes de seguir leyendo...*
>
> <details>
> <summary>Ver análisis</summary>
>
> [La respuesta, las alternativas descartadas y sus trade-offs]
>
> </details>

Mi recomendación: abre el código, intenta responder con tus propias palabras y solo después compara con el análisis.

## Cómo usar este repositorio

1. Elige un proyecto (los simples son un buen punto de partida).
2. Lee primero su README, pero **sin abrir las respuestas**.
3. Lee el código con las preguntas en mente.
4. Contrasta tus conclusiones con el análisis.
5. Ejecuta el proyecto y modifícalo: rompe algo a propósito y observa qué pasa.

## Requisitos y ejecución

- Java [25]
- [Maven / Gradle --> ninguno]
- [Cómo ejecutar, por ejemplo: `cd simples/nombre && ./run.sh`]

## Sobre el uso de IA

El código de estos proyectos se generó principalmente de IA. El trabajo propio está en **leerlo críticamente, cuestionar sus decisiones y documentar el análisis**. Se usó principalmente Claude.

## Hoja de ruta

- [ ] [Nuevos proyectos intermedios]
- [ ] [Más temas: programación funcional, persistencia en archivos...]
- [ ] [Pruebas unitarias]

## Autor

**Angel Eduardo Pedraza Ordoñez**, desarrollador Java y estudiante de Ingeniería Informática (Universidad de Matanzas).
[GitHub](https://github.com/TrueLantier) · [LinkedIn / contacto]

## Licencia

[MIT / otra]