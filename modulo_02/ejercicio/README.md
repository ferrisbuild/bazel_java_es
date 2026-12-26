# Ejercicio del módulo 2

El proyecto del módulo 1, ahora con dos bibliotecas de Maven Central: Bazel 9.3.1, `rules_java` 10.0.0 y `rules_jvm_external` 7.3. No necesitas Maven ni un JDK instalados para las órdenes de Bazel; la primera compilación descarga los jars.

```
MODULE.bazel            rules_jvm_external y la lista de artefactos
maven_install.json      versiones y huellas fijadas (no se edita a mano)
BUILD.bazel             paquete raíz, para poder nombrar //:maven_install.json
pom.xml, */pom.xml      lo que ya tenías con Maven
texto/                  usa commons-lang3
core/                   depende de texto
app/                    usa Guava
```

## Tareas

Antes de cada orden, escribe qué esperas ver. Después ejecútala.

1. **Compila y ejecuta.** `bazel run //app -- "tu nombre, otro nombre"`.
2. **Las etiquetas.** `bazel query '@maven//:all' | grep -v _package_metadata`. Empareja cada coordenada de `MODULE.bazel` con su etiqueta. ¿Qué etiquetas no pediste tú?
3. **Sin `deps`.** Quita `deps` de `texto/BUILD.bazel` y compila. Lee el error y restaura la línea.
4. **Un artefacto nuevo.** Añade `"org.slf4j:slf4j-api:2.0.16"` a `artifacts` y compila sin más. Lee el error y ejecuta la orden que propone. Mira `git diff maven_install.json`.
5. **Lo transitivo.** En `app/.../Main.java`, importa `org.apache.commons.lang3.StringUtils` y úsala. Compila, lee el error `[strict]` y arréglalo en `app/BUILD.bazel`. Si tienes Maven, compara con `mvn compile` y `mvn dependency:analyze`.
6. **Dos versiones.** Añade `"com.google.guava:guava:32.1.3-jre"` a `artifacts` y ejecuta `REPIN=1 bazel run @maven//:pin`. ¿Qué avisa y cuál queda? Búscalo en `conflict_resolution`. Deshaz el cambio y vuelve a fijar.
7. **Quién más aporta.** Quita `known_contributing_modules` de `MODULE.bazel` y compila: lee el aviso. ¿Qué artefactos de `maven_install.json` vienen de ese módulo?
8. **El lockfile desde cero.** Borra `maven_install.json`, crea uno vacío y vuelve a generarlo. Compara con el original: ¿cambió algo?
9. **En limpio.** `bazel clean && bazel build //...`. Anota el tiempo: ¿se descargó algo?
10. Añade una dependencia que uses de verdad en `core` (por ejemplo, `org.apache.commons:commons-text:1.13.0`), fija las versiones y úsala en `Saludador`.
