package com.minidbms.almacen;

import com.minidbms.controlador.Controlador;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class Importador {

    /**
     * Cantidad maxima de errores a almacenar en el mapa de metricas por importacion. El conteo de
     * lineas rechazas se calcula en obtenerFilasRechazadas()
     */
    private static final int MAX_ERRORES = 10;

    public record MetricaImportador(
            int filasProcesadas,
            int filasTotales,
            Map<Integer, String> lineasError,
            double tiempoMs) {
        public int obtenerFilasRechazadas() {
            return filasTotales - filasProcesadas;
        }
    }
    ;

    private Importador() {}

    public static MetricaImportador cargarCsv(
            File archivo, ArchivoDatos archivoDatos, Metadata metadata, Controlador controlador)
            throws RegistroInvalidoException, IOException {
        long inicio = System.nanoTime();
        List<Campo> campos = metadata.obtenerCampos();
        if (campos.isEmpty()) {
            throw new RegistroInvalidoException(
                    "Se debe definir al menos un campo antes de importar registros");
        }

        int insertados = 0;
        int filasTotales = 0;
        int numLinea = 0;

        Map<Integer, String> lineasRechazadas = new LinkedHashMap<>();

        try (BufferedReader br =
                new BufferedReader(new FileReader(archivo, StandardCharsets.UTF_8))) {
            String linea;
            while ((linea = br.readLine()) != null) {
                numLinea++;
                if (linea.isBlank()) {
                    continue;
                }
                try {
                    List<String> columnas = dividirLineaCsv(linea);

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
                    controlador.insertarRegistroImportado(registro);
                    insertados++;
                } catch (RegistroInvalidoException | RuntimeException ex) {
                    if (lineasRechazadas.size() < MAX_ERRORES) {
                        lineasRechazadas.put(numLinea, ex.getMessage());
                    }
                }
            }
        }

        double tiempoMs = (System.nanoTime() - inicio) / 1_000_000.0;
        return new MetricaImportador(insertados, filasTotales, lineasRechazadas, tiempoMs);
    }

    public static MetricaImportador cargarJson(
            File archivo, ArchivoDatos archivoDatos, Metadata metadata, Controlador controlador)
            throws RegistroInvalidoException, IOException {
        long inicio = System.nanoTime();
        List<Campo> campos = metadata.obtenerCampos();
        if (campos.isEmpty()) {
            throw new RegistroInvalidoException(
                    "Se debe definir al menos un campo antes de importar registros");
        }
        int insertados = 0;
        int registrosTotales = 0;
        int[] lineaActual = {1};
        Map<Integer, String> lineasRechazadas = new LinkedHashMap<>();

        try (BufferedReader br =
                new BufferedReader(new FileReader(archivo, StandardCharsets.UTF_8))) {
            String keyRegistros = "";
            int ch;
            boolean esArrayValido = false;
            while ((ch = br.read()) != -1) {
                char caracter = (char) ch;
                if (caracter == '\n') {
                    lineaActual[0]++;
                }
                if (keyRegistros.length() == 32) {
                    keyRegistros = keyRegistros.substring(1);
                }
                keyRegistros += caracter;

                if (keyRegistros.endsWith("\"registros\"")) {
                    while ((ch = br.read()) != -1) {
                        char cSig = (char) ch;
                        if (cSig == '\n') {
                            lineaActual[0]++;
                        } else if (cSig == '[') {
                            esArrayValido = true;
                            break;
                        }
                    }
                    break;
                }
            }
            if (!esArrayValido) {
                throw new RegistroInvalidoException(
                        "Formato JSON incorrecto. No se encontro un arreglo de registros");
            }

            String crudoJson;
            while ((crudoJson = leerSigObjetoJson(br, lineaActual)) != null) {
                registrosTotales++;
                int lineaObjeto = lineaActual[0];

                try {
                    List<String> valores = extraerValoresJson(crudoJson, campos);
                    Registro registro = construirRegistro(valores, campos, registrosTotales);
                    controlador.insertarRegistroImportado(registro);
                    insertados++;
                } catch (RegistroInvalidoException | RuntimeException ex) {
                    if (lineasRechazadas.size() < MAX_ERRORES) {
                        lineasRechazadas.put(lineaObjeto, ex.getMessage());
                    }
                }
            }
        }
        double tiempoMs = (System.nanoTime() - inicio) / 1_000_000.0;
        return new MetricaImportador(insertados, registrosTotales, lineasRechazadas, tiempoMs);
    }

    private static List<String> dividirLineaCsv(String lineaCsv) throws RegistroInvalidoException {
        List<String> columnas = new ArrayList<>();
        String actual = "";
        boolean entreComillas = false;
        boolean campoComillas = false;
        boolean comillaCerrada = false;

        for (int i = 0; i < lineaCsv.length(); i++) {
            char caracter = lineaCsv.charAt(i);
            if (entreComillas) {
                if (caracter == '"') {
                    if (i + 1 < lineaCsv.length() && lineaCsv.charAt(i + 1) == '"') {
                        actual += '"';
                        i++;
                    } else {
                        entreComillas = false;
                        comillaCerrada = true;
                    }
                } else {
                    actual += caracter;
                }
            } else {
                if (caracter == ',') {
                    columnas.add(campoComillas ? actual : actual.trim());
                    actual = "";
                    campoComillas = false;
                    comillaCerrada = false;
                } else if (caracter == '"') {
                    if (comillaCerrada || !actual.isBlank()) {
                        throw new RegistroInvalidoException("Comillas mal posicionadas");
                    }
                    actual = "";
                    entreComillas = true;
                    campoComillas = true;
                } else if (comillaCerrada && !Character.isWhitespace(caracter)) {
                    throw new RegistroInvalidoException(
                            "caracteres inesperados despues del cierre de comillas");
                } else if (!comillaCerrada) {
                    actual += caracter;
                }
            }
        }
        if (entreComillas) {
            throw new RegistroInvalidoException("Comillas sin cerrar al final de la linea");
        }

        columnas.add(campoComillas ? actual : actual.trim());
        return columnas;
    }

    private static String leerSigObjetoJson(BufferedReader br, int[] lineaActual)
            throws IOException, RegistroInvalidoException {
        String objStr = "";
        boolean dentroObj = false;
        boolean entreComillas = false;
        boolean esEscape = false;
        int llaves = 0;
        int ch;

        while ((ch = br.read()) != -1) {
            char caracter = (char) ch;
            if (caracter == '\n') {
                lineaActual[0]++;
            }

            if (!dentroObj) {
                if (caracter == '{') {
                    dentroObj = true;
                    llaves = 1;
                    objStr += caracter;
                } else if (caracter == ']') {
                    return null;
                }
            } else {
                objStr += caracter;
                if (esEscape) {
                    esEscape = false;
                } else if (caracter == '\\' && entreComillas) {
                    esEscape = true;
                } else if (caracter == '"') {
                    entreComillas = !entreComillas;
                } else if (!entreComillas) {
                    if (caracter == '{') {
                        llaves++;
                    } else if (caracter == '}') {
                        llaves--;
                        if (llaves == 0) {
                            return objStr;
                        }
                    }
                }
            }
        }

        if (dentroObj) {
            throw new RegistroInvalidoException(
                    "Objeto JSON sin cerrar en linea " + lineaActual[0]);
        }
        return null;
    }

    private static List<String> extraerValoresJson(String crudoJson, List<Campo> campos)
            throws RegistroInvalidoException {
        List<String> valores = new ArrayList<>();
        for (int i = 0; i < campos.size(); i++) {
            valores.add("");
        }

        String contenido = crudoJson.trim();
        if (contenido.startsWith("{") && contenido.endsWith("}")) {
            contenido = contenido.substring(1, contenido.length() - 1);
        }

        List<String> pares = new ArrayList<>();
        String actual = "";
        boolean entreComillas = false;
        boolean esEscape = false;

        for (int i = 0; i < contenido.length(); i++) {
            char caracter = contenido.charAt(i);
            if (esEscape) {
                actual += caracter;
                esEscape = false;
            } else if (caracter == '\\' && entreComillas) {
                actual += caracter;
                esEscape = true;
            } else if (caracter == '"') {
                entreComillas = !entreComillas;
                actual += caracter;
            } else if (caracter == ',' && !entreComillas) {
                pares.add(actual);
                actual = "";
            } else {
                actual += caracter;
            }
        }

        if (!actual.isEmpty()) {
            pares.add(actual);
        }

        for (int i = 0; i < pares.size(); i++) {
            String par = pares.get(i).trim();
            if (par.isEmpty()) {
                continue;
            }

            int idxDosPuntos = -1;
            entreComillas = false;
            for (int j = 0; j < par.length(); j++) {
                char caracter = par.charAt(j);
                if (caracter == '"') {
                    entreComillas = !entreComillas;
                } else if (caracter == ':' && !entreComillas) {
                    idxDosPuntos = j;
                    break;
                }
            }
            if (idxDosPuntos == -1) {
                throw new RegistroInvalidoException("Par inválido en objeto JSON");
            }

            String clave = par.substring(0, idxDosPuntos).trim();
            if (clave.length() >= 2 && clave.startsWith("\"") && clave.endsWith("\"")) {
                clave = clave.substring(1, clave.length() - 1);
            }

            String valor = par.substring(idxDosPuntos + 1).trim();
            if (valor.equalsIgnoreCase("null")) {
                valor = "";
            } else if (valor.length() >= 2 && valor.startsWith("\"") && valor.endsWith("\"")) {
                valor = valor.substring(1, valor.length() - 1);
                valor = normalizarValorCrudoJson(valor);
            }

            for (int j = 0; j < campos.size(); j++) {
                if (campos.get(j).obtenerNombre().equalsIgnoreCase(clave)) {
                    valores.set(j, valor);
                    break;
                }
            }
        }

        return valores;
    }

    private static String normalizarValorCrudoJson(String valorCrudo) {
        String valorNormalizado = "";
        for (int i = 0; i < valorCrudo.length(); i++) {
            char caracter = valorCrudo.charAt(i);
            if (caracter == '\\' && i + 1 < valorCrudo.length()) {
                char sig = valorCrudo.charAt(++i);
                switch (sig) {
                    case '"' -> valorNormalizado += '"';
                    case '\\' -> valorNormalizado += '\\';
                    case 'n' -> valorNormalizado += '\n';
                    default -> valorNormalizado += sig;
                }
            } else {
                valorNormalizado += caracter;
            }
        }
        return valorNormalizado;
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
