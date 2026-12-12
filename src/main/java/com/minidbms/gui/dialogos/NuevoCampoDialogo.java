package com.minidbms.gui.dialogos;

import com.minidbms.controlador.Controlador;
import com.minidbms.excepcion.ArchivoInvalidoException;
import com.minidbms.excepcion.RegistroInvalidoException;
import com.minidbms.gui.VentanaPrincipal;
import com.minidbms.gui.utilidad.MensajesUI;
import com.minidbms.gui.utilidad.PaletaColores;
import com.minidbms.modelo.Campo;
import com.minidbms.modelo.TipoCampo;
import java.io.IOException;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JDialog;
import javax.swing.SpinnerModel;
import javax.swing.SpinnerNumberModel;

public class NuevoCampoDialogo extends JDialog {

    private final DefaultComboBoxModel modeloTipoCampo;
    private final VentanaPrincipal padre;
    private final Campo campoEditar;

    private SpinnerModel enteroModeloSpinner;
    private SpinnerModel decimalModeloSpinner;

    public NuevoCampoDialogo(VentanaPrincipal padre, boolean modal) {
        this(padre, modal, null);
    }

    public NuevoCampoDialogo(VentanaPrincipal padre, boolean modal, Campo campoEditar) {
        super(padre, modal);
        this.padre = padre;
        this.campoEditar = campoEditar;
        this.modeloTipoCampo = new DefaultComboBoxModel<>(TipoCampo.values());

        iniciarModelosNumericos();
        initComponents();

        if (esModificacion()) {
            configurarModificacion();
        } else {
            valorDefectoCamposPanel.setVisible(false);
            tipoCampoCombo.setSelectedIndex(0);
            alternarComponentesPorTipoCampo();
        }

        getRootPane().setDefaultButton(agregarCampoNuevoBtn);
        getRootPane()
                .setBorder(BorderFactory.createLineBorder(PaletaColores.BORDE_SUTIL.color(), 1));
        pack();
        setLocationRelativeTo(padre);
    }

    private boolean esModificacion() {
        return campoEditar != null;
    }

    private void configurarModificacion() {
        tituloCampoNuevoLbl.setText("Modificar Campo");
        agregarCampoNuevoBtn.setText("Guardar");

        chkCampoPanel.setVisible(false);
        valorDefectoCamposPanel.setVisible(false);

        nombreCampoInput.setText(campoEditar.obtenerNombre());
        tipoCampoCombo.setSelectedItem(campoEditar.obtenerTipo());
        alternarComponentesPorTipoCampo();
    }

    private void resetearFormulario() {
        nombreCampoInput.setText("");
        tipoCampoCombo.setSelectedIndex(0);
        obligatorioCheckbox.setSelected(false);
        valorDefectoToggle.setSelected(false);
        valorDefectoField.setText("");
        fechaDefectoField.setText("");
        valorDefectoSpinner.setValue(0);
        valorDefectoCheckbox.setSelected(false);
        llavePrimariaCheckbox.setSelected(false);
        valorDefectoCamposPanel.setVisible(false);
        longitudCampoSpinner.setValue(1);
        alternarComponentesPorTipoCampo();
    }

