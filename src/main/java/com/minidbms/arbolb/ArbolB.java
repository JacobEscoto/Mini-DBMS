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

    public void insertar(Clave k) {
        if (raiz == null) {
            raiz = new NodoB(grado, true);
        }
        if (buscar(k).nodo() != null) {
            return;
        }
        NodoB r = raiz;
        if (r.obtenerCantidadLlaves() == maxLlaves) {
            NodoB s = new NodoB(grado, false);
            s.obtenerHijos()[0] = r;
            raiz = s;
            split(s, 0);
            insertarNoLleno(s, k);
        } else {
            insertarNoLleno(r, k);
        }
    }

    public ResultadoBusqueda buscar(Clave k) {
        if (raiz == null) {
            return new ResultadoBusqueda(null, -1);
        }
        return buscar(raiz, k);
    }

    public void eliminar(Clave k) {
        if (raiz == null) {
            return;
        }
        eliminar(raiz, k);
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
            recorrer(raiz);
        }
    }

    private void recorrer(NodoB nodo) {
        int i;
        for (i = 0; i < nodo.obtenerCantidadLlaves(); i++) {
            if (!nodo.esHoja()) {
                recorrer(nodo.obtenerHijos()[i]);
            }
            System.out.println(nodo.obtenerLlaves()[i] + " ");
        }
        if (!nodo.esHoja()) {
            recorrer(nodo.obtenerHijos()[i]);
        }
    }

    private int buscarEnNodo(NodoB nodo, Clave k) {
        int i = 0;

        while (i < nodo.obtenerCantidadLlaves() && comparar(k, nodo.obtenerLlaves()[i]) > 0) {
            i += 1;
        }
        return i;
    }

    private ResultadoBusqueda buscar(NodoB nodo, Clave k) {
        int i = buscarEnNodo(nodo, k);
        if (i < nodo.obtenerCantidadLlaves() && comparar(k, nodo.obtenerLlaves()[i]) == 0) {
            return new ResultadoBusqueda(nodo, i);
        }
        if (nodo.esHoja()) {
            return new ResultadoBusqueda(null, -1);
        }
        return buscar(nodo.obtenerHijos()[i], k);
    }

    private void split(NodoB nodo, int i) {
        NodoB y = nodo.obtenerHijos()[i];
        NodoB z = new NodoB(grado, y.esHoja());
        int medio = maxLlaves / 2;

        z.establecerCantidadLlaves(minLlaves);
        for (int j = 0; j < minLlaves; j++) {
            z.obtenerLlaves()[j] = y.obtenerLlaves()[medio + 1 + j];
        }

        if (!y.esHoja()) {
            for (int j = 0; j <= minLlaves; j++) {
                z.obtenerHijos()[j] = y.obtenerHijos()[medio + 1 + j];
                y.obtenerHijos()[medio + 1 + j] = null;
            }
        }

        y.establecerCantidadLlaves(medio);

        for (int j = nodo.obtenerCantidadLlaves(); j >= i + 1; j--) {
            nodo.obtenerHijos()[j + 1] = nodo.obtenerHijos()[j];
        }
        nodo.obtenerHijos()[i + 1] = z;

        for (int j = nodo.obtenerCantidadLlaves() - 1; j >= i; j--) {
            nodo.obtenerLlaves()[j + 1] = nodo.obtenerLlaves()[j];
        }
        nodo.obtenerLlaves()[i] = y.obtenerLlaves()[medio];
        nodo.establecerCantidadLlaves(nodo.obtenerCantidadLlaves() + 1);
    }

    private void insertarNoLleno(NodoB nodo, Clave k) {
        int i = nodo.obtenerCantidadLlaves() - 1;

        if (nodo.esHoja()) {
            while (i >= 0 && comparar(k, nodo.obtenerLlaves()[i]) < 0) {
                nodo.obtenerLlaves()[i + 1] = nodo.obtenerLlaves()[i];
                i--;
            }
            nodo.obtenerLlaves()[i + 1] = k;
            nodo.establecerCantidadLlaves(nodo.obtenerCantidadLlaves() + 1);
        } else {
            while (i >= 0 && comparar(k, nodo.obtenerLlaves()[i]) < 0) {
                i--;
            }
            i++;
            if (nodo.obtenerHijos()[i].obtenerCantidadLlaves() == maxLlaves) {
                split(nodo, i);
                if (comparar(k, nodo.obtenerLlaves()[i]) > 0) {
                    i++;
                }
            }
            insertarNoLleno(nodo.obtenerHijos()[i], k);
        }
    }

    private Clave obtenerPredecesor(NodoB nodo, int i) {
        NodoB x = nodo.obtenerHijos()[i];
        while (!x.esHoja()) {
            x = x.obtenerHijos()[x.obtenerCantidadLlaves()];
        }
        return x.obtenerLlaves()[x.obtenerCantidadLlaves() - 1];
    }

    private Clave obtenerSucesor(NodoB nodo, int i) {
        NodoB x = nodo.obtenerHijos()[i + 1];
        while (!x.esHoja()) {
            x = x.obtenerHijos()[0];
        }
        return x.obtenerLlaves()[0];
    }

    private void prestarIzquierda(NodoB nodo, int i) {
        NodoB hijo = nodo.obtenerHijos()[i];
        NodoB hermano = nodo.obtenerHijos()[i - 1];

        for (int j = hijo.obtenerCantidadLlaves() - 1; j >= 0; j--) {
            hijo.obtenerLlaves()[j + 1] = hijo.obtenerLlaves()[j];
        }

        if (!hijo.esHoja()) {
            for (int j = hijo.obtenerCantidadLlaves(); j >= 0; j--) {
                hijo.obtenerHijos()[j + 1] = hijo.obtenerHijos()[j];
            }
            hijo.obtenerHijos()[0] = hermano.obtenerHijos()[hermano.obtenerCantidadLlaves()];
            hermano.obtenerHijos()[hermano.obtenerCantidadLlaves()] = null;
        }
        hijo.obtenerLlaves()[0] = nodo.obtenerLlaves()[i - 1];
        nodo.obtenerLlaves()[i - 1] = hermano.obtenerLlaves()[hermano.obtenerCantidadLlaves() - 1];

        hijo.establecerCantidadLlaves(hijo.obtenerCantidadLlaves() + 1);
        hermano.establecerCantidadLlaves(hermano.obtenerCantidadLlaves() - 1);
    }

    private void prestarDerecha(NodoB nodo, int i) {
        NodoB hijo = nodo.obtenerHijos()[i];
        NodoB hermano = nodo.obtenerHijos()[i + 1];

        hijo.obtenerLlaves()[hijo.obtenerCantidadLlaves()] = nodo.obtenerLlaves()[i];

        if (!hijo.esHoja()) {
            hijo.obtenerHijos()[hijo.obtenerCantidadLlaves() + 1] = hermano.obtenerHijos()[0];
        }

        nodo.obtenerLlaves()[i] = hermano.obtenerLlaves()[0];

        for (int j = 1; j < hermano.obtenerCantidadLlaves(); j++) {
            hermano.obtenerLlaves()[j - 1] = hermano.obtenerLlaves()[j];
        }

        if (!hermano.esHoja()) {
            for (int j = 0; j < hermano.obtenerCantidadLlaves(); j++) {
                hermano.obtenerHijos()[j] = hermano.obtenerHijos()[j + 1];
            }
            hermano.obtenerHijos()[hermano.obtenerCantidadLlaves()] = null;
        }

        hijo.establecerCantidadLlaves(hijo.obtenerCantidadLlaves() + 1);
        hermano.establecerCantidadLlaves(hermano.obtenerCantidadLlaves() - 1);
    }

    private void merge(NodoB nodo, int i) {
        NodoB y = nodo.obtenerHijos()[i];
        NodoB z = nodo.obtenerHijos()[i + 1];

        y.obtenerLlaves()[y.obtenerCantidadLlaves()] = nodo.obtenerLlaves()[i];

        for (int j = 0; j < z.obtenerCantidadLlaves(); j++) {
            y.obtenerLlaves()[y.obtenerCantidadLlaves() + 1 + j] = z.obtenerLlaves()[j];
        }

        if (!y.esHoja()) {
            for (int j = 0; j <= z.obtenerCantidadLlaves(); j++) {
                y.obtenerHijos()[y.obtenerCantidadLlaves() + 1 + j] = z.obtenerHijos()[j];
            }
        }

        y.establecerCantidadLlaves(y.obtenerCantidadLlaves() + z.obtenerCantidadLlaves() + 1);

        for (int j = i + 1; j < nodo.obtenerCantidadLlaves(); j++) {
            nodo.obtenerLlaves()[j - 1] = nodo.obtenerLlaves()[j];
        }
        for (int j = i + 2; j <= nodo.obtenerCantidadLlaves(); j++) {
            nodo.obtenerHijos()[j - 1] = nodo.obtenerHijos()[j];
        }
        nodo.obtenerHijos()[nodo.obtenerCantidadLlaves()] = null;
        nodo.establecerCantidadLlaves(nodo.obtenerCantidadLlaves() - 1);
    }

    private void asegurarMinimo(NodoB nodo, int i) {
        if (i > 0 && nodo.obtenerHijos()[i - 1].obtenerCantidadLlaves() > minLlaves) {
            prestarIzquierda(nodo, i);
        } else if (i < nodo.obtenerCantidadLlaves()
                && nodo.obtenerHijos()[i + 1].obtenerCantidadLlaves() > minLlaves) {
            prestarDerecha(nodo, i);
        } else if (i < nodo.obtenerCantidadLlaves()) {
            merge(nodo, i);
        } else {
            merge(nodo, i - 1);
        }
    }

    private void eliminar(NodoB nodo, Clave k) {
        int i = buscarEnNodo(nodo, k);

        if (i < nodo.obtenerCantidadLlaves() && comparar(nodo.obtenerLlaves()[i], k) == 0) {
            if (nodo.esHoja()) {
                for (int j = i + 1; j < nodo.obtenerCantidadLlaves(); j++) {
                    nodo.obtenerLlaves()[j - 1] = nodo.obtenerLlaves()[j];
                }
                nodo.establecerCantidadLlaves(nodo.obtenerCantidadLlaves() - 1);
            } else if (nodo.obtenerHijos()[i].obtenerCantidadLlaves() > minLlaves) {
                Clave p = obtenerPredecesor(nodo, i);
                nodo.obtenerLlaves()[i] = p;
                eliminar(nodo.obtenerHijos()[i], p);
            } else if (nodo.obtenerHijos()[i + 1].obtenerCantidadLlaves() > minLlaves) {
                Clave s = obtenerSucesor(nodo, i);
                nodo.obtenerLlaves()[i] = s;
                eliminar(nodo.obtenerHijos()[i + 1], s);
            } else {
                merge(nodo, i);
                eliminar(nodo.obtenerHijos()[i], k);
            }
        } else {
            if (nodo.esHoja()) {
                return;
            }
            if (nodo.obtenerHijos()[i].obtenerCantidadLlaves() == minLlaves) {
                asegurarMinimo(nodo, i);
                if (i > nodo.obtenerCantidadLlaves()) {
                    i--;
                }
            }
            eliminar(nodo.obtenerHijos()[i], k);
        }
    }

    public void imprimirArbol() {
        if (raiz == null) {
            System.out.println("El árbol está vacío.");
            return;
        }

        System.out.println("**************************************");
        raiz.imprimirEstructura(0);
        System.out.println("**************************************");
    }

    private int comparar(Clave a, Clave b) {

        Object llaveA = a.getLlave();
        Object llaveB = b.getLlave();

        int resultado;

        if (llaveA instanceof Integer && llaveB instanceof Integer) {
            resultado = Integer.compare((Integer) llaveA, (Integer) llaveB);

        } else if (llaveA instanceof String && llaveB instanceof String) {
            resultado = ((String) llaveA).compareTo((String) llaveB);

        } else {
            throw new IllegalArgumentException("Tipo no compatible");
        }

        if (resultado == 0) {
            return Long.compare(a.getOffset(), b.getOffset());
        }

        return resultado;
    }
}
