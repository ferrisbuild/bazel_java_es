# Ejercicio del módulo 4

El proyecto del módulo 3, con un archivo de recursos y Lombok: Bazel 9.3.1, `rules_java` 10.0.0, `rules_jvm_external` 7.3, `contrib_rules_jvm` 0.35.0 y Lombok 1.18.48. No necesitas Maven ni un JDK instalados para las órdenes de Bazel; para la tarea 6 necesitas `jdb` (viene con cualquier JDK) o tu IDE.

```
core/src/main/resources/saludos.properties   el recurso que lee Saludador
core/src/main/java/.../Persona.java          clase con @Value de Lombok
core/BUILD.bazel                             resources, java_plugin y plugins
.bazelrc                                     build --nojava_header_compilation
```

## Tareas

Antes de cada orden, escribe qué esperas ver. Después ejecútala.

1. **Ejecuta todo.** `bazel test //...` y `bazel run //app -- "tu nombre"`.
2. **Sin recursos.** Quita la línea `resources` de `core/BUILD.bazel`. ¿Compila? ¿Qué pasa con `bazel run //app -- duke` y con `bazel test //...`? Restaura la línea y busca el archivo con `unzip -l bazel-bin/core/libcore.jar`.
3. **Sin plugin.** Quita `plugins = [":lombok"]` y compila `//core`. Lee el error y restaura.
4. **Con cabeceras.** Comenta la última línea de `.bazelrc` y ejecuta `bazel test //...`. ¿Qué target falla, el que usa Lombok o el que depende de él? Restaura.
5. **`generates_api`.** Con la línea de `.bazelrc` comentada, añade `generates_api = True` al `java_plugin` y compila. Lee el error. Deja todo como estaba.
6. **Depura.** En una terminal, `bazel run //app -- --debug duke`. En otra, `jdb -attach 5005`, `stop in com.ejemplo.core.Saludador.saludar(java.lang.String)`, `cont`, `locals`, `cont`. Repítelo sin `(java.lang.String)` y lee lo que responde jdb. Si usas un IDE, conéctalo al puerto 5005 como depuración remota.
7. **Depura una prueba.** `bazel test //core:SaludadorTest --java_debug` y conéctate igual.
8. **Una clase nueva.** Crea `texto/src/main/java/com/ejemplo/texto/Mayusculas.java` y compila `//texto` sin tocar el `BUILD.bazel`. ¿Está en el jar?
9. **En limpio.** `bazel clean && bazel test //...`. Apunta el tiempo y la línea de procesos: el módulo 5 parte de ahí.
