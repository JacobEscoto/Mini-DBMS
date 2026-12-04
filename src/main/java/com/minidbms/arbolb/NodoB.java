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

    public void split(int i) {
        NodoB y = hijos[i];
        NodoB z = new NodoB(t, y.esHoja);
        int medio = maxLlaves / 2;

        z.cantidadLlaves = minLlaves;
        for (int j = 0; j <= minLlaves; j++) {
            z.llaves[j] = y.llaves[medio + 1 + j];
        }

        if (!y.esHoja) {
            for (int j = 0; j <= minLlaves; j++) {
                z.hijos[j] = y.hijos[medio + 1 + j];
                y.hijos[medio + 1 + j] = null;
            }
        }

        int llaveMediana = y.llaves[medio];
        y.cantidadLlaves = medio;
        
        for (int j = cantidadLlaves; j >= i; j--) {
            llaves[j + 1] = llaves[j];
        }
        llaves[i] = llaveMediana;
        cantidadLlaves++;
    }
    
    public void insertarNoLLeno(int k) {
        int i = cantidadLlaves - 1;
        
        if (esHoja) {
            while (i >= 0 && k < llaves[i]) {
                llaves[i + 1] = llaves[i];
                i--;
            }
            llaves[i + 1] = k;
            cantidadLlaves++;
        } else {
            while (i >= 0 && k < llaves[i]) {
                i--;
            }
            i++;
            if (hijos[i].cantidadLlaves == maxLlaves) {
                split(i);
                if (k > llaves[i]) {
                    i++;
                }
            }
            hijos[i].insertarNoLLeno(k);
        }
    }
    
    public int obtenerPredecesor(int i) {
        NodoB x = hijos[i];
        while (!x.esHoja) {
            x = x.hijos[x.cantidadLlaves];
        }
        return x.llaves[x.cantidadLlaves - 1];
    }
    
    public int obtenerSucesor(int i) {
        NodoB x = hijos[i + 1];
        while (!x.esHoja) {
            x = x.hijos[0];
        }
        return x.llaves[0];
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
