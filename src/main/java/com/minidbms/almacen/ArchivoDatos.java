package com.minidbms.almacen;

import com.minidbms.arbolb.ArbolB;
import com.minidbms.arbolb.Clave;
import com.minidbms.availlist.AvailList;
import com.minidbms.availlist.AvailList.Reserva;
import com.minidbms.availlist.Hueco;
import com.minidbms.excepcion.ArchivoInvalidoException;
import com.minidbms.excepcion.RegistroInvalidoException;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.Metadata;
import com.minidbms.modelo.PoliticaReutilizacion;
import com.minidbms.modelo.Registro;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public class ArchivoDatos {

    // Representacion de cada bloque del archivo de datos
    public record MapaBloque(long offset, int tamanio, boolean activo, String label) {}

    public record ResultadoSecuencial(List<Registro> registros, int lecturasEnDisco) {}

    public record PaginaRegistros(List<Registro> registros, int totalCoincidencias) {}

    public static final int VERSION_FORMATO = 1;
    private static final byte[] FIRMA = "AFJDATA\0".getBytes(StandardCharsets.US_ASCII);
    private static final int TAMANIO_FIRMA = FIRMA.length;
    public static final int TAMANIO_ENCABEZADO = TAMANIO_FIRMA + Integer.BYTES + Long.BYTES;

    private RandomAccessFile raf;
    private AvailList availList;

    public void abrir(File archivo, Metadata metadata)
            throws IOException, ArchivoInvalidoException {
        if (archivo == null) {
            throw new IllegalArgumentException("El archivo .dat no puede ser nulo");
        }
        if (metadata == null) {
            throw new IllegalArgumentException("La metadata no puede ser nula");
        }
        if (estaAbierto()) {
            cerrar();
        }

        boolean esNuevo = !archivo.exists() || archivo.length() == 0;
        this.raf = new RandomAccessFile(archivo, "rw"); // rw: r - read; w - write

        if (esNuevo) {
            escribirEncabezadoInicial();
        } else {
            try {
                validarEncabezado();
            } catch (ArchivoInvalidoException ex) {
                cerrar();
                throw ex;
            }
        }

        this.availList
                = new AvailList(raf, TAMANIO_ENCABEZADO, metadata.obtenerTamanioMinimoHueco());
    }

    private void escribirEncabezadoInicial() throws IOException {
        raf.seek(0);
        raf.write(FIRMA);
        raf.writeInt(VERSION_FORMATO);
        raf.writeLong(Hueco.NULO);
    }

    // Valida que la firma y la versión del archivo sean veredictas
    private void validarEncabezado() throws IOException, ArchivoInvalidoException {
        if (raf.length() < TAMANIO_ENCABEZADO) {
            throw new ArchivoInvalidoException("El archivo .dat está incompleto");
        }
        raf.seek(0);
        byte[] firmaObtenida = new byte[TAMANIO_FIRMA];
        raf.readFully(firmaObtenida);
        if (!Arrays.equals(FIRMA, firmaObtenida)) {
            throw new ArchivoInvalidoException(
                    "Firma no válida, no corresponde al archivo .dat del sistema de Mini DBMS");
        }
        int version = raf.readInt();
        if (version != VERSION_FORMATO) {
            throw new ArchivoInvalidoException(
                    "La versión del archivo no es soportado: " + version);
        }
    }

    // Inserta registro en un hueco aplicando la política de reutilización indicada
    public long insertar(Registro registro, Metadata metadata)
            throws IOException, RegistroInvalidoException {
        verificarAbierto();
        if (metadata == null) {
            throw new IllegalArgumentException("La metadata no puede ser nula");
        }

        availList.establecerTamanioMinimoHueco(metadata.obtenerTamanioMinimoHueco());
        registro.establecerActivo(true);

        List<Campo> campos = metadata.obtenerCampos();
        int tamanioRegistro = CodificadorRegistro.calcularTamanioMinimo(registro, campos);
        int tamanioBloqueAsignar = Math.max(tamanioRegistro, Hueco.TAMANIO_MIN_ESTRUCTURA);

        PoliticaReutilizacion politica = metadata.obtenerPoliticaReutilizacion();
        validarLlavePrimariaUnica(registro, metadata, -1);
        Reserva reserva = availList.reservarBloque(tamanioBloqueAsignar, politica);

        long offsetDest;
        byte[] bloqueBytes;

        if (reserva != null) {
            offsetDest = reserva.offset();
            bloqueBytes = CodificadorRegistro.codificar(registro, campos, reserva.tamanioBloque());
        } else {
            offsetDest = raf.length();
            bloqueBytes = CodificadorRegistro.codificar(registro, campos, tamanioBloqueAsignar);
        }

        raf.seek(offsetDest);
        raf.write(bloqueBytes);
        registro.establecerOffset(offsetDest);

        metadata.incrementarRegistrosActivos();
        sincronizarMetadata(metadata);
        return offsetDest;
    }

    public long modificar(Registro registro, long offsetActual, Metadata metadata)
            throws IOException, RegistroInvalidoException {
        verificarAbierto();
        if (registro == null) {
            throw new IllegalArgumentException("El registro no puede ser nulo");
        }
        if (metadata == null) {
            throw new IllegalArgumentException("La metadata no puede ser nula");
        }

        List<Campo> campos = metadata.obtenerCampos();
        Registro registroActual = leerEnOffset(offsetActual, campos);
        if (!registroActual.esActivo()) {
            throw new IllegalStateException("No se puede modificar un registro eliminado");
        }

        validarLlavePrimariaUnica(registro, metadata, offsetActual);

        availList.establecerTamanioMinimoHueco(metadata.obtenerTamanioMinimoHueco());
        registro.establecerActivo(true);
        int tamanioNuevo
                = Math.max(
                        CodificadorRegistro.calcularTamanioMinimo(registro, campos),
                        Hueco.TAMANIO_MIN_ESTRUCTURA);
        int tamanioActual = registroActual.obtenerLongitudTotal();

        if (tamanioNuevo <= tamanioActual) {
            int sobrante = tamanioActual - tamanioNuevo;
            int tamanioFinal
                    = sobrante >= availList.obtenerTamanioMinimoHueco()
                    ? tamanioNuevo
                    : tamanioActual;
            byte[] bloqueBytes = CodificadorRegistro.codificar(registro, campos, tamanioFinal);

            raf.seek(offsetActual);
            raf.write(bloqueBytes);
            registro.establecerOffset(offsetActual);

            if (tamanioFinal < tamanioActual) {
                availList.liberarBloque(offsetActual + tamanioFinal, tamanioActual - tamanioFinal);
            }
            sincronizarMetadata(metadata);
            return offsetActual;
        }

        Reserva reserva
                = availList.reservarBloque(tamanioNuevo, metadata.obtenerPoliticaReutilizacion());
        long nuevoOffset = reserva == null ? raf.length() : reserva.offset();
        int tamanioFinal = reserva == null ? tamanioNuevo : reserva.tamanioBloque();
        byte[] bloqueBytes = CodificadorRegistro.codificar(registro, campos, tamanioFinal);

        raf.seek(nuevoOffset);
        raf.write(bloqueBytes);
        registro.establecerOffset(nuevoOffset);

        availList.liberarBloque(offsetActual, tamanioActual);
        sincronizarMetadata(metadata);
        return nuevoOffset;
    }

    // Elimina registro y fusiona los bloques en la Avail List
    public void eliminar(long offset, Metadata metadata) throws IOException {
        verificarAbierto();
        if (metadata == null) {
            throw new IllegalArgumentException("La metadata no puede ser nula");
        }
        if (offset < TAMANIO_ENCABEZADO
                || offset + CodificadorRegistro.BYTES_FIJOS_BLOQUE > raf.length()) {
            throw new IllegalArgumentException("Offset no válido para eliminar " + offset);
        }

        raf.seek(offset);
        int tamanioBloque = raf.readInt();
        byte estado = raf.readByte();

        if (tamanioBloque < Hueco.TAMANIO_MIN_ESTRUCTURA || offset + tamanioBloque > raf.length()) {
            throw new IllegalStateException("Tamaño del bloque inválido en offset " + offset);
        }
        if (estado != CodificadorRegistro.ESTADO_ACTIVO) {
            throw new IllegalStateException(
                    "El bloque en offset " + offset + " ya estaba elimiando");
        }

        availList.liberarBloque(offset, tamanioBloque);
        metadata.reducirRegistrosActivos();
        metadata.incrementarRegistrosEliminados();
        sincronizarMetadata(metadata);
    }

    // Devuelve el registro, aunque sea un hueco
    public Registro leerEnOffset(long offset, List<Campo> campos) throws IOException {
        verificarAbierto();
        if (offset < TAMANIO_ENCABEZADO
                || offset + CodificadorRegistro.BYTES_FIJOS_BLOQUE > raf.length()) {
            throw new IllegalArgumentException("Offset fuera de rango");
        }

        raf.seek(offset);
        int tamanioBloque = raf.readInt();
        if (tamanioBloque < CodificadorRegistro.BYTES_FIJOS_BLOQUE
                || offset + tamanioBloque > raf.length()) {
            throw new IllegalStateException("Tamaño del bloque inválido en offset " + offset);
        }

        byte[] bloque = new byte[tamanioBloque];
        raf.seek(offset);
        raf.readFully(bloque);
        return CodificadorRegistro.decodificar(offset, bloque, campos);
    }

    public List<Registro> leerPagina(int numPagina, int tamanioPagina, List<Campo> campos)
            throws IOException {
        verificarAbierto();
        if (numPagina < 1 || tamanioPagina < 1) {
            throw new IllegalArgumentException("La página y su tamaño deben ser mayores que cero");
        }
        List<Registro> pagina = new ArrayList<>();
        int salto = (numPagina - 1) * tamanioPagina;
        int vistos = 0;
        long offsetActual = TAMANIO_ENCABEZADO;

        while (offsetActual < raf.length() && pagina.size() < tamanioPagina) {
            Registro registro = leerEnOffset(offsetActual, campos);
            if (registro.esActivo()) {
                if (vistos >= salto) {
                    pagina.add(registro);
                }
                vistos++;
            }
            offsetActual += registro.obtenerLongitudTotal();
        }
        return pagina;
    }

    public PaginaRegistros buscarPorCampoSecuencialPaginado(
            int posCampo, Object valorBuscado, int numPagina, int tamPagina, List<Campo> campos)
            throws IOException {
        verificarAbierto();
        if (numPagina < 1 || tamPagina < 1) {
            throw new IllegalArgumentException("La pagina y su tamanio deben ser mayores que cero");
        }

        List<Registro> pagina = new ArrayList<>();
        int salto = (numPagina - 1) * tamPagina;
        int coincidencias = 0;
        long offsetActual = TAMANIO_ENCABEZADO;

        while (offsetActual < raf.length()) {
            Registro registro = leerEnOffset(offsetActual, campos);
            if (registro.esActivo()
                    && Objects.equals(valorBuscado, registro.obtenerValor(posCampo))) {
                if (coincidencias >= salto && pagina.size() < tamPagina) {
                    pagina.add(registro);
                }
                coincidencias++;
            }
            offsetActual += registro.obtenerLongitudTotal();
        }
        return new PaginaRegistros(pagina, coincidencias);
    }

    public PaginaRegistros busquedaSecuencialPaginada(
            String criterio,
            boolean coincideExacto,
            int numPagina,
            int tamPagina,
            List<Campo> campos)
            throws IOException {
        verificarAbierto();
        if (numPagina < 1 || tamPagina < 1) {
            throw new IllegalArgumentException("La pagina y su tamanio deben ser mayores que cero");
        }
        String filtro = criterio == null ? "" : criterio.trim().toLowerCase();
        List<Registro> pagina = new ArrayList<>();
        int salto = (numPagina - 1) * tamPagina;
        int coincidencias = 0;
        long offsetActual = TAMANIO_ENCABEZADO;

        while (offsetActual < raf.length()) {
            Registro registro = leerEnOffset(offsetActual, campos);
            if (registro.esActivo()) {
                boolean coincideRegistro = false;
                for (int i = 0; i < campos.size(); i++) {
                    Object valor = registro.obtenerValor(i);
                    String textoValor = valor == null ? "" : valor.toString().trim().toLowerCase();
                    boolean coincide
                            = coincideExacto
                                    ? textoValor.equals(filtro)
                                    : textoValor.contains(filtro);
                    if (coincide) {
                        coincideRegistro = true;
                        break;
                    }
                }
                if (coincideRegistro) {
                    if (coincidencias >= salto && pagina.size() < tamPagina) {
                        pagina.add(registro);
                    }
                    coincidencias++;
                }
            }
            offsetActual += registro.obtenerLongitudTotal();
        }
        return new PaginaRegistros(pagina, coincidencias);
    }

    // Recorre los registros activos en el archivo, luego inserta la llave y offset en el arbol
    public void poblar(ArbolB arbol, int campoId, Metadata metadata) throws IOException {
        verificarAbierto();
        List<Campo> campos = metadata.obtenerCampos();
        int pos = metadata.obtenerPosicionCampo(campoId);
        if (pos < 0) {
            return;
        }

        long offsetActual = TAMANIO_ENCABEZADO;
        while (offsetActual < raf.length()) {
            Registro registro = leerEnOffset(offsetActual, campos);
            if (registro.esActivo()) {
                Object valor = registro.obtenerValor(pos);
                if (valor != null) {
                    arbol.insertar(new Clave(valor, offsetActual));
                }
            }
            offsetActual += registro.obtenerLongitudTotal();
        }
    }

    public List<MapaBloque> obtenerMapaBloques(Metadata metadata) throws IOException {
        verificarAbierto();
        List<MapaBloque> bloques = new ArrayList<>();
        List<Campo> campos = metadata.obtenerCampos();
        int posPk = metadata.obtenerPosicionLlavePrimaria();

        bloques.add(new MapaBloque(0, TAMANIO_ENCABEZADO, true, "ENCABEZADO"));

        long offsetActual = TAMANIO_ENCABEZADO;
        while (offsetActual < raf.length()) {
            Registro registro = leerEnOffset(offsetActual, campos);
            String etiqueta = "HUECO";
            if (registro.esActivo()) {
                Object pk = (posPk >= 0) ? registro.obtenerValor(posPk) : null;
                etiqueta = pk != null ? "PK: " + pk : "ACTIVO";
            }
            bloques.add(
                    new MapaBloque(
                            offsetActual,
                            registro.obtenerLongitudTotal(),
                            registro.esActivo(),
                            etiqueta));
            offsetActual += registro.obtenerLongitudTotal();
        }
        return bloques;
    }

    // Recorre el archivo secuencialmente buscando una coincidencia exacta, cuenta las lecturas
    public ResultadoSecuencial buscarExactoSecuencial(
            int posCampo, Object valorBuscado, List<Campo> campos) throws IOException {
        verificarAbierto();
        List<Registro> encontrados = new ArrayList<>();
        int lecturas = 0;
        long offsetActual = TAMANIO_ENCABEZADO;

        while (offsetActual < raf.length()) {
            Registro registro = leerEnOffset(offsetActual, campos);
            if (registro.esActivo()) {
                lecturas++;
                if (Objects.equals(valorBuscado, registro.obtenerValor(posCampo))) {
                    encontrados.add(registro);
                }
            }
            offsetActual += registro.obtenerLongitudTotal();
        }
        return new ResultadoSecuencial(encontrados, lecturas);
    }

    /**
     * Sincroniza la metadata con los valores recientes de cabeza de la avail
     * list y bytes libres.
     */
    private void sincronizarMetadata(Metadata metadata) throws IOException {
        metadata.establecerInicioAvailList(availList.leerInicio());
        metadata.establecerBytesLibres(availList.obtenerBytesLibres());
    }

    public void compactar(File archivo, Metadata metadata)
            throws IOException, ArchivoInvalidoException,
            RegistroInvalidoException {

        verificarAbierto();

        File temporal = File.createTempFile(
                "compactacion-", ".dat",
                archivo.getAbsoluteFile().getParentFile());

        List<Campo> campos = metadata.obtenerCampos();

        int activos = 0;

        try {
            try (RandomAccessFile nuevo
                    = new RandomAccessFile(temporal, "rw")) {

                nuevo.write(FIRMA);
                nuevo.writeInt(VERSION_FORMATO);
                nuevo.writeLong(Hueco.NULO);

                long offset = TAMANIO_ENCABEZADO;

                while (offset < raf.length()) {

                    Registro registro
                            = leerEnOffset(offset, campos);

                    offset += registro.obtenerLongitudTotal();

                    if (registro.esActivo()) {

                        int tamanio = Math.max(
                                CodificadorRegistro.calcularTamanioMinimo(
                                        registro, campos),
                                Hueco.TAMANIO_MIN_ESTRUCTURA);

                        byte[] bytes
                                = CodificadorRegistro.codificar(
                                        registro, campos, tamanio);

                        nuevo.write(bytes);

                        activos++;
                    }
                }
            }

            cerrar();

            try {
                Files.move(
                        temporal.toPath(),
                        archivo.toPath(),
                        StandardCopyOption.REPLACE_EXISTING);
            } finally {
                abrir(archivo, metadata);
            }

            metadata.establecerRegistrosActivos(activos);
            metadata.establecerRegistrosEliminados(0);

            sincronizarMetadata(metadata);

        } finally {
            Files.deleteIfExists(temporal.toPath());
        }
    }

    public void cerrar() throws IOException {
        try {
            if (raf != null) {
                raf.close();
            }
        } finally {
            raf = null;
            availList = null;
        }
    }

    public AvailList obtenerAvailList() {
        verificarAbierto();
        return availList;
    }

    public long obtenerTamanioArchivo() throws IOException {
        verificarAbierto();
        return raf.length();
    }

    public boolean estaAbierto() {
        return raf != null;
    }

    private void validarLlavePrimariaUnica(
            Registro registro, Metadata metadata, long offsetExclusion)
            throws IOException, RegistroInvalidoException {
        int posPrimaria = metadata.obtenerPosicionLlavePrimaria();
        Object valorPrimaria = registro.obtenerValor(posPrimaria);

        if (valorPrimaria == null || (valorPrimaria instanceof String texto && texto.isBlank())) {
            throw new RegistroInvalidoException("La llave primaria no puede estar vacía");
        }

        List<Campo> campos = metadata.obtenerCampos();
        long offsetActual = TAMANIO_ENCABEZADO;

        while (offsetActual < raf.length()) {
            Registro existente = leerEnOffset(offsetActual, campos);
            if (existente.esActivo()
                    && existente.obtenerOffset() != offsetExclusion
                    && Objects.equals(valorPrimaria, existente.obtenerValor(posPrimaria))) {
                throw new RegistroInvalidoException(
                        "Ya existe un registro con la llave primaria: " + valorPrimaria);
            }
            offsetActual += existente.obtenerLongitudTotal();
        }
    }

    private void verificarAbierto() {
        if (!estaAbierto()) {
            throw new IllegalStateException("El archivo .dat no está abierto");
        }
    }
}
