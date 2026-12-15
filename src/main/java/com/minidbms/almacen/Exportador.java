package com.minidbms.almacen;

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

    private Exportador() {}

    public static void convertir(
            TipoExportacion tipo, File destino, ArchivoDatos archivoDatos, Metadata metadata)
            throws IOException {
        if (tipo == null) {
            throw new IllegalArgumentException("El tipo de exportación no puede ser nulo");
        }
        if (destino == null || (destino.exists() && destino.isDirectory())) {
            throw new IllegalArgumentException("El archivo destino no es válido");
        }
        switch (tipo) {
            case JSON -> {
                aJson(destino, archivoDatos, metadata);
            }
            case XLSX -> {
                aExcel(destino, archivoDatos, metadata);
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

    private static void aJson(File destino, ArchivoDatos archivoDatos, Metadata metadata)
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

            bw.write("  \"registrosActivos\": " + metadata.obtenerRegistrosActivos() + ",\n");
            bw.write("  \"registros\": [\n");

            long offsetActual = ArchivoDatos.TAMANIO_ENCABEZADO;
            long tamanioArchivo = archivoDatos.obtenerTamanioArchivo();
            boolean esPrimerRegistro = true;

            List<Campo> campos = metadata.obtenerCampos();
            while (offsetActual < tamanioArchivo) {
                Registro registro = archivoDatos.leerEnOffset(offsetActual, campos);
                if (registro.esActivo()) {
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

    private static void aExcel(File destino, ArchivoDatos archivoDatos, Metadata metadata)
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
                if (registro.esActivo()) {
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
}
