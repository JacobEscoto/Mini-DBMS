package com.minidbms.arbolb;

import com.minidbms.almacen.ArchivoDatos;
import com.minidbms.almacen.ArchivoIndices;
import com.minidbms.excepcion.ArchivoInvalidoException;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.Metadata;
import com.minidbms.modelo.Registro;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class AdminIndices {

    private static final String EXT_INDICE = ".mdbidx";
    private final Map<Integer, ArbolB> indices = new HashMap<>();

    public void cargar(File folder, Metadata metadata, ArchivoDatos archivoDatos)
            throws IOException {
        indices.clear();
        int pkId = metadata.obtenerLlavePrimariaId();
        if (pkId == -1) {
            return;
        }

        Campo campoPk = metadata.buscarCampoPorId(pkId);
        File archivoIndice = obtenerArchivoIndice(folder, metadata, pkId);
        if (archivoIndice.exists()) {
            try {
                indices.put(pkId, ArchivoIndices.leer(archivoIndice, campoPk.obtenerTipo()));
                return;
            } catch (ArchivoInvalidoException | IOException ex) {
            } // Si hay error se reconstruye.
        }
        reconstruir(metadata, archivoDatos);
    }

    // Guarda en disco los arboles B de la tabla actual
    public void guardar(File folder, Metadata metadata) throws IOException {
        for (Map.Entry<Integer, ArbolB> entrada : indices.entrySet()) {
            int campoId = entrada.getKey();
            Campo campo = metadata.buscarCampoPorId(campoId);
            if (campo != null) {
                File archivoIndice = obtenerArchivoIndice(folder, metadata, campoId);
                ArchivoIndices.guardar(archivoIndice, entrada.getValue(), campo.obtenerTipo());
            }
        }
    }

    public void reconstruir(Metadata metadata, ArchivoDatos archivoDatos) throws IOException {
        indices.clear();
        int pkId = metadata.obtenerLlavePrimariaId();
        if (pkId != -1) {
            ArbolB arbol = new ArbolB();
            indices.put(pkId, arbol);
            archivoDatos.poblar(arbol, pkId, metadata);
        }
    }

    // insertar la llave y offset de registro en indices activos
    public void alInsertar(Registro registro, long offset, Metadata metadata) {
        for (Map.Entry<Integer, ArbolB> entrada : indices.entrySet()) {
            int pos = metadata.obtenerPosicionCampo(entrada.getKey());
            Object valor = registro.obtenerValor(pos);
            if (valor != null) {
                entrada.getValue().insertar(new Clave(valor, offset));
            }
        }
    }

    public void alModificar(
            Registro anterior,
            long offsetAnterior,
            Registro nuevo,
            long offsetNuevo,
            Metadata metadata) {
        alEliminar(anterior, offsetAnterior, metadata);
        alInsertar(nuevo, offsetNuevo, metadata);
    }

    // eliminar de los árboles cualquier clave relacionada con un registro eliminado
    public void alEliminar(Registro registro, long offset, Metadata metadata) {
        for (Map.Entry<Integer, ArbolB> entrada : indices.entrySet()) {
            int pos = metadata.obtenerPosicionCampo(entrada.getKey());
            Object valor = registro.obtenerValor(pos);
            if (valor != null) {
                entrada.getValue().eliminar(new Clave(valor, offset));
            }
        }
    }

    public Clave buscarPorLlave(int campoId, Object valor) {
        ArbolB arbol = indices.get(campoId);
        return arbol != null ? arbol.buscarPorLlave(valor) : null;
    }

    public List<Clave> buscarRango(int campoId, Object inicio, Object fin) {
        ArbolB arbol = indices.get(campoId);
        return arbol != null ? arbol.buscarRango(inicio, fin) : List.of();
    }

    public ArbolB obtenerArbol(int campoId) {
        return indices.get(campoId);
    }

    private File obtenerArchivoIndice(File folder, Metadata metadata, int campoId) {
        return new File(folder, metadata.obtenerNombreArchivo() + "_" + campoId + EXT_INDICE);
    }
}
