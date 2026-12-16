package com.minidbms.almacen;

import com.minidbms.arbolb.ArbolB;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.LlaveForanea;
import com.minidbms.modelo.Metadata;
import com.minidbms.modelo.Registro;
import com.minidbms.modelo.TipoCampo;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.streaming.SXSSFSheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

public final class Exportador {

    public enum TipoExportacion {
        JSON,
        XLSX
    }

    /**
     * @param posicion posicion del campo
     * @param texto criterio de la busqueda
     * @param inicio valor exacto / inicio de rango
     * @param fin final del rango
     * @param esRango indica si es busqueda por rango
     */
    public record FiltroBusqueda(
            int posicion, String texto, Object inicio, Object fin, boolean esRango) {}

    private Exportador() {}

    public static void convertir(
            TipoExportacion tipo, File destino, ArchivoDatos archivoDatos, Metadata metadata)
            throws IOException {
        convertir(tipo, destino, archivoDatos, metadata, null, metadata.obtenerRegistrosActivos());
    }

    public static void convertir(
            TipoExportacion tipo,
            File destino,
            ArchivoDatos archivoDatos,
            Metadata metadata,
            FiltroBusqueda filtro,
            int totalResultados)
            throws IOException {
        if (tipo == null) {
            throw new IllegalArgumentException("El tipo de exportación no puede ser nulo");
        }
        if (destino == null || (destino.exists() && destino.isDirectory())) {
            throw new IllegalArgumentException("El archivo destino no es válido");
        }
        switch (tipo) {
            case JSON -> {
                aJson(destino, archivoDatos, metadata, filtro, totalResultados);
            }
            case XLSX -> {
                aExcel(destino, archivoDatos, metadata, filtro);
            }
        }
    }

    public static void exportarLista(
            TipoExportacion tipo, File destino, List<Registro> registros, Metadata metadata)
            throws IOException {
        if (tipo == null) {
            throw new IllegalArgumentException("El tipo de exportación no puede ser nulo");
        }
        if (destino == null || (destino.exists() && destino.isDirectory())) {
            throw new IllegalArgumentException("El archivo destino no es válido");
        }
        switch (tipo) {
            case JSON -> aJsonLista(destino, registros, metadata);
            case XLSX -> aExcelLista(destino, registros, metadata);
        }
    }

    private static void aJson(
            File destino,
            ArchivoDatos archivoDatos,
            Metadata metadata,
            FiltroBusqueda filtro,
            int totalResultados)
            throws IOException {
        try (BufferedWriter bw =
                new BufferedWriter(new FileWriter(destino, StandardCharsets.UTF_8))) {
            int pkId = metadata.obtenerLlavePrimariaId();
            Campo campoPk = pkId != -1 ? metadata.buscarCampoPorId(pkId) : null;
            String nombrePk = campoPk != null ? campoPk.obtenerNombre() : "";

            bw.write("{\n");
            bw.write("  \"archivo\": \"" + validarJson(metadata.obtenerNombreArchivo()) + "\",\n");
            bw.write(
                    "  \"llavePrimaria\": "
                            + (nombrePk.isEmpty() ? "null" : "\"" + validarJson(nombrePk) + "\"")
                            + ",\n");

            List<LlaveForanea> fks = metadata.obtenerLlavesForaneas();
            bw.write("  \"llavesForaneas\": [");
            for (int i = 0; i < fks.size(); i++) {
                LlaveForanea fk = fks.get(i);
                Campo campoOrigen = metadata.buscarCampoPorId(fk.campoId());
                String nombreCampo =
                        campoOrigen != null
                                ? campoOrigen.obtenerNombre()
                                : String.valueOf(fk.campoId());
                if (i > 0) {
                    bw.write(", ");
                }
                bw.write(
                        "{\"campo\": \""
                                + validarJson(nombreCampo)
                                + "\", \"archivoRef\": \""
                                + validarJson(fk.archivoRef())
                                + "\", \"campoIdRef\": "
                                + fk.campoIdRef()
                                + "}");
            }
            bw.write("],\n");

            bw.write("  \"registrosActivos\": " + totalResultados + ",\n");
            bw.write("  \"registros\": [\n");

            long offsetActual = ArchivoDatos.TAMANIO_ENCABEZADO;
            long tamanioArchivo = archivoDatos.obtenerTamanioArchivo();
            boolean esPrimerRegistro = true;

            List<Campo> campos = metadata.obtenerCampos();
            while (offsetActual < tamanioArchivo) {
                Registro registro = archivoDatos.leerEnOffset(offsetActual, campos);
                if (registro.esActivo() && coincideFiltro(registro, campos, filtro)) {
                    if (!esPrimerRegistro) {
                        bw.write(",\n");
                    }
                    bw.write("    {");
                    for (int i = 0; i < campos.size(); i++) {
                        Campo campo = campos.get(i);
                        Object valor = registro.obtenerValor(i);
                        if (i > 0) {
                            bw.write(", ");
                        }
                        bw.write("\"" + validarJson(campo.obtenerNombre()) + "\": ");

                        if (valor == null) {
                            bw.write("null");
                        } else if (campo.obtenerTipo() == TipoCampo.ENTERO
                                || campo.obtenerTipo() == TipoCampo.DECIMAL
                                || campo.obtenerTipo() == TipoCampo.BOOLEANO) {
                            bw.write(valor.toString());
                        } else {
                            bw.write("\"" + validarJson(valor.toString()) + "\"");
                        }
                    }
                    bw.write("}");
                    esPrimerRegistro = false;
                }
                offsetActual += registro.obtenerLongitudTotal();
            }

            bw.write("\n  ]\n");
            bw.write("}\n");
        }
    }

