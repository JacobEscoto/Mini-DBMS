package com.minidbms.availlist;

import com.minidbms.almacen.CodificadorRegistro;
import com.minidbms.modelo.PoliticaReutilizacion;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public class AvailList {

    private static final int POS_INICIO_AVAIL_LIST = 12;
    private static final int TAMANIO_ENCABEZADO_HUECO = 21;
    public static final int TAMANIO_MIN_HUECO = 25;

    private final RandomAccessFile raf;
    private final long inicioDatos;

    /** Datos inmutables luego de reservar espacio. Guarda el offset y el tamaño total del bloque */
    public record Reserva(long offset, int tamanioBloque) {}

    public AvailList(RandomAccessFile raf, long inicioDatos) {
        if (raf == null) {
            throw new IllegalArgumentException("El archivo no puede ser nulo");
        }
        if (inicioDatos < 0) {
            throw new IllegalArgumentException("El inicio de datos no puede ser negativo");
        }
        this.raf = raf;
        this.inicioDatos = inicioDatos;
    }

    public long leerInicio() throws IOException {
        raf.seek(POS_INICIO_AVAIL_LIST);
        return raf.readLong();
    }

    public void escribirInicio(long nuevoInicio) throws IOException {
        raf.seek(POS_INICIO_AVAIL_LIST);
        raf.writeLong(nuevoInicio);
    }

    public List<Hueco> listarHuecos() throws IOException {
        List<Hueco> huecos = new ArrayList<>();
        long actual = leerInicio();

        while (actual != Hueco.NULO) {
            Hueco hueco = leerHueco(actual);
            huecos.add(hueco);
            actual = hueco.siguiente();
        }
        return huecos;
    }

    // Libera un bloque y fusiona los huecos vecinos (anterior y posterior) e
    // inserta el bloque al inicio de la Avail List.
    public void liberarBloque(long offset, int tamanioBloque) throws IOException {
        if (tamanioBloque < TAMANIO_MIN_HUECO) {
            throw new IllegalArgumentException(
                    "El bloque a liberar mide " + tamanioBloque + " bytes");
        }
        if (offset < inicioDatos) {
            throw new IllegalArgumentException("El offset está dentro del encabezado");
        }

        long offsetFinal = offset;
        int tamanioFinal = tamanioBloque;

        if (offsetFinal > inicioDatos) {
            raf.seek(offsetFinal - 4);
            int etiquetaAnterior = raf.readInt();
            if (etiquetaAnterior < 0) {
                int tamanioAnterior = -etiquetaAnterior;
                long offsetAnterior = offsetFinal - tamanioAnterior;
                if (tamanioAnterior < TAMANIO_MIN_HUECO || offsetAnterior < inicioDatos) {
                    throw new IllegalStateException(
                            "Etiqueta de cierre corrupta antes del offset " + offsetFinal);
                }
                Hueco huecoAnterior = leerHueco(offsetAnterior);
                desenlazarHueco(huecoAnterior);

                offsetFinal = offsetAnterior;
                tamanioFinal += tamanioAnterior;
            }
        }

        long offsetPost = offsetFinal + tamanioFinal;
        if (offsetPost + CodificadorRegistro.BYTES_FIJOS_BLOQUE <= raf.length()) {
            raf.seek(offsetPost);
            int tamanioPost = raf.readInt();
            byte estadoPost = raf.readByte();
            if (estadoPost == CodificadorRegistro.ESTADO_HUECO) {
                Hueco huecoPost = leerHueco(offsetPost);
                desenlazarHueco(huecoPost);

                tamanioFinal += tamanioPost;
            }
        }

        long cabeza = leerInicio();
        escribirHueco(offsetFinal, tamanioFinal, Hueco.NULO, cabeza);
        if (cabeza != Hueco.NULO) {
            escribirAnteriorHueco(cabeza, offsetFinal);
        }
        escribirInicio(offsetFinal);
    }

    public Reserva reservarBloque(int tamanioNecesario, PoliticaReutilizacion politica)
            throws IOException {
        if (tamanioNecesario < TAMANIO_MIN_HUECO) {
            throw new IllegalArgumentException(
                    "El bloque debe de medir al menos " + TAMANIO_MIN_HUECO + " bytes");
        }
        if (politica == null) {
            throw new IllegalArgumentException("La política de reutilización no puede ser nula");
        }

        Hueco seleccionado = seleccionarHueco(tamanioNecesario, politica);
        if (seleccionado == null) {
            return null;
        }

        int sobrante = seleccionado.tamanio() - tamanioNecesario;
        if (sobrante >= TAMANIO_MIN_HUECO) {
            escribirHueco(
                    seleccionado.offset(),
                    sobrante,
                    seleccionado.anterior(),
                    seleccionado.siguiente());
            return new Reserva(seleccionado.offset() + sobrante, tamanioNecesario);
        }

        desenlazarHueco(seleccionado);
        return new Reserva(seleccionado.offset(), seleccionado.tamanio());
    }

    private Hueco seleccionarHueco(int tamanioNecesario, PoliticaReutilizacion politica)
            throws IOException {
        Hueco seleccionado = null;
        long actual = leerInicio();

        while (actual != Hueco.NULO) {
            Hueco hueco = leerHueco(actual);
            if (hueco.tamanio() >= tamanioNecesario) {
                switch (politica) {
                    case FIRST_FIT -> {
                        return hueco;
                    }
                    case BEST_FIT -> {
                        if (seleccionado == null || hueco.tamanio() < seleccionado.tamanio()) {
                            seleccionado = hueco;
                        }
                    }
                    case WORST_FIT -> {
                        if (seleccionado == null || hueco.tamanio() > seleccionado.tamanio()) {
                            seleccionado = hueco;
                        }
                    }
                }
            }
            actual = hueco.siguiente();
        }
        return seleccionado;
    }

    private void desenlazarHueco(Hueco hueco) throws IOException {
        if (hueco.tieneAnterior()) {
            escribirSiguienteHueco(hueco.anterior(), hueco.siguiente());
        } else {
            escribirInicio(hueco.siguiente());
        }

        if (hueco.tieneSiguiente()) {
            escribirAnteriorHueco(hueco.siguiente(), hueco.anterior());
        }
    }

    private void escribirAnteriorHueco(long offsetHueco, long nuevoAnterior) throws IOException {
        raf.seek(offsetHueco + Hueco.POS_ANTERIOR);
        raf.writeLong(nuevoAnterior);
    }

    private void escribirSiguienteHueco(long offsetHueco, long nuevoSiguiente) throws IOException {
        raf.seek(offsetHueco + Hueco.POS_SIGUIENTE);
        raf.writeLong(nuevoSiguiente);
    }

    private void escribirHueco(long offset, int tamanio, long anterior, long siguiente)
            throws IOException {
        ByteBuffer encabezado = ByteBuffer.allocate(TAMANIO_ENCABEZADO_HUECO);
        encabezado.putInt(tamanio);
        encabezado.put(CodificadorRegistro.ESTADO_HUECO);
        encabezado.putLong(anterior);
        encabezado.putLong(siguiente);
        raf.seek(offset);
        raf.write(encabezado.array());

        raf.seek(offset + tamanio - Integer.BYTES);
        raf.writeInt(-tamanio);
    }

    private Hueco leerHueco(long offset) throws IOException {
        raf.seek(offset);
        int tamanio = raf.readInt();
        byte estado = raf.readByte();
        if (estado != CodificadorRegistro.ESTADO_HUECO) {
            throw new IllegalStateException(
                    "Se esperaba un hueco en offset " + offset + ". Leído: " + estado);
        }
        if (tamanio < TAMANIO_MIN_HUECO) {
            throw new IllegalStateException(
                    "Tamaño del hueco corrupto en offset " + offset + ": " + tamanio);
        }
        long anterior = raf.readLong();
        long siguiente = raf.readLong();
        return new Hueco(offset, tamanio, anterior, siguiente);
    }
}
