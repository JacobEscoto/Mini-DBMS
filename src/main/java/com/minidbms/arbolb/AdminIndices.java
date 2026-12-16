package com.minidbms.arbolb;

import com.minidbms.almacen.ArchivoDatos;
import com.minidbms.almacen.ArchivoIndices;
import com.minidbms.excepcion.ArchivoInvalidoException;
import com.minidbms.excepcion.RegistroInvalidoException;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.DefinicionIndice;
import com.minidbms.modelo.Metadata;
import com.minidbms.modelo.Registro;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class AdminIndices {

    private static final String EXT_INDICE = ".mdbidx";
    private final Map<Integer, ArbolB> indices = new HashMap<>();

    public void cargar(File folder, Metadata metadata, ArchivoDatos archivoDatos)
            throws IOException {
        indices.clear();
        for (int campoId : obtenerIdsIndexados(metadata)) {
            Campo campo = metadata.buscarCampoPorId(campoId);
            if (campo == null) {
                continue;
            }
            DefinicionIndice def = metadata.buscarIndicePorCampo(campoId);
            int orden = def != null ? def.orden() : DefinicionIndice.ORDEN_DEFAULT;
            File archivoIndice = obtenerArchivoIndice(folder, metadata, campoId);

            boolean cargado = false;
            if (archivoIndice.exists()) {
                try {
                    indices.put(campoId, ArchivoIndices.leer(archivoIndice, campo.obtenerTipo()));
                    cargado = true;
                } catch (ArchivoInvalidoException | IOException ex) {
                    // si la lectura falla, se reconstruye
                }
            }

            if (!cargado) {
                ArbolB arbol = new ArbolB(orden);
                indices.put(campoId, arbol);
                archivoDatos.poblar(arbol, campoId, metadata);
            }
        }
    }

    // Guarda en disco los arboles B de la tabla actual
    public void guardar(File folder, Metadata metadata) throws IOException {
        // elimina archivos de indice huerfanos (no existen en metadata)
        String prefix = metadata.obtenerNombreArchivo() + "_";
        File[] existentes =
                folder.listFiles(
                        (dir, name) -> name.startsWith(prefix) && name.endsWith(EXT_INDICE));
        if (existentes != null) {
            for (File file : existentes) {
                String numStr =
                        file.getName()
                                .substring(
                                        prefix.length(),
                                        file.getName().length() - EXT_INDICE.length());
                try {
                    int idArchivo = Integer.parseInt(numStr);
                    if (!indices.containsKey(idArchivo)) {
                        file.delete();
                    }
                } catch (NumberFormatException ex) {
                }
            }
        }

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
        for (int campoId : obtenerIdsIndexados(metadata)) {
            DefinicionIndice def = metadata.buscarIndicePorCampo(campoId);
            int orden = def != null ? def.orden() : DefinicionIndice.ORDEN_DEFAULT;
            ArbolB arbol = new ArbolB(orden);
            indices.put(campoId, arbol);
            archivoDatos.poblar(arbol, campoId, metadata);
        }
    }

    public void eliminarIndice(File folder, Metadata metadata, int campoId) {
        indices.remove(campoId);
    }

    public void validarUnicoSecundaria(Registro registro, long offsetExcluir, Metadata metadata)
            throws RegistroInvalidoException {
        int pkId = metadata.obtenerLlavePrimariaId();
        for (DefinicionIndice def : metadata.obtenerIndices()) {
            if (!def.unico() || def.campoId() == pkId) {
                continue;
            }
            int pos = metadata.obtenerPosicionCampo(def.campoId());
            Object valor = registro.obtenerValor(pos);
            if (valor == null) {
                continue;
            }
            Clave existente = buscarPorLlave(def.campoId(), valor);
            if (existente != null && existente.offset() != offsetExcluir) {
                Campo campo = metadata.buscarCampoPorId(def.campoId());
                throw new RegistroInvalidoException(
                        "Ya existe un registro con "
                                + valor
                                + " en el indice unico de "
                                + campo.obtenerNombre());
            }
        }
    }

    public void validarLlavePrimariaUnica(Registro registro, long offsetExcluir, Metadata metadata)
            throws RegistroInvalidoException {
        int pkId = metadata.obtenerLlavePrimariaId();
        if (pkId == -1) {
            throw new RegistroInvalidoException("No existe una llave primaria");
        }
        int posicion = metadata.obtenerPosicionLlavePrimaria();
        Object valor = registro.obtenerValor(posicion);

        if (valor == null || (valor instanceof String texto && texto.isBlank())) {
            throw new RegistroInvalidoException("La llave primaria no puede estar vacía");
        }

        if (obtenerArbol(pkId) == null) {
            throw new RegistroInvalidoException("El índice primario no está disponible");
        }

        Clave existente = buscarPorLlave(pkId, valor);
        if (existente != null && existente.offset() != offsetExcluir) {
            throw new RegistroInvalidoException(
                    "Ya existe un registro con la llave primaria: " + valor);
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

    public List<Clave> buscarRangoPaginado(
            int campoId, Object inicio, Object fin, int saltar, int limite) {
        ArbolB arbol = indices.get(campoId);
        return arbol != null ? arbol.buscarRangoPaginado(inicio, fin, saltar, limite) : List.of();
    }

    public ArbolB obtenerArbol(int campoId) {
        return indices.get(campoId);
    }

    private File obtenerArchivoIndice(File folder, Metadata metadata, int campoId) {
        DefinicionIndice def = metadata.buscarIndicePorCampo(campoId);
        String nombreArchivo =
                (def != null)
                        ? def.archivoIndice()
                        : metadata.obtenerNombreArchivo() + "_" + campoId + EXT_INDICE;
        return new File(folder, nombreArchivo);
    }

    private List<Integer> obtenerIdsIndexados(Metadata metadata) {
        List<Integer> ids = new ArrayList<>();
        int pkId = metadata.obtenerLlavePrimariaId();
        if (pkId != -1) {
            ids.add(pkId);
        }
        for (DefinicionIndice def : metadata.obtenerIndices()) {
            if (!ids.contains(def.campoId())) {
                ids.add(def.campoId());
            }
        }
        return ids;
    }

    public int verificarIntegridad(Metadata metadata, ArchivoDatos archivoDatos)
            throws IOException {
        int verificadas = 0;

        List<Campo> campos = metadata.obtenerCampos();
        long tamArchivo = archivoDatos.obtenerTamanioArchivo();

        for (int campoId : obtenerIdsIndexados(metadata)) {
            Campo campo = metadata.buscarCampoPorId(campoId);
            ArbolB arbol = obtenerArbol(campoId);

            if (arbol == null) {
                throw new IllegalStateException("No existe un indice de " + campo.obtenerNombre());
            }

            int pos = metadata.obtenerPosicionCampo(campoId);
            List<Clave> claves = arbol.obtenerTodasLasClaves();
            Set<Clave> pendientes = new HashSet<>(claves);

            if (pendientes.size() != claves.size()) {
                throw new IllegalStateException("Duplicado en " + campo.obtenerNombre());
            }

            DefinicionIndice def = metadata.buscarIndicePorCampo(campoId);
            boolean esPk = campoId == metadata.obtenerLlavePrimariaId();
            boolean esUnico = esPk || (def != null && def.unico());

            Set<Object> valoresUnicos = new HashSet<>();
            long offset = ArchivoDatos.TAMANIO_ENCABEZADO;

            while (offset < tamArchivo) {
                Registro registro = archivoDatos.leerEnOffset(offset, campos);

                if (registro.esActivo()) {
                    Object valor = registro.obtenerValor(pos);

                    if (esPk
                            && (valor == null
                                    || (valor instanceof String texto && texto.isBlank()))) {
                        throw new IllegalStateException(
                                "Llave primaria vacia en el offset " + offset);
                    }

                    if (valor != null) {
                        if (esUnico && !valoresUnicos.add(valor)) {
                            throw new IllegalStateException("Llave duplicada: " + valor);
                        }

                        Clave clave = new Clave(valor, offset);
                        if (!pendientes.remove(clave)) {
                            throw new IllegalStateException(
                                    "Entrada faltante en "
                                            + campo.obtenerNombre()
                                            + " | llave: "
                                            + valor
                                            + " | offset: "
                                            + offset);
                        }
                        verificadas++;
                    }
                }
                offset += registro.obtenerLongitudTotal();
            }

            if (!pendientes.isEmpty()) {
                Clave invalida = pendientes.iterator().next();

                throw new IllegalStateException(
                        "Entrada invalida en "
                                + campo.obtenerNombre()
                                + " | Llave: "
                                + invalida.llave()
                                + " | offset: "
                                + invalida.offset());
            }
        }
        return verificadas;
    }
}
