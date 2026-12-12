package com.minidbms.modelo;

import java.util.Arrays;

public class Registro {

    private long offset;
    private int longitudTotal;
    private boolean activo;
    private Object[] valores;

    public Registro(int cantidadCampos) {
        if (cantidadCampos < 0) {
            throw new IllegalArgumentException("La cantidad de campos no puede ser negativa");
        }
        this(-1L, 0, true, new Object[cantidadCampos]);
    }

    public Registro(long offset, int longitud, boolean activo, Object[] valores) {
        if (valores == null) {
            throw new IllegalArgumentException("Los valores del registro no pueden ser nulos");
        }
        validarOffset(offset);
        validarLongitud(longitud);
        this.offset = offset;
        this.longitudTotal = longitud;
        this.activo = activo;
        this.valores = valores.clone();
    }

    public long obtenerOffset() {
        return offset;
    }

    public void establecerOffset(long offset) {
        validarOffset(offset);
        this.offset = offset;
    }

    public int obtenerLongitudTotal() {
        return longitudTotal;
    }

    public void establecerLongitudTotal(int longitudTotal) {
        validarLongitud(longitudTotal);
        this.longitudTotal = longitudTotal;
    }

    public boolean esActivo() {
        return activo;
    }

    public void establecerActivo(boolean activo) {
        this.activo = activo;
    }

    public int obtenerCantidadCampos() {
        return valores.length;
    }

    public Object[] obtenerValores() {
        return valores.clone();
    }

    public Object obtenerValor(int indiceCampo) {
        validarIndice(indiceCampo);
        return valores[indiceCampo];
    }

    public void establecerValor(int indiceCampo, Object valor) {
        validarIndice(indiceCampo);
        valores[indiceCampo] = valor;
    }

    private void validarIndice(int indice) {
        if (indice < 0 || indice >= valores.length) {
            throw new IndexOutOfBoundsException(
                    "Indice de campo fuera de rango: "
                            + indice
                            + " (Maximo permitido: "
                            + (valores.length - 1)
                            + ")");
        }
    }

    private void validarOffset(long offset) {
        if (offset < -1L) {
            throw new IllegalArgumentException("El offset no puede ser menor que -1");
        }
    }

    private void validarLongitud(int longitud) {
        if (longitud < 0) {
            throw new IllegalArgumentException("La longitud no puede ser negativa");
        }
    }

    @Override
    public String toString() {
        return Arrays.toString(valores);
    }
}
