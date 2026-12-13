package com.minidbms.modelo;

import com.minidbms.excepcion.ArchivoInvalidoException;
import com.minidbms.excepcion.CampoDuplicadoException;
import com.minidbms.excepcion.CampoInexistenteException;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class Metadata {

    public static final int VERSION_FORMATO = 1;
    public static final int TAMANIO_MINIMO_HUECO_DEFECTO = 25;
    public static final byte[] FIRMA_FORMATO_BIN = "AFJMETA\0".getBytes(StandardCharsets.US_ASCII);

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
        agregarCampo(campo, false);
    }

    public void agregarCampo(Campo campo, boolean esLlavePrimaria) {
        if (campo == null) {
            throw new IllegalArgumentException("El campo no debe ser nulo");
        }
        if (buscarCampoPorId(campo.obtenerId()) != null) {
            throw new CampoDuplicadoException(nombreArchivo, campo.obtenerNombre());
        }
        if (!esNombreUnico(campo.obtenerNombre())) {
            throw new CampoDuplicadoException(nombreArchivo, campo.obtenerNombre());
        }
        if (esLlavePrimaria && llavePrimariaId != -1 && llavePrimariaId != campo.obtenerId()) {
            throw new IllegalStateException("Ya existe una llave primaria definida");
        }
        campos.add(campo);
        if (siguienteCampoId <= campo.obtenerId()) {
            siguienteCampoId = campo.obtenerId() + 1;
        }
        if (esLlavePrimaria) {
            establecerLlavePrimaria(campo.obtenerId());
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
        if (registrosActivos > 0) {
            throw new IllegalStateException(
                    "No se puede cambiar la llave primaria ya que hay registros activos");
        }
        Campo campo = buscarCampoPorId(id);
        if (campo == null) {
            throw new CampoInexistenteException(nombreArchivo, id);
        }
        if (esLlavePrimaria(id)) {
            return;
        }
        validarLlaveCandidata(campo.obtenerTipo(), campo.esObligatorio());

        DefinicionIndice indiceExistente = buscarIndicePorCampo(id);
        if (indiceExistente != null && !indiceExistente.unico()) {
            indices.removeIf(idx -> idx.campoId() == id);
            indiceExistente = null;
        }
        if (llavePrimariaId != -1) {
            indices.removeIf(idx -> idx.campoId() == llavePrimariaId);
        }

        llavePrimariaId = id;
        if (indiceExistente == null) {
            indices.add(
                    new DefinicionIndice(
                            id,
                            DefinicionIndice.ORDEN_DEFAULT,
                            true,
                            nombreIndiceLlavePrimaria(campo)));
        }
    }

    public void cambiarValorPredeterminado(int id, String valorPredeterminado) {
        if (registrosActivos > 0) {
            throw new IllegalStateException(
                    "No se puede modificar el valor predeterminado ya que hay registros activos");
        }
        Campo campo = buscarCampoPorId(id);
        if (campo == null) {
            throw new CampoInexistenteException(nombreArchivo, id);
        }
        validarValorPredeterminado(campo, valorPredeterminado);
        campo.cambiarValorPredeterminado(valorPredeterminado);
    }

    public void cambiarObligatoriedad(int id, boolean obligatorio) {
        if (registrosActivos > 0) {
            throw new IllegalStateException(
                    "No se puede modificar la obligatoriedad ya que hay registros activos");
        }
        Campo campo = buscarCampoPorId(id);
        if (campo == null) {
            throw new CampoInexistenteException(nombreArchivo, id);
        }
        if (!obligatorio && esLlavePrimaria(id)) {
            throw new IllegalStateException("La llave primaria debe ser un campo obligatorio");
        }
        campo.cambiarObligatoriedad(obligatorio);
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
        try (DataInputStream dis =
                new DataInputStream(new BufferedInputStream(new FileInputStream(archivo)))) {
            byte[] firma = new byte[FIRMA_FORMATO_BIN.length];
            dis.readFully(firma);
            if (!Arrays.equals(FIRMA_FORMATO_BIN, firma)) {
                throw new ArchivoInvalidoException("Firma inválida, no es un archivo *.mdbd");
            }
            int version = dis.readInt();
            if (version < 1 || version > VERSION_FORMATO) {
                throw new ArchivoInvalidoException("Versión no soportada: " + version);
            }

            String nombreArchivo = dis.readUTF();
            int siguienteCampoId = dis.readInt();
            int llavePrimariaId = dis.readInt();

            Metadata metadata = new Metadata(nombreArchivo, siguienteCampoId);
            metadata.establecerFormatoArchivo(version);

            int cantidadCampos = dis.readInt();
            TipoCampo[] tipos = TipoCampo.values();
            for (int i = 0; i < cantidadCampos; i++) {
                int id = dis.readInt();
                String nombre = dis.readUTF();
                int tipoOrd = dis.readByte();
                if (tipoOrd < 0 || tipoOrd >= tipos.length) {
                    throw new ArchivoInvalidoException("Tipo de campo no válido");
                }
                TipoCampo tipo = tipos[tipoOrd];
                int longMax = dis.readInt();
                boolean obligatorio = dis.readBoolean();
                String valorDefecto = dis.readUTF();

                Campo campo =
                        (tipo == TipoCampo.TEXTO)
                                ? new Campo(id, nombre, tipo, longMax, obligatorio, valorDefecto)
                                : new Campo(id, nombre, tipo, obligatorio, valorDefecto);

                metadata.agregarCampo(campo);
            }

            int cantidadIndices = dis.readInt();
            for (int i = 0; i < cantidadIndices; i++) {
                int campoId = dis.readInt();
                int orden = dis.readInt();
                boolean unico = dis.readBoolean();
                String archivoIndice = dis.readUTF();
                metadata.agregarIndice(new DefinicionIndice(campoId, orden, unico, archivoIndice));
            }

            if (cantidadCampos > 0 && llavePrimariaId == -1) {
                throw new ArchivoInvalidoException(
                        "El archivo de metadata tiene campos definidos pero no llave primaria");
            }
            if (llavePrimariaId != -1) {
                metadata.establecerLlavePrimaria(llavePrimariaId);
            }

            int cantidadForaneas = dis.readInt();
            for (int i = 0; i < cantidadForaneas; i++) {
                int campoId = dis.readInt();
                String archivoRef = dis.readUTF();
                int campoIdRef = dis.readInt();
                metadata.agregarLlaveForanea(new LlaveForanea(campoId, archivoRef, campoIdRef));
            }

            metadata.establecerInicioAvailList(dis.readLong());

            int politicaOrd = dis.readByte();
            PoliticaReutilizacion[] politicas = PoliticaReutilizacion.values();
            if (politicaOrd < 0 || politicaOrd >= politicas.length) {
                throw new ArchivoInvalidoException("Política de reutilización no válida");
            }
            metadata.establecerPoliticaReutilizacion(politicas[politicaOrd]);

            metadata.establecerTamanioMinimoHueco(dis.readInt());
            metadata.establecerRegistrosActivos(dis.readInt());
            metadata.establecerRegistrosEliminados(dis.readInt());
            metadata.establecerBytesLibres(dis.readLong());

            return metadata;
        } catch (ArchivoInvalidoException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw new ArchivoInvalidoException("Archivo de metadata corrupto: " + ex.getMessage());
        }
    }

    public void guardar(File archivo) throws IOException {
        if (archivo == null) {
            throw new IllegalArgumentException("El archivo destino no puede ser nulo");
        }
        if (!campos.isEmpty() && llavePrimariaId == -1) {
            throw new IllegalStateException("Se debe definir una llave primaria antes de guardar");
        }

        try (DataOutputStream dos =
                new DataOutputStream(new BufferedOutputStream(new FileOutputStream(archivo)))) {
            dos.write(FIRMA_FORMATO_BIN);
            dos.writeInt(versionFormato);
            dos.writeUTF(nombreArchivo);
            dos.writeInt(siguienteCampoId);
            dos.writeInt(llavePrimariaId);

            // Campos
            dos.writeInt(campos.size());
            for (Campo campo : campos) {
                dos.writeInt(campo.obtenerId());
                dos.writeUTF(campo.obtenerNombre());
                dos.writeByte(campo.obtenerTipo().ordinal());
                dos.writeInt(campo.obtenerLongitudMaxima());
                dos.writeBoolean(campo.esObligatorio());
                String def = campo.obtenerValorPredeterminado();
                dos.writeUTF(def != null ? def : "");
            }

            // Indices
            dos.writeInt(indices.size());
            for (DefinicionIndice idx : indices) {
                dos.writeInt(idx.campoId());
                dos.writeInt(idx.orden());
                dos.writeBoolean(idx.unico());
                dos.writeUTF(idx.archivoIndice());
            }

            // Llaves foráneas
            dos.writeInt(llavesForaneas.size());
            for (LlaveForanea fk : llavesForaneas) {
                dos.writeInt(fk.campoId());
                dos.writeUTF(fk.archivoRef());
                dos.writeInt(fk.campoIdRef());
            }

            dos.writeLong(inicioAvailList);
            dos.writeByte(politicaReutilizacion.ordinal());
            dos.writeInt(tamanioMinimoHueco);
            dos.writeInt(registrosActivos);
            dos.writeInt(registrosEliminados);
            dos.writeLong(bytesLibres);
        }
    }

    private void validarLlaveCandidata(TipoCampo tipo, boolean obligatorio) {
        if (!obligatorio) {
            throw new IllegalStateException("La llave primaria debe ser un campo obligatorio");
        }
        if (tipo == TipoCampo.BOOLEANO) {
            throw new IllegalStateException("Un campo BOOLEANO no puede ser llave primaria");
        }
    }

    private void validarValorPredeterminado(Campo campo, String valorPredeterminado) {
        if (valorPredeterminado == null || valorPredeterminado.isBlank()) {
            return;
        }

        TipoCampo tipo = campo.obtenerTipo();
        try {
            switch (tipo) {
                case ENTERO -> Integer.valueOf(valorPredeterminado);
                case DECIMAL -> Double.valueOf(valorPredeterminado);
                case FECHA -> LocalDate.parse(valorPredeterminado);
                case BOOLEANO -> {
                    if (!valorPredeterminado.equalsIgnoreCase("true")
                            && !valorPredeterminado.equalsIgnoreCase("false")) {
                        throw new IllegalArgumentException(
                                "El valor predeterminado de un campo BOOLEANO debe ser true o false");
                    }
                }
                case TEXTO -> {
                    if (valorPredeterminado.length() > campo.obtenerLongitudMaxima()) {
                        throw new IllegalArgumentException(
                                "El valor predeterminado excede la longitud máxima del campo");
                    }
                }
            }
        } catch (NumberFormatException | DateTimeParseException ex) {
            throw new IllegalArgumentException(
                    "El valor predeterminado no es válido para el tipo " + tipo);
        }
    }

    private String nombreIndiceLlavePrimaria(Campo campo) {
        return nombreArchivo + "-pk_" + campo.obtenerNombre() + ".idx";
    }
}
