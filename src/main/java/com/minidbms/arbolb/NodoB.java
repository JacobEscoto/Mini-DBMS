package com.minidbms.arbolb;

public class NodoB {

    private int[] llaves;
    private NodoB[] hijos;
    private int cantidadLlaves;
    private boolean esHoja;
    private final int t;
    private final int maxLlaves;
    private final int minLlaves;

    public NodoB(int t, boolean esHoja) {
        this.t = t;
        this.maxLlaves = t - 1;
        this.minLlaves =  (t / 2) - 1;
        this.llaves = new int[maxLlaves];
        this.hijos = new NodoB[t];
        this.cantidadLlaves = 0;
        this.esHoja = esHoja;
    }

    public int buscarEnNodo(int k) {
        int i = 0;
        while (i < cantidadLlaves && k > llaves[i]) {
            i += 1;
        }
        return i;
    }

    public ResultadoBusqueda buscar(int k) {
        int i = buscarEnNodo(k);
        if (i < cantidadLlaves && llaves[i] == k) {
            return new ResultadoBusqueda(this, i);
        }
        if (esHoja) {
            return new ResultadoBusqueda(null, -1);
        }
        return hijos[i].buscar(k);
    }

    public int[] obtenerLlaves() {
        return llaves;
    }

    public NodoB[] obtenerHijos() {
        return hijos;
    }

    public int obtenerCantidadLlaves() {
        return cantidadLlaves;
    }

    public boolean esHoja() {
        return esHoja;
    }
    
    public int obtenerMaxLlaves() {
        return maxLlaves;
    }
    
    public int obtenerMinLlaves() {
        return minLlaves;
    }
}