    private void alternarComponentesPorTipoCampo() {
        TipoCampo campoSeleccionado = (TipoCampo) tipoCampoCombo.getSelectedItem();
        boolean esTexto = campoSeleccionado == TipoCampo.TEXTO;
        filler4.setVisible(esTexto);
        longitudCampoTextoLbl.setVisible(esTexto);
        longitudCampoSpinner.setVisible(esTexto);

        if (esTexto) {
            if (esModificacion() && campoEditar.obtenerTipo() == TipoCampo.TEXTO) {
                int maxActual = campoEditar.obtenerLongitudMaxima();
                longitudCampoSpinner.setModel(new SpinnerNumberModel(maxActual, 1, maxActual, 1));
            } else {
                longitudCampoSpinner.setModel(new SpinnerNumberModel(1, 1, null, 1));
            }
        }

        if (!esModificacion()) {
            valorDefectoField.setVisible(campoSeleccionado == TipoCampo.TEXTO);
            fechaDefectoField.setVisible(campoSeleccionado == TipoCampo.FECHA);
            valorDefectoCheckbox.setVisible(campoSeleccionado == TipoCampo.BOOLEANO);
            llavePrimariaCheckbox.setEnabled(campoSeleccionado != TipoCampo.BOOLEANO);

            boolean esNumerico =
                    campoSeleccionado == TipoCampo.ENTERO || campoSeleccionado == TipoCampo.DECIMAL;
            valorDefectoSpinner.setVisible(esNumerico);
            if (esNumerico) {
                valorDefectoSpinner.setModel(
                        campoSeleccionado == TipoCampo.ENTERO
                                ? enteroModeloSpinner
                                : decimalModeloSpinner);
            }
        }

        formCampoNuevoPanel.revalidate();
        formCampoNuevoPanel.repaint();
        pack();
    }

    private void iniciarModelosNumericos() {
        this.enteroModeloSpinner =
                new SpinnerNumberModel(0, Integer.MIN_VALUE, Integer.MAX_VALUE, 1);

        this.decimalModeloSpinner = new SpinnerNumberModel(0.0, -1_000_000.0, 1_000_000.0, 0.1);
    }

    private void crearCampo() {
        String nombreCampo = nombreCampoInput.getText().trim();
        TipoCampo tipoSeleccionado = (TipoCampo) tipoCampoCombo.getSelectedItem();
        boolean obligatorio = obligatorioCheckbox.isSelected();
        int longitud =
                tipoSeleccionado == TipoCampo.TEXTO ? (int) longitudCampoSpinner.getValue() : 0;

        String valorPredeterminado = "";
        if (valorDefectoToggle.isSelected()) {
            switch (tipoSeleccionado) {
                case TEXTO -> valorPredeterminado = valorDefectoField.getText().trim();
                case ENTERO, TipoCampo.DECIMAL ->
                        valorPredeterminado = String.valueOf(valorDefectoSpinner.getValue());
                case BOOLEANO ->
                        valorPredeterminado = valorDefectoCheckbox.isSelected() ? "true" : "false";
                case FECHA -> valorPredeterminado = fechaDefectoField.getText();
                default -> valorPredeterminado = "";
            }
        }
        try {
            padre.obtenerControlador()
                    .crearCampo(
                            nombreCampo,
                            tipoSeleccionado,
                            longitud,
                            obligatorio,
                            valorPredeterminado,
                            llavePrimariaCheckbox.isSelected());
            MensajesUI.info(padre, "Campo creado exitosamente");
            dispose();
            resetearFormulario();
            padre.actualizarTablaCampos();
            padre.actualizarEstadoPestanias();
            padre.actualizarTituloApp();
        } catch (IOException | ArchivoInvalidoException | RegistroInvalidoException ex) {
            MensajesUI.error(padre, "Error al crear el campo: " + ex.getMessage());
        }
    }

