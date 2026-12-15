package com.minidbms.almacen;

import com.minidbms.excepcion.ArchivoInvalidoException;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.DefinicionIndice;
import com.minidbms.modelo.LlaveForanea;
import com.minidbms.modelo.Metadata;
import com.minidbms.modelo.PoliticaReutilizacion;
import com.minidbms.modelo.TipoCampo;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

public class ArchivoMetadata {

    public static final int VERSION_FORMATO = 1;
    public static final byte[] FIRMA_FORMATO_BIN = "AFJMETA\0".getBytes(StandardCharsets.US_ASCII);

    public Metadata leer(File archivo) throws ArchivoInvalidoException {
        if (archivo == null || !archivo.exists() || !archivo.isFile()) {
            throw new ArchivoInvalidoException("El archivo de metadata no existe o no es válido");
        }
        try (DataInputStream dis =
                new DataInputStream(new BufferedInputStream(new FileInputStream(archivo)))) {
            byte[] firma = new byte[FIRMA_FORMATO_BIN.length];
            dis.readFully(firma);
            if (!Arrays.equals(FIRMA_FORMATO_BIN, firma)) {
                throw new ArchivoInvalidoException("Firma inválida, no es un archivo *.mdbd");
            }
            int version = dis.readInt();
            if (version < 1 || version > VERSION_FORMATO) {
                throw new ArchivoInvalidoException("Versión no soportada: " + version);
            }

            String nombreArchivo = dis.readUTF();
            int siguienteCampoId = dis.readInt();
            int llavePrimariaId = dis.readInt();

            Metadata metadata = new Metadata(nombreArchivo, siguienteCampoId);

            int cantidadCampos = dis.readInt();
            TipoCampo[] tipos = TipoCampo.values();
            for (int i = 0; i < cantidadCampos; i++) {
                int id = dis.readInt();
                String nombre = dis.readUTF();
                int tipoOrd = dis.readByte();
                if (tipoOrd < 0 || tipoOrd >= tipos.length) {
                    throw new ArchivoInvalidoException("Tipo de campo no válido");
                }
                TipoCampo tipo = tipos[tipoOrd];
                int longMax = dis.readInt();
                boolean obligatorio = dis.readBoolean();
                String valorDefecto = dis.readUTF();

                Campo campo =
                        (tipo == TipoCampo.TEXTO)
                                ? new Campo(id, nombre, tipo, longMax, obligatorio, valorDefecto)
                                : new Campo(id, nombre, tipo, obligatorio, valorDefecto);

                metadata.agregarCampo(campo);
            }

            int cantidadIndices = dis.readInt();
            for (int i = 0; i < cantidadIndices; i++) {
                int campoId = dis.readInt();
                int orden = dis.readInt();
                boolean unico = dis.readBoolean();
                String archivoIndice = dis.readUTF();
                metadata.agregarIndice(new DefinicionIndice(campoId, orden, unico, archivoIndice));
            }

            if (cantidadCampos > 0 && llavePrimariaId == -1) {
                throw new ArchivoInvalidoException(
                        "El archivo de metadata tiene campos definidos pero no llave primaria");
            }
            if (llavePrimariaId != -1) {
                metadata.establecerLlavePrimaria(llavePrimariaId);
                asegurarIndiceLlavePrimaria(metadata);
            }

            int cantidadForaneas = dis.readInt();
            for (int i = 0; i < cantidadForaneas; i++) {
                int campoId = dis.readInt();
                String archivoRef = dis.readUTF();
                int campoIdRef = dis.readInt();
                metadata.agregarLlaveForanea(new LlaveForanea(campoId, archivoRef, campoIdRef));
            }

            metadata.establecerInicioAvailList(dis.readLong());

            int politicaOrd = dis.readByte();
            PoliticaReutilizacion[] politicas = PoliticaReutilizacion.values();
            if (politicaOrd < 0 || politicaOrd >= politicas.length) {
                throw new ArchivoInvalidoException("Política de reutilización no válida");
            }
            metadata.establecerPoliticaReutilizacion(politicas[politicaOrd]);

            metadata.establecerTamanioMinimoHueco(dis.readInt());
            metadata.establecerRegistrosActivos(dis.readInt());
            metadata.establecerRegistrosEliminados(dis.readInt());
            metadata.establecerBytesLibres(dis.readLong());

            return metadata;
        } catch (ArchivoInvalidoException ex) {
            throw ex;
        } catch (IOException | RuntimeException ex) {
            throw new ArchivoInvalidoException("Archivo de metadata corrupto: " + ex.getMessage());
        }
    }

