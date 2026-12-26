# Módulo 2: Dependencias de Maven Central

El proyecto del módulo 1 ahora usa bibliotecas de Maven Central. Este módulo explica dónde se declaran en Bazel, cómo quedan fijadas sus versiones y qué cambia respecto a Maven.

Toda la evidencia se ejecutó el 2026-12-26 con Bazel 9.3.1, `rules_java` 10.0.0 y `rules_jvm_external` 7.3 en macOS 26 arm64, sobre el workspace de `ejercicio/` y con `--disk_cache=`. Las órdenes de `mvn` se ejecutaron con Maven 3.10.3 y el JDK 25 de la máquina, sobre una copia del ejercicio sin los archivos de Bazel. Los tiempos son de esa máquina: fíate de las proporciones. No se midió con Gradle, en Linux ni con ejecución remota.

## 0. Tus dependencias hoy

`texto/pom.xml` declara una dependencia, y `Formato.java` la usa:

```xml
<dependency>
  <groupId>org.apache.commons</groupId>
  <artifactId>commons-lang3</artifactId>
  <version>3.17.0</version>
</dependency>
```

`app/pom.xml` declara Guava (`com.google.guava:guava:33.4.0-jre`). Lo demás lo resuelve Maven:

```
$ mvn dependency:tree
[INFO] com.ejemplo:app:jar:1.0
[INFO] +- com.google.guava:guava:jar:33.4.0-jre:compile
[INFO] |  +- com.google.guava:failureaccess:jar:1.0.2:compile
[INFO] |  +- com.google.guava:listenablefuture:jar:9999.0-empty-to-avoid-conflict-with-guava:compile
[INFO] |  +- com.google.code.findbugs:jsr305:jar:3.0.2:compile
[INFO] |  +- org.checkerframework:checker-qual:jar:3.43.0:compile
[INFO] |  +- com.google.errorprone:error_prone_annotations:jar:2.36.0:compile
[INFO] |  \- com.google.j2objc:j2objc-annotations:jar:3.0.0:compile
[INFO] \- com.ejemplo:core:jar:1.0:compile
[INFO]    \- com.ejemplo:texto:jar:1.0:compile
[INFO]       \- org.apache.commons:commons-lang3:jar:3.17.0:compile
```

Guava trae seis dependencias más, y `commons-lang3` llega a `app` a través de `core` y `texto`.

## 1. Declararlas en Bazel

Las dependencias externas de todo el repositorio se declaran en un solo sitio, `MODULE.bazel`:

```starlark
bazel_dep(name = "rules_jvm_external", version = "7.3")

maven = use_extension("@rules_jvm_external//:extensions.bzl", "maven")
maven.install(
    artifacts = [
        "com.google.guava:guava:33.4.0-jre",
        "org.apache.commons:commons-lang3:3.17.0",
    ],
    known_contributing_modules = ["protobuf"],
    lock_file = "//:maven_install.json",
)
use_repo(maven, "maven")
```

`rules_jvm_external` es el conjunto de reglas que habla con Maven Central. En `artifacts` van las coordenadas de tu `pom.xml`: `grupo:artefacto:versión`. No hay importador de `pom.xml`: se copian. (Para Gradle sí existe `maven.from_toml`, que lee un `libs.versions.toml`; no lo medí.)

**Qué es `@maven`.** Para Bazel, un repositorio es un árbol de directorios con sus propios `BUILD`. Tu proyecto es uno. Con la lista de `artifacts`, la extensión genera otro, fuera de tu código, y `use_repo(maven, "maven")` lo hace visible en tu módulo con el nombre `maven`. Su `BUILD` tiene un target por artefacto:

```
$ bazel query --output=build @maven//:org_apache_commons_commons_lang3
# …/external/rules_jvm_external++maven+maven/BUILD:275:11
jvm_import(
  name = "org_apache_commons_commons_lang3",
  […]
  jar = "@maven//:org/apache/commons/commons-lang3/3.17.0/commons-lang3-3.17.0.jar",
```

`rules_jvm_external++maven+maven` es el nombre canónico del repositorio; `maven` es el nombre con el que lo ve tu módulo.

Declararla ahí no basta. Sin `deps` en el `BUILD.bazel` de `texto`:

```
$ bazel build //texto
texto/src/main/java/com/ejemplo/texto/Formato.java:3: error: package org.apache.commons.lang3 does not exist
```

Cada target declara lo que usa, con una etiqueta del repositorio `@maven`:

```starlark
java_library(
    name = "texto",
    srcs = glob(["src/main/java/**/*.java"]),
    visibility = ["//visibility:public"],
    deps = ["@maven//:org_apache_commons_commons_lang3"],
)
```

