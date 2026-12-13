package com.minidbms.gui.utilidad;

import javax.swing.JFrame;
import javax.swing.JOptionPane;

/** Clase de utilidad para mostrar mensajes de información, advertencia, error y confirmación */
public final class MensajesUI {

    private MensajesUI() {}

    public static void info(JFrame padre, String mensaje) {
        JOptionPane.showMessageDialog(padre, mensaje, "Info", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void advertencia(JFrame padre, String mensaje) {
        JOptionPane.showMessageDialog(padre, mensaje, "Advertencia", JOptionPane.WARNING_MESSAGE);
    }

    public static void error(JFrame padre, String mensaje) {
        JOptionPane.showMessageDialog(padre, mensaje, "Error", JOptionPane.ERROR_MESSAGE);
    }

    public static int confirmarModificaciones(JFrame padre) {
        return JOptionPane.showConfirmDialog(
                padre,
                "Hay cambios sin guardar. ¿Desea guardarlos?",
                "Cambios sin guardar",
                JOptionPane.YES_NO_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE);
    }
}
