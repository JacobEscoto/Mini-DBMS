package com.minidbms.almacen;

import java.io.File;
import java.io.IOException;

public final class Exportador {

    public enum TipoExportacion {
        JSON,
        XML
    }

    private Exportador() {}

    public static void convertir(TipoExportacion tipo, File destino) throws Exception {
        if (tipo == null) {
            throw new IllegalArgumentException("El tipo de exportación no puede ser nulo");
        }
        if (destino == null || (destino.exists() && destino.isDirectory())) {
            throw new IllegalArgumentException("El archivo destino no es válido");
        }
        switch (tipo) {
            case JSON -> {
                aJson(destino);
            }
            case XML -> {
                aXml(destino);
            }
        }
    }

    private static void aJson(File destino) throws IOException {
        // TODO
    }

    private static void aXml(File destino) throws IOException {
        // TODO
    }
}
