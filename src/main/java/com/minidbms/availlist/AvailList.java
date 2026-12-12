package com.minidbms.availlist;

import com.minidbms.modelo.PoliticaReutilizacion;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public class AvailList {

    private static final int POS_INICIO_AVAIL_LIST = 12;
    private static final int TAMANIO_ENCABEZADO_HUECO = Hueco.POS_SIGUIENTE + Long.BYTES;

    private final RandomAccessFile raf;
    private final long inicioDatos;
    private int tamanioMinimoHueco;

    private long bytesLibres;
    private int cantidadHuecos;

    /** Datos inmutables luego de reservar espacio. Guarda el offset y el tamaño total del bloque */
    public record Reserva(long offset, int tamanioBloque) {}

    public AvailList(RandomAccessFile raf, long inicioDatos) throws IOException {
        this(raf, inicioDatos, Hueco.TAMANIO_MIN_ESTRUCTURA);
    }

    public AvailList(RandomAccessFile raf, long inicioDatos, int tamanioMinimoHueco)
            throws IOException {
        if (raf == null) {
            throw new IllegalArgumentException("El archivo no puede ser nulo");
        }
        if (inicioDatos < 0) {
            throw new IllegalArgumentException("El inicio de datos no puede ser negativo");
        }
        this.raf = raf;
        this.inicioDatos = inicioDatos;
        establecerTamanioMinimoHueco(tamanioMinimoHueco);
        calcularHuecosYBytesLibres();
    }

    public final void establecerTamanioMinimoHueco(int tamanioMinimoHueco) {
        if (tamanioMinimoHueco < Hueco.TAMANIO_MIN_ESTRUCTURA) {
            throw new IllegalArgumentException(
                    "El tamaño mínimo del hueco debe ser "
                            + Hueco.TAMANIO_MIN_ESTRUCTURA
                            + " bytes");
        }
        this.tamanioMinimoHueco = tamanioMinimoHueco;
    }

    public int obtenerTamanioMinimoHueco() {
        return tamanioMinimoHueco;
    }

    public long obtenerBytesLibres() {
        return bytesLibres;
    }

    public int obtenerCantidadHuecos() {
        return cantidadHuecos;
    }

    // Recorrer el Avail List en disco sin cargar todo a la memoria
    public final void calcularHuecosYBytesLibres() throws IOException {
        if (raf.length() < POS_INICIO_AVAIL_LIST + Long.BYTES) {
            this.bytesLibres = 0L;
            this.cantidadHuecos = 0;
            return;
        }

        long totalBytes = 0L;
        int totalHuecos = 0;
        long actual = leerInicio();

        while (actual != Hueco.NULO) {
            Hueco hueco = leerHueco(actual);
            totalBytes += hueco.tamanio();
            totalHuecos++;
            actual = hueco.siguiente();
        }
        this.bytesLibres = totalBytes;
        this.cantidadHuecos = totalHuecos;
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
        if (tamanioBloque < Hueco.TAMANIO_MIN_ESTRUCTURA) {
            throw new IllegalArgumentException(
                    "El bloque a liberar mide " + tamanioBloque + " bytes");
        }
        if (offset < inicioDatos || offset + tamanioBloque > raf.length()) {
            throw new IllegalArgumentException(
                    "El offset está fuera del rango de datos: " + offset);
        }

        long offsetFinal = offset;
        int tamanioFinal = tamanioBloque;
        int fusionados = 0;

        if (offsetFinal > inicioDatos) {
            raf.seek(offsetFinal - Integer.BYTES);
            int etiquetaAnterior = raf.readInt();
            if (etiquetaAnterior < 0) {
                int tamanioAnterior = -etiquetaAnterior;
                long offsetAnterior = offsetFinal - tamanioAnterior;
                if (tamanioAnterior < Hueco.TAMANIO_MIN_ESTRUCTURA
                        || offsetAnterior < inicioDatos) {
                    throw new IllegalStateException(
                            "Etiqueta de cierre corrupta antes del offset " + offsetFinal);
                }
                Hueco huecoAnterior = leerHueco(offsetAnterior);
                desenlazarHueco(huecoAnterior);

                offsetFinal = offsetAnterior;
                tamanioFinal += tamanioAnterior;
                fusionados++;
            }
        }

        long offsetPost = offsetFinal + tamanioFinal;
        if (offsetPost + Hueco.BYTES_CABECERA <= raf.length()) {
            raf.seek(offsetPost);
            int tamanioPost = raf.readInt();
            byte estadoPost = raf.readByte();
            if (estadoPost == Hueco.ESTADO_HUECO) {
                Hueco huecoPost = leerHueco(offsetPost);
                desenlazarHueco(huecoPost);

                tamanioFinal += tamanioPost;
                fusionados++;
            }
        }

        long cabeza = leerInicio();
        escribirHueco(offsetFinal, tamanioFinal, Hueco.NULO, cabeza);
        if (cabeza != Hueco.NULO) {
            escribirAnteriorHueco(cabeza, offsetFinal);
        }
        escribirInicio(offsetFinal);

        bytesLibres += tamanioBloque;
        cantidadHuecos += (1 - fusionados);
    }

    public Reserva reservarBloque(int tamanioNecesario, PoliticaReutilizacion politica)
            throws IOException {
        if (tamanioNecesario < Hueco.TAMANIO_MIN_ESTRUCTURA) {
            throw new IllegalArgumentException(
                    "El bloque debe de medir al menos " + Hueco.TAMANIO_MIN_ESTRUCTURA + " bytes");
        }
        if (politica == null) {
            throw new IllegalArgumentException("La política de reutilización no puede ser nula");
        }

        Hueco seleccionado = seleccionarHueco(tamanioNecesario, politica);
        if (seleccionado == null) {
            return null;
        }

        int sobrante = seleccionado.tamanio() - tamanioNecesario;
        if (sobrante >= tamanioMinimoHueco) {
            escribirHueco(
                    seleccionado.offset(),
                    sobrante,
                    seleccionado.anterior(),
                    seleccionado.siguiente());
            bytesLibres -= tamanioNecesario;
            return new Reserva(seleccionado.offset() + sobrante, tamanioNecesario);
        }

        desenlazarHueco(seleccionado);
        bytesLibres -= seleccionado.tamanio();
        cantidadHuecos--;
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
        encabezado.put(Hueco.ESTADO_HUECO);
        encabezado.putLong(anterior);
        encabezado.putLong(siguiente);
        raf.seek(offset);
        raf.write(encabezado.array());

        raf.seek(offset + tamanio - Integer.BYTES);
        raf.writeInt(-tamanio);
    }

    private Hueco leerHueco(long offset) throws IOException {
        byte[] datos = new byte[TAMANIO_ENCABEZADO_HUECO];
        raf.seek(offset);
        raf.readFully(datos);

        ByteBuffer buffer = ByteBuffer.wrap(datos);
        int tamanio = buffer.getInt();
        byte estado = buffer.get();
        if (estado != Hueco.ESTADO_HUECO) {
            throw new IllegalStateException(
                    "Se esperaba un hueco en offset " + offset + ". Leído: " + estado);
        }
        if (tamanio < Hueco.TAMANIO_MIN_ESTRUCTURA) {
            throw new IllegalStateException(
                    "Tamaño del hueco corrupto en offset " + offset + ": " + tamanio);
        }
        long anterior = buffer.getLong();
        long siguiente = buffer.getLong();
        return new Hueco(offset, tamanio, anterior, siguiente);
    }
}
