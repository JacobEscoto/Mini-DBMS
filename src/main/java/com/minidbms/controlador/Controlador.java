package com.minidbms.controlador;

import com.minidbms.almacen.ArchivoDatos;
import com.minidbms.excepcion.ArchivoInvalidoException;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.Metadata;
import com.minidbms.modelo.TipoCampo;
import java.io.File;
import java.io.IOException;
import java.util.List;

public class Controlador {

    private String ruta;
    private Metadata metadata;
    private final ArchivoDatos archivoDatos = new ArchivoDatos();
    private boolean modificado;

    public void crearArchivo(String nombre) throws IOException {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("Se necesita un nombre válido para el archivo");
        }
        String nombreBase = nombre.trim();
        if (nombre.toLowerCase().endsWith(".txt")) {
            nombreBase = nombre.substring(0, nombre.length() - ".txt".length()).trim();
            if (nombreBase.isEmpty()) {
                throw new IllegalStateException(
                        "El nombre del archivo no puede ser solo la extensión");
            }
        }
        Metadata metadataTemp = new Metadata(nombreBase, 1);

        File destino = new File(nombre.endsWith(".txt") ? nombre : nombre + ".txt");
        if (!destino.createNewFile()) {
            throw new IllegalStateException("El archivo" + nombre + " ya existe en esta carpeta");
        }
        try {
            metadataTemp.guardar(destino);
        } catch (IOException | RuntimeException ex) {
            destino.delete();
            throw ex;
        }
        this.ruta = destino.getAbsolutePath();
        this.metadata = metadataTemp;
        this.modificado = false;
    }

    public void abrirArchivo(File archivo) throws IOException, ArchivoInvalidoException {
        Metadata metadataTemp = Metadata.leer(archivo);
        File archivoDat =
                new File(archivo.getParentFile(), metadataTemp.obtenerNombreArchivo() + ".dat");
        archivoDatos.abrir(archivoDat, metadataTemp);
        this.ruta = archivo.getAbsolutePath();
        this.metadata = metadataTemp;
        this.modificado = false;
    }

    public void guardar() throws IOException {
        exigirArchivoAbierto();
        metadata.guardar(new File(ruta));
        modificado = false;
    }

    public void cerrar() throws IOException {
        this.ruta = null;
        this.metadata = null;
        this.modificado = false;
        archivoDatos.cerrar();
    }

    public void crearCampo(
            String nombre,
            TipoCampo tipo,
            int longitudMax,
            boolean obligatorio,
            String valorPredeterminado,
            boolean llavePrimaria) {
        exigirArchivoAbierto();
        metadata.agregarCampo(
                nombre, tipo, longitudMax, obligatorio, valorPredeterminado, llavePrimaria);
        modificado = true;
    }

    public void borrarCampo(int id) {
        exigirArchivoAbierto();
        metadata.borrarCampo(id);
        modificado = true;
    }

    public void renombrarCampo(int id, String nuevoNombre) {
        exigirArchivoAbierto();
        metadata.renombrarCampo(id, nuevoNombre);
        modificado = true;
    }

    public void cambiarTipoCampo(int id, TipoCampo nuevoTipo, int nuevaLongitud) {
        exigirArchivoAbierto();
        metadata.cambiarTipoCampo(id, nuevoTipo, nuevaLongitud);
        modificado = true;
    }

    public void reducirLongitudCampo(int id, int nuevaLongitud) {
        exigirArchivoAbierto();
        metadata.reducirLongitudCampo(id, nuevaLongitud);
        modificado = true;
    }

    public String obtenerLlaveForaneaCampo(int campoId) {
        exigirArchivoAbierto();
        return metadata.obtenerTextoLlaveForanea(campoId);
    }

    public boolean hayArchivoAbierto() {
        return metadata != null;
    }

    public String obtenerRuta() {
        return ruta;
    }

    public Metadata obtenerMetadata() {
        return metadata;
    }

    public List<Campo> listarCampos() {
        exigirArchivoAbierto();
        return metadata.obtenerCampos();
    }

    public boolean hayModificaciones() {
        return modificado;
    }

    private void exigirArchivoAbierto() {
        if (!hayArchivoAbierto()) {
            throw new IllegalStateException("No hay un archivo abierto");
        }
    }
}
