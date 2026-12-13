package com.minidbms.gui.dialogos;

import com.minidbms.controlador.Controlador;
import com.minidbms.excepcion.ArchivoInvalidoException;
import com.minidbms.excepcion.RegistroInvalidoException;
import com.minidbms.gui.VentanaPrincipal;
import com.minidbms.gui.utilidad.MensajesUI;
import com.minidbms.gui.utilidad.PaletaColores;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.LlaveForanea;
import com.minidbms.modelo.TipoCampo;
import java.awt.event.ActionEvent;
import java.awt.event.FocusEvent;
import java.awt.event.ItemEvent;
import java.io.File;
import java.io.IOException;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.SpinnerModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.ChangeEvent;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Dialogo para crear y modificar un campo. */
public class CampoDialogo extends JDialog {

    private final DefaultComboBoxModel modeloTipoCampo;
    private final VentanaPrincipal padre;
    private final Campo campoEditar;

    private File archivoRefFk;

    private SpinnerModel enteroModeloSpinner;
    private SpinnerModel decimalModeloSpinner;

    public CampoDialogo(VentanaPrincipal padre, boolean modal) {
        this(padre, modal, null);
    }

    public CampoDialogo(VentanaPrincipal padre, boolean modal, Campo campoEditar) {
        super(padre, modal);
        this.padre = padre;
        this.campoEditar = campoEditar;
        this.modeloTipoCampo = new DefaultComboBoxModel<>(TipoCampo.values());

        iniciarModelosNumericos();
        initComponents();

        if (esModificacion()) {
            configurarModificacion();
        } else {
            panelValorDefault.setVisible(false);
            panelForanea.setVisible(false);
            comboTipo.setSelectedIndex(0);
            alternarComponentesPorTipoCampo();
        }

        pack();
        setLocationRelativeTo(padre);
    }

    private boolean esModificacion() {
        return campoEditar != null;
    }

    private void configurarModificacion() {
        Controlador controlador = padre.obtenerControlador();

        lblTituloDialogo.setText("Modificar Campo");
        btnGuardar.setText("Guardar");

        txtNombre.setText(campoEditar.obtenerNombre());
        comboTipo.setSelectedItem(campoEditar.obtenerTipo());

        int pkActualId = padre.obtenerControlador().obtenerMetadata().obtenerLlavePrimariaId();
        boolean esPk = campoEditar.obtenerId() == pkActualId;

        cbPrimaria.setSelected(esPk);
        cbObligatorio.setSelected(campoEditar.esObligatorio());

        String valorDefecto = campoEditar.obtenerValorPredeterminado();
        boolean tieneValorDefecto = valorDefecto != null && !valorDefecto.isBlank();
        cbValorDefecto.setSelected(tieneValorDefecto);
        panelValorDefault.setVisible(tieneValorDefecto);

        LlaveForanea fkActual =
                controlador.obtenerMetadata().buscarLlaveForaneaPorCampo(campoEditar.obtenerId());
        if (fkActual != null) {
            cbForanea.setSelected(true);
            panelForanea.setVisible(true);
            archivoRefFk =
                    new File(controlador.obtenerCarpetaActual(), fkActual.archivoRef() + ".mdbd");
            txtArchivoForanea.setText(fkActual.archivoRef() + ".mdbd");
        } else {
            cbForanea.setSelected(false);
            panelForanea.setVisible(false);
            archivoRefFk = null;
            txtArchivoForanea.setText("");
        }

        alternarComponentesPorTipoCampo();

        if (esPk) {
            cbPrimaria.setEnabled(false);
            cbObligatorio.setEnabled(false);
        }

        if (tieneValorDefecto) {
            switch (campoEditar.obtenerTipo()) {
                case TEXTO -> txtValorDefecto.setText(valorDefecto);
                case ENTERO -> spinnerValorDefecto.setValue(Integer.valueOf(valorDefecto));
                case DECIMAL -> spinnerValorDefecto.setValue(Double.valueOf(valorDefecto));
                case BOOLEANO -> cbBooleanDefecto.setSelected(Boolean.parseBoolean(valorDefecto));
                case FECHA -> fieldFechaDefecto.setText(valorDefecto);
            }
        }
    }

