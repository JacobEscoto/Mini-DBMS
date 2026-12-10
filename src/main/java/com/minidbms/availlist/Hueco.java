package com.minidbms.availlist;

public record Hueco(long offset, int tamanio, long anterior, long siguiente) {

    public static final long NULO = -1L;
    public static final byte ESTADO_HUECO = 0;
    public static final byte ESTADO_ACTIVO = 1;

    public static final int POS_TAMANIO = 0;
    public static final int POS_ESTADO = POS_TAMANIO + Integer.BYTES;
    public static final int BYTES_CABECERA = POS_ESTADO + Byte.BYTES;
    public static final int POS_ANTERIOR = BYTES_CABECERA;
    public static final int POS_SIGUIENTE = POS_ANTERIOR + Long.BYTES;
    public static final int TAMANIO_ENCABEZADO = POS_SIGUIENTE + Long.BYTES;
    public static final int BYTES_ETIQUETA_CIERRE = Integer.BYTES;
    public static final int TAMANIO_MIN_ESTRUCTURA = TAMANIO_ENCABEZADO + BYTES_ETIQUETA_CIERRE;

    public Hueco {
        if (offset < 0) {
            throw new IllegalArgumentException("El offset del hueco no puede ser negativo");
        }
        if (tamanio < TAMANIO_MIN_ESTRUCTURA) {
            throw new IllegalArgumentException(
                    "El tamaño del hueco de "
                            + tamanio
                            + " es menor que el mínimo: "
                            + TAMANIO_MIN_ESTRUCTURA);
        }
        if (anterior < NULO || siguiente < NULO) {
            throw new IllegalArgumentException("Puntero de hueco no válido");
        }
        if (anterior == offset || siguiente == offset) {
            throw new IllegalArgumentException("Un hueco no puede apuntarse a el mismo");
        }
        if (anterior != NULO && anterior == siguiente) {
            throw new IllegalArgumentException(
                    "Los punteros anterior y siguiente no pueden apuntar al mismo offset "
                            + offset);
        }
    }

    public boolean tieneAnterior() {
        return anterior != NULO;
    }

    public boolean tieneSiguiente() {
        return siguiente != NULO;
    }
}
