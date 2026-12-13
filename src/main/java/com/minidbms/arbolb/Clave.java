/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package com.minidbms.arbolb;

/**
 *
 * @author a3281
 */
public class Clave {
    private Object llave;
    private long offset;

    public Clave(Object llave, long offset) {
        this.llave = llave;
        this.offset = offset;
    }

    public Object getLlave() {
        return llave;
    }

    public long getOffset() {
        return offset;
    }
}