    private void resetearFormulario() {
        txtNombre.setText("");
        comboTipo.setSelectedIndex(0);
        cbObligatorio.setSelected(false);
        cbValorDefecto.setSelected(false);
        txtValorDefecto.setText("");
        fieldFechaDefecto.setText("");
        spinnerValorDefecto.setValue(0);
        cbBooleanDefecto.setSelected(false);
        cbPrimaria.setSelected(false);
        panelValorDefault.setVisible(false);
        spinnerLongitud.setValue(1);
        cbForanea.setSelected(false);
        archivoRefFk = null;
        txtArchivoForanea.setText("");
        panelForanea.setVisible(false);
        alternarComponentesPorTipoCampo();
    }

    private void alternarComponentesPorTipoCampo() {
        TipoCampo campoSeleccionado = (TipoCampo) comboTipo.getSelectedItem();
        boolean esTexto = campoSeleccionado == TipoCampo.TEXTO;
        filler4.setVisible(esTexto);
        lblLongitud.setVisible(esTexto);
        spinnerLongitud.setVisible(esTexto);

        if (esTexto) {
            if (esModificacion() && campoEditar.obtenerTipo() == TipoCampo.TEXTO) {
                int maxActual = campoEditar.obtenerLongitudMaxima();
                spinnerLongitud.setModel(new SpinnerNumberModel(maxActual, 1, maxActual, 1));
            } else {
                spinnerLongitud.setModel(new SpinnerNumberModel(1, 1, null, 1));
            }
        }

        txtValorDefecto.setVisible(campoSeleccionado == TipoCampo.TEXTO);
        fieldFechaDefecto.setVisible(campoSeleccionado == TipoCampo.FECHA);
        cbBooleanDefecto.setVisible(campoSeleccionado == TipoCampo.BOOLEANO);

        boolean esBool = campoSeleccionado == TipoCampo.BOOLEANO;

        int pkActualId = padre.obtenerControlador().obtenerMetadata().obtenerLlavePrimariaId();
        boolean esPk = esModificacion() && campoEditar.obtenerId() == pkActualId;
        cbPrimaria.setEnabled(!esPk && !esBool);

        cbForanea.setEnabled(!esBool);
        if (esBool && cbForanea.isSelected()) {
            cbForanea.setSelected(false);
        }

        boolean esNumerico =
                campoSeleccionado == TipoCampo.ENTERO || campoSeleccionado == TipoCampo.DECIMAL;
        spinnerValorDefecto.setVisible(esNumerico);
        if (esNumerico) {
            spinnerValorDefecto.setModel(
                    campoSeleccionado == TipoCampo.ENTERO
                            ? enteroModeloSpinner
                            : decimalModeloSpinner);
        }
        panelFormulario.revalidate();
        panelFormulario.repaint();
        pack();
    }

    private void iniciarModelosNumericos() {
        this.enteroModeloSpinner =
                new SpinnerNumberModel(0, Integer.MIN_VALUE, Integer.MAX_VALUE, 1);

        this.decimalModeloSpinner = new SpinnerNumberModel(0.0, -1_000_000.0, 1_000_000.0, 0.1);
    }

