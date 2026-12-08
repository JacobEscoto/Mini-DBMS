package com.minidbms.gui.utilidad;

import javax.swing.JFrame;
import javax.swing.JOptionPane;

public final class MensajesUI {

    private MensajesUI() {}

    public static void info(JFrame padre, String mensaje) {
        JOptionPane.showMessageDialog(padre, mensaje, "Info", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void error(JFrame padre, String mensaje) {
        JOptionPane.showMessageDialog(padre, mensaje, "Error", JOptionPane.ERROR_MESSAGE);
    }
}
