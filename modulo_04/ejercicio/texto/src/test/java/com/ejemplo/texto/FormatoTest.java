package com.ejemplo.texto;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class FormatoTest {
    @Test
    void capitalizaLaPrimeraLetra() {
        assertEquals("Duke", Formato.capitalizar("duke"));
    }

    @Test
    void dejaIgualLoQueYaEmpiezaEnMayuscula() {
        assertEquals("Duke", Formato.capitalizar("Duke"));
    }
}