    private void crearCampo() {
        String nombreCampo = txtNombre.getText().trim();
        TipoCampo tipoSeleccionado = (TipoCampo) comboTipo.getSelectedItem();
        boolean obligatorio = cbObligatorio.isSelected();
        int longitud = tipoSeleccionado == TipoCampo.TEXTO ? (int) spinnerLongitud.getValue() : 0;

        if (cbForanea.isSelected() && archivoRefFk == null) {
            MensajesUI.error(
                    padre, "Se debe seleccionar el archivo a referenciar como llave foránea");
            return;
        }

        String valorPredeterminado = "";
        if (cbValorDefecto.isSelected()) {
            switch (tipoSeleccionado) {
                case TEXTO -> valorPredeterminado = txtValorDefecto.getText().trim();
                case ENTERO, TipoCampo.DECIMAL ->
                        valorPredeterminado = String.valueOf(spinnerValorDefecto.getValue());
                case BOOLEANO ->
                        valorPredeterminado = cbBooleanDefecto.isSelected() ? "true" : "false";
                case FECHA -> valorPredeterminado = fieldFechaDefecto.getText();
                default -> valorPredeterminado = "";
            }
        }
        try {
            Controlador controlador = padre.obtenerControlador();
            Campo campoCreado =
                    controlador.crearCampo(
                            nombreCampo,
                            tipoSeleccionado,
                            longitud,
                            obligatorio,
                            valorPredeterminado,
                            cbPrimaria.isSelected());
            if (cbForanea.isSelected()) {
                controlador.definirLlaveForanea(campoCreado.obtenerId(), archivoRefFk);
                controlador.guardar();
            }
            MensajesUI.info(padre, "Campo creado exitosamente");
            dispose();
            resetearFormulario();
            padre.actualizarTablaCampos();
            padre.actualizarEstadoPestanias();
            padre.actualizarTituloApp();
        } catch (IOException
                | ArchivoInvalidoException
                | RegistroInvalidoException
                | IllegalArgumentException
                | IllegalStateException ex) {
            MensajesUI.error(padre, "Error al crear el campo: " + ex.getMessage());
        }
    }

