package com.minidbms.availlist;

public record Hueco(long offset, int tamanio, long anterior, long siguiente) {

    public static final long NULO = -1L;
    public static final int POS_TAMANIO = 0;
    public static final int POS_ANTERIOR = Integer.BYTES + 1;
    public static final int POS_SIGUIENTE = POS_ANTERIOR + Long.BYTES;

    public Hueco {
        if (offset < 0) {
            throw new IllegalArgumentException("El offset del hueco no puede ser negativeo");
        }
        if (anterior < NULO || siguiente < NULO) {
            throw new IllegalArgumentException("Puntero de hueco inválido");
        }
        if (anterior == offset || siguiente == offset) {
            throw new IllegalArgumentException("Un hueco no puede apuntarse a el mismo");
        }
    }

    public boolean tieneAnterior() {
        return anterior != NULO;
    }

    public boolean tieneSiguiente() {
        return siguiente != NULO;
    }
}
