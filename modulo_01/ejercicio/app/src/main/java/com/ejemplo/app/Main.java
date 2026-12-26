package com.ejemplo.app;

import com.ejemplo.core.Saludador;
import com.ejemplo.texto.Formato;

public final class Main {
    public static void main(String[] args) {
        String nombre = args.length > 0 ? args[0] : "mundo";
        if (nombre.equals("--jdk")) {
            System.out.println("Java " + Runtime.version() + " en " + System.getProperty("java.home"));
            return;
        }
        System.out.println(Saludador.saludar(nombre));
        System.out.println(Formato.capitalizar("hasta luego."));
    }
}
