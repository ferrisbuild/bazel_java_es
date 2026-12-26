# Módulo 4: Lo que Maven hacía solo

Hay cosas que con Maven funcionan sin que las pienses: los archivos de `src/main/resources` llegan al jar, Lombok genera código, tu IDE depura. Este módulo las pasa a Bazel, una por una, con el error que verás si te olvidas de alguna.

Toda la evidencia se ejecutó el 2026-12-26 con Bazel 9.3.1, `rules_java` 10.0.0, `rules_jvm_external` 7.3, `contrib_rules_jvm` 0.35.0, JUnit 5.14.5 y Lombok 1.18.48 en macOS 26 arm64, sobre el workspace de `ejercicio/` y con `--disk_cache=`. Las órdenes de `mvn` se ejecutaron con Maven 3.10.3 sobre una copia sin los archivos de Bazel; `jdb` es el del JDK 25 de la máquina.

**Sin medir en este módulo: IntelliJ.** La máquina donde se escribió no tiene IntelliJ instalado, así que la navegación y la depuración desde el IDE con el plugin de Bazel no se comprobaron. La sección 3 mide lo que hay debajo (el puerto de depuración), que es a lo que se conecta cualquier IDE.

## 0. Lo que el proyecto usa hoy

`core` lee un archivo del classpath:

```java
try (InputStream entrada = Saludador.class.getResourceAsStream("/saludos.properties")) {
    propiedades.load(entrada);
}
```

y tiene una clase con Lombok:

```java
@Value
public class Persona {
    String nombre;
}
```

En `core/pom.xml`, Lombok es una dependencia `provided` y un `annotationProcessorPaths` del `maven-compiler-plugin` (con el JDK 25 de la máquina, sin esa segunda parte Maven tampoco ejecuta el procesador: `cannot find symbol … getNombre()`).

```
$ mvn test
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0   (FormatoTest)
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0   (SaludadorTest)
[INFO] BUILD SUCCESS
```

## 1. Recursos

Con el `BUILD.bazel` del módulo 3, que solo nombra los `.java`:

```
$ bazel build //...
INFO: Build completed successfully

$ bazel run //app -- duke
Exception in thread "main" java.lang.NullPointerException: inStream parameter is null
	at java.base/java.util.Properties.load(Properties.java:408)
	at com.ejemplo.core.Saludador.saludo(Saludador.java:22)
```

Compila, y falla al ejecutar: el archivo no está en el jar. La prueba lo detecta:

```
$ bazel test //...
//texto:FormatoTest    (cached) PASSED in 0.6s
//core:SaludadorTest            FAILED in 0.4s
```

**Patrón correcto.**

```starlark
java_library(
    name = "core",
    srcs = glob(["src/main/java/**/*.java"]),
    resources = glob(["src/main/resources/**"]),
    ...
)
```

```
$ unzip -l bazel-bin/core/libcore.jar | grep properties
       12  01-01-2010 00:00   saludos.properties
```

`rules_java` reconoce el prefijo `src/main/resources` y deja el archivo en la raíz del jar, igual que Maven.

## 2. Procesadores de anotaciones (Lombok)

Tres estados, tres resultados:

**a) Lombok solo en `deps`.** Bazel no ejecuta un procesador de anotaciones que nadie declaró:

```
$ bazel build //core
core/src/main/java/com/ejemplo/core/Saludador.java:16: error: cannot find symbol
  symbol:   method getNombre()
```

**b) Con `java_plugin`.**

```starlark
java_plugin(
    name = "lombok",
    processor_class = "lombok.launch.AnnotationProcessorHider$AnnotationProcessor",
    deps = ["@maven//:org_projectlombok_lombok"],
)

java_library(
    name = "core",
    plugins = [":lombok"],
    deps = [
        "//texto",
        "@maven//:org_projectlombok_lombok",
    ],
    ...
)
```

`//core` compila. Pero quien depende de `core` no ve lo que generó Lombok:

```
$ bazel test //...
core/src/test/java/com/ejemplo/core/SaludadorTest.java:15: error: constructor Persona in class Persona cannot be applied to given types;
  required: no arguments
  found:    String
```

Para ir más rápido, Bazel compila a los dependientes contra un resumen de `core` (compilación de cabeceras), y ese resumen se hace sin ejecutar el procesador.

**c) Con `generates_api = True` en el `java_plugin`**, que es lo que la documentación indica para procesadores que generan API:

```
<>: error: Turbine is not currently supported by lombok.
```

**Patrón correcto (el que mide bien hoy).** El `java_plugin` de (b) y, en `.bazelrc`:

```
build --nojava_header_compilation
```

```
$ bazel test //...
//core:SaludadorTest            PASSED in 0.7s
```

Costo: sin compilación de cabeceras, un cambio en el cuerpo de un método de `core` puede recompilar a quien depende de él. No lo medí en este módulo. Un procesador que no modifica clases existentes (los que generan clases nuevas) no necesita esta línea; tampoco lo medí.

## 3. Depurar

El lanzador que Bazel genera para un `java_binary` acepta `--debug`:

```
$ bazel run //app -- --debug duke
Listening for transport dt_socket at address: 5005
```

La máquina virtual queda esperando. A ese puerto se conecta cualquier depurador de Java; con el del JDK:

```
$ jdb -attach 5005
> stop in com.ejemplo.core.Saludador.saludar(java.lang.String)
> cont
Breakpoint hit: "thread=main", com.ejemplo.core.Saludador.saludar(), line=12 bci=0
main[1] where
  [1] com.ejemplo.core.Saludador.saludar (Saludador.java:12)
  [2] com.ejemplo.app.Main.main (Main.java:11)
main[1] locals
Method arguments:
nombre = "duke"
```

