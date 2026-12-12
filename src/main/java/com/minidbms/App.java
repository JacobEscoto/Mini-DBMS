package com.minidbms;

import com.formdev.flatlaf.FlatDarculaLaf;
import com.minidbms.arbolb.ArbolB;
import com.minidbms.controlador.Controlador;
import com.minidbms.gui.VentanaPrincipal;
import javax.swing.SwingUtilities;

public class App {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(
                () -> {
                    Controlador controlador = new Controlador();
                    FlatDarculaLaf.setup();
                    new VentanaPrincipal(controlador).setVisible(true);
                });
    }
}
