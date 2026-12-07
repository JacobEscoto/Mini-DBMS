package com.minidbms.modelo;

import java.util.Arrays;

public class Registro {

    private long offset;
    private boolean activo;
    private Object[] valores;

    public Registro(int cantidadCampos) {
        this(-1L, true, new Object[cantidadCampos]);
    }

    public Registro(long offset, boolean activo, Object[] valores) {
        this.offset = offset;
        this.activo = activo;
        this.valores = valores;
    }

    public long obtenerOffset() {
        return offset;
    }

    public void establecerOffset(long offset) {
        this.offset = offset;
    }

    public boolean esActivo() {
        return activo;
    }

    public void establecerActivo(boolean activo) {
        this.activo = activo;
    }

    public Object[] obtenerValores() {
        return valores;
    }

    public Object obtenerValor(int indiceCampo) {
        return valores[indiceCampo];
    }

    public void establecerValor(int indiceCampo, Object valor) {
        valores[indiceCampo] = valor;
    }

    @Override
    public String toString() {
        if (valores == null) {
            return "";
        }
        return Arrays.toString(valores);
    }
}
