package com.ejemplo.texto;

import org.apache.commons.lang3.StringUtils;

public final class Formato {
    private Formato() {}

    public static String capitalizar(String palabra) {
        return StringUtils.capitalize(palabra);
    }
}
