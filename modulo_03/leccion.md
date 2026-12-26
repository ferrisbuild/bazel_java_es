# Módulo 3: Pruebas con JUnit 5

El proyecto ya tiene pruebas de JUnit 5 que corres con `mvn test`. Este módulo las ejecuta con Bazel sin tocar una línea de las pruebas, y enseña la diferencia que más se nota en el día a día: Bazel no vuelve a ejecutar una prueba si nada de lo que usa cambió.

Toda la evidencia se ejecutó el 2026-12-26 con Bazel 9.3.1, `rules_java` 10.0.0, `rules_jvm_external` 7.3, `contrib_rules_jvm` 0.35.0 y JUnit 5.14.5 en macOS 26 arm64, sobre el workspace de `ejercicio/` y con `--disk_cache=`. Las órdenes de `mvn` se ejecutaron con Maven 3.10.3 (surefire 3.6.1) sobre una copia del ejercicio sin los archivos de Bazel. Los tiempos son de esa máquina; lo que importa es la proporción.

## 0. Tus pruebas hoy

Las pruebas viven donde Maven las espera, `src/test/java`:

```java
class FormatoTest {
    @Test
    void capitalizaLaPrimeraLetra() {
        assertEquals("Duke", Formato.capitalizar("duke"));
    }

    @Test
    void dejaIgualLoQueYaEmpiezaEnMayuscula() {
        assertEquals("Duke", Formato.capitalizar("Duke"));
    }
}
```

En `texto/pom.xml` y `core/pom.xml`, JUnit es una dependencia con alcance `test`:

```xml
<dependency>
  <groupId>org.junit.jupiter</groupId>
  <artifactId>junit-jupiter</artifactId>
  <version>5.14.5</version>
  <scope>test</scope>
</dependency>
```

```
$ mvn test
[INFO] Running com.ejemplo.texto.FormatoTest
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.ejemplo.core.SaludadorTest
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

## 1. JUnit 5 es una dependencia más

En Bazel entra por el mismo camino del módulo 2: la lista `artifacts` de `MODULE.bazel`.

```starlark
bazel_dep(name = "contrib_rules_jvm", version = "0.35.0")

maven.install(
    artifacts = [
        "com.google.guava:guava:33.4.0-jre",
        "org.apache.commons:commons-lang3:3.17.0",
        "org.junit.jupiter:junit-jupiter-api:5.14.5",
        "org.junit.jupiter:junit-jupiter-engine:5.14.5",
        "org.junit.platform:junit-platform-launcher:1.14.5",
        "org.junit.platform:junit-platform-reporting:1.14.5",
    ],
    ...
)
```

Dos cosas nuevas:

- **Cuatro artefactos en vez de uno.** En Maven, `junit-jupiter` es un artefacto agregador y surefire trae el lanzador por su cuenta. Aquí se nombra cada pieza: la API contra la que compilan tus pruebas, y el motor, el lanzador y los informes, que hacen falta al ejecutarlas.
- **`contrib_rules_jvm`.** `rules_java` trae `java_test`, que por defecto ejecuta JUnit 4. La regla que sabe lanzar JUnit 5 es `java_junit5_test`, de este módulo.

Como la lista cambió, hay que volver a fijar (módulo 2):

```
$ REPIN=1 bazel run @maven//:pin
Successfully pinned resolved artifacts for @maven, …/maven_install.json is now up-to-date.
```

`maven_install.json` pasa a tener 18 artefactos: a los del módulo 2 se suman los cuatro que pediste y cinco transitivos (`junit-platform-commons`, `junit-platform-engine`, `opentest4j`, `apiguardian-api` y `open-test-reporting-tooling-spi`).

## 2. Declarar una prueba

Una prueba es un target más en el `BUILD.bazel` de su módulo:

```starlark
load("@contrib_rules_jvm//java:defs.bzl", "java_junit5_test")

