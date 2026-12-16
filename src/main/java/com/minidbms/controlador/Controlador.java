package com.minidbms.controlador;

import com.minidbms.almacen.ArchivoDatos;
import com.minidbms.almacen.ArchivoDatos.MapaBloque;
import com.minidbms.almacen.ArchivoDatos.PaginaRegistros;
import com.minidbms.almacen.ArchivoDatos.ResultadoSecuencial;
import com.minidbms.almacen.ArchivoMetadata;
import com.minidbms.almacen.CodificadorRegistro;
import com.minidbms.almacen.CruzadorArchivos;
import com.minidbms.almacen.CruzadorArchivos.ResultadoCruce;
import com.minidbms.almacen.Exportador;
import com.minidbms.almacen.Importador;
import com.minidbms.almacen.Importador.MetricaImportador;
import com.minidbms.arbolb.AdminIndices;
import com.minidbms.arbolb.ArbolB;
import com.minidbms.arbolb.Clave;
import com.minidbms.availlist.Hueco;
import com.minidbms.excepcion.ArchivoInvalidoException;
import com.minidbms.excepcion.RegistroInvalidoException;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.DefinicionIndice;
import com.minidbms.modelo.LlaveForanea;
import com.minidbms.modelo.Metadata;
import com.minidbms.modelo.PoliticaReutilizacion;
import com.minidbms.modelo.Registro;
import com.minidbms.modelo.TipoCampo;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Controlador {

    public record MetricaOperacion(
            String operacion,
            int registrosLeidosEnDisco,
            int nodosVisitados,
            double tiempoMs,
            int resultadosEncontrados) {}

    private MetricaOperacion ultimaMetrica;

    private int ultimoCampoIndiceBuscado = -1;

    private String ruta;
    private Metadata metadata;
    private final ArchivoMetadata archivoMetadata = new ArchivoMetadata();
    private final ArchivoDatos archivoDatos = new ArchivoDatos();
    private final AdminIndices adminIndices = new AdminIndices();
    private boolean modificado;

    private static final String EXT_METADATA = ".mdbd";

    // Gestión del archivo
    public void crearArchivo(String nombre) throws IOException, ArchivoInvalidoException {
        crearArchivo(nombre, PoliticaReutilizacion.FIRST_FIT);
    }

    public void crearArchivo(String nombre, PoliticaReutilizacion politica)
            throws IOException, ArchivoInvalidoException {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException("Se necesita un nombre válido para el archivo");
        }
        String rutaArchivo = nombre.trim();
        if (rutaArchivo.toLowerCase().endsWith(EXT_METADATA)) {
            rutaArchivo =
                    rutaArchivo.substring(0, rutaArchivo.length() - EXT_METADATA.length()).trim();
        }
        if (rutaArchivo.isEmpty()) {
            throw new IllegalStateException(
                    "No se permite que el archivo solo contenga la extensión. Se requiere un nombre válido");
        }
        if (hayArchivoAbierto()) {
            cerrar();
        }
        File archivoMeta = new File(rutaArchivo + EXT_METADATA);
        String nombreArchivo = archivoMeta.getName();
        String nombreTabla =
                nombreArchivo.substring(0, nombreArchivo.length() - EXT_METADATA.length());

        Metadata metadataTemp = new Metadata(nombreTabla, 1);
        if (politica != null) {
            metadataTemp.establecerPoliticaReutilizacion(politica);
        }

        if (!archivoMeta.createNewFile()) {
            throw new IllegalStateException(
                    "El archivo " + archivoMeta.getName() + " ya existe en esta carpeta");
        }

        File archivoDat = obtenerArchivoDat(archivoMeta, metadataTemp);
        try {
            archivoMetadata.guardar(archivoMeta, metadataTemp);
            archivoDatos.abrir(archivoDat, metadataTemp);
            adminIndices.cargar(archivoDat.getParentFile(), metadataTemp, archivoDatos);
        } catch (IOException | ArchivoInvalidoException | RuntimeException ex) {
            archivoDatos.cerrar();
            archivoMeta.delete();
            archivoDat.delete();
            throw ex;
        }
        this.metadata = metadataTemp;
        this.ruta = archivoMeta.getAbsolutePath();
        this.modificado = false;
    }

    public void abrirArchivo(File archivo) throws IOException, ArchivoInvalidoException {
        if (hayArchivoAbierto()) {
            cerrar();
        }
        Metadata metadataTemp = archivoMetadata.leer(archivo);
        File archivoDat = obtenerArchivoDat(archivo, metadataTemp);
        archivoDatos.abrir(archivoDat, metadataTemp);
        adminIndices.cargar(archivoDat.getParentFile(), metadataTemp, archivoDatos);

        this.metadata = metadataTemp;
        this.ruta = archivo.getAbsolutePath();
        this.modificado = false;
    }

    public void guardar() throws IOException {
        exigirArchivoAbierto();
        File archivoMeta = new File(ruta);
        try {
            archivoMetadata.guardar(archivoMeta, metadata);
        } catch (ArchivoInvalidoException ex) {
            throw new IOException("No se pudo guardar la metadata: " + ex.getMessage(), ex);
        }
        adminIndices.guardar(archivoMeta.getParentFile(), metadata);
        modificado = false;
    }

    public void cerrar() throws IOException {
        this.ruta = null;
        this.metadata = null;
        this.modificado = false;
        this.ultimaMetrica = null;
        this.ultimoCampoIndiceBuscado = -1;
        archivoDatos.cerrar();
    }

    public File obtenerCarpetaActual() {
        exigirArchivoAbierto();
        return new File(ruta).getParentFile();
    }

    public void cambiarPoliticaReutilizacion(PoliticaReutilizacion nuevaPolitica) {
        exigirArchivoAbierto();
        metadata.establecerPoliticaReutilizacion(nuevaPolitica);
        modificado = true;
    }

    // Operaciones de campo
    public Campo crearCampo(
            String nombre,
            TipoCampo tipo,
            int longitudMax,
            boolean obligatorio,
            String valorPredeterminado,
            boolean llavePrimaria,
            File archivoRefFk)
            throws IOException, ArchivoInvalidoException, RegistroInvalidoException {
        exigirArchivoAbierto();
        exigirSinRegistrosActivos("No se puede agregar mas campos porque ya existen ");
        boolean teniaIndicePkPrevio = metadata.obtenerLlavePrimariaId() != -1;
        Campo campoNuevo =
                metadata.agregarCampo(
                        nombre, tipo, longitudMax, obligatorio, valorPredeterminado, llavePrimaria);
        try {
            if (archivoRefFk != null) {
                definirLlaveForanea(campoNuevo.obtenerId(), archivoRefFk);
            }
            archivoMetadata.asegurarIndiceLlavePrimaria(metadata);
            adminIndices.reconstruir(metadata, archivoDatos);
            modificado = true;
            return campoNuevo;
        } catch (RuntimeException | ArchivoInvalidoException | IOException ex) {
            metadata.borrarCampo(campoNuevo.obtenerId());
            if (!teniaIndicePkPrevio && llavePrimaria) {
                adminIndices.eliminarIndice(
                        obtenerCarpetaActual(), metadata, campoNuevo.obtenerId());
            }
            throw ex;
        }
    }

    public void borrarCampo(int id) {
        exigirArchivoAbierto();
        exigirSinRegistrosActivos("No se puede borrar un campo porque ya existen ");
        metadata.borrarCampo(id);
        adminIndices.eliminarIndice(obtenerCarpetaActual(), metadata, id);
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
        exigirSinRegistrosActivos("No se puede cambiar el tipo de un campo porque ya existen ");
        metadata.cambiarTipoCampo(id, nuevoTipo, nuevaLongitud);
        modificado = true;
    }

    public void reducirLongitudCampo(int id, int nuevaLongitud) throws RegistroInvalidoException {
        exigirArchivoAbierto();
        exigirSinRegistrosActivos("No se puede reducir la longitud de un campo porque ya existen ");
        metadata.reducirLongitudCampo(id, nuevaLongitud);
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

    public List<Campo> listarCampos() {
        exigirArchivoAbierto();
        return metadata.obtenerCampos();
    }

    public void cambiarLlavePrimaria(int id) throws IOException {
        exigirArchivoAbierto();
        metadata.establecerLlavePrimaria(id);
        archivoMetadata.asegurarIndiceLlavePrimaria(metadata);
        adminIndices.reconstruir(metadata, archivoDatos);
        modificado = true;
    }

    // Operaciones de llave foránea
    public String obtenerLlaveForaneaCampo(int campoId) {
        exigirArchivoAbierto();
        return metadata.obtenerTextoLlaveForanea(campoId);
    }

    public void definirLlaveForanea(int campoId, File archivoRef) throws ArchivoInvalidoException {
        exigirArchivoAbierto();
        exigirSinRegistrosActivos("No se puede definir llaves foráneas porque ya existen ");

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

        Metadata metadataRef = archivoMetadata.leer(archivoRefAbs);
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
        exigirSinRegistrosActivos("No se puede eliminar una llave foránea porque ya existen ");
        metadata.eliminarLlaveForanea(campoId);
        modificado = true;
    }

    public boolean tieneLlaveForanea(int campoId) {
        exigirArchivoAbierto();
        return metadata.buscarLlaveForaneaPorCampo(campoId) != null;
    }

    public void cruzarPorLlaveForanea(int campoId) throws IOException, ArchivoInvalidoException {
        exigirArchivoAbierto();
        LlaveForanea fk = metadata.buscarLlaveForaneaPorCampo(campoId);

        if (fk == null) {
            throw new IllegalArgumentException("El campo no tiene llave foránea");
        }
        File archivo = new File(obtenerCarpetaActual(), fk.archivoRef() + ".mdbd");
        cruzarArchivos(archivo, fk.campoId(), fk.campoIdRef());
    }

    // Operaciones de registros
    public List<Registro> obtenerPaginaRegistros(int numPagina, int tamanioPagina)
            throws IOException {
        exigirArchivoAbierto();
        return archivoDatos.leerPagina(numPagina, tamanioPagina, metadata.obtenerCampos());
    }

    public Registro insertarRegistro(List<String> entradasTexto)
            throws IOException, RegistroInvalidoException {
        exigirArchivoAbierto();
        Registro registro = construirRegistroDesdeTexto(entradasTexto);
        adminIndices.validarLlavePrimariaUnica(registro, -1L, metadata);
        adminIndices.validarUnicoSecundaria(registro, -1L, metadata);
        validarReferencias(registro);
        long offset = archivoDatos.insertar(registro, metadata);
        adminIndices.alInsertar(registro, offset, metadata);
        modificado = true;
        return registro;
    }

    public void insertarRegistroImportado(Registro registro)
            throws RegistroInvalidoException, IOException {
        exigirArchivoAbierto();
        adminIndices.validarLlavePrimariaUnica(registro, -1L, metadata);
        adminIndices.validarUnicoSecundaria(registro, -1L, metadata);
        validarReferencias(registro);
        long offset = archivoDatos.insertar(registro, metadata);
        adminIndices.alInsertar(registro, offset, metadata);
    }

    public Registro modificarRegistro(long offsetActual, List<String> entradasTexto)
            throws IOException, RegistroInvalidoException {
        exigirArchivoAbierto();
        Registro regAnterior = archivoDatos.leerEnOffset(offsetActual, metadata.obtenerCampos());
        Registro registro = construirRegistroDesdeTexto(entradasTexto);
        adminIndices.validarLlavePrimariaUnica(registro, offsetActual, metadata);
        adminIndices.validarUnicoSecundaria(registro, offsetActual, metadata);
        validarReferencias(registro); // valida llave foranea

        int pkId = metadata.obtenerLlavePrimariaId();
        if (pkId != -1) {
            int posPk = metadata.obtenerPosicionLlavePrimaria();
            Object pkAnterior = regAnterior.obtenerValor(posPk);
            Object pkNueva = registro.obtenerValor(posPk);
            if (!pkAnterior.equals(pkNueva)) {
                sinRefEnHijos(pkAnterior);
            }
        }

        long offsetNuevo = archivoDatos.modificar(registro, offsetActual, metadata);
        adminIndices.alModificar(regAnterior, offsetActual, registro, offsetNuevo, metadata);
        modificado = true;
        return registro;
    }

    public void eliminarRegistro(long offset) throws IOException {
        exigirArchivoAbierto();
        Registro registro = archivoDatos.leerEnOffset(offset, metadata.obtenerCampos());
        int pkId = metadata.obtenerLlavePrimariaId();
        if (pkId != -1) {
            Object valorPk = registro.obtenerValor(metadata.obtenerPosicionLlavePrimaria());
            sinRefEnHijos(valorPk);
        }
        archivoDatos.eliminar(offset, metadata);
        adminIndices.alEliminar(registro, offset, metadata);
        modificado = true;
    }

    public PaginaRegistros buscarRegistros(
            String criterio, boolean coincideExacto, int numPagina, int tamPagina)
            throws IOException {
        exigirArchivoAbierto();
        this.ultimoCampoIndiceBuscado = -1;
        long inicioNano = System.nanoTime();
        PaginaRegistros resultado =
                archivoDatos.busquedaSecuencialPaginada(
                        criterio, coincideExacto, numPagina, tamPagina, metadata.obtenerCampos());
        double tiempoMs = (System.nanoTime() - inicioNano) / 1_000_000.0;
        ultimaMetrica =
                new MetricaOperacion(
                        "Búsqueda secuencial",
                        metadata.obtenerRegistrosActivos(),
                        0,
                        tiempoMs,
                        resultado.totalCoincidencias());
        return resultado;
    }

    public Registro buscarPorLlavePrimaria(String textoLlave)
            throws IOException, RegistroInvalidoException {
        exigirArchivoAbierto();
        int pkId = metadata.obtenerLlavePrimariaId();
        if (pkId == -1 || textoLlave == null || textoLlave.isBlank()) {
            return null;
        }
        Campo campoPk = metadata.buscarCampoPorId(pkId);
        Object valorLlave;
        try {
            valorLlave =
                    CodificadorRegistro.convertirDesdeTexto(
                            campoPk.obtenerTipo(), textoLlave.trim());
        } catch (RuntimeException ex) {
            throw new RegistroInvalidoException("Llave no válida para " + campoPk.obtenerTipo());
        }

        long inicioNano = System.nanoTime();
        Clave clave = adminIndices.buscarPorLlave(pkId, valorLlave);
        ArbolB arbol = obtenerArbolPrimario();
        int nodos = arbol != null ? arbol.obtenerNodosVisitadosEnUltimaBusqueda() : 0;
        Registro encontrado =
                clave == null
                        ? null
                        : archivoDatos.leerEnOffset(clave.offset(), metadata.obtenerCampos());
        double tiempoMs = (System.nanoTime() - inicioNano) / 1_000_000.0;
        ultimaMetrica =
                new MetricaOperacion(
                        "Búsqueda de Llave Primaria en Árbol B",
                        encontrado != null ? 1 : 0,
                        nodos,
                        tiempoMs,
                        encontrado != null ? 1 : 0);
        return encontrado;
    }

    public PaginaRegistros buscarPorRango(
            String textoInicio, String textoFin, int numPagina, int tamPagina)
            throws RegistroInvalidoException, IOException {
        exigirArchivoAbierto();
        int pkId = metadata.obtenerLlavePrimariaId();
        if (pkId == -1) {
            return new PaginaRegistros(List.of(), 0);
        }
        return buscarPorRangoEnIndice(pkId, textoInicio, textoFin, numPagina, tamPagina);
    }

    public void limpiarUltimoIndiceBuscado() {
        this.ultimoCampoIndiceBuscado = -1;
    }

    public PaginaRegistros buscarPorRangoEnIndice(
            int campoId, String textoInicio, String textoFin, int numPagina, int tamPagina)
            throws RegistroInvalidoException, IOException {
        exigirArchivoAbierto();
        Campo campo = metadata.buscarCampoPorId(campoId);
        if (campo == null) {
            throw new IllegalArgumentException("El campo no existe");
        }
        this.ultimoCampoIndiceBuscado = campoId;
        ArbolB arbol = adminIndices.obtenerArbol(campoId);
        if (arbol == null) {
            throw new IllegalStateException(
                    "El campo " + campo.obtenerNombre() + " no tiene indice definido");
        }

        Object inicio;
        Object fin;
        try {
            if (textoInicio == null
                    || textoInicio.isBlank()
                    || textoFin == null
                    || textoFin.isBlank()) {
                throw new RegistroInvalidoException("Debe especificar ambos valores por rango");
            }
            inicio =
                    CodificadorRegistro.convertirDesdeTexto(
                            campo.obtenerTipo(), textoInicio.trim());
            fin = CodificadorRegistro.convertirDesdeTexto(campo.obtenerTipo(), textoFin.trim());

            if (((Comparable) inicio).compareTo(fin) > 0) {
                throw new RegistroInvalidoException(
                        "El valor inicial no puede ser mayor que el valor final");
            }
        } catch (RuntimeException ex) {
            throw new RegistroInvalidoException("Rango no válido para tipo " + campo.obtenerTipo());
        }

        long inicioNano = System.nanoTime();
        int saltar = Math.max(0, (numPagina - 1) * tamPagina);
        List<Clave> claves =
                adminIndices.buscarRangoPaginado(campoId, inicio, fin, saltar, tamPagina);
        int totalCoincidencias = arbol.obtenerTotalCoincidenciasUltimaBusqueda();
        int nodos = arbol.obtenerNodosVisitadosEnUltimaBusqueda();

        List<Registro> pagina = new ArrayList<>();
        for (int i = 0; i < claves.size(); i++) {
            pagina.add(archivoDatos.leerEnOffset(claves.get(i).offset(), metadata.obtenerCampos()));
        }
        double tiempoMs = (System.nanoTime() - inicioNano) / 1_000_000.0;
        ultimaMetrica =
                new MetricaOperacion(
                        "Búsqueda por Rango en Indice (" + campo.obtenerNombre() + ")",
                        pagina.size(),
                        nodos,
                        tiempoMs,
                        totalCoincidencias);
        return new PaginaRegistros(pagina, totalCoincidencias);
    }

    public PaginaRegistros buscarSecuencialPorCampo(
            int campoId, String textoValor, int numPagina, int tamPagina)
            throws RegistroInvalidoException, IOException {
        exigirArchivoAbierto();
        this.ultimoCampoIndiceBuscado = -1;
        Campo campo = metadata.buscarCampoPorId(campoId);
        if (campo == null) {
            throw new IllegalArgumentException("El campo no existe");
        }
        if (textoValor == null || textoValor.isBlank()) {
            return new PaginaRegistros(List.of(), 0);
        }
        String criterio = textoValor.trim();
        Object valorTipado = null;
        if (campo.obtenerTipo() != TipoCampo.TEXTO) {
            try {
                valorTipado =
                        CodificadorRegistro.convertirDesdeTexto(campo.obtenerTipo(), criterio);
            } catch (RuntimeException ex) {
                throw new RegistroInvalidoException("valor no valido para " + campo.obtenerTipo());
            }
        }

        int pos = metadata.obtenerPosicionCampo(campoId);
        int desde = Math.max(0, (numPagina - 1) * tamPagina);
        int hasta = desde + tamPagina;

        long inicioNano = System.nanoTime();
        List<Registro> pagina = new ArrayList<>();
        int totalCoincidencias = 0;
        int registrosLeidos = 0;

        long offset = ArchivoDatos.TAMANIO_ENCABEZADO;
        long tamanioArchivo = archivoDatos.obtenerTamanioArchivo();
        while (offset < tamanioArchivo) {
            Registro reg = archivoDatos.leerEnOffset(offset, metadata.obtenerCampos());
            registrosLeidos++;
            if (reg.esActivo()) {
                Object val = reg.obtenerValor(pos);
                boolean coincide = false;
                if (val != null) {
                    if (campo.obtenerTipo() == TipoCampo.TEXTO) {
                        coincide = val.toString().equals(criterio);
                    } else if (val instanceof Comparable comp && valorTipado != null) {
                        coincide = comp.compareTo(valorTipado) == 0;
                    } else {
                        coincide = val.equals(valorTipado);
                    }
                }
                if (coincide) {
                    if (totalCoincidencias >= desde && totalCoincidencias < hasta) {
                        pagina.add(reg);
                    }
                    totalCoincidencias++;
                }
            }
            offset += reg.obtenerLongitudTotal();
        }

        double tiempoMs = (System.nanoTime() - inicioNano) / 1_000_000.0;
        ultimaMetrica =
                new MetricaOperacion(
                        "Búsqueda secuencial (" + campo.obtenerNombre() + ")",
                        registrosLeidos,
                        0,
                        tiempoMs,
                        totalCoincidencias);
        return new PaginaRegistros(pagina, totalCoincidencias);
    }

    public void reconstruirIndice() throws IOException {
        exigirArchivoAbierto();

        adminIndices.reconstruir(metadata, archivoDatos);
        modificado = true;
    }

    // Importación y exportación
    public MetricaImportador importarRegistros(File archivo)
            throws IOException, RegistroInvalidoException {
        exigirArchivoAbierto();
        if (archivo == null || !archivo.exists()) {
            throw new IllegalArgumentException("El archivo seleccionado no existe");
        }
        String nombre = archivo.getName().toLowerCase();
        MetricaImportador metrica;

        if (nombre.endsWith(".csv")) {
            metrica = Importador.cargarCsv(archivo, archivoDatos, metadata, this);
        } else if (nombre.endsWith(".json")) {
            metrica = Importador.cargarJson(archivo, archivoDatos, metadata, this);
        } else {
            throw new IllegalArgumentException(
                    "Formato no aceptado. Utilizar archivos .csv o .json");
        }
        if (metrica.filasProcesadas() > 0) {
            modificado = true;
        }
        return metrica;
    }

    public void exportarAJson(File archivo) throws IOException {
        exigirArchivoAbierto();
        File destino =
                obtenerDestinoExportacion(
                        archivo, ".json", "Se debe seleccionar un archivo para exportar a JSON");
        Exportador.convertir(Exportador.TipoExportacion.JSON, destino, archivoDatos, metadata);
    }

    public void exportarAExcel(File archivo) throws IOException {
        exigirArchivoAbierto();
        File destino =
                obtenerDestinoExportacion(
                        archivo, ".xlsx", "Se debe seleccionar un archivo para exportar a Excel");
        Exportador.convertir(Exportador.TipoExportacion.XLSX, destino, archivoDatos, metadata);
    }

    public void exportarBusquedaAJson(File archivo, List<Registro> registros) throws IOException {
        exigirArchivoAbierto();
        File destino =
                obtenerDestinoExportacion(
                        archivo, ".json", "Se debe seleccionar un archivo para exportar a JSON");
        Exportador.exportarLista(Exportador.TipoExportacion.JSON, destino, registros, metadata);
    }

    public void exportarBusquedaAExcel(File archivo, List<Registro> registros) throws IOException {
        exigirArchivoAbierto();
        File destino =
                obtenerDestinoExportacion(
                        archivo, ".xlsx", "Se debe seleccionar un archivo para exportar a Excel");
        Exportador.exportarLista(Exportador.TipoExportacion.XLSX, destino, registros, metadata);
    }

    // Operaciones de índices
    public void crearIndiceSecundario(int campoId, int orden, boolean unico)
            throws IOException, ArchivoInvalidoException {
        exigirArchivoAbierto();
        Campo campo = metadata.buscarCampoPorId(campoId);
        if (campo == null) {
            throw new IllegalArgumentException("El campo seleccionado no existe");
        }
        if (campo.obtenerTipo() == TipoCampo.BOOLEANO) {
            throw new IllegalArgumentException("No se puede indexar un campo booleano");
        }
        if (unico && metadata.obtenerRegistrosActivos() > 0) {
            int pos = metadata.obtenerPosicionCampo(campoId);
            Set<Object> vistos = new HashSet<>();
            long offset = ArchivoDatos.TAMANIO_ENCABEZADO;
            while (offset < archivoDatos.obtenerTamanioArchivo()) {
                Registro registro = archivoDatos.leerEnOffset(offset, metadata.obtenerCampos());
                if (registro.esActivo()) {
                    Object valor = registro.obtenerValor(pos);
                    if (valor != null && !vistos.add(valor)) {
                        throw new IllegalStateException(
                                "No se puede crear un indice unico. Valores duplicados en "
                                        + campo.obtenerNombre());
                    }
                }
                offset += registro.obtenerLongitudTotal();
            }
        }
        String nombreArchivoIdx = metadata.obtenerNombreArchivo() + "_" + campoId + ".mdbidx";
        metadata.agregarIndice(new DefinicionIndice(campoId, orden, unico, nombreArchivoIdx));
        adminIndices.reconstruir(metadata, archivoDatos);
        this.modificado = true;
    }

    public void eliminarIndiceSecundario(int campoId) throws IOException {
        exigirArchivoAbierto();
        metadata.eliminarIndice(campoId);
        adminIndices.eliminarIndice(obtenerCarpetaActual(), metadata, campoId);
        modificado = true;
    }

    public PaginaRegistros buscarPorIndice(
            int campoId, String textoValor, int numPagina, int tamPagina)
            throws RegistroInvalidoException, IOException {
        exigirArchivoAbierto();
        Campo campo = metadata.buscarCampoPorId(campoId);
        if (campo == null) {
            throw new IllegalArgumentException("El campo no existe");
        }
        this.ultimoCampoIndiceBuscado = campoId;
        ArbolB arbol = adminIndices.obtenerArbol(campoId);
        if (arbol == null) {
            throw new IllegalStateException(
                    "El campo " + campo.obtenerNombre() + " no tiene indice definido");
        }
        if (textoValor == null || textoValor.isBlank()) {
            return new PaginaRegistros(List.of(), 0);
        }

        Object valorBuscado;
        try {
            valorBuscado =
                    CodificadorRegistro.convertirDesdeTexto(campo.obtenerTipo(), textoValor.trim());
        } catch (RuntimeException ex) {
            throw new RegistroInvalidoException("Valor no válido para " + campo.obtenerTipo());
        }

        DefinicionIndice def = metadata.buscarIndicePorCampo(campoId);
        boolean esUnico =
                (campoId == metadata.obtenerLlavePrimariaId()) || (def != null && def.unico());
        long inicioNano = System.nanoTime();
        List<Registro> pagina = new ArrayList<>();
        int totalCoincidencias;

        if (esUnico) {
            Clave clave = adminIndices.buscarPorLlave(campoId, valorBuscado);
            totalCoincidencias = (clave != null) ? 1 : 0;
            if (clave != null && numPagina == 1 && tamPagina > 0) {
                pagina.add(archivoDatos.leerEnOffset(clave.offset(), metadata.obtenerCampos()));
            }
        } else {
            int saltar = Math.max(0, (numPagina - 1) * tamPagina);
            List<Clave> claves =
                    adminIndices.buscarRangoPaginado(
                            campoId, valorBuscado, valorBuscado, saltar, tamPagina);
            totalCoincidencias = arbol.obtenerTotalCoincidenciasUltimaBusqueda();
            for (int i = 0; i < claves.size(); i++) {
                pagina.add(
                        archivoDatos.leerEnOffset(
                                claves.get(i).offset(), metadata.obtenerCampos()));
            }
        }

        int nodos = arbol.obtenerNodosVisitadosEnUltimaBusqueda();
        double tiempoMs = (System.nanoTime() - inicioNano) / 1_000_000.0;
        ultimaMetrica =
                new MetricaOperacion(
                        "Búsqueda en Índice (" + campo.obtenerNombre() + ")",
                        pagina.size(),
                        nodos,
                        tiempoMs,
                        totalCoincidencias);
        return new PaginaRegistros(pagina, totalCoincidencias);
    }

    public void reconstruirIndices() throws IOException {
        exigirArchivoAbierto();
        adminIndices.reconstruir(metadata, archivoDatos);
        modificado = true;
        guardar();
    }

    public ArbolB obtenerArbolPrimario() {
        exigirArchivoAbierto();
        return adminIndices.obtenerArbol(metadata.obtenerLlavePrimariaId());
    }

    public ArbolB obtenerArbolPorCampo(int campoId) {
        exigirArchivoAbierto();
        return adminIndices.obtenerArbol(campoId);
    }

    public boolean tieneIndice(int campoId) {
        exigirArchivoAbierto();
        return adminIndices.obtenerArbol(campoId) != null;
    }

    public MetricaOperacion[] compararBusquedaIndiceVsSecuencial(int campoId, String valor)
            throws IOException, RegistroInvalidoException {
        exigirArchivoAbierto();
        if (valor == null || valor.isBlank()) {
            throw new IllegalArgumentException("Debe introducir un valor");
        }
        if (!tieneIndice(campoId)) {
            throw new IllegalStateException("El campo seleccionado no tiene índice");
        }

        int tamanioPagina = 10;

        buscarPorIndice(campoId, valor, 1, tamanioPagina);
        MetricaOperacion metricaIndice = ultimaMetrica;
        buscarSecuencialPorCampo(campoId, valor, 1, tamanioPagina);

        MetricaOperacion metricaSecuencial = ultimaMetrica;
        ultimaMetrica = metricaIndice;
        ultimoCampoIndiceBuscado = campoId;

        return new MetricaOperacion[] {metricaIndice, metricaSecuencial};
    }

    public void actualizarIndiceSecundario(int campoId, int orden, boolean unico)
            throws IOException, ArchivoInvalidoException {
        exigirArchivoAbierto();
        if (campoId == metadata.obtenerLlavePrimariaId()) {
            throw new IllegalStateException("No se puede modificar el indice primario");
        }
        metadata.eliminarIndice(campoId);
        crearIndiceSecundario(campoId, orden, unico);
    }

    // Cruce y estado físico de archivos
    public void cruzarArchivos(File archivo, int campoId1, int campoId2)
            throws IOException, ArchivoInvalidoException {
        exigirArchivoAbierto();
        Metadata metadata2 = archivoMetadata.leer(archivo);
        File archivoDat = obtenerArchivoDat(archivo, metadata2);

        if (!archivoDat.isFile() || archivoDat.length() == 0) {
            throw new ArchivoInvalidoException("El archivo de datos no existe o está vacío");
        }
        ArchivoDatos archivo2 = new ArchivoDatos();
        try {
            archivo2.abrir(archivoDat, metadata2);
            CruzadorArchivos.cruzar(
                    archivoDatos, metadata, campoId1, archivo2, metadata2, campoId2);
        } finally {
            archivo2.cerrar();
        }
    }

    public ResultadoCruce cruzarArchivosPaginado(
            File archivo,
            int campoId1,
            int campoId2,
            boolean incluirSinCoincidencia,
            int pagina,
            int tamanioPagina)
            throws IOException, ArchivoInvalidoException {

        exigirArchivoAbierto();

        Metadata metadata2 = archivoMetadata.leer(archivo);

        File archivoDat = obtenerArchivoDat(archivo, metadata2);

        if (!archivoDat.isFile() || archivoDat.length() == 0) {
            throw new ArchivoInvalidoException("El archivo de datos no existe o esta vacio");
        }

        ArchivoDatos archivo2 = new ArchivoDatos();

        try {

            archivo2.abrir(archivoDat, metadata2);

            AdminIndices indices2 = new AdminIndices();

            indices2.cargar(archivo.getAbsoluteFile().getParentFile(), metadata2, archivo2);

            ArbolB arbol = indices2.obtenerArbol(campoId2);

            if (arbol == null) {
                throw new IllegalArgumentException("El segundo campo necesita un indice");
            }

            ResultadoCruce resultado =
                    CruzadorArchivos.cruzarPaginado(
                            archivoDatos,
                            metadata,
                            campoId1,
                            archivo2,
                            metadata2,
                            campoId2,
                            arbol,
                            incluirSinCoincidencia,
                            pagina,
                            tamanioPagina);

            ultimaMetrica =
                    new MetricaOperacion(
                            "Cruce de archivos",
                            resultado.registrosLeidos(),
                            resultado.nodosVisitados(),
                            resultado.tiempoMs(),
                            resultado.totalResultados());

            return resultado;

        } finally {
            archivo2.cerrar();
        }
    }

    public void exportarCruce(
            File destino,
            File archivo,
            int campoId1,
            int campoId2,
            boolean incluirSinCoincidencia,
            boolean excel)
            throws IOException, ArchivoInvalidoException {

        exigirArchivoAbierto();

        Metadata metadata2 = archivoMetadata.leer(archivo);

        File archivoDat = obtenerArchivoDat(archivo, metadata2);

        if (!archivoDat.isFile() || archivoDat.length() == 0) {
            throw new ArchivoInvalidoException(
                    "El segundo archivo de datos no existe o esta vacio");
        }

        ArchivoDatos archivo2 = new ArchivoDatos();

        try {

            archivo2.abrir(archivoDat, metadata2);

            AdminIndices indices2 = new AdminIndices();

            indices2.cargar(archivo.getAbsoluteFile().getParentFile(), metadata2, archivo2);

            ArbolB arbol = indices2.obtenerArbol(campoId2);

            if (arbol == null) {
                throw new IllegalArgumentException("El segundo campo necesita un indice");
            }

            if (excel) {

                Exportador.exportarCruceExcel(
                        destino,
                        archivoDatos,
                        metadata,
                        campoId1,
                        archivo2,
                        metadata2,
                        campoId2,
                        arbol,
                        incluirSinCoincidencia);

            } else {

                Exportador.exportarCruceJson(
                        destino,
                        archivoDatos,
                        metadata,
                        campoId1,
                        archivo2,
                        metadata2,
                        campoId2,
                        arbol,
                        incluirSinCoincidencia);
            }

        } finally {
            archivo2.cerrar();
        }
    }

    public void crearIndiceParaCruce(File archivo, int campoId)
            throws IOException, ArchivoInvalidoException {

        exigirArchivoAbierto();

        if (archivo.getCanonicalFile().equals(new File(ruta).getCanonicalFile())) {

            if (!tieneIndice(campoId)) {
                crearIndiceSecundario(campoId, 6, false);
                guardar();
            }

            return;
        }

        Metadata metaTemporal = archivoMetadata.leer(archivo);

        File datos = obtenerArchivoDat(archivo, metaTemporal);

        if (!datos.isFile() || datos.length() == 0) {
            throw new ArchivoInvalidoException(
                    "El segundo archivo de datos no existe o esta vacio");
        }

        Controlador temporal = new Controlador();

        try {
            temporal.abrirArchivo(archivo);

            if (!temporal.tieneIndice(campoId)) {
                temporal.crearIndiceSecundario(campoId, 6, false);
                temporal.guardar();
            }

        } finally {
            temporal.cerrar();
        }
    }

    public long obtenerTamanioArchivoDatos() throws IOException {
        exigirArchivoAbierto();
        return archivoDatos.obtenerTamanioArchivo();
    }

    public List<Hueco> obtenerHuecosAvailList() throws IOException {
        exigirArchivoAbierto();
        return archivoDatos.obtenerAvailList().listarHuecos();
    }

    public List<MapaBloque> obtenerMapaArchivo(int limite) throws IOException {
        exigirArchivoAbierto();
        return archivoDatos.obtenerMapaBloques(metadata, limite);
    }

    // Estado del controlador
    public boolean hayArchivoAbierto() {
        return metadata != null;
    }

    public String obtenerRuta() {
        return ruta;
    }

    public Metadata obtenerMetadata() {
        return metadata;
    }

    public MetricaOperacion obtenerUltimaMetrica() {
        return ultimaMetrica;
    }

    public boolean hayModificaciones() {
        return modificado;
    }

    // Métodos auxiliares privados
    private File obtenerArchivoDat(File archivoMeta, Metadata metadataArchivo) {
        return new File(
                archivoMeta.getParentFile(), metadataArchivo.obtenerNombreArchivo() + ".dat");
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

    // Centraliza la regla del controlador que bloquea cambios en campos con registros activos
    private void exigirSinRegistrosActivos(String mensaje) {
        int registrosActivos = metadata.obtenerRegistrosActivos();
        if (registrosActivos > 0) {
            throw new IllegalStateException(mensaje + registrosActivos + " registros");
        }
    }

    // Comparte la validación del archivo y la resolución de extensión entre las exportaciones
    private File obtenerDestinoExportacion(File archivo, String extension, String mensaje) {
        if (archivo == null) {
            throw new IllegalArgumentException(mensaje);
        }
        return archivo.getName().endsWith(extension)
                ? archivo
                : new File(archivo.getAbsolutePath() + extension);
    }

    public void validarReferencias(Registro registro)
            throws RegistroInvalidoException, IOException {
        List<LlaveForanea> fks = metadata.obtenerLlavesForaneas();
        for (int i = 0; i < fks.size(); i++) {
            LlaveForanea fk = fks.get(i);
            int pos = metadata.obtenerPosicionCampo(fk.campoId());
            Object valorFk = registro.obtenerValor(pos);
            if (valorFk == null) {
                continue;
            }

            boolean existe = false;

            if (fk.archivoRef().equalsIgnoreCase(metadata.obtenerNombreArchivo())) {
                if (adminIndices.obtenerArbol(fk.campoIdRef()) != null) {
                    existe = adminIndices.buscarPorLlave(fk.campoIdRef(), valorFk) != null;
                } else {
                    int posRef = metadata.obtenerPosicionCampo(fk.campoIdRef());
                    ResultadoSecuencial res =
                            archivoDatos.buscarExactoSecuencial(
                                    posRef, valorFk, metadata.obtenerCampos());
                    existe = !res.registros().isEmpty();
                }
            } else {
                File carpeta = obtenerCarpetaActual();
                File archivoPadre = new File(carpeta, fk.archivoRef() + EXT_METADATA);
                if (!archivoPadre.isFile()) {
                    throw new RegistroInvalidoException(
                            "No existe el archivo referenciado: " + fk.archivoRef());
                }

                Metadata metadataPadre;
                try {
                    metadataPadre = archivoMetadata.leer(archivoPadre);
                } catch (ArchivoInvalidoException ex) {
                    throw new RegistroInvalidoException(
                            "Archivo referenciado corrupto o no válido: " + fk.archivoRef());
                }

                File datPadre = obtenerArchivoDat(archivoPadre, metadataPadre);
                if (!datPadre.isFile()) {
                    throw new RegistroInvalidoException(
                            "No existe el archivo de datos de: " + fk.archivoRef());
                }

                try (ArchivoDatos datosPadre = new ArchivoDatos()) {
                    datosPadre.abrir(datPadre, metadataPadre);
                    AdminIndices indicesPadre = new AdminIndices();
                    indicesPadre.cargar(carpeta, metadataPadre, datosPadre);

                    if (indicesPadre.obtenerArbol(fk.campoIdRef()) != null) {
                        existe = indicesPadre.buscarPorLlave(fk.campoIdRef(), valorFk) != null;
                    } else if (datPadre.length() > ArchivoDatos.TAMANIO_ENCABEZADO) {
                        int posPkPadre = metadataPadre.obtenerPosicionCampo(fk.campoIdRef());
                        ResultadoSecuencial resultado =
                                datosPadre.buscarExactoSecuencial(
                                        posPkPadre, valorFk, metadataPadre.obtenerCampos());
                        existe = !resultado.registros().isEmpty();
                    }
                } catch (ArchivoInvalidoException ex) {
                    throw new RegistroInvalidoException(
                            "Error leyendo datos de " + fk.archivoRef() + ": " + ex.getMessage());
                }
            }

            if (!existe) {
                Campo campoLocal = metadata.buscarCampoPorId(fk.campoId());
                throw new RegistroInvalidoException(
                        "El valor "
                                + valorFk
                                + " en "
                                + campoLocal.obtenerNombre()
                                + " no existe en "
                                + fk.archivoRef());
            }
        }
    }

    private void sinRefEnHijos(Object valorPk) throws IOException {
        if (valorPk == null) {
            return;
        }
        File carpeta = obtenerCarpetaActual();
        File[] archivos = carpeta.listFiles();
        if (archivos == null) {
            return;
        }

        String archivoActual = metadata.obtenerNombreArchivo();

        for (File archivo : archivos) {
            if (!archivo.isFile() || !archivo.getName().endsWith(EXT_METADATA)) {
                continue;
            }
            if (archivo.getName().equalsIgnoreCase(archivoActual + EXT_METADATA)) {
                continue;
            }

            Metadata metadataHija;
            try {
                metadataHija = archivoMetadata.leer(archivo);
            } catch (ArchivoInvalidoException ex) {
                throw new IllegalStateException(
                        "No se puede verificar integridad referencial: metadata corrupta en "
                                + archivo.getName());
            }

            List<LlaveForanea> fksHija = metadataHija.obtenerLlavesForaneas();
            for (int j = 0; j < fksHija.size(); j++) {
                LlaveForanea fk = fksHija.get(j);
                if (!fk.archivoRef().equalsIgnoreCase(archivoActual)) {
                    continue;
                }

                File datHijo = obtenerArchivoDat(archivo, metadataHija);
                if (!datHijo.isFile()) {
                    throw new IllegalStateException(
                            "No se puede verificar integridad referencial: falta el archivo de datos "
                                    + datHijo.getName());
                }

                try (ArchivoDatos datosHijo = new ArchivoDatos()) {
                    datosHijo.abrir(datHijo, metadataHija);
                    boolean enUso = false;

                    if (metadataHija.buscarIndicePorCampo(fk.campoId()) != null) {
                        AdminIndices indicesHijo = new AdminIndices();
                        indicesHijo.cargar(carpeta, metadataHija, datosHijo);
                        if (indicesHijo.obtenerArbol(fk.campoId()) != null) {
                            enUso = indicesHijo.buscarPorLlave(fk.campoId(), valorPk) != null;
                        }
                    } else if (datHijo.length() > ArchivoDatos.TAMANIO_ENCABEZADO) {
                        int posFk = metadataHija.obtenerPosicionCampo(fk.campoId());
                        ResultadoSecuencial resultado =
                                datosHijo.buscarExactoSecuencial(
                                        posFk, valorPk, metadataHija.obtenerCampos());
                        enUso = !resultado.registros().isEmpty();
                    }

                    if (enUso) {
                        throw new IllegalStateException(
                                "No se puede borrar o cambiar "
                                        + valorPk
                                        + " porque se utiliza en "
                                        + metadataHija.obtenerNombreArchivo());
                    }
                } catch (ArchivoInvalidoException ex) {
                    throw new IllegalStateException(
                            "No se puede verificar integridad referencial: archivo de datos corrupto en "
                                    + datHijo.getName());
                }
            }
        }
    }

    private void exigirArchivoAbierto() {
        if (!hayArchivoAbierto()) {
            throw new IllegalStateException("No hay un archivo abierto");
        }
    }

    public int obtenerUltimoCampoIndiceBuscado() {
        return ultimoCampoIndiceBuscado;
    }

    public void compactarArchivo()
            throws IOException, ArchivoInvalidoException, RegistroInvalidoException {
        exigirArchivoAbierto();
        File archivo = obtenerArchivoDat(new File(ruta), metadata);
        archivoDatos.compactar(archivo, metadata);
        adminIndices.reconstruir(metadata, archivoDatos);
        modificado = true;
        guardar();
    }
}