**Trampa medida: el método sobrecargado.** `saludar` tiene dos versiones (`String` y `Persona`). Con `stop in com.ejemplo.core.Saludador.saludar`, sin el argumento, jdb responde `Method saludar is overloaded; specify arguments` y se detiene en otro sitio.

Para una prueba:

```
$ bazel test //core:SaludadorTest --java_debug
Listening for transport dt_socket at address: 5005
...
Breakpoint hit: "thread=main", com.ejemplo.core.Saludador.saludar(), line=12 bci=0
  [1] com.ejemplo.core.Saludador.saludar (Saludador.java:12)
  [2] com.ejemplo.core.Saludador.saludar (Saludador.java:16)
  [3] com.ejemplo.core.SaludadorTest.saludaAUnaPersona (SaludadorTest.java:15)
```

Ojo: `--java_debug` es de `bazel test`. Con `bazel run --java_debug //app` el programa se ejecutó sin esperar a nadie.

## 4. Clases nuevas, dependencias nuevas

**Una clase nueva no toca el `BUILD`.** `glob(["src/main/java/**/*.java"])` recoge lo que haya:

```
$ # nuevo: texto/src/main/java/com/ejemplo/texto/Mayusculas.java
$ bazel build //texto
INFO: 2 processes: 1 internal, 1 worker.
$ unzip -l bazel-bin/texto/libtexto.jar | grep -c Mayusculas
1
```

**Una dependencia nueva se declara** (módulo 2). Si falta:

```
$ bazel build //app
app/src/main/java/com/ejemplo/app/Main.java:5: error: package com.google.common.base does not exist
```

**¿Y generar los `BUILD` con Gazelle, como en Go?** Existe una extensión de Gazelle para Java en `contrib_rules_jvm`. La probé sobre este ejercicio (`contrib_rules_jvm` 0.35.0, Gazelle 0.55.0, `rules_go` 0.66.0, Go 1.27.3):

- Primera ejecución: 115 s y 1627 procesos (compila Gazelle, protobuf y más).
- Propone un `BUILD.bazel` por directorio de paquete Java (`core/src/main/java/com/ejemplo/core/BUILD.bazel`), no uno por módulo de Maven, con `java_test_suite` para las pruebas y un target aparte para los recursos.
- No pudo leer `maven_install.json` de `rules_jvm_external` 7.3 (`not loading maven dependencies … unknown version`), así que no resolvió ningún import externo y terminó con `the java extension encountered errors that will create invalid build files`.

Con estas versiones, hoy no sirve para este proyecto. Un `BUILD.bazel` por módulo de Maven con `glob` se toca solo cuando cambian las dependencias, y el compilador dice cuál falta.

## 5. Tu flujo diario

```
$ bazel test //...
INFO: Elapsed time: 0.389s, Critical Path: 0.00s
Executed 0 out of 2 tests: 2 tests pass.

$ bazel clean && bazel test //...
INFO: Elapsed time: 6.725s, Critical Path: 5.22s
INFO: 141 processes: 47 internal, 79 darwin-sandbox, 15 worker.
Executed 2 out of 2 tests: 2 tests pass.
```

En limpio, 7 s y 141 procesos. Es lo que paga cada máquina limpia de integración continua, en cada ejecución. La solución es el módulo 5.

## 6. Guía rápida de Maven a Bazel

| Idea | Con Maven | Con Bazel |
|---|---|---|
| Recursos | por estar en `src/main/resources` | `resources = glob(["src/main/resources/**"])` |
| Procesador de anotaciones | `annotationProcessorPaths` | `java_plugin` + `plugins` |
| Lombok | lo anterior | lo anterior + `build --nojava_header_compilation` |
| Depurar el programa | desde el IDE | `bazel run //app -- --debug` y conectar al 5005 |
| Depurar una prueba | desde el IDE | `bazel test //core:SaludadorTest --java_debug` |
| Clase nueva | nada | nada (`glob`) |

## 7. Lo que te llevas, y lo que sigue

- Los recursos se declaran con `resources`; si faltan, compila y falla al ejecutar.
- Lombok necesita `java_plugin` y apagar la compilación de cabeceras.
- Cualquier depurador de Java se conecta al puerto que abre `--debug` o `--java_debug`.
- Una clase nueva no toca el `BUILD`; una dependencia nueva, sí.

El módulo 5 trae la caché que sobrevive a una máquina limpia.

Cómo construye Bazel el classpath de cada compilación está en la serie "Bazel al descubierto", en el mismo canal.

## 8. Preguntas

1. `bazel build //...` pasa y `bazel run //app` lanza `NullPointerException: inStream parameter is null`. ¿Qué falta y en qué archivo?
2. ¿Por qué tener Lombok en `deps` no basta? ¿Qué declara `java_plugin` y qué activa `plugins`?
3. `//core` compila con Lombok pero `//core:SaludadorTest` dice que `Persona` no tiene ese constructor. ¿Contra qué se compiló la prueba?
4. ¿Qué error da Lombok con `generates_api = True` y qué línea de `.bazelrc` deja el proyecto funcionando?
5. ¿Qué diferencia hay entre `bazel run //app -- --debug` y `bazel test … --java_debug`? ¿Qué pasa con `bazel run --java_debug //app`?
6. Añades `Mayusculas.java` a `texto`. ¿Qué tocas en `texto/BUILD.bazel`? ¿Y si esa clase usa Guava?
7. ¿Por qué Gazelle para Java no resolvió los imports externos en este ejercicio?
8. ¿Por qué `stop in com.ejemplo.core.Saludador.saludar` no pone el punto de parada, y cómo se escribe?
