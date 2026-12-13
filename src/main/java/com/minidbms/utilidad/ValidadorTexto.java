package com.minidbms.utilidad;

public class ValidadorTexto {

    private static final String CHARS_PROHIBIDOS = "<>:\"/\\|?*";

    private ValidadorTexto() {}

    public static void validarNombreArchivo(String nombreArchivo) {
        if (nombreArchivo == null) {
            return;
        }

        for (int i = 0; i < CHARS_PROHIBIDOS.length(); i++) {
            char prohibido = CHARS_PROHIBIDOS.charAt(i);
            if (nombreArchivo.indexOf(prohibido) != -1) {
                throw new IllegalArgumentException(
                        "El nombre de archivo '"
                                + nombreArchivo
                                + "' contiene un carácter no válido: "
                                + prohibido);
            }
        }
    }
}
