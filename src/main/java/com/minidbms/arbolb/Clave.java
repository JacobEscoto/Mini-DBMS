package com.minidbms.arbolb;

/**
 * Representa la entrada del índice. Contiene el valor indexado y el offset en el archivo de datos
 */
public record Clave(Object llave, long offset) {}
