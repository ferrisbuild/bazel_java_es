# Ejercicio del módulo 3

El proyecto del módulo 2, ahora con pruebas de JUnit 5: Bazel 9.3.1, `rules_java` 10.0.0, `rules_jvm_external` 7.3 y `contrib_rules_jvm` 0.35.0. No necesitas Maven ni un JDK instalados para las órdenes de Bazel; las de Maven son opcionales, para comparar.

```
MODULE.bazel            contrib_rules_jvm y los cuatro artefactos de JUnit 5
maven_install.json      versiones y huellas fijadas (no se edita a mano)
.bazelrc                Java 21 y test --test_env=HOSTNAME=localhost
texto/                  FormatoTest (dos métodos)
core/                   SaludadorTest (un método)
app/                    sin pruebas
```

## Tareas

Antes de cada orden, escribe qué esperas ver. Después ejecútala.

1. **Ejecuta todo.** `bazel test //...`. ¿Cuántas líneas de resultado hay y cuántos métodos de prueba existen?
2. **Otra vez.** Repite la orden sin cambiar nada. Lee la última línea.
3. **Un cambio sin pruebas.** Cambia el texto de despedida en `app/.../Main.java` y ejecuta `bazel test //...`. ¿Cuántas se ejecutaron? Si tienes Maven, compara con `mvn test`.
4. **Rompe una.** Cambia `"Hola, "` por `"Buenas, "` en `core/.../Saludador.java`. Ejecuta `bazel test //...` y después añade `--test_output=errors`. ¿Qué prueba no se ejecutó y por qué? Restaura el archivo.
5. **La base.** Cambia el cuerpo de `Formato.capitalizar` (por ejemplo, `palabra.trim()`). ¿Qué pruebas se ejecutan? Explícalo con `bazel query 'rdeps(//..., //texto)'`.
6. **Un solo método.** `bazel test //texto:FormatoTest --test_filter=capitalizaLaPrimeraLetra`. Comprueba en `bazel-testlogs/texto/FormatoTest/test.xml` cuántos `<testcase>` hay.
7. **Sin `runtime_deps`.** Quita `runtime_deps` de `texto/BUILD.bazel` y ejecuta la prueba con `--test_output=errors`. Lee el error y restaura.
8. **Cinco segundos.** Comenta la última línea de `.bazelrc` y ejecuta `bazel test //...`. Mira el tiempo de cada prueba y vuelve a activarla.
9. **Una prueba nueva.** Escribe un método más en `SaludadorTest`. ¿Tienes que tocar `core/BUILD.bazel`? ¿Y si escribes una clase nueva?
