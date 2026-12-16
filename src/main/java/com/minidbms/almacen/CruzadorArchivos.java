package com.minidbms.almacen;

import com.minidbms.arbolb.ArbolB;
import com.minidbms.arbolb.Clave;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.Metadata;
import com.minidbms.modelo.Registro;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class CruzadorArchivos {

    public record ResultadoCruce(
            List<Object[]> filas,
            int totalResultados,
            int registrosLeidos,
            int nodosVisitados,
            double tiempoMs) {}

    public static ResultadoCruce cruzarPaginado(
            ArchivoDatos archivo1,
            Metadata metadata1,
            int campoId1,
            ArchivoDatos archivo2,
            Metadata metadata2,
            int campoId2,
            ArbolB arbol,
            boolean incluirSinCoincidencia,
            int pagina,
            int tamanioPagina)
            throws IOException {

        long inicio = System.nanoTime();

        Campo campo1 = metadata1.buscarCampoPorId(campoId1);
        Campo campo2 = metadata2.buscarCampoPorId(campoId2);

        if (campo1 == null || campo2 == null) {
            throw new IllegalArgumentException("Los campos no existen");
        }

        if (campo1.obtenerTipo() != campo2.obtenerTipo()) {
            throw new IllegalArgumentException("Los campos tienen tipos diferentes");
        }

        if (pagina < 1 || tamanioPagina < 1) {
            throw new IllegalArgumentException("Pagina invalida");
        }

        int posicion1 = metadata1.obtenerPosicionCampo(campoId1);
        List<Object[]> filas = new ArrayList<>();
        int desde = (pagina - 1) * tamanioPagina;
        int hasta = desde + tamanioPagina;
        int total = 0;
        int registrosLeidos = 0;
        int nodosVisitados = 0;
        long offset = ArchivoDatos.TAMANIO_ENCABEZADO;
        while (offset < archivo1.obtenerTamanioArchivo()) {
            Registro registro1 = archivo1.leerEnOffset(offset, metadata1.obtenerCampos());
            registrosLeidos++;
            offset += registro1.obtenerLongitudTotal();
            if (!registro1.esActivo()) {
                continue;
            }
            Object valor = registro1.obtenerValor(posicion1);
            boolean encontrado = false;
            if (valor != null) {
                List<Clave> coincidencias = arbol.buscarRango(valor, valor);
                nodosVisitados += arbol.obtenerNodosVisitadosEnUltimaBusqueda();
                for (Clave clave : coincidencias) {
                    Registro registro2 =
                            archivo2.leerEnOffset(clave.offset(), metadata2.obtenerCampos());
                    registrosLeidos++;
                    if (registro2.esActivo()) {
                        encontrado = true;
                        if (total >= desde && total < hasta) {
                            filas.add(
                                    combinarRegistros(
                                            registro1,
                                            registro2,
                                            metadata2.obtenerCantidadCampos()));
                        }
                        total++;
                    }
                }
            }

            if (!encontrado && incluirSinCoincidencia) {
                if (total >= desde && total < hasta) {
                    filas.add(
                            combinarRegistros(registro1, null, metadata2.obtenerCantidadCampos()));
                }
                total++;
            }
        }
        double tiempoMs = (System.nanoTime() - inicio) / 1000000.0;
        return new ResultadoCruce(filas, total, registrosLeidos, nodosVisitados, tiempoMs);
    }

    private static Object[] combinarRegistros(
            Registro registro1, Registro registro2, int cantidadCampos2) {
        Object[] valores1 = registro1.obtenerValores();
        Object[] fila = new Object[valores1.length + cantidadCampos2];
        for (int i = 0; i < valores1.length; i++) {
            fila[i] = valores1[i];
        }
        for (int i = 0; i < cantidadCampos2; i++) {
            if (registro2 != null) {
                fila[valores1.length + i] = registro2.obtenerValor(i);
            } else {
                fila[valores1.length + i] = "Sin coincidencia";
            }
        }
        return fila;
    }

    public static void recorrerCruce(
            ArchivoDatos archivo1,
            Metadata metadata1,
            int campoId1,
            ArchivoDatos archivo2,
            Metadata metadata2,
            int campoId2,
            ArbolB arbol,
            boolean incluirSinCoincidencia,
            EscritorFila escritor)
            throws IOException {

        Campo campo1 = metadata1.buscarCampoPorId(campoId1);
        Campo campo2 = metadata2.buscarCampoPorId(campoId2);

        if (campo1 == null || campo2 == null) {
            throw new IllegalArgumentException("Los campos no existen");
        }

        if (campo1.obtenerTipo() != campo2.obtenerTipo()) {
            throw new IllegalArgumentException("Los campos tienen tipos diferentes");
        }

        int posicion1 = metadata1.obtenerPosicionCampo(campoId1);

        long offset = ArchivoDatos.TAMANIO_ENCABEZADO;

        while (offset < archivo1.obtenerTamanioArchivo()) {

            Registro registro1 = archivo1.leerEnOffset(offset, metadata1.obtenerCampos());

            offset += registro1.obtenerLongitudTotal();

            if (!registro1.esActivo()) {
                continue;
            }

            Object valor = registro1.obtenerValor(posicion1);

            boolean encontrado = false;

            if (valor != null) {

                List<Clave> coincidencias = arbol.buscarRango(valor, valor);

                for (Clave clave : coincidencias) {

                    Registro registro2 =
                            archivo2.leerEnOffset(clave.offset(), metadata2.obtenerCampos());

                    if (registro2.esActivo()) {

                        encontrado = true;

                        escritor.escribir(
                                combinarRegistros(
                                        registro1, registro2, metadata2.obtenerCantidadCampos()));
                    }
                }
            }

            if (!encontrado && incluirSinCoincidencia) {

                escritor.escribir(
                        combinarRegistros(registro1, null, metadata2.obtenerCantidadCampos()));
            }
        }
    }

    public static void cruzar(
            ArchivoDatos archivo1,
            Metadata metadata1,
            int campoId1,
            ArchivoDatos archivo2,
            Metadata metadata2,
            int campoId2)
            throws IOException {

        Campo campo1 = metadata1.buscarCampoPorId(campoId1);
        Campo campo2 = metadata2.buscarCampoPorId(campoId2);

        if (campo1 == null || campo2 == null) {
            throw new IllegalArgumentException("Los campos no existen");
        }

        if (campo1.obtenerTipo() != campo2.obtenerTipo()) {
            throw new IllegalArgumentException("Los campos tienen tipos diferentes");
        }

        int posicion1 = metadata1.obtenerPosicionCampo(campoId1);

        ArbolB arbol = new ArbolB();

        archivo2.poblar(arbol, campoId2, metadata2);

        long offset = ArchivoDatos.TAMANIO_ENCABEZADO;

        while (offset < archivo1.obtenerTamanioArchivo()) {

            Registro registro1 = archivo1.leerEnOffset(offset, metadata1.obtenerCampos());

            if (registro1.esActivo()) {

                Object valor = registro1.obtenerValor(posicion1);

                if (valor != null) {

                    List<Clave> coincidencias = arbol.buscarRango(valor, valor);

                    for (Clave clave : coincidencias) {

                        Registro registro2 =
                                archivo2.leerEnOffset(clave.offset(), metadata2.obtenerCampos());

                        if (registro2.esActivo()) {
                            System.out.println(registro1 + " | " + registro2);
                        }
                    }
                }
            }

            offset += registro1.obtenerLongitudTotal();
        }
    }

    public interface EscritorFila {

        void escribir(Object[] fila) throws IOException;
    }
}
