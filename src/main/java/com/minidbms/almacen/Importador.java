package com.minidbms.almacen;

import com.minidbms.excepcion.RegistroInvalidoException;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.Metadata;
import com.minidbms.modelo.Registro;
import com.minidbms.modelo.TipoCampo;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class Importador {

    public record MetricaImportador(
            int filasProcesadas, int filasTotales, int lineaError, String msgError) {}
    ;

    private Importador() {}

    public static MetricaImportador cargarCsv(
            File archivo, ArchivoDatos archivoDatos, Metadata metadata)
            throws RegistroInvalidoException, IOException {
        List<Campo> campos = metadata.obtenerCampos();
        if (campos.isEmpty()) {
            throw new RegistroInvalidoException(
                    "Se debe definir al menos un campo antes de importar registros");
        }

        int insertados = 0;
        int filasTotales = 0;
        int numLinea = 0;

        try (BufferedReader br =
                new BufferedReader(new FileReader(archivo, StandardCharsets.UTF_8))) {
            String linea;
            while ((linea = br.readLine()) != null) {
                numLinea++;
                if (linea.isBlank()) {
                    continue;
                }
                try {
                    List<String> columnas = dividirLinea(linea);

                    // se omite si la linea actual tiene los nombres de los campos
                    if (numLinea == 1 && columnas.size() == campos.size()) {
                        boolean esEncabezado = true;
                        for (int i = 0; i < campos.size(); i++) {
                            if (!columnas.get(i).equalsIgnoreCase(campos.get(i).obtenerNombre())) {
                                esEncabezado = false;
                                break;
                            }
                        }
                        if (esEncabezado) {
                            continue;
                        }
                    }

                    filasTotales++;

                    if (columnas.size() != campos.size()) {
                        throw new RegistroInvalidoException(
                                "El registro no es válido, se esperaban "
                                        + campos.size()
                                        + " valores");
                    }

                    Registro registro = construirRegistro(columnas, campos, numLinea);
                    archivoDatos.insertar(registro, metadata);
                    insertados++;
                } catch (RuntimeException ex) {
                    return new MetricaImportador(
                            insertados, filasTotales, numLinea, ex.getMessage());
                }
            }
        }

        return new MetricaImportador(insertados, filasTotales, -1, "");
    }

    private static List<String> dividirLinea(String lineaCsv) {
        List<String> columnas = new ArrayList<>();
        String actual = "";

        for (int i = 0; i < lineaCsv.length(); i++) {
            char caracter = lineaCsv.charAt(i);
            if (caracter == ',') {
                columnas.add(actual.trim());
                actual = "";
            } else {
                actual += caracter;
            }
        }
        columnas.add(actual.trim());
        return columnas;
    }

    private static Registro construirRegistro(
            List<String> valores, List<Campo> campos, int numeroRegistro)
            throws RegistroInvalidoException {
        Registro registro = new Registro(campos.size());

        for (int i = 0; i < campos.size(); i++) {
            Campo campo = campos.get(i);
            String valor = valores.get(i);

            if (valor == null || valor.isBlank()) {
                valor = campo.obtenerValorPredeterminado();
            }
            if (valor == null || valor.isBlank()) {
                if (campo.esObligatorio()) {
                    throw new RegistroInvalidoException(
                            "Registro "
                                    + numeroRegistro
                                    + " es obligatorio en campo: "
                                    + campo.obtenerNombre());
                }
                registro.establecerValor(i, null);
                continue;
            }

            if (campo.obtenerTipo() == TipoCampo.TEXTO
                    && valor.length() > campo.obtenerLongitudMaxima()) {
                throw new RegistroInvalidoException(
                        "Registro "
                                + numeroRegistro
                                + " excede la longitud maxima en campo: "
                                + campo.obtenerLongitudMaxima());
            }

            try {
                Object valorObj =
                        CodificadorRegistro.convertirDesdeTexto(campo.obtenerTipo(), valor);
                registro.establecerValor(i, valorObj);
            } catch (RuntimeException ex) {
                throw new RegistroInvalidoException(
                        "Registro "
                                + numeroRegistro
                                + " tiene valor incorrecto "
                                + valor
                                + " en "
                                + campo.obtenerNombre());
            }
        }
        return registro;
    }
}
