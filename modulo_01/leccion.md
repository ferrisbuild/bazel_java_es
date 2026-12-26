# Módulo 1: De Maven a bazel build

Este módulo es para quien ya trabaja con Maven e IntelliJ y quiere llevar a Bazel un proyecto de varios módulos que ya existe. No explica cómo funciona Bazel por dentro: explica qué cambia en tu día a día.

Toda la evidencia se ejecutó el 2026-12-25 con Bazel 9.3.1 y `rules_java` 10.0.0 en macOS 26 arm64, sobre el workspace de `ejercicio/`, con `--disk_cache=` para que ninguna caché en disco oculte lo que se mide. La máquina tiene instalado un JDK 25 (Temurin). Las órdenes de `mvn` se ejecutaron con Maven 3.10.3 y ese JDK 25, sobre una copia del ejercicio sin los `BUILD.bazel`. Los tiempos son de esa máquina: fíate de las proporciones. No se midió con Gradle, ni en Linux, ni con ejecución remota.

## 0. Tu proyecto Maven hoy

El ejercicio es un proyecto Maven corriente de tres módulos: `texto`, `core` (que usa `texto`) y `app` (que usa los dos).

```
ejercicio/
├── app/
│   ├── pom.xml
│   └── src/main/java/com/ejemplo/app/Main.java
├── core/
│   ├── pom.xml
│   └── src/main/java/com/ejemplo/core/Saludador.java
├── pom.xml
└── texto/
    ├── pom.xml
    └── src/main/java/com/ejemplo/texto/Formato.java
```

Ese código no se mueve ni se reescribe. Bazel se agrega encima.

`Main.java` importa una clase de `core` y otra de `texto`:

```java
import com.ejemplo.core.Saludador;
import com.ejemplo.texto.Formato;
```

Pero `app/pom.xml` declara una sola dependencia, `core`. `texto` le llega porque `core` depende de él, y Maven pone en el classpath de compilación también las dependencias de tus dependencias.

Maven hace tres cosas por ti sin que se las pidas:

```
$ mvn compile                                   # descubre los fuentes de cada módulo y arma el classpath
[INFO] Building texto 1.0
[INFO] Compiling 1 source file with javac [debug release 21] to target/classes
[INFO] Building core 1.0
[INFO] Compiling 1 source file with javac [debug release 21] to target/classes
[INFO] Building app 1.0
[INFO] Compiling 1 source file with javac [debug release 21] to target/classes
[INFO] BUILD SUCCESS
$ mvn -version                                  # usa el JDK de la máquina
Apache Maven 3.10.3
Java version: 25.0.1, vendor: Eclipse Adoptium
```

El `pom.xml` pide `release 21`, pero el compilador que lo produce es el que cada persona tenga instalado.

Bazel vuelve explícitas esas piezas:

| Lo que Maven infería | Con Bazel |
|---|---|
| Qué archivos forman el módulo | `srcs`, en `BUILD.bazel` |
| De qué módulos depende tu código | `deps`, en `BUILD.bazel` |
| Qué JDK lo compila y lo ejecuta | en `.bazelrc` |

A cambio: el mismo JDK en todo el equipo, recompilar solo lo que de verdad cambió, y un jar ejecutable sin configurar ningún plugin.

## 1. Agregar Bazel sin romper tu flujo

Bazel añade tres tipos de archivo: `MODULE.bazel` y `.bazelrc` en la raíz, y un `BUILD.bazel` por módulo. Los `.java` y los `pom.xml` son los mismos.

`MODULE.bazel`:

```starlark
module(name = "bazel_con_java")

bazel_dep(name = "rules_java", version = "10.0.0")
```

En Bazel 9 las reglas de Java ya no vienen dentro de Bazel: hay que traer `rules_java` y cargarlas con `load`.

`.bazelrc`:

```
common --java_language_version=21
common --java_runtime_version=remotejdk_21
common --tool_java_language_version=21
common --tool_java_runtime_version=remotejdk_21
```

Aquí se fija el JDK, no en `MODULE.bazel`. `remotejdk_21` es un JDK que descarga Bazel. Las dos líneas `tool_` dicen lo mismo para las herramientas de compilación.

`core/BUILD.bazel`:

```starlark
load("@rules_java//java:defs.bzl", "java_library")

java_library(
    name = "core",
    srcs = glob(["src/main/java/**/*.java"]),
    visibility = ["//visibility:public"],
    deps = ["//texto"],
)
```

`app/BUILD.bazel`:

```starlark
load("@rules_java//java:defs.bzl", "java_binary")

java_binary(
    name = "app",
    srcs = glob(["src/main/java/**/*.java"]),
    main_class = "com.ejemplo.app.Main",
    deps = [
        "//core",
        "//texto",
    ],
)
```

- Un módulo de Maven pasa a ser un target. `glob` recoge los fuentes de la carpeta de siempre: no se listan uno por uno.
- `visibility` dice qué otros paquetes de Bazel pueden depender de la biblioteca.
- `deps` de `app` lleva los dos módulos que su código usa, no solo `core` (sección 4).

