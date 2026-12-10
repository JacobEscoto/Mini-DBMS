package com.minidbms.modelo;

import com.minidbms.excepcion.ArchivoInvalidoException;
import com.minidbms.excepcion.CampoDuplicadoException;
import com.minidbms.excepcion.CampoInexistenteException;
import com.minidbms.utilidad.ValidadorTexto;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class Metadata {

    public static final int VERSION_FORMATO = 1;
    public static final String FIRMA_FORMATO = "DBMS-AFJ";
    public static final int TAMANIO_MINIMO_HUECO_DEFECTO = 25;

    private static final int CANTIDAD_INFO_ARCHIVO = 2;
    private static final int CANTIDAD_MIN_CAMPO_TEXTO = 5;
    private static final int CANTIDAD_MIN_CAMPO_NON_TEXTO = 4;

    private String nombreArchivo;
    private int versionFormato;

    private List<Campo> campos;
    private List<LlaveForanea> llavesForaneas;
    private List<DefinicionIndice> indices;

    private int siguienteCampoId;
    private int llavePrimariaId;

    // Avail List y política de reutilización
    private long inicioAvailList = -1L;
    private PoliticaReutilizacion politicaReutilizacion = PoliticaReutilizacion.FIRST_FIT;
    private int tamanioMinimoHueco = TAMANIO_MINIMO_HUECO_DEFECTO;

    // Contadores
    private int registrosActivos;
    private int registrosEliminados;
    private long bytesLibres;

    public Metadata(String nombreArchivo, int siguienteCampoId) {
        if (nombreArchivo == null) {
            throw new IllegalArgumentException("El nombre del archivo es nulo");
        } else if (nombreArchivo.trim().isEmpty() || nombreArchivo.trim().isBlank()) {
            throw new IllegalArgumentException("El nombre del archivo está vacío");
        }
        ValidadorTexto.validarCaracteresProhibidos(nombreArchivo);
        if (siguienteCampoId <= 0) {
            throw new IllegalArgumentException("El id del siguiente campo debe ser mayor que cero");
        }
        this.versionFormato = VERSION_FORMATO;
        this.nombreArchivo = nombreArchivo.trim();
        this.siguienteCampoId = siguienteCampoId;
        this.llavePrimariaId = -1;
        this.registrosActivos = 0;
        this.registrosEliminados = 0;
        this.bytesLibres = 0L;

        this.campos = new ArrayList<>();
        this.indices = new ArrayList<>();
        this.llavesForaneas = new ArrayList<>();
    }

    public Campo agregarCampo(
            String nombre,
            TipoCampo tipo,
            int longitudMaxima,
            boolean obligatorio,
            String valorPredeterminado,
            boolean llavePrimaria) {
        if (llavePrimaria) {
            if (llavePrimariaId != -1) {
                throw new IllegalStateException("El archivo ya tiene una llave primaria definida");
            }
            validarLlaveCandidata(tipo, obligatorio);
        }
        if (!esNombreUnico(nombre)) {
            throw new CampoDuplicadoException(nombreArchivo, nombre);
        }

        Campo campoNuevo =
                tipo == TipoCampo.TEXTO
                        ? new Campo(
                                siguienteCampoId,
                                nombre,
                                tipo,
                                longitudMaxima,
                                obligatorio,
                                valorPredeterminado)
                        : new Campo(
                                siguienteCampoId, nombre, tipo, obligatorio, valorPredeterminado);
        campos.add(campoNuevo);
        if (llavePrimaria) {
            establecerLlavePrimaria(siguienteCampoId);
        }
        siguienteCampoId++;
        return campoNuevo;
    }

    public void agregarCampo(Campo campo) {
        if (campo == null) {
            throw new IllegalArgumentException("El campo no debe ser nulo");
        }
        if (buscarCampoPorId(campo.obtenerId()) != null) {
            throw new CampoDuplicadoException(nombreArchivo, campo.obtenerNombre());
        }
        if (!esNombreUnico(campo.obtenerNombre())) {
            throw new CampoDuplicadoException(nombreArchivo, campo.obtenerNombre());
        }
        campos.add(campo);
        if (siguienteCampoId <= campo.obtenerId()) {
            siguienteCampoId = campo.obtenerId() + 1;
        }
    }

    public Campo buscarCampoPorId(int id) {
        return campos.stream().filter(campo -> campo.obtenerId() == id).findFirst().orElse(null);
    }

    public Campo buscarCampoPorNombre(String nombre) {
        if (nombre == null || nombre.isBlank()) {
            return null;
        }

        String nombreTrimmed = nombre.trim();
        return campos.stream()
                .filter(campo -> campo.obtenerNombre().equalsIgnoreCase(nombreTrimmed))
                .findFirst()
                .orElse(null);
    }

    public void renombrarCampo(int id, String nuevoNombre) {
        if (nuevoNombre == null || nuevoNombre.isBlank()) {
            throw new IllegalArgumentException("El nuevo nombre está vacío");
        }
        Campo campo = buscarCampoPorId(id);
        if (campo == null) {
            throw new CampoInexistenteException(nombreArchivo, id);
        }

        nuevoNombre = nuevoNombre.trim();
        Campo existente = buscarCampoPorNombre(nuevoNombre);
        if (existente != null && existente.obtenerId() != id) {
            throw new CampoDuplicadoException(nombreArchivo, nuevoNombre);
        }
        campo.renombrar(nuevoNombre);
    }

    public void reducirLongitudCampo(int id, int longitudMaxima) {
        Campo campo = buscarCampoPorId(id);
        if (campo == null) {
            throw new CampoInexistenteException(nombreArchivo, id);
        }
        campo.reducirLongitudMaxima(longitudMaxima);
    }

    public void cambiarTipoCampo(int id, TipoCampo nuevoTipo, int nuevaLongitud) {
        Campo campo = buscarCampoPorId(id);
        if (campo == null) {
            throw new CampoInexistenteException(nombreArchivo, id);
        }
        if (esLlavePrimaria(id)) {
            validarLlaveCandidata(nuevoTipo, campo.esObligatorio());
        }
        campo.cambiarTipo(nuevoTipo, nuevaLongitud);
    }

    public void borrarCampo(int id) {
        Campo campo = buscarCampoPorId(id);
        if (campo == null) {
            throw new CampoInexistenteException(nombreArchivo, id);
        }
        if (esLlavePrimaria(id)) {
            throw new IllegalStateException(
                    "El campo no se puede eliminar porque es llave primaria.");
        }
        if (esLlaveForanea(id)) {
            throw new IllegalStateException(
                    "El campo no se puede eliminar porque está definido como llave foránea");
        }
        indices.removeIf(idx -> idx.campoId() == id);
        campos.remove(campo);
    }

    public void establecerLlavePrimaria(int id) {
        Campo campo = buscarCampoPorId(id);
        if (campo == null) {
            throw new CampoInexistenteException(nombreArchivo, id);
        }
        validarLlaveCandidata(campo.obtenerTipo(), campo.esObligatorio());
        if (llavePrimariaId != -1 && llavePrimariaId != id) {
            throw new IllegalStateException("Ya existe una llave primaria definida");
        }

        DefinicionIndice indiceExistente = buscarIndicePorCampo(id);
        if (indiceExistente != null && !indiceExistente.unico()) {
            throw new IllegalStateException("El índice de la llave primaria debe ser único");
        }
        llavePrimariaId = id;
        if (indiceExistente == null) {
            String nombreIdx = nombreArchivo + "-pk_" + campo.obtenerNombre() + ".idx";
            indices.add(new DefinicionIndice(id, DefinicionIndice.ORDEN_DEFAULT, true, nombreIdx));
        }
    }

    public void agregarIndice(DefinicionIndice indice) {
        if (indice == null) {
            throw new IllegalArgumentException("La definición de índice no puede ser nula");
        }
        if (buscarCampoPorId(indice.campoId()) == null) {
            throw new CampoInexistenteException(nombreArchivo, indice.campoId());
        }
        if (buscarIndicePorCampo(indice.campoId()) != null) {
            throw new IllegalStateException(
                    "Ya existe un índice definido para el campo con ID: " + indice.campoId());
        }
        indices.add(indice);
    }

    public void eliminarIndice(int campoId) {
        if (esLlavePrimaria(campoId)) {
            throw new IllegalStateException("No se puede eliminar el índice de la llave primaria");
        }
        indices.removeIf(idx -> idx.campoId() == campoId);
    }

    public DefinicionIndice buscarIndicePorCampo(int campoId) {
        return indices.stream().filter(idx -> idx.campoId() == campoId).findFirst().orElse(null);
    }

    public void agregarLlaveForanea(LlaveForanea fk) {
        if (fk == null) {
            throw new IllegalArgumentException("La llave foránea es nula");
        }
        if (buscarCampoPorId(fk.campoId()) == null) {
            throw new CampoInexistenteException(nombreArchivo, fk.campoId());
        }
        boolean existente = llavesForaneas.stream().anyMatch(f -> f.campoId() == fk.campoId());
        if (existente) {
            throw new IllegalStateException(
                    "El campo con ID " + fk.campoId() + " ya tiene una llave foránea asociada");
        }
        llavesForaneas.add(fk);
    }

    public void eliminarLlaveForanea(int campoId) {
        llavesForaneas.removeIf(fk -> fk.campoId() == campoId);
    }

    public LlaveForanea buscarLlaveForaneaPorCampo(int campoId) {
        return llavesForaneas.stream()
                .filter(fk -> fk.campoId() == campoId)
                .findFirst()
                .orElse(null);
    }

    public String obtenerTextoLlaveForanea(int campoId) {
        LlaveForanea fk = buscarLlaveForaneaPorCampo(campoId);
        if (fk == null) {
            return "---";
        }
        return fk.archivoRef() + " (ID: " + fk.campoIdRef() + ")";
    }

    private boolean esLlavePrimaria(int id) {
        return llavePrimariaId != -1 && llavePrimariaId == id;
    }

    private boolean esLlaveForanea(int id) {
        return llavesForaneas.stream().anyMatch(fk -> fk.campoId() == id);
    }

    private boolean esNombreUnico(String nombre) {
        return buscarCampoPorNombre(nombre) == null;
    }

    public String obtenerNombreArchivo() {
        return nombreArchivo;
    }

    public int obtenerVersionFormato() {
        return versionFormato;
    }

    public void establecerFormatoArchivo(int nuevaVersionFormato) {
        if (nuevaVersionFormato <= 0) {
            throw new IllegalArgumentException(
                    "La versión del formato del archivo debe ser mayor que cero");
        }
        this.versionFormato = nuevaVersionFormato;
    }

    public List<Campo> obtenerCampos() {
        return List.copyOf(campos);
    }

    public List<DefinicionIndice> obtenerIndices() {
        return List.copyOf(indices);
    }

    public List<LlaveForanea> obtenerLlavesForaneas() {
        return List.copyOf(llavesForaneas);
    }

    public int obtenerLlavePrimariaId() {
        return llavePrimariaId;
    }

    public int obtenerCantidadCampos() {
        return campos.size();
    }

    public int obtenerPosicionCampo(int id) {
        for (int i = 0; i < campos.size(); i++) {
            if (campos.get(i).obtenerId() == id) {
                return i;
            }
        }
        throw new CampoInexistenteException(nombreArchivo, id);
    }

    public int obtenerPosicionLlavePrimaria() {
        if (llavePrimariaId == -1) {
            throw new IllegalStateException("El archivo no tiene llave primaria definida");
        }
        return obtenerPosicionCampo(llavePrimariaId);
    }

    public long obtenerInicioAvailList() {
        return inicioAvailList;
    }

    public void establecerInicioAvailList(long inicioAvailList) {
        if (inicioAvailList < -1L) {
            throw new IllegalArgumentException(
                    "El inicio de la avail list no puede ser menor que -1");
        }
        this.inicioAvailList = inicioAvailList;
    }

    public PoliticaReutilizacion obtenerPoliticaReutilizacion() {
        return politicaReutilizacion;
    }

    public void establecerPoliticaReutilizacion(PoliticaReutilizacion politica) {
        if (politica == null) {
            throw new IllegalArgumentException("La política de reutilización no puede ser nula");
        }
        this.politicaReutilizacion = politica;
    }

    public int obtenerTamanioMinimoHueco() {
        return tamanioMinimoHueco;
    }

    public void establecerTamanioMinimoHueco(int tamanioMinimoHueco) {
        if (tamanioMinimoHueco < TAMANIO_MINIMO_HUECO_DEFECTO) {
            throw new IllegalArgumentException(
                    "El tamaño mínimo del hueco debe ser al menos "
                            + TAMANIO_MINIMO_HUECO_DEFECTO
                            + " bytes");
        }
        this.tamanioMinimoHueco = tamanioMinimoHueco;
    }

    public int obtenerRegistrosActivos() {
        return registrosActivos;
    }

    public void establecerRegistrosActivos(int registrosActivos) {
        if (registrosActivos < 0) {
            throw new IllegalArgumentException("Los registros activos no pueden ser negativos");
        }
        this.registrosActivos = registrosActivos;
    }

    public void incrementarRegistrosActivos() {
        this.registrosActivos++;
    }

    public void reducirRegistrosActivos() {
        if (this.registrosActivos > 0) {
            this.registrosActivos--;
        }
    }

    public int obtenerRegistrosEliminados() {
        return registrosEliminados;
    }

    public void establecerRegistrosEliminados(int registrosEliminados) {
        if (registrosEliminados < 0) {
            throw new IllegalArgumentException("Los registros eliminados no pueden ser negativos");
        }
        this.registrosEliminados = registrosEliminados;
    }

    public void incrementarRegistrosEliminados() {
        this.registrosEliminados++;
    }

    public void reducirRegistrosEliminados() {
        if (this.registrosEliminados > 0) {
            this.registrosEliminados--;
        }
    }

    public long obtenerBytesLibres() {
        return bytesLibres;
    }

    public void establecerBytesLibres(long bytesLibres) {
        if (bytesLibres < 0L) {
            throw new IllegalArgumentException("Los bytes libres no pueden ser negativos");
        }
        this.bytesLibres = bytesLibres;
    }

    public void sumarBytesLibres(long bytes) {
        this.bytesLibres = Math.max(0L, this.bytesLibres + bytes);
    }

    public void restarBytesLibres(long bytes) {
        this.bytesLibres = Math.max(0L, this.bytesLibres - bytes);
    }

    public static Metadata leer(File archivo) throws ArchivoInvalidoException {
        if (archivo == null || !archivo.exists() || !archivo.isFile()) {
            throw new ArchivoInvalidoException("El archivo de metadata no existe o no es válido");
        }
        try (BufferedReader br =
                new BufferedReader(new FileReader(archivo, StandardCharsets.UTF_8))) {
            return leer(br);
        } catch (IOException ex) {
            throw new ArchivoInvalidoException(
                    "No se pudo abrir el archivo de metadata: " + ex.getMessage());
        }
    }

    public static Metadata leer(BufferedReader br) throws ArchivoInvalidoException {
        if (br == null) {
            throw new IllegalArgumentException("El buffer de lectura es nulo");
        }
        String linea;
        String seccion = "";

        String nombreArchivo = "";
        int versionFormato = VERSION_FORMATO;
        int siguienteCampoId = 1;
        int llavePrimariaId = -1;

        long inicioAvailList = -1L;
        PoliticaReutilizacion politica = PoliticaReutilizacion.FIRST_FIT;
        int tamanioMinHueco = TAMANIO_MINIMO_HUECO_DEFECTO;

        int registrosActivos = 0;
        int registrosEliminados = 0;
        long bytesLibres = 0L;

        List<Campo> camposLeidos = new ArrayList<>();
        List<DefinicionIndice> indicesLeidos = new ArrayList<>();
        List<LlaveForanea> fksLeidas = new ArrayList<>();

        boolean esPrimeraLinea = true;
        int numeroLinea = 0;
        try {
            while ((linea = br.readLine()) != null) {
                numeroLinea++;
                linea = linea.trim();
                if (linea.isEmpty()) {
                    continue;
                }

                if (esPrimeraLinea) {
                    if (!linea.equals(FIRMA_FORMATO)) {
                        throw new ArchivoInvalidoException(
                                "La firma del archivo no coincide: " + linea);
                    }
                    esPrimeraLinea = false;
                    continue;
                }

                if (linea.startsWith("[") && linea.endsWith("]")) {
                    seccion = linea.substring(1, linea.length() - 1).trim().toUpperCase();
                    continue;
                }

                if (seccion.isEmpty()) {
                    throw new ArchivoInvalidoException(
                            "Contenido inesperado antes de la primera sección: " + linea);
                }

                switch (seccion) {
                    case "ARCHIVO" -> {
                        String[] info = obtenerInformacion(linea, "=", CANTIDAD_INFO_ARCHIVO);
                        String clave = info[0].trim();
                        String valor = info[1].trim();

                        if (clave.equalsIgnoreCase("Nombre")) {
                            nombreArchivo = valor;
                        } else if (clave.equalsIgnoreCase("Version")) {
                            versionFormato = Integer.parseInt(valor);
                            if (versionFormato > VERSION_FORMATO || versionFormato < 1) {
                                throw new ArchivoInvalidoException(
                                        "La versión del formato del archivo es inválida: "
                                                + versionFormato);
                            }
                        } else if (clave.equalsIgnoreCase("CampoSiguienteId")) {
                            siguienteCampoId = Integer.parseInt(valor);
                        }
                    }
                    case "LLAVE_PRIMARIA" -> {
                        String[] info = obtenerInformacion(linea, "=", 2);
                        if (info[0].trim().equalsIgnoreCase("Campo")) {
                            llavePrimariaId = Integer.parseInt(info[1].trim());
                        }
                    }
                    case "CAMPOS" -> {
                        String[] info = linea.split("\\|", -1);
                        if (info.length < CANTIDAD_MIN_CAMPO_NON_TEXTO) {
                            throw new IllegalStateException("Línea de campo incompleta: " + linea);
                        }

                        int id = Integer.parseInt(info[0].trim());
                        String nombre = info[1].trim();
                        TipoCampo tipo = TipoCampo.valueOf(info[2].trim().toUpperCase());

                        int tamanio = 0;
                        boolean obligatorio;
                        String valorPredeterminado;

                        if (tipo == TipoCampo.TEXTO) {
                            if (info.length < CANTIDAD_MIN_CAMPO_TEXTO) {
                                throw new IllegalStateException(
                                        "El campo de texto no tiene la cantidad de datos esperado: "
                                                + linea);
                            }
                            tamanio = Integer.parseInt(info[3].trim());
                            obligatorio = parsearBooleano(info[4].trim());
                            valorPredeterminado =
                                    info.length > CANTIDAD_MIN_CAMPO_TEXTO ? info[5] : "";
                        } else {
                            obligatorio = parsearBooleano(info[3].trim());
                            valorPredeterminado =
                                    info.length > CANTIDAD_MIN_CAMPO_NON_TEXTO ? info[4] : "";
                        }

                        Campo campo =
                                tipo == TipoCampo.TEXTO
                                        ? new Campo(
                                                id,
                                                nombre,
                                                tipo,
                                                tamanio,
                                                obligatorio,
                                                valorPredeterminado)
                                        : new Campo(
                                                id, nombre, tipo, obligatorio, valorPredeterminado);
                        camposLeidos.add(campo);
                    }
                    case "INDICES" -> {
                        String[] info = obtenerInformacion(linea, "\\|", 4);
                        int campoId = Integer.parseInt(info[0].trim());
                        int orden = Integer.parseInt(info[1].trim());
                        boolean unico = parsearBooleano(info[2].trim());
                        String archivoIndice = info[3].trim();
                        indicesLeidos.add(
                                new DefinicionIndice(campoId, orden, unico, archivoIndice));
                    }
                    case "LLAVES_FORANEAS" -> {
                        String[] info = obtenerInformacion(linea, "\\|", 3);
                        int campoId = Integer.parseInt(info[0].trim());
                        String archivoRef = info[1].trim();
                        int campoIdRef = Integer.parseInt(info[2].trim());
                        fksLeidas.add(new LlaveForanea(campoId, archivoRef, campoIdRef));
                    }
                    case "AVAIL_LIST" -> {
                        String[] info = obtenerInformacion(linea, "=", 2);
                        String clave = info[0].trim();
                        String valor = info[1].trim();

                        if (clave.equalsIgnoreCase("Inicio")) {
                            inicioAvailList = Long.parseLong(valor);
                        } else if (clave.equalsIgnoreCase("Politica")) {
                            politica = PoliticaReutilizacion.valueOf(valor.toUpperCase());
                        } else if (clave.equalsIgnoreCase("TamanioMinimoHueco")) {
                            tamanioMinHueco = Integer.parseInt(valor);
                        }
                    }
                    case "CONTADORES" -> {
                        String[] info = obtenerInformacion(linea, "=", 2);
                        String clave = info[0].trim();
                        String valor = info[1].trim();

                        if (clave.equalsIgnoreCase("RegistrosActivos")) {
                            registrosActivos = Integer.parseInt(valor);
                        } else if (clave.equalsIgnoreCase("RegistrosEliminados")) {
                            registrosEliminados = Integer.parseInt(valor);
                        } else if (clave.equalsIgnoreCase("BytesLibres")) {
                            bytesLibres = Long.parseLong(valor);
                        }
                    }
                    default -> {
                        if (!seccion.isEmpty()) {
                            throw new ArchivoInvalidoException(
                                    "Sección desconocida en la metadata: [" + seccion + "]");
                        }
                    }
                }
            }
            if (esPrimeraLinea) {
                throw new ArchivoInvalidoException("El archivo de metadata está vacío");
            }
            Metadata metadata = new Metadata(nombreArchivo, siguienteCampoId);
            metadata.establecerFormatoArchivo(versionFormato);

            for (Campo campo : camposLeidos) {
                metadata.agregarCampo(campo);
            }

            for (DefinicionIndice idx : indicesLeidos) {
                metadata.agregarIndice(idx);
            }

            if (llavePrimariaId != -1) {
                metadata.establecerLlavePrimaria(llavePrimariaId);
            }

            for (LlaveForanea fk : fksLeidas) {
                metadata.agregarLlaveForanea(fk);
            }

            metadata.establecerInicioAvailList(inicioAvailList);
            metadata.establecerPoliticaReutilizacion(politica);
            metadata.establecerTamanioMinimoHueco(tamanioMinHueco);
            metadata.establecerRegistrosActivos(registrosActivos);
            metadata.establecerRegistrosEliminados(registrosEliminados);
            metadata.establecerBytesLibres(bytesLibres);

            return metadata;
        } catch (ArchivoInvalidoException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new ArchivoInvalidoException("No se pudo leer el archivo: " + ex.getMessage());
        } catch (NumberFormatException ex) {
            String ubicacion = (numeroLinea > 0) ? "Linea " + numeroLinea + ": " : "";
            throw new ArchivoInvalidoException(ubicacion + "se encontro un valor que no es número");
        } catch (IllegalStateException | IllegalArgumentException ex) {
            String ubicacion = (numeroLinea > 0) ? "Linea " + numeroLinea + ": " : "";
            throw new ArchivoInvalidoException(ubicacion + ex.getMessage());
        }
    }

    public void guardar(File archivo) throws IOException {
        if (archivo == null) {
            throw new IllegalArgumentException("El archivo destino no puede ser nulo");
        }
        if (!campos.isEmpty() && llavePrimariaId == -1) {
            throw new IllegalStateException("Se debe definir una llave primaria antes de guardar");
        }

        try (BufferedWriter bw =
                new BufferedWriter(new FileWriter(archivo, StandardCharsets.UTF_8))) {
            bw.write(FIRMA_FORMATO);
            bw.newLine();

            bw.write("[ARCHIVO]");
            bw.newLine();
            bw.write("Nombre=" + nombreArchivo);
            bw.newLine();
            bw.write("Version=" + versionFormato);
            bw.newLine();
            bw.write("CampoSiguienteId=" + siguienteCampoId);
            bw.newLine();

            bw.write("[LLAVE_PRIMARIA]");
            bw.newLine();
            bw.write("Campo=" + llavePrimariaId);
            bw.newLine();

            bw.write("[CAMPOS]");
            bw.newLine();
            for (Campo campo : campos) {
                bw.write(campo.toString());
                bw.newLine();
            }

            bw.write("[INDICES]");
            bw.newLine();
            for (DefinicionIndice idx : indices) {
                bw.write(
                        idx.campoId()
                                + "|"
                                + idx.orden()
                                + "|"
                                + idx.unico()
                                + "|"
                                + idx.archivoIndice());
                bw.newLine();
            }

            bw.write("[LLAVES_FORANEAS]");
            bw.newLine();
            for (LlaveForanea fk : llavesForaneas) {
                bw.write(fk.campoId() + "|" + fk.archivoRef() + "|" + fk.campoIdRef());
                bw.newLine();
            }

            bw.write("[AVAIL_LIST]");
            bw.newLine();
            bw.write("Inicio=" + inicioAvailList);
            bw.newLine();
            bw.write("Politica=" + politicaReutilizacion.name());
            bw.newLine();
            bw.write("TamanioMinimoHueco=" + tamanioMinimoHueco);
            bw.newLine();

            bw.write("[CONTADORES]");
            bw.newLine();
            bw.write("RegistrosActivos=" + registrosActivos);
            bw.newLine();
            bw.write("RegistrosEliminados=" + registrosEliminados);
            bw.newLine();
            bw.write("BytesLibres=" + bytesLibres);
            bw.newLine();
        }
    }

    private static String[] obtenerInformacion(String linea, String regex, int cantidad) {
        String[] info = linea.split(regex, 2);
        if (regex.equals("\\|")) {
            info = linea.split(regex, -1);
        }
        if (info.length < cantidad) {
            throw new IllegalStateException(
                    "La cantidad deseada de información no coincide con la información obtenida");
        }
        return info;
    }

    private static boolean parsearBooleano(String valor) {
        if (valor.equalsIgnoreCase("true")) {
            return true;
        }
        if (valor.equalsIgnoreCase("false")) {
            return false;
        }
        throw new IllegalStateException("Valor booleano no válido: " + valor);
    }

    private void validarLlaveCandidata(TipoCampo tipo, boolean obligatorio) {
        if (!obligatorio) {
            throw new IllegalStateException("La llave primaria debe ser un campo obligatorio");
        }
        if (tipo == TipoCampo.BOOLEANO) {
            throw new IllegalStateException("Un campo BOOLEANO no puede ser llave primaria");
        }
    }
}
