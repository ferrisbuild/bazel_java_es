package com.ejemplo.core;

import com.ejemplo.texto.Formato;

public final class Saludador {
    private Saludador() {}

    public static String saludar(String nombre) {
        return "Hola, " + Formato.capitalizar(nombre) + ".";
    }
}