`@maven` dice de qué repositorio viene; lo que sigue, qué target dentro de él: grupo y artefacto, con puntos y guiones cambiados por guiones bajos, sin versión. Para Bazel es una arista más del grafo:

```
$ bazel query 'somepath(//app, @maven//:org_apache_commons_commons_lang3)'
//app:app
//texto:texto
@maven//:org_apache_commons_commons_lang3
```

(`app` declara `//core` y `//texto`, por eso el camino más corto pasa por `texto`.)

Las seis dependencias de Guava son `deps` de su `jvm_import`, dentro del mismo repositorio.

| En el `pom.xml` | En el `BUILD.bazel` |
|---|---|
| `org.apache.commons:commons-lang3` | `@maven//:org_apache_commons_commons_lang3` |
| `com.google.guava:guava` | `@maven//:com_google_guava_guava` |

La versión no aparece en ningún `BUILD.bazel`: vive solo en `MODULE.bazel`.

```
$ bazel run //app -- "duke, gopher"
Hola, Duke.
Hola, Gopher.
Hasta luego.
```

## 2. Las versiones quedan fijadas

`lock_file` apunta a `maven_install.json`. Ahí queda el resultado de resolver: cada artefacto, directo o transitivo, con su versión exacta y la huella SHA-256 de su jar.

```
$ grep "guava:guava:33" maven_install.json
    ["com.google.guava:guava:33.4.0-jre","b918c98a7e44dbe94ebd9fe3e40cddaadb5a93e6a78eb6008b42df237241e538",-593711922,{"requests":[{}]}],
```

Ese archivo va al repositorio. Bazel no resuelve en cada compilación: lee de ahí.

**Si cambias la lista y no el archivo**, Bazel se niega a compilar. Añadiendo `org.slf4j:slf4j-api:2.0.16` a `artifacts`:

```
$ bazel build //...
Error in fail: maven_install.json contains stale input metadata (changed artifacts) and must be regenerated. […]
 REPIN=1 bazel run @maven//:pin
```

Con esa orden se resuelve de nuevo y el archivo se actualiza:

```
$ REPIN=1 bazel run @maven//:pin
Successfully pinned resolved artifacts for @maven, …/maven_install.json is now up-to-date.
$ git diff --stat
 maven_install.json | 7 +++++--
 1 file changed, 5 insertions(+), 2 deletions(-)
```

**Para crearlo la primera vez** hacen falta dos archivos en la raíz, y luego la misma orden:

1. Un `BUILD.bazel` en la raíz, aunque esté vacío. Sin él, `//:maven_install.json` no se puede nombrar: `Unable to load package for //:maven_install.json: BUILD file not found`.
2. Un `maven_install.json` vacío.
3. `REPIN=1 bazel run @maven//:pin`.

La trampa de la documentación: si ejecutas `bazel run @maven//:pin` antes de declarar `lock_file`, el archivo se crea con el nombre `rules_jvm_external++maven+maven_install.json` y el mensaje final habla de `WORKSPACE` y de `maven_install_json`, que no aplican con `MODULE.bazel`. Con los tres pasos de arriba no ocurre.

## 3. Lo transitivo no se usa sin declararlo

Si `app` usa `StringUtils` directamente, sin declarar `commons-lang3` (le llega por `core` y `texto`):

```
$ mvn compile
[INFO] BUILD SUCCESS
$ mvn dependency:analyze
[WARNING] Used undeclared dependencies found:
[WARNING]    org.apache.commons:commons-lang3:jar:3.17.0:compile
[WARNING]    com.ejemplo:texto:jar:1.0:compile
```

Maven compila, y solo avisa si se lo preguntas. Con Bazel es un error de compilación, la misma regla del módulo 1:

```
$ bazel build //app
app/src/main/java/com/ejemplo/app/Main.java:14: error: [strict] Using type org.apache.commons.lang3.StringUtils from an indirect dependency (TOOL_INFO: "@maven//:org_apache_commons_commons_lang3").
buildozer 'add deps @maven//:org_apache_commons_commons_lang3' //app
```

**Patrón correcto.** Si `app` la usa, `app` la declara en sus `deps`. Así, quitar una dependencia de `texto` no rompe a `app` por sorpresa. La orden de `buildozer` no la ejecuté.

## 4. Una sola versión para todo el repositorio

En Maven cada módulo resuelve por su cuenta. Con `texto` pidiendo Guava 32.1.3-jre y `app` la 33.4.0-jre:

