package com.ejemplo.texto;

public final class Formato {
    private Formato() {}

    public static String capitalizar(String palabra) {
        if (palabra.isEmpty()) {
            return palabra;
        }
        return palabra.substring(0, 1).toUpperCase() + palabra.substring(1);
    }
}