    public void asegurarIndiceLlavePrimaria(Metadata metadata) {
        if (metadata == null) {
            throw new IllegalArgumentException("La metadata no puede ser nula");
        }
        int pkId = metadata.obtenerLlavePrimariaId();
        if (pkId == -1 || metadata.buscarIndicePorCampo(pkId) != null) {
            return;
        }
        Campo campo = metadata.buscarCampoPorId(pkId);
        if (campo == null) {
            throw new IllegalStateException("La llave primaria no corresponde a ningún campo");
        }
        metadata.agregarIndice(
                new DefinicionIndice(
                        pkId,
                        DefinicionIndice.ORDEN_DEFAULT,
                        true,
                        nombreIndiceLlavePrimaria(metadata, campo)));
    }

    private String nombreIndiceLlavePrimaria(Metadata metadata, Campo campo) {
        return metadata.obtenerNombreArchivo() + "-pk_" + campo.obtenerNombre() + ".mdbidx";
    }

    public void guardar(File archivo, Metadata metadata)
            throws IOException, ArchivoInvalidoException {
        if (archivo == null) {
            throw new IllegalArgumentException("El archivo destino no puede ser nulo");
        }
        if (metadata == null) {
            throw new ArchivoInvalidoException("La metadata no puede ser nula");
        }
        if (metadata.obtenerCantidadCampos() != 0 && metadata.obtenerLlavePrimariaId() == -1) {
            throw new IllegalStateException("Se debe definir una llave primaria antes de guardar");
        }

        List<Campo> campos = metadata.obtenerCampos();
        List<DefinicionIndice> indices = metadata.obtenerIndices();
        List<LlaveForanea> llavesForaneas = metadata.obtenerLlavesForaneas();

        try (DataOutputStream dos =
                new DataOutputStream(new BufferedOutputStream(new FileOutputStream(archivo)))) {
            dos.write(FIRMA_FORMATO_BIN);
            dos.writeInt(VERSION_FORMATO);
            dos.writeUTF(metadata.obtenerNombreArchivo());
            dos.writeInt(metadata.obtenerSiguienteCampoId());
            dos.writeInt(metadata.obtenerLlavePrimariaId());

            // Campos
            dos.writeInt(campos.size());
            for (Campo campo : campos) {
                dos.writeInt(campo.obtenerId());
                dos.writeUTF(campo.obtenerNombre());
                dos.writeByte(campo.obtenerTipo().ordinal());
                dos.writeInt(campo.obtenerLongitudMaxima());
                dos.writeBoolean(campo.esObligatorio());
                String def = campo.obtenerValorPredeterminado();
                dos.writeUTF(def != null ? def : "");
            }

            // Indices
            dos.writeInt(indices.size());
            for (DefinicionIndice idx : indices) {
                dos.writeInt(idx.campoId());
                dos.writeInt(idx.orden());
                dos.writeBoolean(idx.unico());
                dos.writeUTF(idx.archivoIndice());
            }

            // Llaves foráneas
            dos.writeInt(llavesForaneas.size());
            for (LlaveForanea fk : llavesForaneas) {
                dos.writeInt(fk.campoId());
                dos.writeUTF(fk.archivoRef());
                dos.writeInt(fk.campoIdRef());
            }

            dos.writeLong(metadata.obtenerInicioAvailList());
            dos.writeByte(metadata.obtenerPoliticaReutilizacion().ordinal());
            dos.writeInt(metadata.obtenerTamanioMinimoHueco());
            dos.writeInt(metadata.obtenerRegistrosActivos());
            dos.writeInt(metadata.obtenerRegistrosEliminados());
            dos.writeLong(metadata.obtenerBytesLibres());
        }
    }
}
