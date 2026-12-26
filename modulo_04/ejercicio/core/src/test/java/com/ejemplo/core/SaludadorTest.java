package com.ejemplo.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SaludadorTest {
    @Test
    void saludaConElNombreCapitalizado() {
        assertEquals("Hola, Duke.", Saludador.saludar("duke"));
    }

    @Test
    void saludaAUnaPersona() {
        assertEquals("Hola, Duke.", Saludador.saludar(new Persona("duke")));
    }
}
