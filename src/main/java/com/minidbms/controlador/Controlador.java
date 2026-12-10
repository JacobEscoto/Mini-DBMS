package com.minidbms.controlador;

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
    private boolean modificado;

    public void crearArchivo(String nombre) throws IOException {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("Se necesita un nombre válido para el archivo");
        }
        nombre = nombre.trim();
        if (nombre.toLowerCase().endsWith(".txt")) {
            nombre = nombre.substring(0, nombre.length() - ".txt".length()).trim();
        }

        File archivo = new File(nombre);
        if (!archivo.createNewFile()) {
            throw new IllegalStateException("El archivo ya existe");
        }
        Metadata metadataTemp = new Metadata(nombre, 1);
        metadataTemp.guardar(archivo);
        this.ruta = archivo.getAbsolutePath();
        this.metadata = metadataTemp;
        this.modificado = false;
    }

    public void abrirArchivo(File archivo) throws IOException, ArchivoInvalidoException {
        Metadata metadataTemp = Metadata.leer(archivo);
        this.ruta = archivo.getAbsolutePath();
        this.metadata = metadataTemp;
        this.modificado = false;
    }

    public void guardar() throws IOException {
        if (!hayArchivoAbierto()) {
            return;
        }
        metadata.guardar(new File(ruta));
        modificado = false;
    }

    public void cerrar() {
        this.ruta = null;
        this.metadata = null;
        this.modificado = false;
    }

    public void crearCampo(
            String nombre,
            TipoCampo tipo,
            int longitudMax,
            boolean obligatorio,
            String valorPredeterminado,
            boolean llavePrimaria) {
        exigirArchivoAbierto();
        if (llavePrimaria && metadata.obtenerLlavePrimariaId() != -1) {
            throw new IllegalStateException(
                    "Ya existe un campo con llave primaria. Intenta agregar el campo sin llave primaria");
        }
        Campo campoCreado =
                metadata.agregarCampo(nombre, tipo, longitudMax, obligatorio, valorPredeterminado);
        if (llavePrimaria) {
            metadata.establecerLlavePrimaria(campoCreado.obtenerId());
        }
        this.modificado = true;
    }

    public void borrarCampo(int id) throws ArchivoInvalidoException {
        if (!hayArchivoAbierto()) {
            throw new ArchivoInvalidoException("No hay un archivo abierto");
        }
        metadata.borrarCampo(id);
        this.modificado = true;
    }

    public void renombrarCampo(int id, String nuevoNombre) throws ArchivoInvalidoException {
        if (!hayArchivoAbierto()) {
            throw new ArchivoInvalidoException("No hay un archivo abierto");
        }
        metadata.renombrarCampo(id, nuevoNombre);
        this.modificado = true;
    }

    public void modificarTipoOLongitudCampo(int id, TipoCampo nuevoTipo, int nuevaLongitud)
            throws ArchivoInvalidoException {
        if (!hayArchivoAbierto()) {
            throw new ArchivoInvalidoException("No hay un archivo abierto");
        }
        metadata.cambiarTipoCampo(id, nuevoTipo, nuevaLongitud);
        this.modificado = true;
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