**Cuatro dudas de quien programa en Java.**

- *¿Pierdo IntelliJ?* No. Hay un plugin de Bazel para IntelliJ (módulo 4). No lo probé en este módulo.
- *¿Manejo a mano los jar de Maven Central?* No. Se declaran con `rules_jvm_external` y un archivo de versiones fijadas (módulo 2).
- *¿Escribo a mano cada `BUILD.bazel`?* Aquí sí, una vez, para entenderlos. Después se automatiza (módulo 4).
- *¿Borro los `pom.xml`?* No hace falta. Bazel no los lee: el ejercicio compila con ellos presentes, y pueden convivir mientras dura la migración.

```
$ bazel run //app -- duke
Hola, Duke.
Hasta luego.
```

`//app` es una etiqueta: el paquete `app` (el directorio que tiene un `BUILD.bazel`) y, dentro, el target `app`. Lo que va después de `--` es para tu programa.

La prueba de que el JDK ya no es el de la máquina:

```
$ java -version
openjdk version "25.0.1" 2025-10-21 LTS
$ bazel run //app -- --jdk
Java 21.0.13.1+2-LTS en <donde Bazel guarda sus descargas>/Contents/Home
$ bazel --noworkspace_rc run //app -- --jdk          # sin el .bazelrc del ejercicio
Java 25.0.1+8-LTS en /Library/Java/JavaVirtualMachines/temurin-25.jdk/Contents/Home
```

Sin las líneas de `.bazelrc`, el programa corre con el Java que haya en la máquina. Con ellas, con el 21 que descarga Bazel.

## 2. Tu flujo diario

```
$ bazel build //...                  # desde cero, con todo ya descargado
INFO: Elapsed time: 3.870s, Critical Path: 2.30s
INFO: 13 processes: 6 internal, 4 darwin-sandbox, 3 worker.
$ bazel build //...                  # sin cambios
INFO: Elapsed time: 0.062s, Critical Path: 0.00s
INFO: 1 process: 1 internal.
```

Lo que se ejecutó, según el log de ejecución:

| Acción | Target | Tiempo |
|---|---|---|
| `JavaToolchainCompileBootClasspath` | de `rules_java` | 0.90 s |
| `Ijar` | de `rules_java` | 0.34 s |
| `Javac` | `//texto` | 0.85 s |
| `Javac` | `//core` | 0.79 s |
| `Javac` | `//app` | 0.75 s |
| `Turbine` | `//texto`, `//core` | 0.05 s y 0.04 s |

Las tres compilaciones corren en un *worker*: un compilador que queda vivo entre acciones. `Turbine` extrae la interfaz de cada biblioteca (sección 3).

La primera vez de verdad, con las descargas de `rules_java` y del JDK, tardó 104 s en esta máquina; depende de la red.

**En limpio se paga todo otra vez.**

```
$ bazel clean && bazel build //...
INFO: Elapsed time: 3.023s, Critical Path: 2.09s
INFO: 13 processes: 6 internal, 4 darwin-sandbox, 3 worker.
```

Aquí son tres segundos porque son tres clases. Ese costo crece con el proyecto y se repite en cada máquina limpia: una rama nueva, un contenedor de integración continua. El módulo 5 vuelve sobre este número.

El resultado queda en `bazel-bin/app/`: `app` es un script lanzador y `app.jar` lleva solo las clases de `app`. `bazel cquery //app --output=files` da las rutas.

## 3. Cambiar un cuerpo no recompila a los demás

El cambio más común: tocar el cuerpo de un método sin tocar su firma. Aquí, el texto `"Hola, "` en `Saludador.saludar`, en `core`.

Con Maven:

```
$ mvn compile
[INFO] Building texto 1.0
[INFO] Nothing to compile - all classes are up to date.
[INFO] Building core 1.0
[INFO] Recompiling the module because of changed source code.
[INFO] Building app 1.0
[INFO] Recompiling the module because of changed dependency.
```

`app` se recompila aunque nada de lo que ve cambió. Maven no distingue firma de cuerpo.

Con Bazel, el mismo cambio:

```
$ bazel build //app
INFO: Elapsed time: 0.138s, Critical Path: 0.07s
INFO: 4 processes: 1 action cache hit, 2 internal, 1 darwin-sandbox, 1 worker.
```

Se ejecutan dos acciones: `Javac` de `//core` (el `1 worker`) y `Turbine` de `//core` (el `1 darwin-sandbox`), que extrae su interfaz: las firmas, sin los cuerpos. `app` se compila contra ese jar de interfaz, no contra el jar completo. Como la interfaz salió idéntica, la compilación de `app` no se ejecuta: es el `1 action cache hit`.

Si cambia la firma (por ejemplo, agregando un parámetro `String... extra`):

```
$ bazel build //app
INFO: 5 processes: 2 internal, 1 darwin-sandbox, 2 worker.
```

Dos compilaciones: `core` y `app`.

