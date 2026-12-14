package com.minidbms.almacen;

import com.minidbms.arbolb.ArbolB;
import com.minidbms.arbolb.Clave;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.Metadata;
import com.minidbms.modelo.Registro;
import java.io.IOException;
import java.util.List;

public class CruzadorArchivos {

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
}
