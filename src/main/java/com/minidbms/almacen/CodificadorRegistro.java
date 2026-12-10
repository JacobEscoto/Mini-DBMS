package com.minidbms.almacen;

import com.minidbms.availlist.Hueco;
import com.minidbms.excepcion.RegistroInvalidoException;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.Registro;
import com.minidbms.modelo.TipoCampo;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

public class CodificadorRegistro {

    public static final byte ESTADO_HUECO = Hueco.ESTADO_HUECO;
    public static final byte ESTADO_ACTIVO = Hueco.ESTADO_ACTIVO;
    public static final int BYTES_FIJOS_BLOQUE =
            Hueco.BYTES_CABECERA + Short.BYTES + Hueco.BYTES_ETIQUETA_CIERRE;

    private CodificadorRegistro() {}

    // Calcula el tamaño minimo en bytes que necesita el registro en el disco
    public static int calcularTamanioMinimo(Registro registro, List<Campo> campos)
            throws RegistroInvalidoException {
        validarCantidadCampos(registro, campos);
        int total = BYTES_FIJOS_BLOQUE;
        for (int i = 0; i < campos.size(); i++) {
            Object valor = registro.obtenerValor(i);
            total += 4;
            if (valor != null) {
                total += valor.toString().getBytes(StandardCharsets.UTF_8).length;
            }
        }
        return total;
    }

    public static byte[] codificar(Registro registro, List<Campo> campos)
            throws RegistroInvalidoException {
        int tamanioMinimo = calcularTamanioMinimo(registro, campos);
        return codificar(registro, campos, tamanioMinimo);
    }

    // Codifica el registro en un bloque de parametro tamanioBloqueFinal en bytes
    public static byte[] codificar(Registro registro, List<Campo> campos, int tamanioBloqueFinal)
            throws RegistroInvalidoException {
        validarCantidadCampos(registro, campos);
        if (!registro.esActivo()) {
            throw new IllegalArgumentException("No se puede codiificar un registro inactivo");
        }
        int tamanioMinimo = calcularTamanioMinimo(registro, campos);

        if (tamanioBloqueFinal < tamanioMinimo) {
            throw new IllegalArgumentException(
                    "El tamaño del bloque es de "
                            + tamanioBloqueFinal
                            + " y es menor que el minimo que se pide como requisito: "
                            + tamanioMinimo);
        }

        ByteBuffer buffer = ByteBuffer.allocate(tamanioBloqueFinal);

        // Se codifica el tamaño, estado y la cantidad de campos del registro
        buffer.putInt(tamanioBloqueFinal);
        buffer.put(registro.esActivo() ? ESTADO_ACTIVO : ESTADO_HUECO);
        buffer.putShort((short) campos.size());

        for (int i = 0; i < campos.size(); i++) {
            Object valor = registro.obtenerValor(i);
            if (valor == null) {
                buffer.putInt(-1);
            } else {
                byte[] bytesCampo = valor.toString().getBytes(StandardCharsets.UTF_8);
                buffer.putInt(bytesCampo.length);
                buffer.put(bytesCampo);
            }
        }

        int bytesRelleno = tamanioBloqueFinal - tamanioMinimo;
        for (int i = 0; i < bytesRelleno; i++) {
            buffer.put((byte) 0);
        }

        int etiquetaCierre = registro.esActivo() ? tamanioBloqueFinal : -tamanioBloqueFinal;
        buffer.putInt(etiquetaCierre);

        registro.establecerLongitudTotal(tamanioBloqueFinal);
        return buffer.array();
    }

