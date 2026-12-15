package com.minidbms.gui.dialogos;

import com.minidbms.arbolb.ArbolB;
import com.minidbms.arbolb.NodoB;
import com.minidbms.availlist.Hueco;
import com.minidbms.controlador.Controlador;
import com.minidbms.gui.VentanaPrincipal;
import com.minidbms.gui.utilidad.MensajesUI;
import com.minidbms.gui.utilidad.PaletaColores;
import java.awt.Font;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JDialog;
import javax.swing.table.DefaultTableModel;

public class VisualizacionDialogo extends JDialog {

    private final VentanaPrincipal padre;
    private final Controlador controlador;

    DefaultTableModel modeloAvail =
            new DefaultTableModel(
                    new String[] {"Orden", "Posición", "Tamaño en bytes", "Anterior", "Siguiente"},
                    0) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    public VisualizacionDialogo(VentanaPrincipal padre, Controlador controlador) {
        super(padre, false);
        initComponents();
        setTitle("Métricas y Visualización");
        this.padre = padre;
        this.controlador = controlador;

        tablaAvail.setModel(modeloAvail);
        tablaAvail.getTableHeader().setReorderingAllowed(false);
        txtArbolVisual.setEditable(false);
        txtArbolVisual.setBackground(PaletaColores.FONDO_SECUNDARIO.color());
        txtArbolVisual.setFont(new Font("Monospaced", Font.PLAIN, 14));
    }

    public void actualizar() {
        modeloAvail.setRowCount(0);

        try {
            List<Hueco> huecos = controlador.obtenerHuecosAvailList();
            String inicio = huecos.isEmpty() ? "NULO" : String.valueOf(huecos.getFirst().offset());
            lblInicioAvail.setText("Inicio Avail List: " + inicio);
            lblHuecosLibres.setText("Huecos Libres: " + huecos.size());

            for (int i = 0; i < huecos.size(); i++) {
                Hueco hueco = huecos.get(i);
                modeloAvail.addRow(
                        new Object[] {
                            i + 1,
                            hueco.offset(),
                            hueco.tamanio(),
                            hueco.anterior() == Hueco.NULO ? "NULO" : hueco.anterior(),
                            hueco.siguiente() == Hueco.NULO ? "NULO" : hueco.siguiente()
                        });
            }
        } catch (IOException ex) {
            MensajesUI.error(
                    padre, "Error al cargar la visualización del Avail List: " + ex.getMessage());
        }
        actualizarMetricas();
        actualizarArbol();
    }

    private void actualizarMetricas() {
        if (!controlador.hayArchivoAbierto()) {
            return;
        }

        Controlador.MetricaOperacion metrica = controlador.obtenerUltimaMetrica();

        if (metrica != null) {
            lblOperacion.setText("Última operación: " + metrica.operacion());
            lblEjecucion.setText("Tiempo: " + String.format("%.2f", metrica.tiempoMs()) + "ms");
            lblLeidos.setText("Registros leidos: " + metrica.registrosLeidosEnDisco());
            lblVisitados.setText("Nodos visitados: " + metrica.nodosVisitados());
            lblResultados.setText("Resultados: " + metrica.resultadosEncontrados());
        }
    }

    private void actualizarArbol() {
        if (!controlador.hayArchivoAbierto()) {
            lblMetricaArbol.setText("Arbol B: (Sin archivo abierto)");
            txtArbolVisual.setText("");
            return;
        }

        int campoId = controlador.obtenerUltimoCampoIndiceBuscado();
        ArbolB arbol = (campoId != -1) ? controlador.obtenerArbolPorCampo(campoId) : null;
        if (arbol == null) {
            campoId = controlador.obtenerMetadata().obtenerLlavePrimariaId();
            arbol = controlador.obtenerArbolPrimario();
        }

        if (arbol == null) {
            lblMetricaArbol.setText("Arbol B: (No hay índice disponible)");
            txtArbolVisual.setText("Defina una llave primaria o índice para generar el Árbol B.");
            return;
        }

        String nombreCampo =
                controlador.obtenerMetadata().buscarCampoPorId(campoId).obtenerNombre();

        if (arbol.obtenerRaiz() == null) {
            lblMetricaArbol.setText(
                    "Arbol B ["
                            + nombreCampo
                            + "]: (Grado: "
                            + arbol.obtenerGrado()
                            + " | Llaves: 0)");
            txtArbolVisual.setText("El árbol está vacío.");
            return;
        }

        int totalClaves = arbol.obtenerTodasLasClaves().size();
        lblMetricaArbol.setText(
                "Arbol B ["
                        + nombreCampo
                        + "]: (Grado: "
                        + arbol.obtenerGrado()
                        + " | Llaves: "
                        + totalClaves
                        + ")");

        txtArbolVisual.setText(escribirPorNiveles(arbol.obtenerRaiz()));
        txtArbolVisual.setCaretPosition(0);
    }