    private static void aExcel(
            File destino, ArchivoDatos archivoDatos, Metadata metadata, FiltroBusqueda filtro)
            throws IOException {
        List<Campo> campos = metadata.obtenerCampos();
        int pkId = metadata.obtenerLlavePrimariaId();

        try (SXSSFWorkbook lib = new SXSSFWorkbook(100);
                FileOutputStream fos = new FileOutputStream(destino)) {
            SXSSFSheet hoja = lib.createSheet(metadata.obtenerNombreArchivo());
            hoja.trackAllColumnsForAutoSizing();

            // Negrita para encabezado
            CellStyle estiloEnc = lib.createCellStyle();
            Font fuenteNegrita = lib.createFont();
            fuenteNegrita.setBold(true);
            estiloEnc.setFont(fuenteNegrita);

            Row filaEnc = hoja.createRow(0);
            for (int i = 0; i < campos.size(); i++) {
                Campo campo = campos.get(i);
                Cell celda = filaEnc.createCell(i);
                String titulo =
                        campo.obtenerId() == pkId
                                ? campo.obtenerNombre() + " (PK)"
                                : campo.obtenerNombre();
                celda.setCellValue(titulo);
                celda.setCellStyle(estiloEnc);
            }

            int numFila = 1;
            long offsetActual = ArchivoDatos.TAMANIO_ENCABEZADO;
            long tamanioArchivo = archivoDatos.obtenerTamanioArchivo();

            while (offsetActual < tamanioArchivo) {
                Registro registro = archivoDatos.leerEnOffset(offsetActual, campos);
                if (registro.esActivo() && coincideFiltro(registro, campos, filtro)) {
                    Row fila = hoja.createRow(numFila++);
                    for (int j = 0; j < campos.size(); j++) {
                        Object valor = registro.obtenerValor(j);
                        Cell celda = fila.createCell(j);
                        if (valor == null) {
                            celda.setBlank();
                        } else if (valor instanceof Integer entero) {
                            celda.setCellValue(entero);
                        } else if (valor instanceof Double decimal) {
                            celda.setCellValue(decimal);
                        } else if (valor instanceof Boolean booleano) {
                            celda.setCellValue(booleano);
                        } else {
                            celda.setCellValue(valor.toString());
                        }
                    }
                }
                offsetActual += registro.obtenerLongitudTotal();
            }

            for (int i = 0; i < campos.size(); i++) {
                hoja.autoSizeColumn(i);
            }

            lib.write(fos);
            lib.dispose();
        }
    }

