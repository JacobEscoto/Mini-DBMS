package com.minidbms.almacen;

import com.minidbms.modelo.Campo;
import com.minidbms.modelo.LlaveForanea;
import com.minidbms.modelo.Metadata;
import com.minidbms.modelo.Registro;
import com.minidbms.modelo.TipoCampo;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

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
                aExcel(destino);
            }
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
            bw.write("  \"archivo\": \"" + metadata.obtenerNombreArchivo() + "\",\n");
            bw.write(
                    "  \"llavePrimaria\": "
                            + (nombrePk.isEmpty() ? "null" : "\"" + nombrePk + "\"")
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
                                + nombreCampo
                                + "\", \"archivoRef\": \""
                                + fk.archivoRef()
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
                        bw.write("\"" + campo.obtenerNombre() + "\": ");

                        if (valor == null) {
                            bw.write("null");
                        } else if (campo.obtenerTipo() == TipoCampo.ENTERO
                                || campo.obtenerTipo() == TipoCampo.DECIMAL
                                || campo.obtenerTipo() == TipoCampo.BOOLEANO) {
                            bw.write(valor.toString());
                        } else {
                            bw.write("\"" + valor.toString() + "\"");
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

    private static void aExcel(File destino) throws IOException {
        // TODO
    }
}
