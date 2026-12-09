package com.minidbms.almacen;

import com.minidbms.availlist.AvailList;
import com.minidbms.availlist.AvailList.Reserva;
import com.minidbms.availlist.Hueco;
import com.minidbms.excepcion.ArchivoInvalidoException;
import com.minidbms.excepcion.RegistroInvalidoException;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.PoliticaReutilizacion;
import com.minidbms.modelo.Registro;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

public class ArchivoDatos {

    public static final int TAMANIO_ENCABEZADO = 20;
    public static final int VERSION_FORMATO = 1;
    private static final byte[] FIRMA = "AFJDATA\0".getBytes(StandardCharsets.US_ASCII);

    private File archivo;
    private RandomAccessFile raf;
    private AvailList availList;

    public void abrir(File archivo) throws IOException, ArchivoInvalidoException {
        this.archivo = Objects.requireNonNull(archivo, "El archivo .dat no puede ser nulo");

        boolean esNuevo = !archivo.exists() || archivo.length() == 0;
        this.raf = new RandomAccessFile(archivo, "rw"); // rw: r - read; w - write
        this.availList = new AvailList(raf, TAMANIO_ENCABEZADO);

        if (esNuevo) {
            escribirEncabezadoInicial();
        } else {
            validarEncabezado();
        }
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
        byte[] firmaObtenida = new byte[8];
        raf.readFully(firmaObtenida);
        if (!Arrays.equals(FIRMA, firmaObtenida)) {
            throw new ArchivoInvalidoException(
                    "Firma no válida, no corresponde al archivo .dat del sistema de Mini DBMS");
        }
        int version = raf.readInt();
        if (version != VERSION_FORMATO) {
            throw new ArchivoInvalidoException("La ersión del archivo no es soportado: " + version);
        }
    }

    // Inserta registro en un hueco aplicando la política de reutilización indicada
    public long insertar(Registro registro, List<Campo> campos, PoliticaReutilizacion politica)
            throws IOException, RegistroInvalidoException {
        verificarAbierto();
        registro.establecerActivo(true);

        int tamanioCalculado = CodificadorRegistro.calcularTamanioMinimo(registro, campos);
        int tamanioNecesario = Math.max(tamanioCalculado, AvailList.TAMANIO_MIN_HUECO);

        PoliticaReutilizacion politicaFinal =
                (politica != null) ? politica : PoliticaReutilizacion.FIRST_FIT;

        Reserva reserva = availList.reservarBloque(tamanioNecesario, politicaFinal);

        long offsetDest;
        byte[] bloqueBytes;

        if (reserva != null) {
            offsetDest = reserva.offset();
            bloqueBytes = CodificadorRegistro.codificar(registro, campos, reserva.tamanioBloque());
        } else {
            offsetDest = raf.length();
            bloqueBytes = CodificadorRegistro.codificar(registro, campos, tamanioNecesario);
        }

        raf.seek(offsetDest);
        raf.write(bloqueBytes);

        registro.establecerOffset(offsetDest);
        return offsetDest;
    }

    // Elimina registro y fusiona los bloques en la Avail List
    public void eliminar(long offset) throws IOException {
        verificarAbierto();
        if (offset < TAMANIO_ENCABEZADO
                || offset + CodificadorRegistro.BYTES_FIJOS_BLOQUE > raf.length()) {
            throw new IllegalArgumentException("Offset no válido para eliminar " + offset);
        }

        raf.seek(offset);
        int tamanioBloque = raf.readInt();
        byte estado = raf.readByte();

        if (estado != CodificadorRegistro.ESTADO_ACTIVO) {
            throw new IllegalStateException(
                    "El bloque en offset " + offset + " ya estaba elimiando");
        }

        availList.liberarBloque(offset, tamanioBloque);
    }

    public Registro leerEnOffset(long offset) {
        return null;
    }

    public AvailList obtenerAvailList() {
        return availList;
    }

    public long obtenerTamanioArchivo() throws IOException {
        verificarAbierto();
        return raf.length();
    }

    public boolean estaAbierto() {
        return raf != null;
    }

    private void verificarAbierto() {
        if (raf == null) {
            throw new IllegalStateException("El archivo .dat no está abierto");
        }
    }
}
