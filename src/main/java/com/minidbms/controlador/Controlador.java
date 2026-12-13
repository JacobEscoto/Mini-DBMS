package com.minidbms.controlador;

import com.minidbms.almacen.ArchivoDatos;
import com.minidbms.almacen.CodificadorRegistro;
import com.minidbms.almacen.Exportador;
import com.minidbms.almacen.Importador;
import com.minidbms.almacen.Importador.MetricaImportador;
import com.minidbms.excepcion.ArchivoInvalidoException;
import com.minidbms.excepcion.RegistroInvalidoException;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.LlaveForanea;
import com.minidbms.modelo.Metadata;
import com.minidbms.modelo.Registro;
import com.minidbms.modelo.TipoCampo;
import java.io.File;
import java.io.IOException;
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

    public Campo crearCampo(
            String nombre,
            TipoCampo tipo,
            int longitudMax,
            boolean obligatorio,
            String valorPredeterminado,
            boolean llavePrimaria)
            throws IOException, ArchivoInvalidoException, RegistroInvalidoException {
        exigirArchivoAbierto();
        int registrosActivos = metadata.obtenerRegistrosActivos();
        if (registrosActivos > 0) {
            throw new IllegalStateException(
                    "No se puede agregar mas campos porque ya existen "
                            + registrosActivos
                            + " registros");
        }
        Campo campoNuevo =
                metadata.agregarCampo(
                        nombre, tipo, longitudMax, obligatorio, valorPredeterminado, llavePrimaria);
        guardar();
        return campoNuevo;
    }

    public void borrarCampo(int id) {
        exigirArchivoAbierto();
        int registrosActivos = metadata.obtenerRegistrosActivos();
        if (registrosActivos > 0) {
            throw new IllegalStateException(
                    "No se puede borrar un campo porque ya existen "
                            + registrosActivos
                            + " registros");
        }
        metadata.borrarCampo(id);
        modificado = true;
    }

    public void renombrarCampo(int id, String nuevoNombre) {
        exigirArchivoAbierto();
        metadata.renombrarCampo(id, nuevoNombre);
        modificado = true;
    }

    public void cambiarTipoCampo(int id, TipoCampo nuevoTipo, int nuevaLongitud)
            throws IOException, ArchivoInvalidoException, RegistroInvalidoException {
        exigirArchivoAbierto();
        int registrosActivos = metadata.obtenerRegistrosActivos();
        if (registrosActivos > 0) {
            throw new IllegalStateException(
                    "No se puede cambiar el tipo de un campo porque ya existen "
                            + registrosActivos
                            + " registros");
        }
        metadata.cambiarTipoCampo(id, nuevoTipo, nuevaLongitud);
        modificado = true;
    }

    public void reducirLongitudCampo(int id, int nuevaLongitud) throws RegistroInvalidoException {
        exigirArchivoAbierto();
        int registrosActivos = metadata.obtenerRegistrosActivos();
        if (registrosActivos > 0) {
            throw new IllegalStateException(
                    "No se puede reducir la longitud de un campo porque ya existen "
                            + registrosActivos
                            + " registros");
        }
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

    public void definirLlaveForanea(int campoId, File archivoRef) throws ArchivoInvalidoException {
        exigirArchivoAbierto();
        int registrosActivos = metadata.obtenerRegistrosActivos();
        if (registrosActivos > 0) {
            throw new IllegalStateException(
                    "No se puede definir llaves foráneas porque ya existen "
                            + registrosActivos
                            + " registros");
        }

        if (archivoRef == null || !archivoRef.exists()) {
            throw new IllegalArgumentException("El archivo no es válido");
        }
        if (!archivoRef.getName().endsWith(EXT_METADATA)) {
            throw new IllegalArgumentException(
                    "El archivo referenciado debe tener extensión .mdbd");
        }

        File archivoActual = new File(ruta).getAbsoluteFile();
        File archivoRefAbs = archivoRef.getAbsoluteFile();

        // error si el archivo a referenciar no esta en la misma carpeta que el archivo actual
        if (!archivoActual.getParentFile().equals(archivoRefAbs.getParentFile())) {
            throw new IllegalArgumentException(
                    "El archivo referenciado debe estar en la misma carpeta que "
                            + metadata.obtenerNombreArchivo()
                            + ".mdbd");
        }

        Campo campoLocal = metadata.buscarCampoPorId(campoId);
        if (campoLocal == null) {
            throw new IllegalArgumentException("El campo seleccionado no existe");
        }
        if (campoLocal.obtenerTipo() == TipoCampo.BOOLEANO) {
            throw new IllegalArgumentException(
                    "Un campo BOOLEANO no es candidata a ser llave foránea");
        }

        Metadata metadataRef = Metadata.leer(archivoRefAbs);
        int pkRefId = metadataRef.obtenerLlavePrimariaId();
        if (pkRefId == -1) {
            throw new IllegalStateException(
                    "El archivo "
                            + metadataRef.obtenerNombreArchivo()
                            + "no tiene llave primaria definida");
        }

        Campo campoPkRef = metadataRef.buscarCampoPorId(pkRefId);
        if (campoLocal.obtenerTipo() != campoPkRef.obtenerTipo()) {
            throw new IllegalArgumentException(
                    "El tipo  de campo "
                            + campoLocal.obtenerTipo()
                            + "tiene que coincidir con la llave primaria de "
                            + metadataRef.obtenerNombreArchivo()
                            + ": "
                            + campoPkRef.obtenerTipo());
        }

        if (campoLocal.obtenerTipo() == TipoCampo.TEXTO
                && campoLocal.obtenerLongitudMaxima() != campoPkRef.obtenerLongitudMaxima()) {
            throw new IllegalArgumentException(
                    "La longitud del campo es de "
                            + campoLocal.obtenerLongitudMaxima()
                            + ", pero no coincide con la llave primaria de "
                            + metadataRef.obtenerNombreArchivo()
                            + ": "
                            + campoPkRef.obtenerLongitudMaxima());
        }

        metadata.eliminarLlaveForanea(campoId);
        metadata.agregarLlaveForanea(
                new LlaveForanea(campoId, metadataRef.obtenerNombreArchivo(), pkRefId));
        modificado = true;
    }

    public void eliminarLlaveForanea(int campoId) {
        exigirArchivoAbierto();
        int registrosActivos = metadata.obtenerRegistrosActivos();
        if (registrosActivos > 0) {
            throw new IllegalStateException(
                    "No se puede eliminar una llave foránea porque ya existen "
                            + registrosActivos
                            + " registros");
        }
        metadata.eliminarLlaveForanea(campoId);
        modificado = true;
    }

    public boolean tieneLlaveForanea(int campoId) {
        exigirArchivoAbierto();
        return metadata.buscarLlaveForaneaPorCampo(campoId) != null;
    }

    public File obtenerCarpetaActual() {
        exigirArchivoAbierto();
        return new File(ruta).getParentFile();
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
        MetricaImportador metrica;

        if (nombre.endsWith(".csv")) {
            metrica = Importador.cargarCsv(archivo, archivoDatos, metadata);
        } else if (nombre.endsWith(".json")) {
            metrica = Importador.cargarJson(archivo, archivoDatos, metadata);
        } else {
            throw new IllegalArgumentException(
                    "Formato no aceptado. Utilizar archivos .csv o .json");
        }
        if (metrica.filasProcesadas() > 0) {
            guardar();
        }
        return metrica;
    }

    public void exportarAJson(File archivo) throws IOException {
        exigirArchivoAbierto();
        if (archivo == null) {
            throw new IllegalArgumentException(
                    "Se debe seleccionar un archivo para exportar a JSON");
        }
        File destino =
                archivo.getName().endsWith(".json")
                        ? archivo
                        : new File(archivo.getAbsolutePath() + ".json");
        Exportador.convertir(Exportador.TipoExportacion.JSON, destino, archivoDatos, metadata);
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