    private static void aJsonLista(File destino, List<Registro> registros, Metadata metadata)
            throws IOException {
        try (BufferedWriter bw =
                new BufferedWriter(new FileWriter(destino, StandardCharsets.UTF_8))) {
            int pkId = metadata.obtenerLlavePrimariaId();
            Campo campoPk = pkId != -1 ? metadata.buscarCampoPorId(pkId) : null;
            String nombrePk = campoPk != null ? campoPk.obtenerNombre() : "";

            bw.write("{\n");
            bw.write("  \"archivo\": \"" + validarJson(metadata.obtenerNombreArchivo()) + "\",\n");
            bw.write(
                    "  \"llavePrimaria\": "
                            + (nombrePk.isEmpty() ? "null" : "\"" + validarJson(nombrePk) + "\"")
                            + ",\n");

            List<LlaveForanea> fks = metadata.obtenerLlavesForaneas();
            bw.write("  \"llavesForaneas\": [");
            for (int i = 0; i < fks.size(); i++) {
                LlaveForanea fk = fks.get(i);
                Campo campoOrigen = metadata.buscarCampoPorId(fk.campoId());
                String nombreCampo =
                        campoOrigen != null
                                ? campoOrigen.obtenerNombre()
                                : String.valueOf(fk.campoId());
                if (i > 0) {
                    bw.write(", ");
                }
                bw.write(
                        "{\"campo\": \""
                                + validarJson(nombreCampo)
                                + "\", \"archivoRef\": \""
                                + validarJson(fk.archivoRef())
                                + "\", \"campoIdRef\": "
                                + fk.campoIdRef()
                                + "}");
            }
            bw.write("],\n");

            bw.write("  \"registrosActivos\": " + registros.size() + ",\n");
            bw.write("  \"registros\": [\n");

            List<Campo> campos = metadata.obtenerCampos();
            for (int r = 0; r < registros.size(); r++) {
                if (r > 0) {
                    bw.write(",\n");
                }
                Registro registro = registros.get(r);
                bw.write("    {");
                for (int i = 0; i < campos.size(); i++) {
                    Campo campo = campos.get(i);
                    Object valor = registro.obtenerValor(i);
                    if (i > 0) {
                        bw.write(", ");
                    }
                    bw.write("\"" + validarJson(campo.obtenerNombre()) + "\": ");

                    if (valor == null) {
                        bw.write("null");
                    } else if (campo.obtenerTipo() == TipoCampo.ENTERO
                            || campo.obtenerTipo() == TipoCampo.DECIMAL
                            || campo.obtenerTipo() == TipoCampo.BOOLEANO) {
                        bw.write(valor.toString());
                    } else {
                        bw.write("\"" + validarJson(valor.toString()) + "\"");
                    }
                }
                bw.write("}");
            }

            bw.write("\n  ]\n");
            bw.write("}\n");
        }
    }

    private static void aExcelLista(File destino, List<Registro> registros, Metadata metadata)
            throws IOException {
        List<Campo> campos = metadata.obtenerCampos();
        int pkId = metadata.obtenerLlavePrimariaId();

        try (SXSSFWorkbook lib = new SXSSFWorkbook(100);
                FileOutputStream fos = new FileOutputStream(destino)) {
            SXSSFSheet hoja = lib.createSheet(metadata.obtenerNombreArchivo());
            hoja.trackAllColumnsForAutoSizing();

            CellStyle estiloEnc = lib.createCellStyle();
            Font fuenteNegrita = lib.createFont();
            fuenteNegrita.setBold(true);
            estiloEnc.setFont(fuenteNegrita);

            Row filaEnc = hoja.createRow(0);
            for (int i = 0; i < campos.size(); i++) {
                Campo campo = campos.get(i);
                Cell celda = filaEnc.createCell(i);
                String titulo =
                        campo.obtenerId() == pkId
                                ? campo.obtenerNombre() + " (PK)"
                                : campo.obtenerNombre();
                celda.setCellValue(titulo);
                celda.setCellStyle(estiloEnc);
            }

            for (int r = 0; r < registros.size(); r++) {
                Registro registro = registros.get(r);
                Row fila = hoja.createRow(r + 1);
                for (int j = 0; j < campos.size(); j++) {
                    Object valor = registro.obtenerValor(j);
                    Cell celda = fila.createCell(j);
                    if (valor == null) {
                        celda.setBlank();
                    } else if (valor instanceof Integer entero) {
                        celda.setCellValue(entero);
                    } else if (valor instanceof Double decimal) {
                        celda.setCellValue(decimal);
                    } else if (valor instanceof Boolean booleano) {
                        celda.setCellValue(booleano);
                    } else {
                        celda.setCellValue(valor.toString());
                    }
                }
            }

            for (int i = 0; i < campos.size(); i++) {
                hoja.autoSizeColumn(i);
            }

            lib.write(fos);
            lib.dispose();
        }
    }

    private static String validarJson(String linea) {
        if (linea == null) {
            return "";
        }
        String normalizado = "";
        for (int i = 0; i < linea.length(); i++) {
            char caracter = linea.charAt(i);
            switch (caracter) {
                case '"' -> normalizado += "\\\"";
                case '\\' -> normalizado += "\\\\";
                case '\n' -> normalizado += "\\n";
                case '\t' -> normalizado += "\\t";
                default -> normalizado += caracter;
            }
        }
        return normalizado;
    }

