package com.minidbms.availlist;

import com.minidbms.almacen.CodificadorRegistro;
import com.minidbms.modelo.PoliticaReutilizacion;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

public class AvailList {
    private final RandomAccessFile raf;
    private final long inicioDatos;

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

    /** Datos inmutables luego de reservar espacio. Guarda el offset y el tamaño total del bloque */
    public record Reserva(long offset, int tamanioBloque) {}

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

        while (actual != -1L) {
            Hueco hueco = leerHueco(actual);
            huecos.add(hueco);
            actual = hueco.siguiente();
        }
        return huecos;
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

        while (actual != -1L) {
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
        if (hueco.anterior() != -1L) {
            escribirSiguienteHueco(hueco.anterior(), hueco.siguiente());
        } else {
            escribirInicio(hueco.siguiente());
        }

        if (hueco.siguiente() != -1L) {
            escribirAnteriorHueco(hueco.siguiente(), hueco.anterior());
        }
    }

    private void escribirAnteriorHueco(long offsetHueco, long nuevoAnterior) throws IOException {
        raf.seek(offsetHueco + 5);
        raf.writeLong(nuevoAnterior);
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

        raf.seek(offset + tamanio - 4);
        raf.writeInt(-tamanio);
    }

    private void escribirSiguienteHueco(long offsetHueco, long nuevoSiguiente) throws IOException {
        raf.seek(offsetHueco + 13);
        raf.writeLong(nuevoSiguiente);
    }

    private Hueco leerHueco(long offset) throws IOException {
        raf.seek(offset);
        int tamanio = raf.readInt();
        byte estado = raf.readByte();
        if (estado != CodificadorRegistro.ESTADO_HUECO) {
            throw new IllegalStateException("");
        }
        if (tamanio < TAMANIO_MIN_HUECO) {
            throw new IllegalStateException(
                    "Tamaño del hueco corrupto en offset " + offset + ": " + tamanio);
        }
        long anterior = raf.readLong();
        long siguiente = raf.readLong();
        return new Hueco(offset, tamanio, anterior, siguiente);
    }

    private static final int POS_INICIO_AVAIL_LIST = 12;
    private static final int TAMANIO_ENCABEZADO_HUECO = 21;
    public static final int TAMANIO_MIN_HUECO = 25;
}