java_junit5_test(
    name = "FormatoTest",
    size = "small",
    srcs = ["src/test/java/com/ejemplo/texto/FormatoTest.java"],
    test_class = "com.ejemplo.texto.FormatoTest",
    runtime_deps = [
        "@maven//:org_junit_jupiter_junit_jupiter_engine",
        "@maven//:org_junit_platform_junit_platform_launcher",
        "@maven//:org_junit_platform_junit_platform_reporting",
    ],
    deps = [
        ":texto",
        "@maven//:org_junit_jupiter_junit_jupiter_api",
    ],
)
```

| Atributo | Qué es | En Maven |
|---|---|---|
| `srcs` | el archivo de la prueba | todo `src/test/java` |
| `test_class` | la clase que se ejecuta | surefire las busca por nombre |
| `deps` | lo que la prueba usa al compilar: el código que prueba y la API de JUnit | `<scope>test</scope>` |
| `runtime_deps` | lo que solo hace falta al ejecutar | lo trae surefire |
| `size` | cuánto esperas que tarde (`small`: hasta 60 s) | no existe |

Sin `size`, Bazel asume `medium` y avisa al terminar: `There were tests whose specified size is too big`.

```
$ bazel test //...
//core:SaludadorTest            PASSED in 0.6s
//texto:FormatoTest             PASSED in 0.7s
Executed 2 out of 2 tests: 2 tests pass.
```

Una línea por target, no por método: `FormatoTest` tiene dos métodos y es un solo target.

## 3. Cuando una prueba falla

Cambia `"Hola, "` por `"Buenas, "` en `Saludador.java`:

```
$ bazel test //...
//texto:FormatoTest    (cached) PASSED in 0.3s
//core:SaludadorTest            FAILED in 0.3s
Executed 1 out of 2 tests: 1 test passes and 1 fails locally.
```

El detalle queda en un archivo (`bazel-testlogs/core/SaludadorTest/test.log`). Para verlo en la terminal:

```
$ bazel test //... --test_output=errors
==================== Test output for //core:SaludadorTest:
Failures: 1
1) saludaConElNombreCapitalizado() (com.ejemplo.core.SaludadorTest)
org.opentest4j.AssertionFailedError: expected: <Hola, Duke.> but was: <Buenas, Duke.>
```

Y para ejecutar un solo método mientras lo arreglas:

```
$ mvn test -pl texto -Dtest='FormatoTest#capitalizaLaPrimeraLetra'
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0

$ bazel test //texto:FormatoTest --test_filter=capitalizaLaPrimeraLetra
//texto:FormatoTest             PASSED in 0.4s
Executed 1 out of 1 test: 1 test passes.
```

Que solo corrió ese método se ve en `bazel-testlogs/texto/FormatoTest/test.xml`: un único `<testcase>`.

## 4. Lo que no cambió no se vuelve a probar

Cambia una línea en `app/.../Main.java`. `app` no tiene pruebas.

```
$ mvn test
[INFO] Running com.ejemplo.texto.FormatoTest
[INFO] Running com.ejemplo.core.SaludadorTest
[INFO] BUILD SUCCESS
```

Maven vuelve a ejecutar las pruebas de `texto` y de `core`. Con Bazel:

```
$ bazel test //...
//core:SaludadorTest   (cached) PASSED in 0.6s
//texto:FormatoTest    (cached) PASSED in 0.7s
Executed 0 out of 2 tests: 2 tests pass.
```

Cero de dos. Ninguna prueba depende de `app`, así que su resultado anterior sigue valiendo.

Al revés: cambia el cuerpo de `Formato.capitalizar` en `texto`, de lo que depende todo.

```
$ bazel test //...
//core:SaludadorTest            PASSED in 0.3s
//texto:FormatoTest             PASSED in 0.3s
Executed 2 out of 2 tests: 2 tests pass.
```

Se ejecutan las dos: la de `texto`, y la de `core` porque `core` usa `texto`. La regla es la del grafo: una prueba se vuelve a ejecutar cuando cambia algo de lo que depende, directa o transitivamente.

| Cambio | Maven ejecuta | Bazel ejecuta |
|---|---|---|
| ninguno | 2 clases | 0 de 2 |
| una línea en `app` | 2 clases | 0 de 2 |
| el saludo en `core` | 2 clases | 1 de 2 (`SaludadorTest`) |
| el cuerpo de un método en `texto` | 2 clases | 2 de 2 |

Con tres pruebas no se nota en el reloj (`mvn test` tarda 1.0 s). Con tres mil, es la diferencia entre esperar y no esperar.

## 5. Tu flujo diario

**Una trampa: cinco segundos por prueba.** Sin la última línea de `.bazelrc`:

```
$ bazel test //...
//core:SaludadorTest            PASSED in 5.7s
//texto:FormatoTest             PASSED in 5.8s
```

El ejecutor de JUnit 5 de `contrib_rules_jvm` busca el nombre de la máquina para el informe XML. Dentro del sandbox de macOS esa búsqueda no responde y el ejecutor espera hasta 5 s antes de rendirse (`TestSuiteXmlRenderer.resolveHostname`). Si la variable `HOSTNAME` existe, no busca:

```
test --test_env=HOSTNAME=localhost
```

```
//core:SaludadorTest            PASSED in 0.3s
//texto:FormatoTest             PASSED in 0.3s
```

Medido solo en macOS con el sandbox local; en Linux puede no ocurrir. La línea no hace daño en ninguno de los dos.

**Los tiempos.**

```
$ bazel test //...
INFO: Elapsed time: 0.080s, Critical Path: 0.00s
Executed 0 out of 2 tests: 2 tests pass.