    private static List<String> obtenerColumnasCruce(Metadata metadata1, Metadata metadata2) {

        List<String> columnas = new ArrayList<>();
        for (Campo campo : metadata1.obtenerCampos()) {
            columnas.add(metadata1.obtenerNombreArchivo() + "." + campo.obtenerNombre());
        }
        for (Campo campo : metadata2.obtenerCampos()) {
            columnas.add(metadata2.obtenerNombreArchivo() + "." + campo.obtenerNombre());
        }
        return columnas;
    }

    public static void exportarCruceExcel(
            File destino,
            ArchivoDatos archivo1,
            Metadata metadata1,
            int campoId1,
            ArchivoDatos archivo2,
            Metadata metadata2,
            int campoId2,
            ArbolB arbol,
            boolean incluirSinCoincidencia)
            throws IOException {

        List<String> columnas = obtenerColumnasCruce(metadata1, metadata2);
        try (SXSSFWorkbook libro = new SXSSFWorkbook(100);
                FileOutputStream fos = new FileOutputStream(destino)) {
            SXSSFSheet hoja = libro.createSheet("Cruce");
            Row encabezado = hoja.createRow(0);

            for (int i = 0; i < columnas.size(); i++) {
                encabezado.createCell(i).setCellValue(columnas.get(i));
            }
            int[] numeroFila = {1};
            CruzadorArchivos.recorrerCruce(
                    archivo1,
                    metadata1,
                    campoId1,
                    archivo2,
                    metadata2,
                    campoId2,
                    arbol,
                    incluirSinCoincidencia,
                    valores -> {
                        Row fila = hoja.createRow(numeroFila[0]++);
                        for (int i = 0; i < valores.length; i++) {
                            Cell celda = fila.createCell(i);
                            Object valor = valores[i];
                            if (valor == null) {
                                celda.setBlank();
                            } else if (valor instanceof Number numero) {
                                celda.setCellValue(numero.doubleValue());
                            } else if (valor instanceof Boolean booleano) {
                                celda.setCellValue(booleano);
                            } else {
                                celda.setCellValue(valor.toString());
                            }
                        }
                    });

            libro.write(fos);
            libro.dispose();
        }
    }

    public static void exportarCruceJson(
            File destino,
            ArchivoDatos archivo1,
            Metadata metadata1,
            int campoId1,
            ArchivoDatos archivo2,
            Metadata metadata2,
            int campoId2,
            ArbolB arbol,
            boolean incluirSinCoincidencia)
            throws IOException {
        List<String> columnas = obtenerColumnasCruce(metadata1, metadata2);
        try (BufferedWriter bw =
                new BufferedWriter(new FileWriter(destino, StandardCharsets.UTF_8))) {
            bw.write("[\n");
            boolean[] primeraFila = {true};
            CruzadorArchivos.recorrerCruce(
                    archivo1,
                    metadata1,
                    campoId1,
                    archivo2,
                    metadata2,
                    campoId2,
                    arbol,
                    incluirSinCoincidencia,
                    valores -> {
                        if (!primeraFila[0]) {
                            bw.write(",\n");
                        }
                        bw.write("  {");
                        for (int i = 0; i < valores.length; i++) {
                            if (i > 0) {
                                bw.write(", ");
                            }
                            bw.write("\"" + validarJson(columnas.get(i)) + "\": ");
                            Object valor = valores[i];
                            if (valor == null) {
                                bw.write("null");
                            } else if (valor instanceof Number || valor instanceof Boolean) {
                                bw.write(valor.toString());
                            } else {
                                bw.write("\"" + validarJson(valor.toString()) + "\"");
                            }
                        }

                        bw.write("}");
                        primeraFila[0] = false;
                    });

            bw.write("\n]");
        }
    }

    private static boolean coincideFiltro(
            Registro registro, List<Campo> campos, FiltroBusqueda filtro) {
        if (filtro == null) {
            return true;
        }

        if (filtro.posicion() == -1) {
            String criterio = filtro.texto().trim().toLowerCase();

            for (int i = 0; i < campos.size(); i++) {
                Object valor = registro.obtenerValor(i);
                String texto = valor == null ? "" : valor.toString().trim().toLowerCase();

                if (texto.contains(criterio)) {
                    return true;
                }
            }
            return false;
        }

        Object valor = registro.obtenerValor(filtro.posicion());
        if (valor == null) {
            return false;
        }

        if (filtro.esRango()) {
            return ArbolB.compararLlaves(valor, filtro.inicio()) >= 0
                    && ArbolB.compararLlaves(valor, filtro.fin()) <= 0;
        }
        return ArbolB.compararLlaves(valor, filtro.inicio()) == 0;
    }
}
