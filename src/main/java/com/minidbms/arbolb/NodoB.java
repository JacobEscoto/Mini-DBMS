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
        this.minLlaves = (t / 2) - 1;
        this.llaves = new int[maxLlaves];
        this.hijos = new NodoB[t];
        this.cantidadLlaves = 0;
        this.esHoja = esHoja;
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

    public void establecerCantidadLlaves(int cantidadLlaves) {
        this.cantidadLlaves = cantidadLlaves;
    }
}
