/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.minidbms.arbolb;

/**
 * @author a3281
 */
public class ArbolB {

    private int grado;
    private int MaxLlave;
    private int MiniLlave;
    private NodoB raiz;

    public ArbolB(int grado) {
        this.grado = grado;
        this.MaxLlave = grado - 1;
        this.MiniLlave = (grado / 2) - 1;
        this.raiz = null;
    }

    public int getGrado() {
        return grado;
    }

    public int getMaxLlave() {
        return MaxLlave;
    }

    public int getMiniLlave() {
        return MiniLlave;
    }

    public NodoB getRaiz() {
        return raiz;
    }

    public void setRaiz(NodoB raiz) {
        this.raiz = raiz;
    }

    public void insertar(int k) {
        if (raiz == null) {
            raiz = new NodoB(grado, true);
            raiz.insertarNoLLeno(k);

        } else {

            if (raiz.obtenerCantidadLlaves() == MaxLlave) {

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