$ bazel clean && bazel test //...
INFO: Elapsed time: 6.017s, Critical Path: 4.09s
INFO: 134 processes: 44 internal, 75 darwin-sandbox, 15 worker.
Executed 2 out of 2 tests: 2 tests pass.
```

Sin cambios, ocho centésimas. En limpio, seis segundos y 134 procesos: se compila todo y se prueba todo. Eso es lo que hace, en cada ejecución, una máquina limpia de integración continua. Tiene solución y es el tema del módulo 5.

## 6. Guía rápida de Maven a Bazel

| Idea | Con Maven | Con Bazel |
|---|---|---|
| Todas las pruebas | `mvn test` | `bazel test //...` |
| Las de un módulo | `mvn test -pl texto` | `bazel test //texto/...` |
| Un solo método | `-Dtest=Clase#metodo` | `--test_filter=metodo` |
| Por qué falló | la salida de surefire | `--test_output=errors` |
| JUnit | `<scope>test</scope>` | `deps` + `runtime_deps` de la prueba |

## 7. Lo que te llevas, y lo que sigue

- Tus pruebas de JUnit 5 siguen donde estaban, sin tocar una línea.
- Cada prueba es un target, con sus dependencias declaradas.
- Bazel solo ejecuta las pruebas que dependen de lo que cambió; las demás salen de la caché.
- `--test_output=errors` dice por qué falló; `--test_filter` ejecuta un solo método.

El módulo 4 trata lo que Maven hacía solo: recursos, Lombok y depuración.

Cómo decide Bazel que un resultado sigue siendo válido está en la serie "Bazel al descubierto", en el mismo canal.

## 8. Preguntas

1. Tu `pom.xml` tiene `junit-jupiter` con alcance `test`. ¿Qué artefactos escribes en `MODULE.bazel` y en qué atributo de la prueba va cada uno?
2. `bazel test //...` dice `Executed 0 out of 2 tests: 2 tests pass.` ¿Se ejecutó alguna prueba? ¿Por qué Bazel puede afirmar que pasan?
3. Cambias una línea en `core`. ¿Qué pruebas se ejecutan y cuáles salen de la caché? ¿Y si cambias `texto`?
4. Una prueba falla y la terminal solo muestra `FAILED`. ¿Qué dos formas tienes de ver el motivo?
5. `FormatoTest` tiene dos métodos. ¿Cuántas líneas muestra `bazel test` y cómo ejecutas solo uno?
6. Tus pruebas tardan 5 s cada una aunque no hacen nada. ¿Qué mirarías primero y qué línea de `.bazelrc` lo arregla?
7. ¿Qué hace una máquina limpia de integración continua con `bazel test //...` y cuánto de eso es repetir trabajo ya hecho?
