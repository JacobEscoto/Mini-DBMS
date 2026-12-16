package com.minidbms.gui.dialogos;

import com.minidbms.almacen.ArchivoDatos.MapaBloque;
import com.minidbms.arbolb.ArbolB;
import com.minidbms.arbolb.NodoB;
import com.minidbms.availlist.Hueco;
import com.minidbms.controlador.Controlador;
import com.minidbms.excepcion.RegistroInvalidoException;
import com.minidbms.gui.VentanaPrincipal;
import com.minidbms.gui.utilidad.MensajesUI;
import com.minidbms.gui.utilidad.PaletaColores;
import com.minidbms.modelo.Campo;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.swing.JDialog;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.BadLocationException;

public class VisualizacionDialogo extends JDialog {

    private final VentanaPrincipal padre;
    private final Controlador controlador;

    private NodoB raizVisual;
    private final Set<NodoB> nodosExpandidos = new HashSet<>();
    private final List<NodoB> nodosVisibles = new ArrayList<>();

    DefaultTableModel modeloAvail =
            new DefaultTableModel(
                    new String[] {"Orden", "Posición", "Tamaño en bytes", "Anterior", "Siguiente"},
                    0) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };

    private final DefaultTableModel modeloComparacion =
            new DefaultTableModel(new String[] {"Metrica", "Con indice", "Sin indice"}, 0) {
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

        comparacionTabla.setModel(modeloComparacion);
        comparacionTabla.getTableHeader().setReorderingAllowed(false);

        txtValor.setColumns(12);
        actualizarCamposIndexados();

        txtMapa.setEditable(false);
        txtMapa.setLineWrap(true);
        txtMapa.setWrapStyleWord(true);

        txtArbolVisual.setLineWrap(false);
        txtArbolVisual.addMouseListener(
                new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent evt) {
                        expandirNodo(evt);
                    }
                });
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
        actualizarCamposIndexados();
        if (tabsInspeccion.getSelectedComponent() == panelMapaArchivo) {
            actualizarMapaDeArchivo();
        }
        modeloComparacion.setRowCount(0);
    }

    private void actualizarMetricas() {
        if (!controlador.hayArchivoAbierto()) {
            return;
        }

        Controlador.MetricaOperacion metrica = controlador.obtenerUltimaMetrica();

        if (metrica != null) {
            lblOperacion1.setText("Última operación: " + metrica.operacion());
            lblEjecucion.setText(
                    "Tiempo de ejecución: " + String.format("%.2f", metrica.tiempoMs()) + " ms");
            lblLeidos.setText("Registros leídos: " + metrica.registrosLeidosEnDisco());
            lblVisitados.setText("Nodos visitados: " + metrica.nodosVisitados());
            lblResultados.setText("Resultados: " + metrica.resultadosEncontrados());
        } else {
            lblOperacion1.setText("Última operación: (Ninguna)");
            lblEjecucion.setText("Tiempo de ejecución: -");
            lblLeidos.setText("Registros leídos: -");
            lblVisitados.setText("Nodos visitados: -");
            lblResultados.setText("Resultados: -");
        }

        try {
            long tamanioTotal = controlador.obtenerTamanioArchivoDatos();
            int activos = controlador.obtenerMetadata().obtenerRegistrosActivos();
            int cantHuecos = modeloAvail.getRowCount();
            long bytesLibres = controlador.obtenerMetadata().obtenerBytesLibres();
            double fragmentacion = (tamanioTotal > 0) ? (bytesLibres * 100.0) / tamanioTotal : 0.0;

            lblEstadoActual.setText("Estado actual del archivo:");
            lblTamanioArchivo.setText("Tamaño total: " + tamanioTotal + " bytes");
            lblRegistrosActivos.setText("Registros activos: " + activos);
            lblCantHuecos.setText("Cantidad de Huecos: " + cantHuecos);
            lblBytesLibres.setText("Bytes Libres: " + bytesLibres + " bytes");
            lblFragmentacion.setText(
                    "Fragmentación: " + String.format("%.2f", fragmentacion) + "%");
            lblPoliticaActual.setText(
                    "Política Actual: "
                            + controlador.obtenerMetadata().obtenerPoliticaReutilizacion());
        } catch (IOException ex) {
            MensajesUI.error(padre, "Error al cargar las métricas del archivo: " + ex.getMessage());
        }
    }

    private void actualizarArbol() {

        raizVisual = null;
        nodosExpandidos.clear();
        nodosVisibles.clear();

        if (!controlador.hayArchivoAbierto()) {
            lblMetricaArbol.setText("Árbol B: Sin archivo abierto");
            txtArbolVisual.setText("");
            return;
        }
        int campoId = controlador.obtenerUltimoCampoIndiceBuscado();
        ArbolB arbol = campoId != -1 ? controlador.obtenerArbolPorCampo(campoId) : null;

        if (arbol == null) {
            campoId = controlador.obtenerMetadata().obtenerLlavePrimariaId();
            arbol = controlador.obtenerArbolPrimario();
        }
        if (arbol == null) {
            lblMetricaArbol.setText("Árbol B: Sin índice");
            txtArbolVisual.setText("");
            return;
        }

        String nombreCampo =
                controlador.obtenerMetadata().buscarCampoPorId(campoId).obtenerNombre();

        lblMetricaArbol.setText(
                "Árbol B [" + nombreCampo + "]" + " | Grado: " + arbol.obtenerGrado());
        raizVisual = arbol.obtenerRaiz();

        if (raizVisual == null) {
            txtArbolVisual.setText("El árbol está vacío.");
            return;
        }

        nodosExpandidos.add(raizVisual);
        dibujarArbol();
        txtArbolVisual.setCaretPosition(0);
    }

    private String escribirNodo(NodoB nodo, int nivel) {

        if (nodo == null) {
            return "";
        }

        nodosVisibles.add(nodo);

        String str = "    ".repeat(nivel);

        if (nodo.esHoja()) {
            str += "    ";
        } else if (nodosExpandidos.contains(nodo)) {
            str += "[-] ";
        } else {
            str += "[+] ";
        }

        str += nodo.toString().replace('\n', ' ').replace('\r', ' ');
        str += "\n";

        if (!nodo.esHoja() && nodosExpandidos.contains(nodo)) {

            for (int i = 0; i <= nodo.obtenerCantidadLlaves(); i++) {

                str += escribirNodo(nodo.obtenerHijos()[i], nivel + 1);
            }
        }

        return str;
    }

    private void dibujarArbol() {
        nodosVisibles.clear();
        String str = escribirNodo(raizVisual, 0);
        txtArbolVisual.setText(str);
    }

    private void expandirNodo(MouseEvent evt) {
        if (evt.getClickCount() != 2) {
            return;
        }
        try {
            int posicion = txtArbolVisual.viewToModel2D(evt.getPoint());
            int linea = txtArbolVisual.getLineOfOffset(posicion);
            if (linea < 0 || linea >= nodosVisibles.size()) {
                return;
            }
            NodoB nodo = nodosVisibles.get(linea);
            if (nodo.esHoja()) {
                return;
            }
            if (nodosExpandidos.contains(nodo)) {
                nodosExpandidos.remove(nodo);
            } else {
                nodosExpandidos.add(nodo);
            }
            dibujarArbol();
            txtArbolVisual.setCaretPosition(txtArbolVisual.getLineStartOffset(linea));
        } catch (BadLocationException ex) {
            MensajesUI.error(padre, ex.getMessage());
        }
    }

    private void actualizarCamposIndexados() {
        cmbIndexados.removeAllItems();

        if (!controlador.hayArchivoAbierto()) {
            btnComparar.setEnabled(false);
            return;
        }

        for (Campo campo : controlador.listarCampos()) {
            if (controlador.tieneIndice(campo.obtenerId())) {
                cmbIndexados.addItem(campo.obtenerNombre());
            }
        }
        btnComparar.setEnabled(cmbIndexados.getItemCount() > 0);
    }

    private void compararBusquedas() {
        if (!controlador.hayArchivoAbierto()) {
            return;
        }
        String nombreCampo = (String) cmbIndexados.getSelectedItem();
        String valor = txtValor.getText().trim();

        if (nombreCampo == null) {
            MensajesUI.error(padre, "Seleccionar un campo indexado");
            return;
        }

        if (valor.isEmpty()) {
            MensajesUI.error(padre, "Introducir un valor para buscar");
            return;
        }

        Campo campo = controlador.obtenerMetadata().buscarCampoPorNombre(nombreCampo);

        try {
            Controlador.MetricaOperacion[] metricas =
                    controlador.compararBusquedaIndiceVsSecuencial(campo.obtenerId(), valor);

            Controlador.MetricaOperacion conIndice = metricas[0];
            Controlador.MetricaOperacion sinIndice = metricas[1];

            modeloComparacion.setRowCount(0);

            modeloComparacion.addRow(
                    new Object[] {
                        "Tiempo de ejecucion",
                        String.format("%.2f ms", conIndice.tiempoMs()),
                        String.format("%.2f ms", sinIndice.tiempoMs())
                    });

            modeloComparacion.addRow(
                    new Object[] {
                        "Registros leidos",
                        conIndice.registrosLeidosEnDisco(),
                        sinIndice.registrosLeidosEnDisco()
                    });

            modeloComparacion.addRow(
                    new Object[] {
                        "Nodos visitados", conIndice.nodosVisitados(), sinIndice.nodosVisitados()
                    });

            modeloComparacion.addRow(
                    new Object[] {
                        "Resultados encontados",
                        conIndice.resultadosEncontrados(),
                        sinIndice.resultadosEncontrados()
                    });

            actualizarMetricas();
            actualizarArbol();
        } catch (IOException
                | RegistroInvalidoException
                | IllegalArgumentException
                | IllegalStateException ex) {
            MensajesUI.error(padre, "Error al comparar busquedas: " + ex.getMessage());
        }
    }

    private void actualizarMapaDeArchivo() {
        if (!controlador.hayArchivoAbierto()) {
            txtMapa.setText("");
            return;
        }

        try {
            int limite = 200;
            List<MapaBloque> bloques = controlador.obtenerMapaArchivo(limite);

            String str = new String();

            for (MapaBloque bloque : bloques) {
                str +=
                        "["
                                + bloque.label()
                                + " | Offset: "
                                + bloque.offset()
                                + " | "
                                + bloque.tamanio()
                                + "B]";
            }

            if (!bloques.isEmpty()) {
                MapaBloque ultimo = bloques.getLast();

                if (ultimo.offset() + ultimo.tamanio() < controlador.obtenerTamanioArchivoDatos()) {
                    str += "\n\n* Se muestra los primeros " + limite + " bloques del archivo";
                }
            }

            txtMapa.setText(str);
        } catch (IOException ex) {
            MensajesUI.error(padre, "Error al visualizar el mapa: " + ex.getMessage());
        }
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
        panelResultadosMetrica = new javax.swing.JPanel();
        lblOperacion1 = new javax.swing.JLabel();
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
        lblEstadoActual = new javax.swing.JLabel();
        lblTamanioArchivo = new javax.swing.JLabel();
        filler4 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(32767, 10));
        lblRegistrosActivos = new javax.swing.JLabel();
        filler5 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(32767, 10));
        lblCantHuecos = new javax.swing.JLabel();
        filler6 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(32767, 10));
        lblBytesLibres = new javax.swing.JLabel();
        filler7 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(32767, 10));
        lblFragmentacion = new javax.swing.JLabel();
        filler8 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(32767, 10));
        lblPoliticaActual = new javax.swing.JLabel();
        panelComparacion = new javax.swing.JPanel();
        lblCompararTitle = new javax.swing.JLabel();
        filler9 =
                new javax.swing.Box.Filler(
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(0, 10),
                        new java.awt.Dimension(32767, 10));
        panelOpcionesComparacion = new javax.swing.JPanel();
        lblCampoIndexado = new javax.swing.JLabel();
        cmbIndexados = new javax.swing.JComboBox<>();
        lblValor = new javax.swing.JLabel();
        txtValor = new javax.swing.JTextField();
        btnComparar = new javax.swing.JButton();
        jSeparator1 = new javax.swing.JSeparator();
        scrollComparacion = new javax.swing.JScrollPane();
        comparacionTabla = new javax.swing.JTable();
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
        lblMapa = new javax.swing.JLabel();
        scrollTxtMapa = new javax.swing.JScrollPane();
        txtMapa = new javax.swing.JTextArea();

        setDefaultCloseOperation(javax.swing.WindowConstants.DISPOSE_ON_CLOSE);
        setBackground(PaletaColores.FONDO_PRIMARIO.color());

        panelPadre.setBackground(PaletaColores.FONDO_SECUNDARIO.color());
        panelPadre.setLayout(new java.awt.BorderLayout());

        tabsInspeccion.setBackground(PaletaColores.FONDO_SECUNDARIO.color());
        tabsInspeccion.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        tabsInspeccion.setTabPlacement(javax.swing.JTabbedPane.LEFT);
        tabsInspeccion.setFont(new java.awt.Font("SansSerif", 1, 14)); // NOI18N
        tabsInspeccion.addChangeListener(this::tabsInspeccionStateChanged);

        panelMetricasYComparacion.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        panelMetricasYComparacion.setOpaque(false);
        panelMetricasYComparacion.setLayout(new java.awt.BorderLayout());

        panelResultadosMetrica.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        panelResultadosMetrica.setBorder(
                javax.swing.BorderFactory.createEmptyBorder(10, 15, 10, 15));
        panelResultadosMetrica.setLayout(
                new javax.swing.BoxLayout(panelResultadosMetrica, javax.swing.BoxLayout.Y_AXIS));

        lblOperacion1.setFont(new java.awt.Font("SansSerif", 1, 14)); // NOI18N
        lblOperacion1.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        lblOperacion1.setText("Última operación:");
        lblOperacion1.setBorder(javax.swing.BorderFactory.createEmptyBorder(15, 10, 15, 10));
        panelResultadosMetrica.add(lblOperacion1);

        lblEjecucion.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblEjecucion.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblEjecucion.setText("Tiempo de ejecución:");
        lblEjecucion.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 20, 0, 0));
        panelResultadosMetrica.add(lblEjecucion);
        panelResultadosMetrica.add(filler1);

        lblLeidos.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblLeidos.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblLeidos.setText("Registros leídos:");
        lblLeidos.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 20, 0, 0));
        panelResultadosMetrica.add(lblLeidos);
        panelResultadosMetrica.add(filler2);

        lblVisitados.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblVisitados.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblVisitados.setText("Nodos visitados:");
        lblVisitados.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 20, 0, 0));
        panelResultadosMetrica.add(lblVisitados);
        panelResultadosMetrica.add(filler3);

        lblResultados.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblResultados.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblResultados.setText("Resultados:");
        lblResultados.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 20, 0, 0));
        panelResultadosMetrica.add(lblResultados);

        lblEstadoActual.setFont(new java.awt.Font("SansSerif", 1, 14)); // NOI18N
        lblEstadoActual.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        lblEstadoActual.setText("Estado actual del archivo:");
        lblEstadoActual.setBorder(javax.swing.BorderFactory.createEmptyBorder(15, 10, 15, 10));
        panelResultadosMetrica.add(lblEstadoActual);

        lblTamanioArchivo.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblTamanioArchivo.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblTamanioArchivo.setText("Tamaño total:");
        lblTamanioArchivo.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 20, 0, 0));
        panelResultadosMetrica.add(lblTamanioArchivo);
        panelResultadosMetrica.add(filler4);

        lblRegistrosActivos.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblRegistrosActivos.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblRegistrosActivos.setText("Registros activos:");
        lblRegistrosActivos.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 20, 0, 0));
        panelResultadosMetrica.add(lblRegistrosActivos);
        panelResultadosMetrica.add(filler5);

        lblCantHuecos.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblCantHuecos.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblCantHuecos.setText("Cantidad de Huecos:");
        lblCantHuecos.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 20, 0, 0));
        panelResultadosMetrica.add(lblCantHuecos);
        panelResultadosMetrica.add(filler6);

        lblBytesLibres.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblBytesLibres.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblBytesLibres.setText("Bytes Libres:");
        lblBytesLibres.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 20, 0, 0));
        panelResultadosMetrica.add(lblBytesLibres);
        panelResultadosMetrica.add(filler7);

        lblFragmentacion.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblFragmentacion.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblFragmentacion.setText("Fragmentación:");
        lblFragmentacion.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 20, 0, 0));
        panelResultadosMetrica.add(lblFragmentacion);
        panelResultadosMetrica.add(filler8);

        lblPoliticaActual.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblPoliticaActual.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        lblPoliticaActual.setText("Política Actual:");
        lblPoliticaActual.setBorder(javax.swing.BorderFactory.createEmptyBorder(0, 20, 0, 0));
        panelResultadosMetrica.add(lblPoliticaActual);

        panelMetricasYComparacion.add(panelResultadosMetrica, java.awt.BorderLayout.WEST);

        panelComparacion.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        panelComparacion.setBorder(
                javax.swing.BorderFactory.createMatteBorder(
                        0, 2, 0, 0, PaletaColores.BORDE_SUTIL.color()));
        panelComparacion.setLayout(
                new javax.swing.BoxLayout(panelComparacion, javax.swing.BoxLayout.Y_AXIS));

        lblCompararTitle.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        lblCompararTitle.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        lblCompararTitle.setText("Comparación de Búsquedas");
        lblCompararTitle.setBorder(javax.swing.BorderFactory.createEmptyBorder(10, 0, 10, 0));
        panelComparacion.add(lblCompararTitle);
        panelComparacion.add(filler9);

        panelOpcionesComparacion.setAlignmentX(0.0F);
        panelOpcionesComparacion.setOpaque(false);
        panelOpcionesComparacion.setLayout(
                new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 12, 5));

        lblCampoIndexado.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblCampoIndexado.setText("Campo Indexado:");
        panelOpcionesComparacion.add(lblCampoIndexado);

        cmbIndexados.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        cmbIndexados.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        cmbIndexados.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        cmbIndexados.setModel(
                new javax.swing.DefaultComboBoxModel<>(
                        new String[] {"Item 1", "Item 2", "Item 3", "Item 4"}));
        cmbIndexados.setPreferredSize(new java.awt.Dimension(120, 34));
        panelOpcionesComparacion.add(cmbIndexados);

        lblValor.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        lblValor.setText("Valor:");
        panelOpcionesComparacion.add(lblValor);

        txtValor.setBackground(PaletaColores.FONDO_PESTANIAS.color());
        txtValor.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        txtValor.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        txtValor.setPreferredSize(new java.awt.Dimension(100, 34));
        panelOpcionesComparacion.add(txtValor);

        btnComparar.setBackground(PaletaColores.ACENTO_PRIMARIO.color());
        btnComparar.setFont(new java.awt.Font("SansSerif", 1, 12)); // NOI18N
        btnComparar.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        btnComparar.setText("Comparar");
        btnComparar.setBorder(javax.swing.BorderFactory.createEmptyBorder(5, 10, 5, 10));
        btnComparar.setPreferredSize(new java.awt.Dimension(120, 34));
        btnComparar.addActionListener(this::btnCompararActionPerformed);
        panelOpcionesComparacion.add(btnComparar);

        panelComparacion.add(panelOpcionesComparacion);
        panelComparacion.add(jSeparator1);

        comparacionTabla.setBackground(PaletaColores.FONDO_PESTANIAS.color().brighter());
        comparacionTabla.setFont(new java.awt.Font("SansSerif", 0, 12)); // NOI18N
        comparacionTabla.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        comparacionTabla.setModel(
                new javax.swing.table.DefaultTableModel(
                        new Object[][] {
                            {null, null, null, null},
                            {null, null, null, null},
                            {null, null, null, null},
                            {null, null, null, null}
                        },
                        new String[] {"Title 1", "Title 2", "Title 3", "Title 4"}));
        scrollComparacion.setViewportView(comparacionTabla);

        panelComparacion.add(scrollComparacion);

        panelMetricasYComparacion.add(panelComparacion, java.awt.BorderLayout.CENTER);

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

        tablaAvail.setBackground(PaletaColores.FONDO_PESTANIAS.color().brighter());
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

        panelMapaArchivo.setBackground(PaletaColores.FONDO_SECUNDARIO.color());
        panelMapaArchivo.setLayout(
                new javax.swing.BoxLayout(panelMapaArchivo, javax.swing.BoxLayout.Y_AXIS));

        lblMapa.setFont(new java.awt.Font("SansSerif", 1, 13)); // NOI18N
        lblMapa.setForeground(PaletaColores.TEXTO_SECUNDARIO.color());
        lblMapa.setText("Mapa físico del Archivo");
        lblMapa.setBorder(javax.swing.BorderFactory.createEmptyBorder(15, 10, 15, 10));
        panelMapaArchivo.add(lblMapa);

        txtMapa.setBackground(PaletaColores.FONDO_PESTANIAS.color().brighter());
        txtMapa.setColumns(20);
        txtMapa.setFont(new java.awt.Font("Monospaced", 0, 14)); // NOI18N
        txtMapa.setForeground(PaletaColores.TEXTO_PRIMARIO.color());
        txtMapa.setRows(5);
        txtMapa.setAlignmentX(0.0F);
        scrollTxtMapa.setViewportView(txtMapa);

        panelMapaArchivo.add(scrollTxtMapa);

        tabsInspeccion.addTab("Mapa del Archivo", panelMapaArchivo);

        panelPadre.add(tabsInspeccion, java.awt.BorderLayout.CENTER);

        getContentPane().add(panelPadre, java.awt.BorderLayout.PAGE_START);

        pack();
    } // </editor-fold>//GEN-END:initComponents

    private void tabsInspeccionStateChanged(
            javax.swing.event.ChangeEvent evt) { // GEN-FIRST:event_tabsInspeccionStateChanged
        if (tabsInspeccion.getSelectedComponent() == panelMapaArchivo) {
            actualizarMapaDeArchivo();
        }
    } // GEN-LAST:event_tabsInspeccionStateChanged

    private void btnCompararActionPerformed(ActionEvent evt) {
        compararBusquedas();
    }

    // Variables declaration - do not modify//GEN-BEGIN:variables
    private javax.swing.JButton btnComparar;
    private javax.swing.JComboBox<String> cmbIndexados;
    private javax.swing.JTable comparacionTabla;
    private javax.swing.Box.Filler filler1;
    private javax.swing.Box.Filler filler2;
    private javax.swing.Box.Filler filler3;
    private javax.swing.Box.Filler filler4;
    private javax.swing.Box.Filler filler5;
    private javax.swing.Box.Filler filler6;
    private javax.swing.Box.Filler filler7;
    private javax.swing.Box.Filler filler8;
    private javax.swing.Box.Filler filler9;
    private javax.swing.JSeparator jSeparator1;
    private javax.swing.JLabel lblBytesLibres;
    private javax.swing.JLabel lblCampoIndexado;
    private javax.swing.JLabel lblCantHuecos;
    private javax.swing.JLabel lblCompararTitle;
    private javax.swing.JLabel lblEjecucion;
    private javax.swing.JLabel lblEstadoActual;
    private javax.swing.JLabel lblFragmentacion;
    private javax.swing.JLabel lblHuecosLibres;
    private javax.swing.JLabel lblInicioAvail;
    private javax.swing.JLabel lblLeidos;
    private javax.swing.JLabel lblMapa;
    private javax.swing.JLabel lblMetricaArbol;
    private javax.swing.JLabel lblOperacion1;
    private javax.swing.JLabel lblPoliticaActual;
    private javax.swing.JLabel lblRegistrosActivos;
    private javax.swing.JLabel lblResultados;
    private javax.swing.JLabel lblTamanioArchivo;
    private javax.swing.JLabel lblValor;
    private javax.swing.JLabel lblVisitados;
    private javax.swing.JPanel panelArbolVisualizador;
    private javax.swing.JPanel panelAvailVisualizador;
    private javax.swing.JPanel panelComparacion;
    private javax.swing.JPanel panelDatosAvail;
    private javax.swing.JPanel panelMapaArchivo;
    private javax.swing.JPanel panelMetricasYComparacion;
    private javax.swing.JPanel panelOpcionesComparacion;
    private javax.swing.JPanel panelPadre;
    private javax.swing.JPanel panelResultadosMetrica;
    private javax.swing.JScrollPane scrollArbolVisual;
    private javax.swing.JScrollPane scrollAvail;
    private javax.swing.JScrollPane scrollComparacion;
    private javax.swing.JScrollPane scrollTxtMapa;
    private javax.swing.JTable tablaAvail;
    private javax.swing.JTabbedPane tabsInspeccion;
    private javax.swing.JTextArea txtArbolVisual;
    private javax.swing.JTextArea txtMapa;
    private javax.swing.JTextField txtValor;
    // End of variables declaration//GEN-END:variables
}
