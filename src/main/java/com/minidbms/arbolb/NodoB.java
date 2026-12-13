package com.minidbms.arbolb;

public class NodoB {

    private Clave[] llaves;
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
        this.llaves = new Clave[maxLlaves];
        this.hijos = new NodoB[t];
        this.cantidadLlaves = 0;
        this.esHoja = esHoja;
    }

    public Clave[] obtenerLlaves() {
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

    public void imprimirEstructura(int nivel) {
        String sangria = "    ".repeat(nivel);

        System.out.println(sangria + "Nivel " + nivel + ": " + toString());

        if (!esHoja) {
            for (int i = 0; i <= cantidadLlaves; i++) {
                if (hijos[i] != null) {
                    hijos[i].imprimirEstructura(nivel + 1);
                }
            }
        }
    }

    @Override
    public String toString() {
        String texto = "[";

        for (int i = 0; i < cantidadLlaves; i++) {
            texto += llaves[i].obtenerLlave();

            if (i < cantidadLlaves - 1) {
                texto += " ";
            }
        }

        return texto + "]";
    }
}
