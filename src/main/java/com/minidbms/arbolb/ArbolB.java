package com.minidbms.arbolb;

public class ArbolB {

    private int grado;
    private int maxLlaves;
    private int minLlaves;
    private NodoB raiz;

    public ArbolB() {
        this(6);
    }

    public ArbolB(int grado) {
        if (grado % 2 != 0 || grado < 4) {
            throw new IllegalArgumentException("El grado debe ser par y mayor que 3");
        }
        this.grado = grado;
        this.maxLlaves = grado - 1;
        this.minLlaves = (grado / 2) - 1;
        this.raiz = null;
    }

    public int obtenerGrado() {
        return grado;
    }

    public int obtenerMaxLlaves() {
        return maxLlaves;
    }

    public int obtenerMinLlaves() {
        return minLlaves;
    }

    public NodoB obtenerRaiz() {
        return raiz;
    }

    public void establecerRaiz(NodoB raiz) {
        this.raiz = raiz;
    }

    public void insertar(int k) {
        if (raiz == null) {
            raiz = new NodoB(grado, true);
            raiz.insertarNoLLeno(k);
        } else {
            if (raiz.obtenerCantidadLlaves() == maxLlaves) {
                NodoB nuevaRaiz = new NodoB(grado, false);
                nuevaRaiz.obtenerHijos()[0] = raiz;
                nuevaRaiz.split(0);
                raiz = nuevaRaiz;
            }
            raiz.insertarNoLLeno(k);
        }
    }

    public ResultadoBusqueda buscar(int k) {
        if (raiz == null) {
            return new ResultadoBusqueda(null, -1);
        }
        return raiz.buscar(k);
    }

    public void eliminar(int k) {
        if (raiz == null) {
            return;
        }
        raiz.eliminar(k);

        if (raiz.obtenerCantidadLlaves() == 0) {
            if (raiz.esHoja()) {
                raiz = null;
            } else {
                raiz = raiz.obtenerHijos()[0];
            }
        }
    }

    public void recorrer() {
        if (raiz != null) {
            raiz.recorrer();
        }
    }
}