    private String escribirPorNiveles(NodoB raiz) {
        String str = "";
        List<NodoB> nivelActual = new ArrayList<>();
        nivelActual.add(raiz);
        int nivel = 0;

        while (!nivelActual.isEmpty()) {
            str += "Nivel " + nivel + ": ";
            List<NodoB> siguienteNivel = new ArrayList<>();

            for (int i = 0; i < nivelActual.size(); i++) {
                NodoB nodo = nivelActual.get(i);
                str += nodo.toString() + " ";

                if (!nodo.esHoja()) {
                    for (int j = 0; j <= nodo.obtenerCantidadLlaves(); j++) {
                        NodoB hijo = nodo.obtenerHijos()[j];
                        if (hijo != null) {
                            siguienteNivel.add(hijo);
                        }
                    }
                }
            }

            str += "\n";
            nivelActual = siguienteNivel;
            nivel++;
        }

        return str;
    }

    /**
     * This method is called from within the constructor to initialize the form. WARNING: Do NOT
     * modify this code. The content of this method is always regenerated by the Form Editor.
     */
    @SuppressWarnings("unchecked")
    // <editor-fold defaultstate="collapsed" desc="Generated Code">//GEN-BEGIN:initComponents
    private void initComponents() {

        panelPadre = new javax.swing.JPanel();
        tabsInspeccion = new javax.swing.JTabbedPane();
        panelMetricasYComparacion = new javax.swing.JPanel();
        lblOperacion = new javax.swing.JLabel();
        panelResultadosMetrica = new javax.swing.JPanel();
        lblEjecucion = new javax.swing.JLabel();
        filler1 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(32767, 10));
        lblLeidos = new javax.swing.JLabel();
        filler2 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(32767, 10));
        lblVisitados = new javax.swing.JLabel();
        filler3 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(32767, 10));
        lblResultados = new javax.swing.JLabel();
        panelArbolVisualizador = new javax.swing.JPanel();
        scrollArbolVisual = new javax.swing.JScrollPane();
        txtArbolVisual = new javax.swing.JTextArea();
        lblMetricaArbol = new javax.swing.JLabel();
        panelAvailVisualizador = new javax.swing.JPanel();
        panelDatosAvail = new javax.swing.JPanel();
        lblInicioAvail = new javax.swing.JLabel();
        lblHuecosLibres = new javax.swing.JLabel();
        scrollAvail = new javax.swing.JScrollPane();
        tablaAvail = new javax.swing.JTable();
        panelMapaArchivo = new javax.swing.JPanel();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setBackground(PaletaColores.FONDO_PRIMARIO.color());

        panelPadre.setBackground(PaletaColores.FONDO_SECUNDARIO.color());
        panelPadre.setLayout(new java.awt.BorderLayout());

        tabsInspeccion.setBackground(PaletaColores.FONDO_SECUNDARIO.color());
        tabsInspeccion.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        tabsInspeccion.setTabPlacement(javax.swing.JTabbedPane.LEFT);
        tabsInspeccion.setFont(new java.awt.Font("SansSerif", 1, 14)); // NOI18N

        panelMetricasYComparacion.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        panelMetricasYComparacion.setOpaque(false);
        panelMetricasYComparacion.setLayout(new java.awt.BorderLayout());

        lblOperacion.setFont(new java.awt.Font("SansSerif", 1, 14)); // NOI18N
        lblOperacion.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        lblOperacion.setText("Última operación:");
        lblOperacion.setBorder(javax.swing.BorderFactory.createEmptyBorder(15, 10, 15, 10));
        panelMetricasYComparacion.add(lblOperacion, java.awt.BorderLayout.NORTH);

        panelResultadosMetrica.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        panelResultadosMetrica.setBorder(
                javax.swing.BorderFactory.createEmptyBorder(10, 15, 10, 15));
        panelResultadosMetrica.setLayout(
                new javax.swing.BoxLayout(panelResultadosMetrica, javax.swing.BoxLayout.Y_AXIS));

        lblEjecucion.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblEjecucion.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblEjecucion.setText("Tiempo de ejecución:");
        panelResultadosMetrica.add(lblEjecucion);
        panelResultadosMetrica.add(filler1);

        lblLeidos.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblLeidos.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblLeidos.setText("Registros leídos:");
        panelResultadosMetrica.add(lblLeidos);
        panelResultadosMetrica.add(filler2);

        lblVisitados.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblVisitados.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblVisitados.setText("Nodos visitados:");
        panelResultadosMetrica.add(lblVisitados);
        panelResultadosMetrica.add(filler3);

        lblResultados.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblResultados.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblResultados.setText("Resultados:");
        panelResultadosMetrica.add(lblResultados);

        panelMetricasYComparacion.add(panelResultadosMetrica, java.awt.BorderLayout.CENTER);

        tabsInspeccion.addTab("Métricas y Comparación", panelMetricasYComparacion);

        panelArbolVisualizador.setOpaque(false);
        panelArbolVisualizador.setLayout(new java.awt.BorderLayout());

        txtArbolVisual.setColumns(20);
        txtArbolVisual.setRows(5);
        txtArbolVisual.setWrapStyleWord(true);
        scrollArbolVisual.setViewportView(txtArbolVisual);

        panelArbolVisualizador.add(scrollArbolVisual, java.awt.BorderLayout.CENTER);

        lblMetricaArbol.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblMetricaArbol.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblMetricaArbol.setText("Arbol B: (Grado: | Llaves: )");
        lblMetricaArbol.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 15, 10, 15));
        panelArbolVisualizador.add(lblMetricaArbol, java.awt.BorderLayout.PAGE_START);

        tabsInspeccion.addTab("Visualizar Árbol B", panelArbolVisualizador);

        panelAvailVisualizador.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        panelAvailVisualizador.setBorder(
                javax.swing.BorderFactory.createMatteBorder(
                        0, 1, 0, 0, PaletaColores.BORDE_SUTIL.color()));
        panelAvailVisualizador.setLayout(new java.awt.BorderLayout());

        panelDatosAvail.setOpaque(false);
        panelDatosAvail.setPreferredSize(new java.awt.Dimension(280, 30));
        panelDatosAvail.setLayout(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 12, 5));

        lblInicioAvail.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblInicioAvail.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblInicioAvail.setText("Inicio Avail List:");
        lblInicioAvail.setPreferredSize(new java.awt.Dimension(200, 18));
        panelDatosAvail.add(lblInicioAvail);

        lblHuecosLibres.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblHuecosLibres.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblHuecosLibres.setText("Huecos Libres:");
        lblHuecosLibres.setPreferredSize(new java.awt.Dimension(150, 18));
        panelDatosAvail.add(lblHuecosLibres);

        panelAvailVisualizador.add(panelDatosAvail, java.awt.BorderLayout.PAGE_START);

        tablaAvail.setModel(
                new javax.swing.table.DefaultTableModel(
                        new Object[][] {
                            {null, null, null, null},
                            {null, null, null, null},
                            {null, null, null, null},
                            {null, null, null, null}
                        },
                        new String[] {"Title 1", "Title 2", "Title 3", "Title 4"}));
        scrollAvail.setViewportView(tablaAvail);

        panelAvailVisualizador.add(scrollAvail, java.awt.BorderLayout.CENTER);

        tabsInspeccion.addTab("Visualizar Avail List", panelAvailVisualizador);

        javax.swing.GroupLayout panelMapaArchivoLayout =
                new javax.swing.GroupLayout(panelMapaArchivo);
        panelMapaArchivo.setLayout(panelMapaArchivoLayout);
        panelMapaArchivoLayout.setHorizontalGroup(
                panelMapaArchivoLayout
                        .createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addGap(0, 778, Short.MAX_VALUE));
        panelMapaArchivoLayout.setVerticalGroup(
                panelMapaArchivoLayout
                        .createParallelGroup(javax.swing.GroupLayout.Alignment.LEADING)
                        .addGap(0, 459, Short.MAX_VALUE));

        tabsInspeccion.addTab("Mapa del Archivo", panelMapaArchivo);

        panelPadre.add(tabsInspeccion, java.awt.BorderLayout.CENTER);

        getContentPane().add(panelPadre, java.awt.BorderLayout.PAGE_START);

        pack();
    } // </editor-fold>//GEN-END:initComponents

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.Box.Filler filler1;
    private javax.swing.Box.Filler filler2;
    private javax.swing.Box.Filler filler3;
    private javax.swing.JLabel lblEjecucion;
    private javax.swing.JLabel lblHuecosLibres;
    private javax.swing.JLabel lblInicioAvail;
    private javax.swing.JLabel lblLeidos;
    private javax.swing.JLabel lblMetricaArbol;
    private javax.swing.JLabel lblOperacion;
    private javax.swing.JLabel lblResultados;
    private javax.swing.JLabel lblVisitados;
    private javax.swing.JPanel panelArbolVisualizador;
    private javax.swing.JPanel panelAvailVisualizador;
    private javax.swing.JPanel panelDatosAvail;
    private javax.swing.JPanel panelMapaArchivo;
    private javax.swing.JPanel panelMetricasYComparacion;
    private javax.swing.JPanel panelPadre;
    private javax.swing.JPanel panelResultadosMetrica;
    private javax.swing.JScrollPane scrollArbolVisual;
    private javax.swing.JScrollPane scrollAvail;
    private javax.swing.JTable tablaAvail;
    private javax.swing.JTabbedPane tabsInspeccion;
    private javax.swing.JTextArea txtArbolVisual;
    // End of variables declaration//GEN-END:variables
}
