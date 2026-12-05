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
        for (int j = 0; j < minLlaves; j++) {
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

        for (int j = cantidadLlaves; j >= i + 1; j--) {
            hijos[j + 1] = hijos[j];
        }
        hijos[i + 1] = z;

        for (int j = cantidadLlaves - 1; j >= i; j--) {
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

    public void prestarIzquierda(int i) {
        NodoB hijo = hijos[i];
        NodoB hermano = hijos[i - 1];

        for (int j = hijo.cantidadLlaves - 1; j >= 0; j--) {
            hijo.llaves[j + 1] = hijo.llaves[j];
        }

        if (!hijo.esHoja) {
            for (int j = hijo.cantidadLlaves; j >= 0; j--) {
                hijo.hijos[j + 1] = hijo.hijos[j];
            }
            hijo.hijos[0] = hermano.hijos[hermano.cantidadLlaves];
            hermano.hijos[hermano.cantidadLlaves] = null;
        }
        hijo.llaves[0] = llaves[i - 1];
        llaves[i - 1] = hermano.llaves[hermano.cantidadLlaves - 1];

        hijo.cantidadLlaves++;
        hermano.cantidadLlaves--;
    }

    public void prestarDerecha(int i) {
        NodoB hijo = hijos[i];
        NodoB hermano = hijos[i + 1];

        hijo.llaves[hijo.cantidadLlaves] = llaves[i];

        if (!hijo.esHoja) {
            hijo.hijos[hijo.cantidadLlaves + 1] = hermano.hijos[0];
        }

        llaves[i] = hermano.llaves[0];

        for (int j = 1; j < hermano.cantidadLlaves; j++) {
            hermano.llaves[j - 1] = hermano.llaves[j];
        }

        if (!hermano.esHoja) {
            for (int j = 1; j <= hermano.cantidadLlaves; j++) {
                hermano.hijos[j - 1] = hermano.hijos[j];
            }
            hermano.hijos[hermano.cantidadLlaves] = null;
        }

        hijo.cantidadLlaves++;
        hermano.cantidadLlaves--;
    }

    @SuppressWarnings("ManualArrayToCollectionCopy")
    public void merge(int i) {
        NodoB y = hijos[i];
        NodoB z = hijos[i + 1];

        y.llaves[y.cantidadLlaves] = llaves[i];

        for (int j = 0; j < z.cantidadLlaves; j++) {
            y.llaves[y.cantidadLlaves + 1 + j] = z.llaves[j];
        }

        if (!y.esHoja) {
            for (int j = 0; j <= z.cantidadLlaves; j++) {
                y.hijos[y.cantidadLlaves + 1 + j] = z.hijos[j];
            }
        }

        y.cantidadLlaves += z.cantidadLlaves + 1;

        for (int j = i + 1; j < cantidadLlaves; j++) {
            llaves[j - 1] = llaves[j];
        }
        for (int j = i + 2; j <= cantidadLlaves; j++) {
            hijos[j - 1] = hijos[j];
        }
        hijos[cantidadLlaves] = null;
        cantidadLlaves--;
    }

    public void asegurarMinimo(int i) {
        if (i > 0 && hijos[i - 1].cantidadLlaves > minLlaves) {
            prestarIzquierda(i);
        } else if (i < cantidadLlaves && hijos[i + 1].cantidadLlaves > minLlaves) {
            prestarDerecha(i);
        } else if (i < cantidadLlaves) {
            merge(i);
        } else {
            merge(i - 1);
        }
    }

    public void eliminar(int k) {
        int i = buscarEnNodo(k);

        if (i < cantidadLlaves && llaves[i] == k) {
            if (esHoja) {
                for (int j = i + 1; j < cantidadLlaves; j++) {
                    llaves[j - 1] = llaves[j];
                }
                cantidadLlaves--;
            } else if (hijos[i].cantidadLlaves > minLlaves) {
                int p = obtenerPredecesor(i);
                llaves[i] = p;
                hijos[i].eliminar(p);
            } else if (hijos[i + 1].cantidadLlaves > minLlaves) {
                int s = obtenerSucesor(i);
                llaves[i] = s;
                hijos[i + 1].eliminar(s);
            } else {
                merge(i);
                hijos[i].eliminar(k);
            }
        } else {
            if (esHoja) {
                return;
            }
            if (hijos[i].cantidadLlaves == minLlaves) {
                asegurarMinimo(i);
                if (i > cantidadLlaves) {
                    i--;
                }
            }
            hijos[i].eliminar(k);
        }
    }

    public void recorrer() {
        int i;
        for (i = 0; i < cantidadLlaves; i++) {
            if (!esHoja) {
                hijos[i].recorrer();
            }
            System.out.println(llaves[i] + " ");
        }
        if (!esHoja) {
            hijos[i].recorrer();
        }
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