```
$ mvn dependency:tree -Dverbose -Dincludes=com.google.guava:guava
[INFO] com.ejemplo:texto:jar:1.0
[INFO] \- com.google.guava:guava:jar:32.1.3-jre:compile
[INFO] com.ejemplo:app:jar:1.0
[INFO] +- com.google.guava:guava:jar:33.4.0-jre:compile
[INFO]       \- (com.google.guava:guava:jar:32.1.3-jre:compile - omitted for conflict with 33.4.0-jre)
```

`texto` se compila contra la 32 y la aplicación se ejecuta con la 33.

En Bazel hay una sola lista y una sola versión de cada artefacto. Con las dos en `artifacts`:

```
$ REPIN=1 bazel run @maven//:pin
Found duplicate artifact versions
    com.google.guava:guava has multiple versions 32.1.3-jre, 33.4.0-jre
Please remove duplicate artifacts from the artifact list so you do not get unexpected artifact versions
$ grep "guava:32" maven_install.json
    "com.google.guava:guava:32.1.3-jre": "com.google.guava:guava:33.4.0-jre",
```

Avisa, gana la más alta y queda escrito en `conflict_resolution`.

**Otros módulos de Bazel también aportan artefactos.** `protobuf` llega con `rules_java` y declara los suyos en el mismo repositorio `maven`. Sin `known_contributing_modules`:

```
The maven repository 'maven' has contributions from multiple bzlmod modules, and will be resolved together: ["protobuf"].
```

Por eso en `maven_install.json` aparece `com.google.code.gson:gson:2.8.9`, que el ejercicio no pide. Y si pides una versión menor que la de otro módulo, medido con `gson:2.8.0`: `the root @maven repo wants version 2.8.0, but got 2.8.9 from the protobuf bazel dep`.

## 5. Tu flujo diario

| Qué | Tiempo |
|---|---|
| `bazel build //...` sin cambios | 0.10 s |
| `bazel clean && bazel build //...` | 4.39 s, 51 procesos |
| Máquina limpia: nada descargado ni compilado | 151.1 s, de los que 8.2 s son el camino crítico |

`bazel clean` no borra lo descargado. La máquina limpia se midió con una base de salida y una caché de repositorios nuevas: descargó 1.5 GB entre JDK, reglas, herramientas y jars. Ese costo se repite en cada máquina que arranca de cero, como las de integración continua. El módulo 5 vuelve sobre este número.

## 6. Guía rápida de Maven a Bazel

| Idea | Con Maven | Con Bazel |
|---|---|---|
| Declararla | `<dependency>` en cada `pom.xml` | `maven.install(artifacts = [...])` en `MODULE.bazel` |
| Usarla en un módulo | — | `deps = ["@maven//:grupo_artefacto"]` |
| Versiones resueltas | `mvn dependency:tree` | `maven_install.json` |
| Actualizarlas | — | `REPIN=1 bazel run @maven//:pin` |
| Versiones | una por módulo | una por repositorio |

## 7. Lo que te llevas, y lo que sigue

- Tus dependencias siguen siendo las mismas, con las mismas coordenadas.
- Cada target declara las que usa, también las transitivas.
- Las versiones quedan fijadas en un archivo que se revisa en el diff.
- Hay una sola versión de cada artefacto en todo el repositorio.

El módulo 3 trae las pruebas, con JUnit 5, que es una dependencia más de Maven Central.

Cómo una extensión de módulo crea un repositorio a partir de un archivo está en la serie "Bazel al descubierto", en el mismo canal.

## 8. Preguntas

1. Tu `pom.xml` tiene `com.fasterxml.jackson.core:jackson-databind:2.18.2`. ¿Qué escribes en `MODULE.bazel` y qué etiqueta usas en `deps`?
2. Añades un artefacto a `artifacts` y `bazel build //...` falla. ¿Qué dice el error y por qué es mejor que resolverlo en silencio?
3. ¿Por qué `maven_install.json` va al repositorio? ¿Qué verías en una revisión de código si alguien sube Guava de versión?
4. `app` usa una clase de `commons-lang3` sin declararla y Maven compila. ¿Qué orden de Maven lo delata? ¿Qué hace Bazel?
5. Dos módulos de tu proyecto piden versiones distintas de la misma biblioteca. ¿Qué pasa en Maven, qué pasa en Bazel y dónde queda escrito el resultado?
6. En tu `maven_install.json` aparece un artefacto que no pediste. ¿De dónde puede venir y qué línea de `MODULE.bazel` lo reconoce?
7. De los 151 s de la máquina limpia, ¿cuánto es compilar? ¿Qué se repite en cada ejecución de integración continua?
