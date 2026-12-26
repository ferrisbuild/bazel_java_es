package com.ejemplo.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SaludadorTest {
    @Test
    void saludaConElNombreCapitalizado() {
        assertEquals("Hola, Duke.", Saludador.saludar("duke"));
    }
}
