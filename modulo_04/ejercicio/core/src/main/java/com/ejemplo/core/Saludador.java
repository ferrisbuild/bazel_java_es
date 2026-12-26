package com.ejemplo.core;

import com.ejemplo.texto.Formato;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public final class Saludador {
    private Saludador() {}

    public static String saludar(String nombre) {
        return saludo() + ", " + Formato.capitalizar(nombre) + ".";
    }

    public static String saludar(Persona persona) {
        return saludar(persona.getNombre());
    }

    private static String saludo() {
        Properties propiedades = new Properties();
        try (InputStream entrada = Saludador.class.getResourceAsStream("/saludos.properties")) {
            propiedades.load(entrada);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return propiedades.getProperty("saludo");
    }
}