    private void guardarModificacionDeCampo() {
        String nuevoNombre = nombreCampoInput.getText().trim();
        TipoCampo nuevoTipo = (TipoCampo) tipoCampoCombo.getSelectedItem();
        int nuevaLongitud =
                nuevoTipo == TipoCampo.TEXTO ? (int) longitudCampoSpinner.getValue() : 0;

        boolean cambioNombre = !nuevoNombre.equals(campoEditar.obtenerNombre());
        boolean cambioTipo = nuevoTipo != campoEditar.obtenerTipo();
        boolean cambioLongitud =
                !cambioTipo
                        && nuevoTipo == TipoCampo.TEXTO
                        && nuevaLongitud != campoEditar.obtenerLongitudMaxima();

        if (!cambioNombre && !cambioTipo && !cambioLongitud) {
            dispose();
            return;
        }

        try {
            Controlador controlador = padre.obtenerControlador();
            int idCampo = campoEditar.obtenerId();

            if (cambioTipo) {
                controlador.cambiarTipoCampo(idCampo, nuevoTipo, nuevaLongitud);
            } else if (cambioLongitud) {
                controlador.reducirLongitudCampo(idCampo, nuevaLongitud);
            }

            if (cambioNombre) {
                controlador.renombrarCampo(idCampo, nuevoNombre);
            }

            MensajesUI.info(padre, "Campo modificado correctamente");
            dispose();
            padre.actualizarTablaCampos();
            padre.actualizarEstadoPestanias();
            padre.actualizarTituloApp();
        } catch (IllegalArgumentException | IllegalStateException ex) {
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
        tituloCampoNuevoDialogPanel = new javax.swing.JPanel();
        tituloCampoNuevoLbl = new javax.swing.JLabel();
        formCampoNuevoPanel = new javax.swing.JPanel();
        nombreCampoPanel = new javax.swing.JPanel();
        campoNuevoNombreLbl = new javax.swing.JLabel();
        nombreCampoInput = new javax.swing.JTextField();
        filler1 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 12),
                        new java.awt.Dimension(0, 12),
                        new java.awt.Dimension(0, 12));
        tipoCampoPanel = new javax.swing.JPanel();
        tipoCampoNuevoLbl = new javax.swing.JLabel();
        tipoCampoCombo = new javax.swing.JComboBox<>();
        filler4 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(10, 0),
                        new java.awt.Dimension(16, 0),
                        new java.awt.Dimension(16, 0));
        longitudCampoTextoLbl = new javax.swing.JLabel();
        longitudCampoSpinner = new javax.swing.JSpinner();
        filler2 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 12),
                        new java.awt.Dimension(0, 12),
                        new java.awt.Dimension(0, 12));
        chkCampoPanel = new javax.swing.JPanel();
        llavePrimariaCheckbox = new javax.swing.JCheckBox();
        filler5 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(16, 0),
                        new java.awt.Dimension(16, 0),
                        new java.awt.Dimension(16, 0));
        obligatorioCheckbox = new javax.swing.JCheckBox();
        filler6 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(16, 0),
                        new java.awt.Dimension(16, 0),
                        new java.awt.Dimension(16, 0));
        valorDefectoToggle = new javax.swing.JCheckBox();
        filler3 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 12),
                        new java.awt.Dimension(0, 12),
                        new java.awt.Dimension(0, 12));
        valorDefectoCamposPanel = new javax.swing.JPanel();
        valorDefectoLbl = new javax.swing.JLabel();
        valorDefectoField = new javax.swing.JTextField();
        fechaDefectoField = new javax.swing.JFormattedTextField();
        valorDefectoSpinner = new javax.swing.JSpinner();
        valorDefectoCheckbox = new javax.swing.JCheckBox();
        botonesCampoPanel = new javax.swing.JPanel();
        cancelarCampoNuevoBtn = new javax.swing.JButton();
        agregarCampoNuevoBtn = new javax.swing.JButton();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setFont(new java.awt.Font("SansSerif", 0, 10)); // NOI18N

        dialogPanelPadre.setBackground(PaletaColores.FONDO_SECUNDARIO.color());
        dialogPanelPadre.setLayout(new java.awt.BorderLayout());

        tituloCampoNuevoDialogPanel.setBackground(PaletaColores.FONDO_PRIMARIO.color());
        tituloCampoNuevoDialogPanel.setBorder(
                javax.swing.BorderFactory.createMatteBorder(
                        0, 0, 1, 0, PaletaColores.BORDE_SUTIL.color()));
        tituloCampoNuevoDialogPanel.setLayout(new java.awt.BorderLayout());

        tituloCampoNuevoLbl.setFont(new java.awt.Font("SansSerif", 1, 16)); // NOI18N
        tituloCampoNuevoLbl.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        tituloCampoNuevoLbl.setText("Campo Nuevo");
        tituloCampoNuevoLbl.setBorder(javax.swing.BorderFactory.createEmptyBorder(2, 5, 2, 0));
        tituloCampoNuevoDialogPanel.add(tituloCampoNuevoLbl, java.awt.BorderLayout.CENTER);

        dialogPanelPadre.add(tituloCampoNuevoDialogPanel, java.awt.BorderLayout.PAGE_START);

        formCampoNuevoPanel.setBorder(javax.swing.BorderFactory.createEmptyBorder(16, 20, 16, 20));
        formCampoNuevoPanel.setOpaque(false);
        formCampoNuevoPanel.setLayout(
                new javax.swing.BoxLayout(formCampoNuevoPanel, javax.swing.BoxLayout.Y_AXIS));

        nombreCampoPanel.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        nombreCampoPanel.setAlignmentX(0.0F);
        nombreCampoPanel.setOpaque(false);
        nombreCampoPanel.setLayout(
                new javax.swing.BoxLayout(nombreCampoPanel, javax.swing.BoxLayout.LINE_AXIS));

        campoNuevoNombreLbl.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        campoNuevoNombreLbl.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        campoNuevoNombreLbl.setText("Nombre:");
        campoNuevoNombreLbl.setMaximumSize(new java.awt.Dimension(145, 34));
        campoNuevoNombreLbl.setMinimumSize(new java.awt.Dimension(145, 34));
        campoNuevoNombreLbl.setPreferredSize(new java.awt.Dimension(145, 34));
        nombreCampoPanel.add(campoNuevoNombreLbl);

        nombreCampoInput.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        nombreCampoInput.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        nombreCampoInput.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        nombreCampoInput.setCaretColor(PaletaColores.TEXTO_PRIMARIO.color());
        nombreCampoInput.setMaximumSize(new java.awt.Dimension(2147483647, 34));
        nombreCampoInput.setMinimumSize(new java.awt.Dimension(100, 34));
        nombreCampoInput.setPreferredSize(new java.awt.Dimension(200, 34));
        nombreCampoPanel.add(nombreCampoInput);

        formCampoNuevoPanel.add(nombreCampoPanel);
        formCampoNuevoPanel.add(filler1);

        tipoCampoPanel.setAlignmentX(0.0F);
        tipoCampoPanel.setOpaque(false);
        tipoCampoPanel.setLayout(
                new javax.swing.BoxLayout(tipoCampoPanel, javax.swing.BoxLayout.LINE_AXIS));

        tipoCampoNuevoLbl.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        tipoCampoNuevoLbl.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        tipoCampoNuevoLbl.setText("Tipo:");
        tipoCampoNuevoLbl.setMaximumSize(new java.awt.Dimension(145, 34));
        tipoCampoNuevoLbl.setMinimumSize(new java.awt.Dimension(145, 34));
        tipoCampoNuevoLbl.setPreferredSize(new java.awt.Dimension(145, 34));
        tipoCampoPanel.add(tipoCampoNuevoLbl);

        tipoCampoCombo.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        tipoCampoCombo.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        tipoCampoCombo.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        tipoCampoCombo.setModel(modeloTipoCampo);
        tipoCampoCombo.setMaximumSize(new java.awt.Dimension(32767, 34));
        tipoCampoCombo.setMinimumSize(new java.awt.Dimension(80, 34));
        tipoCampoCombo.setPreferredSize(new java.awt.Dimension(120, 34));
        tipoCampoCombo.addItemListener(this::tipoCampoComboItemStateChanged);
        tipoCampoPanel.add(tipoCampoCombo);
        tipoCampoPanel.add(filler4);

        longitudCampoTextoLbl.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        longitudCampoTextoLbl.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        longitudCampoTextoLbl.setText("Longitud:");
        longitudCampoTextoLbl.setMaximumSize(new java.awt.Dimension(80, 34));
        longitudCampoTextoLbl.setMinimumSize(new java.awt.Dimension(80, 34));
        longitudCampoTextoLbl.setPreferredSize(new java.awt.Dimension(80, 34));
        tipoCampoPanel.add(longitudCampoTextoLbl);

        longitudCampoSpinner.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        longitudCampoSpinner.setModel(new javax.swing.SpinnerNumberModel(1, 1, null, 1));
        longitudCampoSpinner.setMaximumSize(new java.awt.Dimension(32767, 34));
        longitudCampoSpinner.setMinimumSize(new java.awt.Dimension(80, 34));
        longitudCampoSpinner.setOpaque(true);
        longitudCampoSpinner.setPreferredSize(new java.awt.Dimension(120, 34));
        tipoCampoPanel.add(longitudCampoSpinner);

        formCampoNuevoPanel.add(tipoCampoPanel);
        formCampoNuevoPanel.add(filler2);

        chkCampoPanel.setAlignmentX(0.0F);
        chkCampoPanel.setOpaque(false);
        chkCampoPanel.setLayout(
                new javax.swing.BoxLayout(chkCampoPanel, javax.swing.BoxLayout.LINE_AXIS));

        llavePrimariaCheckbox.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        llavePrimariaCheckbox.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        llavePrimariaCheckbox.setText("Llave Primaria");
        llavePrimariaCheckbox.setFocusPainted(false);
        llavePrimariaCheckbox.addChangeListener(this::llavePrimariaCheckboxStateChanged);
        chkCampoPanel.add(llavePrimariaCheckbox);
        chkCampoPanel.add(filler5);

        obligatorioCheckbox.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        obligatorioCheckbox.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        obligatorioCheckbox.setText("Obligatorio");
        obligatorioCheckbox.setFocusPainted(false);
        chkCampoPanel.add(obligatorioCheckbox);
        chkCampoPanel.add(filler6);

        valorDefectoToggle.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        valorDefectoToggle.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        valorDefectoToggle.setText("Valor por defecto");
        valorDefectoToggle.setFocusPainted(false);
        valorDefectoToggle.addItemListener(this::valorDefectoToggleItemStateChanged);
        chkCampoPanel.add(valorDefectoToggle);

        formCampoNuevoPanel.add(chkCampoPanel);
        formCampoNuevoPanel.add(filler3);

        valorDefectoCamposPanel.setAlignmentX(0.0F);
        valorDefectoCamposPanel.setOpaque(false);
        valorDefectoCamposPanel.setLayout(
                new javax.swing.BoxLayout(
                        valorDefectoCamposPanel, javax.swing.BoxLayout.LINE_AXIS));

        valorDefectoLbl.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        valorDefectoLbl.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        valorDefectoLbl.setText("Valor por defecto:");
        valorDefectoLbl.setMaximumSize(new java.awt.Dimension(145, 34));
        valorDefectoLbl.setMinimumSize(new java.awt.Dimension(145, 34));
        valorDefectoLbl.setPreferredSize(new java.awt.Dimension(145, 34));
        valorDefectoCamposPanel.add(valorDefectoLbl);

        valorDefectoField.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        valorDefectoField.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        valorDefectoField.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        valorDefectoField.setCaretColor(PaletaColores.TEXTO_PRIMARIO.color());
        valorDefectoField.setMaximumSize(new java.awt.Dimension(2147483647, 34));
        valorDefectoField.setMinimumSize(new java.awt.Dimension(100, 34));
        valorDefectoField.setPreferredSize(new java.awt.Dimension(200, 34));
        valorDefectoCamposPanel.add(valorDefectoField);

        fechaDefectoField.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        fechaDefectoField.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        try {
            fechaDefectoField.setFormatterFactory(
                    new javax.swing.text.DefaultFormatterFactory(
                            new javax.swing.text.MaskFormatter("####-##-##")));
        } catch (java.text.ParseException ex) {
            ex.printStackTrace();
        }
        fechaDefectoField.setToolTipText("Formato:  YYYY-MM-DD");
        fechaDefectoField.setCaretColor(PaletaColores.TEXTO_PRIMARIO.color());
        fechaDefectoField.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        fechaDefectoField.setMaximumSize(new java.awt.Dimension(2147483647, 34));
        fechaDefectoField.setMinimumSize(new java.awt.Dimension(100, 34));
        fechaDefectoField.setPreferredSize(new java.awt.Dimension(200, 34));
        fechaDefectoField.addFocusListener(
                new java.awt.event.FocusAdapter() {
                    public void focusGained(java.awt.event.FocusEvent evt) {
                        fechaDefectoFieldFocusGained(evt);
                    }
                });
        valorDefectoCamposPanel.add(fechaDefectoField);

        valorDefectoSpinner.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        valorDefectoSpinner.setMaximumSize(new java.awt.Dimension(32767, 34));
        valorDefectoSpinner.setMinimumSize(new java.awt.Dimension(80, 34));
        valorDefectoSpinner.setPreferredSize(new java.awt.Dimension(90, 34));
        valorDefectoCamposPanel.add(valorDefectoSpinner);

        valorDefectoCheckbox.setFont(new java.awt.Font("SansSerif", 0, 13)); // NOI18N
        valorDefectoCheckbox.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        valorDefectoCheckbox.setText("True");
        valorDefectoCheckbox.setFocusPainted(false);
        valorDefectoCamposPanel.add(valorDefectoCheckbox);

        formCampoNuevoPanel.add(valorDefectoCamposPanel);

        dialogPanelPadre.add(formCampoNuevoPanel, java.awt.BorderLayout.CENTER);

        botonesCampoPanel.setBackground(PaletaColores.FONDO_PRIMARIO.color());
        botonesCampoPanel.setBorder(
                javax.swing.BorderFactory.createMatteBorder(
                        1, 0, 0, 0, PaletaColores.BORDE_SUTIL.color()));
        botonesCampoPanel.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 10, 12));

        cancelarCampoNuevoBtn.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        cancelarCampoNuevoBtn.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        cancelarCampoNuevoBtn.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        cancelarCampoNuevoBtn.setText("Cancelar");
        cancelarCampoNuevoBtn.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 15, 5, 15));
        cancelarCampoNuevoBtn.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        cancelarCampoNuevoBtn.setFocusPainted(false);
        cancelarCampoNuevoBtn.setPreferredSize(new java.awt.Dimension(110, 34));
        cancelarCampoNuevoBtn.addActionListener(this::cancelarCampoNuevoBtnActionPerformed);
        botonesCampoPanel.add(cancelarCampoNuevoBtn);

        agregarCampoNuevoBtn.setBackground(PaletaColores.ACENTO_PRIMARIO.color());
        agregarCampoNuevoBtn.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        agregarCampoNuevoBtn.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        agregarCampoNuevoBtn.setText("Agregar");
        agregarCampoNuevoBtn.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 15, 5, 15));
        agregarCampoNuevoBtn.setCursor(new java.awt.Cursor(java.awt.Cursor.HAND_CURSOR));
        agregarCampoNuevoBtn.setFocusPainted(false);
        agregarCampoNuevoBtn.setPreferredSize(new java.awt.Dimension(110, 34));
        agregarCampoNuevoBtn.addActionListener(this::agregarCampoNuevoBtnActionPerformed);
        botonesCampoPanel.add(agregarCampoNuevoBtn);

        dialogPanelPadre.add(botonesCampoPanel, java.awt.BorderLayout.PAGE_END);

        getContentPane().add(dialogPanelPadre, java.awt.BorderLayout.CENTER);

        pack();
    } // </editor-fold>//GEN-END:initComponents

    private void fechaDefectoFieldFocusGained(
            java.awt.event.FocusEvent evt) { // GEN-FIRST:event_fechaDefectoFieldFocusGained
        fechaDefectoField.setCaretPosition(0);
    } // GEN-LAST:event_fechaDefectoFieldFocusGained

    private void tipoCampoComboItemStateChanged(
            java.awt.event.ItemEvent evt) { // GEN-FIRST:event_tipoCampoComboItemStateChanged
        alternarComponentesPorTipoCampo();
    } // GEN-LAST:event_tipoCampoComboItemStateChanged

    private void llavePrimariaCheckboxStateChanged(
            javax.swing.event.ChangeEvent
                    evt) { // GEN-FIRST:event_llavePrimariaCheckboxStateChanged
        obligatorioCheckbox.setEnabled(!llavePrimariaCheckbox.isSelected());
        obligatorioCheckbox.setSelected(llavePrimariaCheckbox.isSelected());
    } // GEN-LAST:event_llavePrimariaCheckboxStateChanged

    private void valorDefectoToggleItemStateChanged(
            java.awt.event.ItemEvent evt) { // GEN-FIRST:event_valorDefectoToggleItemStateChanged
        boolean activo = valorDefectoToggle.isSelected();

        valorDefectoCamposPanel.setVisible(activo);

        valorDefectoField.setEnabled(activo);
        fechaDefectoField.setEnabled(activo);
        valorDefectoSpinner.setEnabled(activo);
        valorDefectoCheckbox.setEnabled(activo);

        if (activo) {
            alternarComponentesPorTipoCampo();
        }
    } // GEN-LAST:event_valorDefectoToggleItemStateChanged

    private void agregarCampoNuevoBtnActionPerformed(
            java.awt.event.ActionEvent evt) { // GEN-FIRST:event_agregarCampoNuevoBtnActionPerformed
        if (esModificacion()) {
            guardarModificacionDeCampo();
        } else {
            crearCampo();
        }
    } // GEN-LAST:event_agregarCampoNuevoBtnActionPerformed

    private void cancelarCampoNuevoBtnActionPerformed(
            java.awt.event.ActionEvent
                    evt) { // GEN-FIRST:event_cancelarCampoNuevoBtnActionPerformed
        resetearFormulario();
        dispose();
    } // GEN-LAST:event_cancelarCampoNuevoBtnActionPerformed

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton agregarCampoNuevoBtn;
    private javax.swing.JPanel botonesCampoPanel;
    private javax.swing.JLabel campoNuevoNombreLbl;
    private javax.swing.JButton cancelarCampoNuevoBtn;
    private javax.swing.JPanel chkCampoPanel;
    private javax.swing.JPanel dialogPanelPadre;
    private javax.swing.JFormattedTextField fechaDefectoField;
    private javax.swing.Box.Filler filler1;
    private javax.swing.Box.Filler filler2;
    private javax.swing.Box.Filler filler3;
    private javax.swing.Box.Filler filler4;
    private javax.swing.Box.Filler filler5;
    private javax.swing.Box.Filler filler6;
    private javax.swing.JPanel formCampoNuevoPanel;
    private javax.swing.JCheckBox llavePrimariaCheckbox;
    private javax.swing.JSpinner longitudCampoSpinner;
    private javax.swing.JLabel longitudCampoTextoLbl;
    private javax.swing.JTextField nombreCampoInput;
    private javax.swing.JPanel nombreCampoPanel;
    private javax.swing.JCheckBox obligatorioCheckbox;
    private javax.swing.JComboBox<String> tipoCampoCombo;
    private javax.swing.JLabel tipoCampoNuevoLbl;
    private javax.swing.JPanel tipoCampoPanel;
    private javax.swing.JPanel tituloCampoNuevoDialogPanel;
    private javax.swing.JLabel tituloCampoNuevoLbl;
    private javax.swing.JPanel valorDefectoCamposPanel;
    private javax.swing.JCheckBox valorDefectoCheckbox;
    private javax.swing.JTextField valorDefectoField;
    private javax.swing.JLabel valorDefectoLbl;
    private javax.swing.JSpinner valorDefectoSpinner;
    private javax.swing.JCheckBox valorDefectoToggle;
    // End of variables declaration//GEN-END:variables
}