    // Reconstrucción de Registro a partir de bytes leidos en el archivo .dat
    public static Registro decodificar(long offset, byte[] bloque, List<Campo> campos) {
        if (campos == null) {
            throw new IllegalArgumentException("La lista de campos no puede ser nula");
        }
        if (bloque == null || bloque.length < BYTES_FIJOS_BLOQUE) {
            throw new IllegalArgumentException(
                    "El bloque presente está corrupto en offset " + offset);
        }

        ByteBuffer buffer = ByteBuffer.wrap(bloque);

        int tamanioBloque = buffer.getInt();
        byte estado = buffer.get();
        if (estado != ESTADO_ACTIVO && estado != ESTADO_HUECO) {
            throw new IllegalStateException(
                    "Estado del bloque inválido en offset " + offset + ": " + estado);
        }

        short numCampos = buffer.getShort();

        if (tamanioBloque != bloque.length) {
            throw new IllegalStateException(
                    "El tamaño del bloque es inconsistente en el offset " + offset);
        }

        boolean activo = (estado == ESTADO_ACTIVO);
        Object[] valores = new Object[campos.size()];

        if (activo) {
            if (numCampos != campos.size()) {
                throw new IllegalStateException(
                        "Cantidad de campos en disco: "
                                + numCampos
                                + "-> no coincide con la metadata: "
                                + campos.size());
            }

            for (int i = 0; i < campos.size(); i++) {
                if (buffer.remaining() < Integer.BYTES + Hueco.BYTES_ETIQUETA_CIERRE) {
                    throw new IllegalStateException(
                            "Bloque truncado en offset " + offset + " al leer campo " + i);
                }
                int longitudBytes = buffer.getInt();
                if (longitudBytes == -1) {
                    valores[i] = null;
                } else {
                    if (longitudBytes < 0 || longitudBytes > buffer.remaining() - 4) {
                        throw new IllegalStateException(
                                "Longitud del campo corrupta en offset " + offset + ", campo " + i);
                    }
                    byte[] bytesCampo = new byte[longitudBytes];
                    buffer.get(bytesCampo);
                    String texto = new String(bytesCampo, StandardCharsets.UTF_8);
                    valores[i] = convertirDesdeTexto(campos.get(i).obtenerTipo(), texto);
                }
            }
        }
        int etiquetaCierre = ByteBuffer.wrap(bloque, bloque.length - 4, 4).getInt();
        int etiquetaEsperada = activo ? tamanioBloque : -tamanioBloque;
        if (etiquetaCierre != etiquetaEsperada) {
            throw new IllegalStateException(
                    "Etiqueta de cierre no válida en offset: "
                            + offset
                            + ". Se esperaba: "
                            + etiquetaEsperada
                            + ". Se leyó: "
                            + etiquetaCierre);
        }
        return new Registro(offset, tamanioBloque, activo, valores);
    }

    private static void validarCantidadCampos(Registro registro, List<Campo> campos)
            throws RegistroInvalidoException {
        if (registro == null || campos == null) {
            throw new IllegalArgumentException(
                    "El registro y la lista de campos no pueden ser nulos");
        }
        if (registro.obtenerValores().length != campos.size()) {
            throw new RegistroInvalidoException(
                    "El registro tiene "
                            + registro.obtenerValores().length
                            + " valores, pero la tabla de campos tiene "
                            + campos.size()
                            + " campos");
        }
    }

    public static Object convertirDesdeTexto(TipoCampo tipo, String texto) {
        if (texto == null) {
            return null;
        }
        if (tipo == TipoCampo.TEXTO) {
            return texto;
        }
        if (texto.isBlank()) {
            return null;
        }

        String textoSinEspacios = texto.trim();
        switch (tipo) {
            case ENTERO -> {
                return Integer.valueOf(textoSinEspacios);
            }
            case DECIMAL -> {
                return Double.valueOf(textoSinEspacios);
            }
            case TEXTO -> {
                return texto;
            }
            case FECHA -> {
                return LocalDate.parse(textoSinEspacios);
            }
            case TipoCampo.BOOLEANO -> {
                if (textoSinEspacios.equalsIgnoreCase("true")) {
                    return Boolean.TRUE;
                }
                if (textoSinEspacios.equalsIgnoreCase("false")) {
                    return Boolean.FALSE;
                }
                throw new IllegalArgumentException("Valor booleano inválido: " + textoSinEspacios);
            }
            default -> throw new IllegalArgumentException("Tipo de campo no soportado: " + tipo);
        }
    }
}