    private void guardarModificacionDeCampo() {
        String nuevoNombre = txtNombre.getText().trim();
        TipoCampo nuevoTipo = (TipoCampo) comboTipo.getSelectedItem();
        int nuevaLongitud = nuevoTipo == TipoCampo.TEXTO ? (int) spinnerLongitud.getValue() : 0;
        boolean nuevoObligatorio = cbObligatorio.isSelected();
        boolean nuevaPrimaria = cbPrimaria.isSelected();

        String nuevoValorPorDefecto = "";

        if (cbValorDefecto.isSelected()) {
            switch (nuevoTipo) {
                case TEXTO -> nuevoValorPorDefecto = txtValorDefecto.getText().trim();
                case ENTERO, DECIMAL ->
                        nuevoValorPorDefecto = String.valueOf(spinnerValorDefecto.getValue());
                case BOOLEANO ->
                        nuevoValorPorDefecto = cbBooleanDefecto.isSelected() ? "true" : "false";
                case FECHA -> nuevoValorPorDefecto = fieldFechaDefecto.getText();
            }
        }

        Controlador controlador = padre.obtenerControlador();
        int idCampo = campoEditar.obtenerId();
        int pkActualId = controlador.obtenerMetadata().obtenerLlavePrimariaId();
        LlaveForanea fkAnterior = controlador.obtenerMetadata().buscarLlaveForaneaPorCampo(idCampo);

        boolean cambioNombre = !nuevoNombre.equals(campoEditar.obtenerNombre());
        boolean cambioTipo = nuevoTipo != campoEditar.obtenerTipo();
        boolean cambioLongitud =
                !cambioTipo
                        && nuevoTipo == TipoCampo.TEXTO
                        && nuevaLongitud != campoEditar.obtenerLongitudMaxima();
        boolean cambioObligatorio = nuevoObligatorio != campoEditar.esObligatorio();
        boolean cambioPrimaria = nuevaPrimaria && (idCampo != pkActualId);
        boolean cambioDefecto =
                !nuevoValorPorDefecto.equals(campoEditar.obtenerValorPredeterminado());
        boolean cambioForanea =
                (cbForanea.isSelected() != (fkAnterior != null))
                        || (cbForanea.isSelected()
                                && !archivoRefFk
                                        .getName()
                                        .equalsIgnoreCase(fkAnterior.archivoRef() + ".mdbd"));

        if (!cambioNombre
                && !cambioTipo
                && !cambioLongitud
                && !cambioObligatorio
                && !cambioPrimaria
                && !cambioDefecto
                && !cambioForanea) {
            dispose();
            return;
        }

        try {
            if (cambioDefecto && !cambioTipo) {
                controlador.cambiarValorPredeterminado(idCampo, nuevoValorPorDefecto);
            }
            if (cambioTipo) {
                if (cambioDefecto) {
                    controlador.cambiarValorPredeterminado(idCampo, "");
                }
                controlador.cambiarTipoCampo(idCampo, nuevoTipo, nuevaLongitud);
                if (cambioDefecto && !nuevoValorPorDefecto.isBlank()) {
                    controlador.cambiarValorPredeterminado(idCampo, nuevoValorPorDefecto);
                }
            } else if (cambioLongitud) {
                controlador.reducirLongitudCampo(idCampo, nuevaLongitud);
            }
            if (cbForanea.isSelected()) {
                controlador.definirLlaveForanea(idCampo, archivoRefFk);
            } else if (controlador.tieneLlaveForanea(idCampo)) {
                controlador.eliminarLlaveForanea(idCampo);
            }
            if (cambioObligatorio) {
                controlador.cambiarObligatoriedad(idCampo, nuevoObligatorio);
            }
            if (cambioPrimaria) {
                controlador.cambiarLlavePrimaria(idCampo);
            }
            if (cambioNombre) {
                controlador.renombrarCampo(idCampo, nuevoNombre);
            }

            MensajesUI.info(padre, "Campo modificado correctamente");
            dispose();
            padre.actualizarTablaCampos();
            padre.actualizarEstadoPestanias();
            padre.actualizarTituloApp();
        } catch (IllegalArgumentException
                | IllegalStateException
                | IOException
                | ArchivoInvalidoException
                | RegistroInvalidoException ex) {
            MensajesUI.error(padre, "Error al modificar el campo: " + ex.getMessage());
        }
    }

    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT
     * modify this code. The content of this method is always regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        dialogPanelPadre = new javax.swing.JPanel();
        panelTituloDialogo = new javax.swing.JPanel();
        lblTituloDialogo = new javax.swing.JLabel();
        panelFormulario = new javax.swing.JPanel();
        panelNombre = new javax.swing.JPanel();
        lblNombre = new javax.swing.JLabel();
        txtNombre = new javax.swing.JTextField();
        filler1 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 12),
                        new java.awt.Dimension(0, 12),
                        new java.awt.Dimension(0, 12));
        panelTipo = new javax.swing.JPanel();
        lblTipo = new javax.swing.JLabel();
        comboTipo = new javax.swing.JComboBox<>();
        filler4 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(10, 0),
                        new java.awt.Dimension(16, 0),
                        new java.awt.Dimension(16, 0));
        lblLongitud = new javax.swing.JLabel();
        spinnerLongitud = new javax.swing.JSpinner();
        filler2 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 12),
                        new java.awt.Dimension(0, 12),
                        new java.awt.Dimension(0, 12));
        panelCheckboxes = new javax.swing.JPanel();
        cbPrimaria = new javax.swing.JCheckBox();
        filler5 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(16, 0),
                        new java.awt.Dimension(16, 0),
                        new java.awt.Dimension(16, 0));
        cbObligatorio = new javax.swing.JCheckBox();
        filler6 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(16, 0),
                        new java.awt.Dimension(16, 0),
                        new java.awt.Dimension(16, 0));
        cbValorDefecto = new javax.swing.JCheckBox();
        filler7 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(16, 0),
                        new java.awt.Dimension(16, 0),
                        new java.awt.Dimension(16, 0));
        cbForanea = new javax.swing.JCheckBox();
        filler3 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 12),
                        new java.awt.Dimension(0, 12),
                        new java.awt.Dimension(0, 12));
        panelValorDefault = new javax.swing.JPanel();
        lblValorDefecto = new javax.swing.JLabel();
        txtValorDefecto = new javax.swing.JTextField();
        fieldFechaDefecto = new javax.swing.JFormattedTextField();
        spinnerValorDefecto = new javax.swing.JSpinner();
        cbBooleanDefecto = new javax.swing.JCheckBox();
        filler8 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 12),
                        new java.awt.Dimension(0, 12),
                        new java.awt.Dimension(0, 12));
        panelForanea = new javax.swing.JPanel();
        lblForanea = new javax.swing.JLabel();
        txtArchivoForanea = new javax.swing.JTextField();
        filler9 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(10, 0),
                        new java.awt.Dimension(10, 0),
                        new java.awt.Dimension(10, 0));
        btnSeleccionarForanea = new javax.swing.JButton();
        panelBotonesDialogo = new javax.swing.JPanel();
        btnCancelar = new javax.swing.JButton();
        btnGuardar = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setFont(new java.awt.Font("SansSerif", 0, 10)); // NOI18N

        dialogPanelPadre.setBackground(PaletaColores.FONDO_SECUNDARIO.color());
        dialogPanelPadre.setLayout(new java.awt.BorderLayout());

        panelTituloDialogo.setBackground(PaletaColores.FONDO_PRIMARIO.color());
        panelTituloDialogo.setBorder(
                javax.swing.BorderFactory.createMatteBorder(
                        0, 0, 1, 0, PaletaColores.BORDE_SUTIL.color()));
        panelTituloDialogo.setLayout(new java.awt.BorderLayout());

        lblTituloDialogo.setFont(new java.awt.Font("SansSerif", 1, 16)); // NOI18N
        lblTituloDialogo.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblTituloDialogo.setText("Campo Nuevo");
        lblTituloDialogo.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 5, 2, 0));
        panelTituloDialogo.add(lblTituloDialogo, java.awt.BorderLayout.CENTER);

        dialogPanelPadre.add(panelTituloDialogo, java.awt.BorderLayout.PAGE_START);

        panelFormulario.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 20, 16, 20));
        panelFormulario.setOpaque(false);
        panelFormulario.setLayout(
                new javax.swing.BoxLayout(panelFormulario, javax.swing.BoxLayout.Y_AXIS));

        panelNombre.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        panelNombre.setAlignmentX(0.0F);
        panelNombre.setOpaque(false);
        panelNombre.setLayout(
                new javax.swing.BoxLayout(panelNombre, javax.swing.BoxLayout.LINE_AXIS));

        lblNombre.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        lblNombre.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        lblNombre.setText("Nombre:");
        lblNombre.setMaximumSize(new java.awt.Dimension(145, 34));
        lblNombre.setMinimumSize(new java.awt.Dimension(145, 34));
        lblNombre.setPreferredSize(new java.awt.Dimension(145, 34));
        panelNombre.add(lblNombre);

        txtNombre.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        txtNombre.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        txtNombre.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        txtNombre.setCaretColor(PaletaColores.TEXTO_PRIMARIO.color());
        txtNombre.setMaximumSize(new java.awt.Dimension(2147483647, 34));
        txtNombre.setMinimumSize(new java.awt.Dimension(100, 34));
        txtNombre.setPreferredSize(new java.awt.Dimension(200, 34));
        panelNombre.add(txtNombre);

        panelFormulario.add(panelNombre);
        panelFormulario.add(filler1);

        panelTipo.setAlignmentX(0.0F);
        panelTipo.setOpaque(false);
        panelTipo.setLayout(new javax.swing.BoxLayout(panelTipo, javax.swing.BoxLayout.LINE_AXIS));

        lblTipo.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        lblTipo.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        lblTipo.setText("Tipo:");
        lblTipo.setMaximumSize(new java.awt.Dimension(145, 34));
        lblTipo.setMinimumSize(new java.awt.Dimension(145, 34));
        lblTipo.setPreferredSize(new java.awt.Dimension(145, 34));
        panelTipo.add(lblTipo);

        comboTipo.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        comboTipo.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        comboTipo.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        comboTipo.setModel(modeloTipoCampo);
        comboTipo.setMaximumSize(new java.awt.Dimension(32767, 34));
        comboTipo.setMinimumSize(new java.awt.Dimension(80, 34));
        comboTipo.setPreferredSize(new java.awt.Dimension(120, 34));
        comboTipo.addItemListener(this::comboTipoItemStateChanged);
        panelTipo.add(comboTipo);
        panelTipo.add(filler4);

        lblLongitud.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        lblLongitud.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        lblLongitud.setText("Longitud:");
        lblLongitud.setMaximumSize(new java.awt.Dimension(80, 34));
        lblLongitud.setMinimumSize(new java.awt.Dimension(80, 34));
        lblLongitud.setPreferredSize(new java.awt.Dimension(80, 34));
        panelTipo.add(lblLongitud);

        spinnerLongitud.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        spinnerLongitud.setModel(new javax.swing.SpinnerNumberModel(1, 1, null, 1));
        spinnerLongitud.setMaximumSize(new java.awt.Dimension(32767, 34));
        spinnerLongitud.setMinimumSize(new java.awt.Dimension(80, 34));
        spinnerLongitud.setOpaque(true);
        spinnerLongitud.setPreferredSize(new java.awt.Dimension(120, 34));
        panelTipo.add(spinnerLongitud);

        panelFormulario.add(panelTipo);
        panelFormulario.add(filler2);

        panelCheckboxes.setAlignmentX(0.0F);
        panelCheckboxes.setOpaque(false);
        panelCheckboxes.setLayout(
                new javax.swing.BoxLayout(panelCheckboxes, javax.swing.BoxLayout.LINE_AXIS));

        cbPrimaria.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        cbPrimaria.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        cbPrimaria.setText("Llave Primaria");
        cbPrimaria.setFocusPainted(false);
        cbPrimaria.addChangeListener(this::cbPrimariaStateChanged);
        panelCheckboxes.add(cbPrimaria);
        panelCheckboxes.add(filler5);

        cbObligatorio.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        cbObligatorio.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        cbObligatorio.setText("Obligatorio");
        cbObligatorio.setFocusPainted(false);
        panelCheckboxes.add(cbObligatorio);
        panelCheckboxes.add(filler6);

        cbValorDefecto.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        cbValorDefecto.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        cbValorDefecto.setText("Valor por defecto");
        cbValorDefecto.setFocusPainted(false);
        cbValorDefecto.addItemListener(this::cbValorDefectoItemStateChanged);
        panelCheckboxes.add(cbValorDefecto);
        panelCheckboxes.add(filler7);

        cbForanea.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        cbForanea.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        cbForanea.setText("Llave Foránea");
        cbForanea.setFocusPainted(false);
        cbForanea.addItemListener(this::cbForaneaItemStateChanged);
        panelCheckboxes.add(cbForanea);

        panelFormulario.add(panelCheckboxes);
        panelFormulario.add(filler3);

        panelValorDefault.setAlignmentX(0.0F);
        panelValorDefault.setOpaque(false);
        panelValorDefault.setLayout(
                new javax.swing.BoxLayout(panelValorDefault, javax.swing.BoxLayout.LINE_AXIS));

        lblValorDefecto.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        lblValorDefecto.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        lblValorDefecto.setText("Valor por defecto:");
        lblValorDefecto.setMaximumSize(new java.awt.Dimension(145, 34));
        lblValorDefecto.setMinimumSize(new java.awt.Dimension(145, 34));
        lblValorDefecto.setPreferredSize(new java.awt.Dimension(145, 34));
        panelValorDefault.add(lblValorDefecto);

        txtValorDefecto.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        txtValorDefecto.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        txtValorDefecto.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        txtValorDefecto.setCaretColor(PaletaColores.TEXTO_PRIMARIO.color());
        txtValorDefecto.setMaximumSize(new java.awt.Dimension(2147483647, 34));
        txtValorDefecto.setMinimumSize(new java.awt.Dimension(100, 34));
        txtValorDefecto.setPreferredSize(new java.awt.Dimension(200, 34));
        panelValorDefault.add(txtValorDefecto);

        fieldFechaDefecto.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        fieldFechaDefecto.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        try {
            fieldFechaDefecto.setFormatterFactory(
                    new javax.swing.text.DefaultFormatterFactory(
                            new javax.swing.text.MaskFormatter("####-##-##")));
        } catch (java.text.ParseException ex) {
            ex.printStackTrace();
        }
        fieldFechaDefecto.setToolTipText("Formato:  YYYY-MM-DD");
        fieldFechaDefecto.setCaretColor(PaletaColores.TEXTO_PRIMARIO.color());
        fieldFechaDefecto.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        fieldFechaDefecto.setMaximumSize(new java.awt.Dimension(2147483647, 34));
        fieldFechaDefecto.setMinimumSize(new java.awt.Dimension(100, 34));
        fieldFechaDefecto.setPreferredSize(new java.awt.Dimension(200, 34));
        fieldFechaDefecto.addFocusListener(
                new java.awt.event.FocusAdapter() {
                    public void focusGained(java.awt.event.FocusEvent evt) {
                        fieldFechaDefectoFocusGained(evt);
                    }
                });
        panelValorDefault.add(fieldFechaDefecto);

        spinnerValorDefecto.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        spinnerValorDefecto.setMaximumSize(new java.awt.Dimension(32767, 34));
        spinnerValorDefecto.setMinimumSize(new java.awt.Dimension(80, 34));
        spinnerValorDefecto.setPreferredSize(new java.awt.Dimension(90, 34));
        panelValorDefault.add(spinnerValorDefecto);

        cbBooleanDefecto.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        cbBooleanDefecto.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        cbBooleanDefecto.setText("True");
        cbBooleanDefecto.setFocusPainted(false);
        panelValorDefault.add(cbBooleanDefecto);

        panelFormulario.add(panelValorDefault);
        panelFormulario.add(filler8);

        panelForanea.setAlignmentX(0.0F);
        panelForanea.setOpaque(false);
        panelForanea.setLayout(
                new javax.swing.BoxLayout(panelForanea, javax.swing.BoxLayout.LINE_AXIS));

        lblForanea.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        lblForanea.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        lblForanea.setText("Referenciado:");
        lblForanea.setMaximumSize(new java.awt.Dimension(145, 34));
        lblForanea.setMinimumSize(new java.awt.Dimension(145, 34));
        lblForanea.setPreferredSize(new java.awt.Dimension(145, 34));
        panelForanea.add(lblForanea);

        txtArchivoForanea.setEditable(false);
        txtArchivoForanea.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        txtArchivoForanea.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        txtArchivoForanea.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        txtArchivoForanea.setMaximumSize(new java.awt.Dimension(2147483647, 34));
        txtArchivoForanea.setPreferredSize(new java.awt.Dimension(200, 34));
        panelForanea.add(txtArchivoForanea);
        panelForanea.add(filler9);

        btnSeleccionarForanea.setBackground(PaletaColores.ACENTO_PRIMARIO.color());
        btnSeleccionarForanea.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        btnSeleccionarForanea.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        btnSeleccionarForanea.setText("Elegir");
        btnSeleccionarForanea.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 10, 5, 10));
        btnSeleccionarForanea.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        btnSeleccionarForanea.setMaximumSize(new java.awt.Dimension(95, 34));
        btnSeleccionarForanea.setPreferredSize(new java.awt.Dimension(95, 34));
        btnSeleccionarForanea.addActionListener(this::btnSeleccionarForaneaActionPerformed);
        panelForanea.add(btnSeleccionarForanea);

        panelFormulario.add(panelForanea);

        dialogPanelPadre.add(panelFormulario, java.awt.BorderLayout.CENTER);

        panelBotonesDialogo.setBackground(PaletaColores.FONDO_PRIMARIO.color());
        panelBotonesDialogo.setBorder(
                javax.swing.BorderFactory.createMatteBorder(
                        1, 0, 0, 0, PaletaColores.BORDE_SUTIL.color()));
        panelBotonesDialogo.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 12));

        btnCancelar.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        btnCancelar.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        btnCancelar.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        btnCancelar.setText("Cancelar");
        btnCancelar.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 15, 5, 15));
        btnCancelar.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        btnCancelar.setFocusPainted(false);
        btnCancelar.setPreferredSize(new java.awt.Dimension(110, 34));
        btnCancelar.addActionListener(this::btnCancelarActionPerformed);
        panelBotonesDialogo.add(btnCancelar);

        btnGuardar.setBackground(PaletaColores.ACENTO_PRIMARIO.color());
        btnGuardar.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        btnGuardar.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        btnGuardar.setText("Agregar");
        btnGuardar.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 15, 5, 15));
        btnGuardar.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        btnGuardar.setFocusPainted(false);
        btnGuardar.setPreferredSize(new java.awt.Dimension(110, 34));
        btnGuardar.addActionListener(this::btnGuardarActionPerformed);
        panelBotonesDialogo.add(btnGuardar);

        dialogPanelPadre.add(panelBotonesDialogo, java.awt.BorderLayout.PAGE_END);

        getContentPane().add(dialogPanelPadre, java.awt.BorderLayout.CENTER);

        pack();
    } // </editor-fold>//GEN-END:initComponents

    private void cbForaneaItemStateChanged(ItemEvent evt) {
        boolean seleccionado = cbForanea.isSelected();
        panelForanea.setVisible(seleccionado);
        if (!seleccionado) {
            archivoRefFk = null;
            txtArchivoForanea.setText("");
        }
        panelFormulario.revalidate();
        panelFormulario.repaint();
        pack();
    }

    private void btnSeleccionarForaneaActionPerformed(ActionEvent evt) {
        Controlador controlador = padre.obtenerControlador();
        JFileChooser seletcor = new JFileChooser(controlador.obtenerCarpetaActual());
        seletcor.setFileFilter(
                new FileNameExtensionFilter("Archivos de MINI DBMS (*.mdbd)", "mdbd"));
        seletcor.setAcceptAllFileFilterUsed(false);

        if (seletcor.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File seleccionado = seletcor.getSelectedFile();
        archivoRefFk = seleccionado;
        txtArchivoForanea.setText(seleccionado.getName());
    }

    private void fieldFechaDefectoFocusGained(FocusEvent evt) {
        fieldFechaDefecto.setCaretPosition(0);
    }

    private void comboTipoItemStateChanged(ItemEvent evt) {
        alternarComponentesPorTipoCampo();
    }

    private void cbPrimariaStateChanged(ChangeEvent evt) {
        cbObligatorio.setEnabled(!cbPrimaria.isSelected());
        cbObligatorio.setSelected(cbPrimaria.isSelected());
    }

    private void cbValorDefectoItemStateChanged(ItemEvent evt) {
        boolean activo = cbValorDefecto.isSelected();

        panelValorDefault.setVisible(activo);

        txtValorDefecto.setEnabled(activo);
        fieldFechaDefecto.setEnabled(activo);
        spinnerValorDefecto.setEnabled(activo);
        cbBooleanDefecto.setEnabled(activo);

        if (activo) {
            alternarComponentesPorTipoCampo();
        }
    }

    private void btnGuardarActionPerformed(ActionEvent evt) {
        if (esModificacion()) {
            guardarModificacionDeCampo();
        } else {
            crearCampo();
        }
    }

    private void btnCancelarActionPerformed(ActionEvent evt) {
        resetearFormulario();
        dispose();
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnCancelar;
    private javax.swing.JButton btnGuardar;
    private javax.swing.JButton btnSeleccionarForanea;
    private javax.swing.JCheckBox cbBooleanDefecto;
    private javax.swing.JCheckBox cbForanea;
    private javax.swing.JCheckBox cbObligatorio;
    private javax.swing.JCheckBox cbPrimaria;
    private javax.swing.JCheckBox cbValorDefecto;
    private javax.swing.JComboBox<String> comboTipo;
    private javax.swing.JPanel dialogPanelPadre;
    private javax.swing.JFormattedTextField fieldFechaDefecto;
    private javax.swing.Box.Filler filler1;
    private javax.swing.Box.Filler filler2;
    private javax.swing.Box.Filler filler3;
    private javax.swing.Box.Filler filler4;
    private javax.swing.Box.Filler filler5;
    private javax.swing.Box.Filler filler6;
    private javax.swing.Box.Filler filler7;
    private javax.swing.Box.Filler filler8;
    private javax.swing.Box.Filler filler9;
    private javax.swing.JLabel lblForanea;
    private javax.swing.JLabel lblLongitud;
    private javax.swing.JLabel lblNombre;
    private javax.swing.JLabel lblTipo;
    private javax.swing.JLabel lblTituloDialogo;
    private javax.swing.JLabel lblValorDefecto;
    private javax.swing.JPanel panelBotonesDialogo;
    private javax.swing.JPanel panelCheckboxes;
    private javax.swing.JPanel panelForanea;
    private javax.swing.JPanel panelFormulario;
    private javax.swing.JPanel panelNombre;
    private javax.swing.JPanel panelTipo;
    private javax.swing.JPanel panelTituloDialogo;
    private javax.swing.JPanel panelValorDefault;
    private javax.swing.JSpinner spinnerLongitud;
    private javax.swing.JSpinner spinnerValorDefecto;
    private javax.swing.JTextField txtArchivoForanea;
    private javax.swing.JTextField txtNombre;
    private javax.swing.JTextField txtValorDefecto;
    // End of variables declaration//GEN-END:variables
}
