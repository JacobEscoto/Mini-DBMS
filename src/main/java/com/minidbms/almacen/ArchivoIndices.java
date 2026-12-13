package com.minidbms.almacen;

import com.minidbms.arbolb.ArbolB;
import com.minidbms.arbolb.Clave;
import com.minidbms.arbolb.NodoB;
import com.minidbms.excepcion.ArchivoInvalidoException;
import com.minidbms.modelo.TipoCampo;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

public class ArchivoIndices {

    private ArchivoIndices() {}

    private static final String FIRMA_INDICE = "MDBIDX";

    // Guarda un archivo en disco, tipo de dato y la estructura completa del arbol
    public static void guardar(File archivo, ArbolB arbol, TipoCampo tipo) throws IOException {
        try (DataOutputStream dos =
                new DataOutputStream(new BufferedOutputStream(new FileOutputStream(archivo)))) {
            dos.writeBytes(FIRMA_INDICE);
            dos.writeInt(arbol.obtenerGrado());
            dos.writeInt(tipo.ordinal());

            NodoB raiz = arbol.obtenerRaiz();
            dos.writeBoolean(raiz != null);
            if (raiz != null) {
                escribirNodo(dos, raiz, tipo);
            }
        }
    }

    // Lee el archivo desde disco y reconstruye el ArbolB guardado
    public static ArbolB leer(File archivo, TipoCampo tipo)
            throws IOException, ArchivoInvalidoException {
        if (archivo == null || !archivo.exists() || archivo.length() == 0) {
            throw new ArchivoInvalidoException("El archivo de índice no existe o está vacío");
        }
        try (DataInputStream dis =
                new DataInputStream(new BufferedInputStream(new FileInputStream(archivo)))) {
            byte[] firmaEnBytes = new byte[FIRMA_INDICE.length()];
            dis.readFully(firmaEnBytes);
            String firmaLeida = new String(firmaEnBytes, StandardCharsets.US_ASCII);
            if (!FIRMA_INDICE.equals(firmaLeida)) {
                throw new ArchivoInvalidoException(
                        "El archivo de índice "
                                + archivo.getName()
                                + " está corrupto o no es válido");
            }
            int grado = dis.readInt();
            if (grado < 4 || grado % 2 != 0) {
                throw new ArchivoInvalidoException(
                        "Grado no válido en el archivo de índice: " + grado);
            }
            int ordTipo = dis.readInt();
            TipoCampo[] tipos = TipoCampo.values();
            if (ordTipo < 0 || ordTipo >= tipos.length || tipos[ordTipo] != tipo) {
                throw new ArchivoInvalidoException(
                        "El tipo del índice en " + archivo.getName() + " no coincide");
            }

            ArbolB arbol = new ArbolB(grado);
            if (dis.readBoolean()) {
                arbol.establecerRaiz(leerNodo(dis, grado, tipo));
            }
            return arbol;
        } catch (EOFException ex) {
            throw new ArchivoInvalidoException("El archivo de índice está incompleto");
        }
    }

    // Escribe el nodo utilizando recursividad en archivo
    private static void escribirNodo(DataOutputStream dos, NodoB nodo, TipoCampo tipo)
            throws IOException {
        dos.writeBoolean(nodo.esHoja());
        int n = nodo.obtenerCantidadLlaves();
        dos.writeInt(n);

        for (int i = 0; i < n; i++) {
            Clave clave = nodo.obtenerLlaves()[i];
            Object valor = clave.obtenerLlave();
            switch (tipo) {
                case ENTERO -> dos.writeInt((Integer) valor);
                case DECIMAL -> dos.writeDouble((Double) valor);
                case TEXTO -> dos.writeUTF((String) valor);
                case FECHA -> dos.writeLong(((LocalDate) valor).toEpochDay());
                case BOOLEANO -> dos.writeBoolean((Boolean) valor);
            }
            dos.writeLong(clave.obtenerOffset());
        }

        if (!nodo.esHoja()) {
            for (int i = 0; i <= n; i++) {
                escribirNodo(dos, nodo.obtenerHijos()[i], tipo);
            }
        }
    }

    // Reconstruye un nodo junto a sus hijos leyendo el orden en que se guardaron
    private static NodoB leerNodo(DataInputStream dis, int grado, TipoCampo tipo)
            throws IOException, ArchivoInvalidoException {
        boolean esHoja = dis.readBoolean();
        int n = dis.readInt();
        if (n < 0 || n >= grado) {
            throw new ArchivoInvalidoException("Cantidad de llaves no permitida en nodo " + n);
        }
        NodoB nodo = new NodoB(grado, esHoja);
        nodo.establecerCantidadLlaves(n);

        for (int i = 0; i < n; i++) {
            Object llave =
                    switch (tipo) {
                        case ENTERO -> dis.readInt();
                        case DECIMAL -> dis.readDouble();
                        case TEXTO -> dis.readUTF();
                        case FECHA -> LocalDate.ofEpochDay(dis.readLong());
                        case BOOLEANO -> dis.readBoolean();
                    };
            long offset = dis.readLong();
            nodo.obtenerLlaves()[i] = new Clave(llave, offset);
        }
        if (!esHoja) {
            for (int i = 0; i <= n; i++) {
                nodo.obtenerHijos()[i] = leerNodo(dis, grado, tipo);
            }
        }
        return nodo;
    }
}