Con tres módulos la diferencia es una compilación. La regla es la que importa: Bazel recompila a quien depende solo cuando cambia lo que ese código puede ver.

## 4. Dependencias estrictas

Con Maven, `app` compilaba sin declarar `texto`. Con Bazel, si `app` declara solo `//core`:

```
$ bazel build //app
app/src/main/java/com/ejemplo/app/Main.java:14: error: [strict] Using type com.ejemplo.texto.Formato from an indirect dependency (TOOL_INFO: "//texto"). See command below **
        System.out.println(Formato.capitalizar("hasta luego."));
                           ^
 ** Please add the following dependencies:
  //texto to //app
 ** You can use the following buildozer command:
buildozer 'add deps //texto' //app
```

El error trae la solución. No ejecuté la orden de `buildozer`; el arreglo se hizo a mano, agregando `"//texto"` a `deps`.

Por qué la exigencia: con el classpath transitivo, el día que `core` deje de usar `texto`, `app` deja de compilar sin que nadie la haya tocado. Con dependencias estrictas, cada módulo declara lo que su código usa, y lo que `core` haga por dentro deja de afectarte.

## 5. Un jar ejecutable sin plugins

Con Maven:

```
$ mvn package
$ java -jar app/target/app-1.0.jar duke
no hay ningún atributo de manifiesto principal en app/target/app-1.0.jar
$ unzip -l app/target/app-1.0.jar | grep class
     1636  02-01-1980 00:00   com/ejemplo/app/Main.class
```

El jar de `app` no declara clase principal y solo lleva la clase de `app`. Un jar ejecutable con todo dentro pide configurar un plugin (`maven-shade-plugin`, `maven-assembly-plugin`).

Con Bazel, todo `java_binary` tiene un target más sin escribir nada: su nombre seguido de `_deploy.jar`.

```
$ bazel build //app:app_deploy.jar
  bazel-bin/app/app_deploy.jar
$ unzip -l bazel-bin/app/app_deploy.jar | grep -c class
3
$ java -jar bazel-bin/app/app_deploy.jar duke
Hola, Duke.
Hasta luego.
```

Un solo jar con `Main-Class: com.ejemplo.app.Main` en el manifiesto y las clases de los tres módulos. No lleva el JDK: `java -jar` usa el que haya en la máquina donde se ejecuta.

## 6. Guía rápida de Maven a Bazel

| Tarea | Con Maven | Con Bazel |
|---|---|---|
| Compilar todo | `mvn compile` | `bazel build //...` |
| Compilar un módulo y lo que necesita | `mvn compile -pl app -am` | `bazel build //app` |
| Ejecutar con argumentos | (plugin o `java -cp`) | `bazel run //app -- duke` |
| Jar ejecutable | `mvn package` y un plugin | `bazel build //app:app_deploy.jar` |
| Versión de Java | `maven.compiler.release` | `--java_language_version`, `--java_runtime_version` |
| Listar módulos o targets | `<modules>` en el `pom.xml` | `bazel query //...` |

## 7. Lo que te llevas, y lo que sigue

- Tu código Java no cambió: Bazel se agregó encima.
- El JDK es el mismo en todas las máquinas.
- Cambiar un cuerpo no recompila a quien depende.
- Cada módulo declara lo que usa.
- El jar ejecutable viene incluido.

El módulo 2 trata las dependencias de Maven Central: `rules_jvm_external` y versiones fijadas.

Este curso enseña a usar `rules_java`. Cómo funciona Bazel por dentro (qué es una acción, qué es la caché de acciones, por qué una interfaz idéntica corta la recompilación) está en la serie "Bazel al descubierto", en el mismo canal.

## 8. Preguntas

1. `app/pom.xml` declara solo `core` y `Main.java` usa una clase de `texto`. ¿Por qué compila con Maven? ¿Qué cambio en `core` rompería `app` sin tocarla?
2. Quitas `"//texto"` de `deps` en `app/BUILD.bazel`. ¿Qué mensaje esperas, de qué herramienta sale, y qué te propone?
3. Cambias el texto de un `return` en `Saludador.java`. Con la línea `processes` de la sección 3, di qué acciones se ejecutaron y cuál no. ¿Qué tendrías que cambiar para que `app` se recompile?
4. Una compañera tiene Java 17 instalado y tú Java 25. ¿Con qué JDK corre `bazel run //app` en cada máquina, y qué líneas de qué archivo lo deciden? ¿Qué pasaría sin ellas?
5. Tu pipeline arranca cada vez en un contenedor limpio. Con la sección 2, ¿qué parte del trabajo se repite en cada ejecución?
6. Necesitas entregar un solo archivo que se ejecute con `java -jar`. ¿Qué target construyes y qué lleva dentro? ¿Qué no lleva?
7. Tu equipo usa IntelliJ y tiene cuarenta dependencias de Maven Central. De las cuatro dudas de la sección 1, ¿cuáles quedan resueltas en este módulo con evidencia y cuáles son promesas de módulos posteriores?
