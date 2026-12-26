package com.ejemplo.app;

import com.ejemplo.core.Saludador;
import com.ejemplo.texto.Formato;
import com.google.common.base.Splitter;

public final class Main {
    public static void main(String[] args) {
        String nombres = args.length > 0 ? args[0] : "mundo";
        for (String nombre : Splitter.on(',').trimResults().omitEmptyStrings().split(nombres)) {
            System.out.println(Saludador.saludar(nombre));
        }
        System.out.println(Formato.capitalizar("hasta luego."));
    }
}
