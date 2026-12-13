package com.minidbms.arbolb;

/**
 * Representa la entrada del índice. Contiene el valor indexado y el offset en el archivo de datos
 */
public class Clave {
    private Object llave;
    private long offset;

    public Clave(Object llave, long offset) {
        this.llave = llave;
        this.offset = offset;
    }

    public Object obtenerLlave() {
        return llave;
    }

    public long obtenerOffset() {
        return offset;
    }
}
