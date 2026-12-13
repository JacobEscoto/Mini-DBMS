package com.minidbms.controlador;

import com.minidbms.almacen.ArchivoDatos;
import com.minidbms.almacen.CodificadorRegistro;
import com.minidbms.almacen.Importador;
import com.minidbms.almacen.Importador.MetricaImportador;
import com.minidbms.excepcion.ArchivoInvalidoException;
import com.minidbms.excepcion.RegistroInvalidoException;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.Metadata;
import com.minidbms.modelo.Registro;
import com.minidbms.modelo.TipoCampo;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class Controlador {

    private String ruta;
    private Metadata metadata;
    private final ArchivoDatos archivoDatos = new ArchivoDatos();
    private boolean modificado;

    private static final String EXT_METADATA = ".mdbd";

    // Gestión de archivos (crear, abrir, guardar y cerrar)
    public void crearArchivo(String nombre) throws IOException, ArchivoInvalidoException {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("Se necesita un nombre válido para el archivo");
        }
        String ruta = nombre.trim();
        if (ruta.toLowerCase().endsWith(EXT_METADATA)) {
            ruta = ruta.substring(0, ruta.length() - EXT_METADATA.length()).trim();
        }
        if (ruta.isEmpty()) {
            throw new IllegalStateException(
                    "No se permite que el archivo solo contenga la extensión. Se requiere un nombre válido");
        }
        if (hayArchivoAbierto()) {
            cerrar();
        }
        File archivoMeta = new File(ruta + EXT_METADATA);
        String nombreArchivo = archivoMeta.getName();
        String nombreTabla =
                nombreArchivo.substring(0, nombreArchivo.length() - EXT_METADATA.length());

        Metadata metadataTemp = new Metadata(nombreTabla, 1);

        if (!archivoMeta.createNewFile()) {
            throw new IllegalStateException(
                    "El archivo " + archivoMeta.getName() + " ya existe en esta carpeta");
        }

        File archivoDat = obtenerArchivoDat(archivoMeta, metadataTemp);
        try {
            metadataTemp.guardar(archivoMeta);
            archivoDatos.abrir(archivoDat, metadataTemp);
        } catch (IOException | ArchivoInvalidoException | RuntimeException ex) {
            archivoDatos.cerrar();
            archivoMeta.delete();
            archivoDat.delete();
            throw ex;
        }
        this.ruta = archivoMeta.getAbsolutePath();
        this.metadata = metadataTemp;
        this.modificado = false;
    }

    public void abrirArchivo(File archivo) throws IOException, ArchivoInvalidoException {
        if (hayArchivoAbierto()) {
            cerrar();
        }
        Metadata metadataTemp = Metadata.leer(archivo);
        File archivoDat = obtenerArchivoDat(archivo, metadataTemp);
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

    private File obtenerArchivoDat(File archivoMetadata, Metadata metadata) {
        return new File(archivoMetadata.getParentFile(), metadata.obtenerNombreArchivo() + ".dat");
    }

    // Operaciones de Campo

    public void crearCampo(
            String nombre,
            TipoCampo tipo,
            int longitudMax,
            boolean obligatorio,
            String valorPredeterminado,
            boolean llavePrimaria)
            throws IOException, ArchivoInvalidoException, RegistroInvalidoException {
        exigirArchivoAbierto();

        boolean sinValorDefecto = valorPredeterminado == null || valorPredeterminado.isBlank();
        if (metadata.obtenerRegistrosActivos() > 0 && obligatorio && sinValorDefecto) {
            throw new RegistroInvalidoException(
                    "No se puede agregar un campo obligatorio sin valor por defecto porque ya existen "
                            + metadata.obtenerRegistrosActivos()
                            + " registros");
        }

        metadata.agregarCampo(
                nombre, tipo, longitudMax, obligatorio, valorPredeterminado, llavePrimaria);

        if (metadata.obtenerRegistrosActivos() > 0) {
            Object valorDefectoConvert =
                    sinValorDefecto
                            ? null
                            : CodificadorRegistro.convertirDesdeTexto(tipo, valorPredeterminado);
        }
        guardar();
    }

    public void borrarCampo(int id)
            throws IOException, ArchivoInvalidoException, RegistroInvalidoException {
        exigirArchivoAbierto();
        List<Campo> camposAnteriores = new ArrayList(metadata.obtenerCampos());
        int indiceEliminado = buscarIndiceCampoPorId(camposAnteriores, id);

        metadata.borrarCampo(id);

        if (metadata.obtenerRegistrosActivos() > 0 && indiceEliminado >= 0) {}
    }

    public void renombrarCampo(int id, String nuevoNombre) {
        exigirArchivoAbierto();
        metadata.renombrarCampo(id, nuevoNombre);
        modificado = true;
    }

    public void cambiarTipoCampo(int id, TipoCampo nuevoTipo, int nuevaLongitud)
            throws IOException, ArchivoInvalidoException, RegistroInvalidoException {
        exigirArchivoAbierto();
        List<Campo> camposAnteriores = new ArrayList(metadata.obtenerCampos());
        int indiceCampo = buscarIndiceCampoPorId(camposAnteriores, id);

        metadata.cambiarTipoCampo(id, nuevoTipo, nuevaLongitud);
        if (metadata.obtenerRegistrosActivos() > 0 && indiceCampo >= 0) {}

        modificado = true;
    }

    public void reducirLongitudCampo(int id, int nuevaLongitud) {
        exigirArchivoAbierto();
        metadata.reducirLongitudCampo(id, nuevaLongitud);
        modificado = true;
    }

    public void cambiarLlavePrimaria(int id) {
        exigirArchivoAbierto();
        metadata.establecerLlavePrimaria(id);
        modificado = true;
    }

    public void cambiarValorPredeterminado(int id, String valorPredeterminado) {
        exigirArchivoAbierto();
        metadata.cambiarValorPredeterminado(id, valorPredeterminado);
        modificado = true;
    }

    public void cambiarObligatoriedad(int id, boolean obligatorio) {
        exigirArchivoAbierto();
        metadata.cambiarObligatoriedad(id, obligatorio);
        modificado = true;
    }

    public String obtenerLlaveForaneaCampo(int campoId) {
        exigirArchivoAbierto();
        return metadata.obtenerTextoLlaveForanea(campoId);
    }

    public List<Campo> listarCampos() {
        exigirArchivoAbierto();
        return metadata.obtenerCampos();
    }

    // Operaciones de Registro

    public List<Registro> obtenerPaginaRegistros(int numPagina, int tamanioPagina)
            throws IOException {
        exigirArchivoAbierto();
        return archivoDatos.leerPagina(numPagina, tamanioPagina, metadata.obtenerCampos());
    }

    public Registro insertarRegistro(List<String> entradasTexto)
            throws IOException, RegistroInvalidoException {
        exigirArchivoAbierto();
        Registro registro = construirRegistroDesdeTexto(entradasTexto);
        archivoDatos.insertar(registro, metadata);
        guardar();
        return registro;
    }

    public Registro modificarRegistro(long offsetActual, List<String> entradasTexto)
            throws IOException, RegistroInvalidoException {
        exigirArchivoAbierto();
        Registro registro = construirRegistroDesdeTexto(entradasTexto);
        archivoDatos.modificar(registro, offsetActual, metadata);
        guardar();
        return registro;
    }

    public void eliminarRegistro(long offset) throws IOException {
        exigirArchivoAbierto();
        archivoDatos.eliminar(offset, metadata);
        guardar();
    }

    public List<Registro> buscarRegistros(String criterio, boolean coincideExacto)
            throws IOException {
        exigirArchivoAbierto();
        return archivoDatos.busquedaSecuencial(criterio, coincideExacto, metadata.obtenerCampos());
    }

    public MetricaImportador importarRegistros(File archivo)
            throws IOException, RegistroInvalidoException {
        exigirArchivoAbierto();
        if (archivo == null || !archivo.exists()) {
            throw new IllegalArgumentException("El archivo seleccionado no existe");
        }
        String nombre = archivo.getName().toLowerCase();
        MetricaImportador cantidadInsertados;

        if (nombre.endsWith(".csv")) {
            cantidadInsertados = Importador.cargarCsv(archivo, archivoDatos, metadata);
        } else {
            throw new IllegalArgumentException("Formato no aceptado. Utilizar archivos .csv");
        }

        guardar();
        return cantidadInsertados;
    }

    private Registro construirRegistroDesdeTexto(List<String> entradasTexto)
            throws RegistroInvalidoException {
        List<Campo> campos = metadata.obtenerCampos();
        if (campos.isEmpty()) {
            throw new RegistroInvalidoException(
                    "Se debe definir al menos un campo antes de agregar registros");
        }
        if (entradasTexto == null || entradasTexto.size() != campos.size()) {
            throw new RegistroInvalidoException(
                    "La cantidad de valores no coincide con los campos definidos");
        }

        Registro registro = new Registro(campos.size());
        for (int i = 0; i < campos.size(); i++) {
            Campo campo = campos.get(i);
            String entrada = entradasTexto.get(i);

            if (entrada == null || entrada.isBlank()) {
                entrada = campo.obtenerValorPredeterminado();
            }
            if (entrada == null || entrada.isBlank()) {
                if (campo.esObligatorio()) {
                    throw new RegistroInvalidoException(
                            "El campo '" + campo.obtenerNombre() + "' es obligatorio");
                }
                registro.establecerValor(i, null);
                continue;
            }

            if (campo.obtenerTipo() == TipoCampo.TEXTO
                    && entrada.length() > campo.obtenerLongitudMaxima()) {
                throw new RegistroInvalidoException(
                        "El campo '"
                                + campo.obtenerNombre()
                                + "' excede la longitud máxima definida de "
                                + campo.obtenerLongitudMaxima());
            }

            try {
                Object valorContenido =
                        CodificadorRegistro.convertirDesdeTexto(campo.obtenerTipo(), entrada);
                registro.establecerValor(i, valorContenido);
            } catch (RuntimeException ex) {
                throw new RegistroInvalidoException(
                        "Valor no válido para '"
                                + campo.obtenerNombre()
                                + "' de tipo "
                                + campo.obtenerTipo());
            }
        }
        return registro;
    }

    private int buscarIndiceCampoPorId(List<Campo> campos, int id) {
        for (int i = 0; i < campos.size(); i++) {
            if (campos.get(i).obtenerId() == id) {
                return i;
            }
        }
        return -1;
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

    public boolean hayModificaciones() {
        return modificado;
    }

    private void exigirArchivoAbierto() {
        if (!hayArchivoAbierto()) {
            throw new IllegalStateException("No hay un archivo abierto");
        }
    }
}
