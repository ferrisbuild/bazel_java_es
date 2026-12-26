# Ejercicio del módulo 1

Un proyecto Maven de tres módulos con Bazel agregado encima: Bazel 9.3.1 y `rules_java` 10.0.0. No necesitas un JDK instalado para las órdenes de Bazel: descarga el 21 que pide `.bazelrc`. Los `pom.xml` siguen ahí y Bazel no los lee.

```
MODULE.bazel            rules_java
.bazelrc                la versión de Java
pom.xml                 el proyecto Maven de siempre
texto/                  java_library sin dependencias
core/                   java_library que depende de texto
app/                    java_binary que usa core y texto
```

## Tareas

Antes de cada orden, escribe qué esperas ver. Después ejecútala.

1. **Compila y ejecuta.** `bazel run //app -- TuNombre`. Luego `bazel build //...` dos veces seguidas y compara las líneas `Elapsed time` y `processes`.
2. **Qué JDK corre.** `java -version` (si tienes Java instalado) y `bazel run //app -- --jdk`. Repite la segunda con `bazel --noworkspace_rc run //app -- --jdk`: ¿qué cambió y por qué?
3. **En limpio.** `bazel clean && bazel build //...`. ¿Cuánto se vuelve a pagar? Anota el número: el módulo 5 vuelve sobre él.
4. **Cambia un cuerpo.** En `core/src/main/java/com/ejemplo/core/Saludador.java`, cambia el texto `"Hola, "` y ejecuta `bazel build //app`. Lee la línea `processes`: ¿cuántas compilaciones hubo?
5. **Cambia una firma.** Agrega un parámetro `String... extra` a `saludar` y repite. ¿Qué número cambió? Deshaz los dos cambios.
6. **Dependencia indirecta.** Quita `"//texto"` de `deps` en `app/BUILD.bazel` y compila `//app`. Lee el error completo, incluida la orden de `buildozer` que propone. Restaura la línea.
7. **El jar ejecutable.** `bazel build //app:app_deploy.jar`, `unzip -l bazel-bin/app/app_deploy.jar` y `java -jar bazel-bin/app/app_deploy.jar TuNombre`.
8. **Dónde queda.** `ls bazel-bin/app/` y `file bazel-bin/app/app`. ¿Qué es `app` y qué es `app.jar`? Pide las rutas con `bazel cquery //app --output=files`.
9. **Con Maven, si lo tienes.** Copia el ejercicio a otro directorio, borra los `BUILD.bazel` y ejecuta `mvn compile`. Repite las tareas 4 y 6 allí: ¿qué módulos recompila tras cambiar un cuerpo? ¿Compila `app` sin declarar `texto` en su `pom.xml`? Después `mvn package` y `java -jar app/target/app-1.0.jar`.
10. Agrega un cuarto módulo `despedida` con una `java_library` que use `//texto`, y úsala desde `app`. Escribe su `BUILD.bazel` a mano.
