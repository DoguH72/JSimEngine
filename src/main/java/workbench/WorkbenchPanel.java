package workbench;

import engine.DigitalFilterBlock;
import engine.DigitalFilterBlock.Coefficients;
import engine.SequenceBlock;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static workbench.WorkbenchColors.*;

final class WorkbenchPanel extends JPanel {
    private static final int ZOOM_INCREMENT = 10;

    private final GraphCanvas canvas;
    private final ScopePanel scopePlot = new ScopePanel();
    private final SpectrumPanel spectrumPlot = new SpectrumPanel();
    private final StatisticsPanel statisticsPlot = new StatisticsPanel();
    private final FilterAnalysisPanel filterAnalysis = new FilterAnalysisPanel();
    private final SampleTableModel sampleTableModel = new SampleTableModel();
    private final JTable sampleTable = new JTable(sampleTableModel);
    private final JList<GraphNode.Kind> palette = new JList<>(GraphNode.Kind.values());
    private final JLabel clock = new JLabel();
    private final JLabel status = new JLabel();
    private final JLabel selection = new JLabel("Select a block");
    private final JLabel signals = new JLabel();
    private final JTextField sampleRate = new JTextField(7);
    private final JLabel stepInterval = new JLabel();
    private final JTextField gain = new JTextField(6);
    private final JTextField amplitude = new JTextField(6);
    private final JTextField frequency = new JTextField(6);
    private final JTextField highLevel = new JTextField(6);
    private final JTextField lowLevel = new JTextField(6);
    private final JTextField startTime = new JTextField(6);
    private final JTextField dcGain = new JTextField(6);
    private final JTextField timeConstant = new JTextField(6);
    private final JTextField bitDepth = new JTextField(6);
    private final JTextField minimum = new JTextField(6);
    private final JTextField maximum = new JTextField(6);
    private final JTextField numerator = new JTextField(12);
    private final JTextField denominator = new JTextField(12);
    private final JTextField sequenceInput = new JTextField(12);
    private final JTextField noiseSeed = new JTextField(11);
    private final JTextField noiseMean = new JTextField(6);
    private final JTextField noiseDeviation = new JTextField(6);
    private final List<JTextField> parameterFields = List.of(amplitude, frequency, highLevel, lowLevel, startTime,
            dcGain, timeConstant, bitDepth, minimum, maximum, numerator, denominator, sequenceInput,
            noiseSeed, noiseMean, noiseDeviation);
    private final JPanel gainEditor = new JPanel(new BorderLayout(6, 6));
    private final JPanel parameterEditor = new JPanel();
    private final JPanel frequencyRow = fieldRow("Frequency (Hz)", frequency);
    private final JPanel amplitudeRow = fieldRow("Amplitude", amplitude);
    private final JPanel highLevelRow = fieldRow("High level", highLevel);
    private final JPanel lowLevelRow = fieldRow("Low level", lowLevel);
    private final JPanel startTimeRow = fieldRow("Start time (s)", startTime);
    private final JPanel dcGainRow = fieldRow("DC gain", dcGain);
    private final JPanel timeConstantRow = fieldRow("Time constant (s)", timeConstant);
    private final JPanel bitDepthRow = fieldRow("Bit depth", bitDepth);
    private final JPanel minimumRow = fieldRow("Minimum", minimum);
    private final JPanel maximumRow = fieldRow("Maximum", maximum);
    private final JPanel numeratorRow = listFieldRow("Numerator (b)", numerator);
    private final JPanel denominatorRow = listFieldRow("Denominator (a)", denominator);
    private final JPanel sequenceRow = listFieldRow("Sequence values", sequenceInput);
    private final JPanel noiseSeedRow = fieldRow("Seed", noiseSeed);
    private final JPanel noiseMeanRow = fieldRow("Mean", noiseMean);
    private final JPanel noiseDeviationRow = fieldRow("Std. deviation", noiseDeviation);
    private final JButton addBlock;
    private final JButton removeBlock;
    private final JButton newGraph;
    private final JButton loadExample;
    private final JButton openJson;
    private final JButton saveJson;
    private final JButton step;
    private final JButton run;
    private final JButton pause;
    private final JButton applyGain;
    private final JButton applyParameters;
    private final JButton clearSamples;
    private final JButton restart;
    private final JButton applySampleRate;
    private GraphNode inspectorNode;
    private Map<String, Double> inspectorSettings = Map.of();
    private Coefficients inspectorCoefficients;
    private List<Double> inspectorSequence = List.of();
    private JFileChooser fileChooser;

    WorkbenchPanel(WorkbenchController controller) {
        super(new BorderLayout(12, 12));
        setBackground(BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(15, 16, 12, 16));
        canvas = new GraphCanvas(controller);
        addBlock = button("Add block", () -> controller.addBlock(palette.getSelectedValue()), true);
        removeBlock = button("Remove block", controller::removeSelected, false);
        newGraph = button("New graph", controller::newGraph, false);
        loadExample = button("Load example", this::showExampleMenu, false);
        JPopupMenu examples = new JPopupMenu();
        JMenuItem sineExample = new JMenuItem("Sine wave and gain");
        sineExample.addActionListener(event -> controller.loadSineExample());
        examples.add(sineExample);
        JMenuItem rcExample = new JMenuItem("RC step response");
        rcExample.addActionListener(event -> controller.loadRcExample());
        examples.add(rcExample);
        JMenuItem adcExample = new JMenuItem("Sampling and quantization");
        adcExample.addActionListener(event -> controller.loadAdcExample());
        examples.add(adcExample);
        JMenuItem filterExample = new JMenuItem("FIR and IIR impulse responses");
        filterExample.addActionListener(event -> controller.loadFilterExample());
        examples.add(filterExample);
        JMenuItem sequenceExample = new JMenuItem("Sequence and convolution");
        sequenceExample.addActionListener(event -> controller.loadSequenceExample());
        examples.add(sequenceExample);
        JMenuItem notchExample = new JMenuItem("50 Hz notch filter");
        notchExample.addActionListener(event -> controller.loadNotchExample());
        examples.add(notchExample);
        JMenuItem noiseExample = new JMenuItem("Gaussian noise and filtering");
        noiseExample.addActionListener(event -> controller.loadNoiseExample());
        examples.add(noiseExample);
        loadExample.setComponentPopupMenu(examples);
        openJson = button("Open JSON", controller::openJson, false);
        saveJson = button("Save JSON", controller::saveJson, false);
        step = button("Step", controller::step, true);
        run = button("Run", controller::run, false);
        pause = button("Pause", controller::pause, false);
        applyGain = button("Apply", () -> controller.changeGain(gain.getText()), false);
        Runnable applyBlockParameters = () -> {
            if (inspectorNode == null) {
                return;
            }
            switch (inspectorNode.kind) {
                case SINE -> controller.changeSine(amplitude.getText(), frequency.getText());
                case SQUARE -> controller.changeSquare(frequency.getText(), highLevel.getText(), lowLevel.getText());
                case STEP -> controller.changeStep(amplitude.getText(), startTime.getText());
                case IMPULSE -> controller.changeImpulse(amplitude.getText());
                case TRANSFER_FUNCTION -> controller.changeTransferFunction(dcGain.getText(), timeConstant.getText());
                case QUANTIZER -> controller.changeQuantizer(bitDepth.getText(), minimum.getText(), maximum.getText());
                case FIR_FILTER, IIR_FILTER -> controller.changeFilter(numerator.getText(), denominator.getText());
                case SEQUENCE -> controller.changeSequence(sequenceInput.getText());
                case GAUSSIAN_NOISE -> controller.changeNoise(noiseSeed.getText(), noiseMean.getText(),
                        noiseDeviation.getText());
                default -> { }
            }
        };
        applyParameters = button("Apply settings", applyBlockParameters, false);
        clearSamples = button("Clear samples", controller::clearSamples, false);
        restart = button("Restart run", controller::restartRun, false);
        restart.setToolTipText("Return to tick zero and clear Scope captures");
        applySampleRate = button("Apply rate", () -> controller.changeSampleRate(sampleRate.getText()), false);
        applySampleRate.setToolTipText("Apply the sample rate and restart from tick zero");
        sampleRate.addActionListener(event -> controller.changeSampleRate(sampleRate.getText()));
        gain.addActionListener(event -> controller.changeGain(gain.getText()));
        for (JTextField field : parameterFields) {
            field.addActionListener(event -> applyBlockParameters.run());
        }

        add(toolbar(), BorderLayout.NORTH);
        add(sidebar(), BorderLayout.WEST);
        add(workspace(), BorderLayout.CENTER);
        add(footer(), BorderLayout.SOUTH);
    }

    private JPanel footer() {
        JPanel footer = new JPanel(new BorderLayout(8, 0));
        footer.setOpaque(false);
        status.setForeground(MUTED);
        footer.add(status, BorderLayout.CENTER);

        JPanel rateControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rateControls.setOpaque(false);
        JLabel sampleRateLabel = new JLabel("Sample rate (Hz)");
        sampleRateLabel.setLabelFor(sampleRate);
        stepInterval.setForeground(MUTED);
        rateControls.add(sampleRateLabel);
        rateControls.add(sampleRate);
        rateControls.add(applySampleRate);
        rateControls.add(stepInterval);
        footer.add(rateControls, BorderLayout.EAST);
        return footer;
    }

    private void showExampleMenu() {
        loadExample.getComponentPopupMenu().show(loadExample, 0, loadExample.getHeight());
    }

    private JPanel toolbar() {
        JPanel toolbar = new JPanel(new BorderLayout(8, 0));
        toolbar.setOpaque(false);
        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 9, 0));
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 9, 0));
        left.setOpaque(false);
        right.setOpaque(false);
        JLabel title = heading("JSimEngine", 24f);
        title.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));
        left.add(title);
        left.add(newGraph);
        left.add(loadExample);
        left.add(openJson);
        left.add(saveJson);
        clock.setForeground(MUTED);
        clock.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));
        right.add(clock);
        right.add(step);
        right.add(run);
        right.add(pause);
        toolbar.add(left, BorderLayout.WEST);
        toolbar.add(right, BorderLayout.EAST);
        return toolbar;
    }

    private JPanel sidebar() {
        JPanel sidebar = card(new BorderLayout(0, 18));
        sidebar.setPreferredSize(new Dimension(208, 400));

        JPanel blockPicker = new JPanel(new BorderLayout(0, 8));
        blockPicker.setOpaque(false);
        blockPicker.add(heading("Blocks", 16f), BorderLayout.NORTH);
        palette.setBorder(BorderFactory.createEmptyBorder(4, 5, 4, 5));
        palette.setFixedCellHeight(25);
        palette.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        palette.setSelectedIndex(0);
        JScrollPane list = new JScrollPane(palette);
        list.setPreferredSize(new Dimension(180, 236));
        list.setBorder(BorderFactory.createLineBorder(BORDER));
        blockPicker.add(list, BorderLayout.CENTER);
        blockPicker.add(addBlock, BorderLayout.SOUTH);
        sidebar.add(blockPicker, BorderLayout.NORTH);

        JPanel inspector = new JPanel(new BorderLayout(0, 9));
        inspector.setOpaque(false);
        JPanel names = new JPanel(new BorderLayout(0, 6));
        names.setOpaque(false);
        names.add(heading("Selected block", 15f), BorderLayout.NORTH);
        selection.setForeground(MUTED);
        names.add(selection, BorderLayout.CENTER);
        signals.setForeground(MUTED);
        names.add(signals, BorderLayout.SOUTH);
        inspector.add(names, BorderLayout.NORTH);
        gainEditor.setOpaque(false);
        JLabel gainLabel = new JLabel("Gain multiplier");
        gainLabel.setLabelFor(gain);
        gainEditor.add(gainLabel, BorderLayout.NORTH);
        gainEditor.add(gain, BorderLayout.CENTER);
        gainEditor.add(applyGain, BorderLayout.EAST);
        parameterEditor.setOpaque(false);
        parameterEditor.setLayout(new BoxLayout(parameterEditor, BoxLayout.Y_AXIS));
        for (JPanel row : List.of(frequencyRow, amplitudeRow, highLevelRow, lowLevelRow,
                startTimeRow, dcGainRow, timeConstantRow, bitDepthRow, minimumRow, maximumRow,
                numeratorRow, denominatorRow, sequenceRow, noiseSeedRow, noiseMeanRow, noiseDeviationRow)) {
            parameterEditor.add(row);
        }
        JPanel applyRow = new JPanel(new BorderLayout());
        applyRow.setOpaque(false);
        applyRow.add(applyParameters);
        parameterEditor.add(applyRow);
        JPanel settingsEditors = new JPanel(new BorderLayout());
        settingsEditors.setOpaque(false);
        settingsEditors.add(gainEditor, BorderLayout.NORTH);
        settingsEditors.add(parameterEditor, BorderLayout.CENTER);
        inspector.add(settingsEditors, BorderLayout.CENTER);
        inspector.add(removeBlock, BorderLayout.SOUTH);
        JPanel inspectorHolder = new JPanel(new BorderLayout());
        inspectorHolder.setOpaque(false);
        inspectorHolder.add(inspector, BorderLayout.NORTH);
        JScrollPane inspectorScroll = new JScrollPane(inspectorHolder, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        inspectorScroll.setBorder(BorderFactory.createEmptyBorder());
        inspectorScroll.setOpaque(false);
        inspectorScroll.getViewport().setOpaque(false);
        sidebar.add(inspectorScroll, BorderLayout.CENTER);
        return sidebar;
    }

    private JSplitPane workspace() {
        JPanel graph = new JPanel(new BorderLayout());
        graph.setBackground(Color.WHITE);
        graph.setBorder(BorderFactory.createLineBorder(BORDER));

        JPanel graphHeader = new JPanel(new BorderLayout(0, 5));
        graphHeader.setOpaque(false);
        graphHeader.setBorder(BorderFactory.createEmptyBorder(10, 14, 9, 14));
        JPanel graphTitle = new JPanel(new BorderLayout());
        graphTitle.setOpaque(false);
        graphTitle.add(heading("Signal graph", 16f), BorderLayout.CENTER);
        graphTitle.add(zoomControls(), BorderLayout.EAST);
        graphHeader.add(graphTitle, BorderLayout.NORTH);
        JLabel hint = new JLabel("Wire output to input. Drag a connected input to move its wire, or drop it on empty space to unplug.");
        hint.setForeground(MUTED);
        graphHeader.add(hint, BorderLayout.CENTER);
        graph.add(graphHeader, BorderLayout.NORTH);

        JScrollPane viewport = new JScrollPane(canvas);
        viewport.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER));
        viewport.getViewport().setBackground(CANVAS);
        graph.add(viewport, BorderLayout.CENTER);
        graph.setMinimumSize(new Dimension(440, 220));

        scopePlot.setBorder(BorderFactory.createLineBorder(BORDER));
        spectrumPlot.setBorder(BorderFactory.createLineBorder(BORDER));
        statisticsPlot.setBorder(BorderFactory.createLineBorder(BORDER));
        filterAnalysis.setBorder(BorderFactory.createLineBorder(BORDER));
        JTabbedPane traces = new JTabbedPane();
        traces.addTab("Waveform", scopePlot);
        traces.addTab("Spectrum", spectrumPlot);
        traces.addTab("Samples", sampleTablePane());
        traces.addTab("Filter analysis", filterAnalysis);
        traces.addTab("Statistics", statisticsPlot);
        JPanel scopeArea = new JPanel(new BorderLayout());
        scopeArea.setBackground(BACKGROUND);
        scopeArea.add(traces, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
        actions.setOpaque(false);
        actions.add(restart);
        actions.add(clearSamples);
        scopeArea.add(actions, BorderLayout.SOUTH);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, graph, scopeArea);
        split.setResizeWeight(0.52);
        split.setDividerSize(9);
        split.setBorder(BorderFactory.createEmptyBorder());
        split.setBackground(BACKGROUND);
        return split;
    }

    private JScrollPane sampleTablePane() {
        DefaultTableCellRenderer number = new DefaultTableCellRenderer();
        number.setHorizontalAlignment(SwingConstants.RIGHT);
        sampleTable.setDefaultRenderer(Double.class, number);
        sampleTable.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        sampleTable.getTableHeader().setReorderingAllowed(false);
        sampleTable.setFillsViewportHeight(true);
        sampleTable.setRowHeight(23);
        sampleTable.setShowVerticalLines(false);
        sampleTable.setGridColor(BORDER);
        sampleTable.setPreferredScrollableViewportSize(new Dimension(690, 250));
        JScrollPane pane = new JScrollPane(sampleTable);
        pane.setColumnHeaderView(sampleTable.getTableHeader());
        pane.getViewport().setBackground(Color.WHITE);
        return pane;
    }

    private JPanel zoomControls() {
        JPanel controls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));
        controls.setOpaque(false);
        JButton zoomOut = button("−", () -> canvas.setZoomPercent(canvas.zoomPercent() - ZOOM_INCREMENT), false);
        zoomOut.setToolTipText("Zoom out");
        zoomOut.getAccessibleContext().setAccessibleName("Zoom out");
        JButton reset = button("100%", () -> canvas.setZoomPercent(100), false);
        reset.setToolTipText("Reset zoom to 100%");
        reset.getAccessibleContext().setAccessibleName("Reset zoom to 100%");
        JButton zoomIn = button("+", () -> canvas.setZoomPercent(canvas.zoomPercent() + ZOOM_INCREMENT), false);
        zoomIn.setToolTipText("Zoom in");
        zoomIn.getAccessibleContext().setAccessibleName("Zoom in");
        JButton fit = button("Fit", canvas::fitToViewport, false);
        fit.setToolTipText("Fit the graph in the workspace");
        canvas.addPropertyChangeListener("zoomPercent", event -> {
            int percent = canvas.zoomPercent();
            reset.setText(percent + "%");
            zoomOut.setEnabled(percent > GraphCanvas.MIN_ZOOM_PERCENT);
            zoomIn.setEnabled(percent < GraphCanvas.MAX_ZOOM_PERCENT);
        });
        controls.add(zoomOut);
        controls.add(reset);
        controls.add(zoomIn);
        controls.add(fit);
        return controls;
    }

    void showState(List<GraphNode> nodes, List<WorkbenchModel.Connection> connections,
                   GraphNode selected, GraphNode activeScope, WorkbenchModel.Snapshot snapshot, double stepSizeSeconds,
                   boolean editable, boolean playing, String message) {
        canvas.showGraph(nodes, connections, selected, editable);
        List<WorkbenchModel.Sample> samples = snapshot.samplesFor(activeScope);
        scopePlot.showTrace(activeScope, samples);
        spectrumPlot.showTrace(activeScope, samples, stepSizeSeconds);
        statisticsPlot.showTrace(activeScope, samples, stepSizeSeconds);
        filterAnalysis.showFilter(selected, stepSizeSeconds);
        if (sampleTableModel.showSamples(nodes, snapshot)) {
            for (int column = 0; column < sampleTable.getColumnCount(); column++) {
                sampleTable.getColumnModel().getColumn(column).setPreferredWidth(column == 0 ? 75 : 136);
            }
        }
        clock.setText(String.format(Locale.ROOT, "Tick %d  ·  Next t %.4g s",
                snapshot.tick(), snapshot.nextTimeSeconds()));
        status.setText(message);
        sampleRate.setEnabled(editable);
        applySampleRate.setEnabled(editable);
        step.setEnabled(editable);
        run.setEnabled(editable);
        pause.setEnabled(playing);
        newGraph.setEnabled(editable);
        loadExample.setEnabled(editable);
        openJson.setEnabled(editable);
        saveJson.setEnabled(editable);
        palette.setEnabled(editable);
        addBlock.setEnabled(editable);
        removeBlock.setEnabled(editable && selected != null);
        clearSamples.setEnabled(editable && !samples.isEmpty());
        restart.setEnabled(editable && !nodes.isEmpty());
        showInspector(selected, editable, snapshot.portValues());
    }

    void showSampleRate(double stepSizeSeconds) {
        sampleRate.setText(Double.toString(1.0 / stepSizeSeconds));
        stepInterval.setText(String.format(Locale.ROOT, "Δt %.4g s", stepSizeSeconds));
    }

    Path chooseJsonFile(boolean saving) {
        if (fileChooser == null) {
            fileChooser = new JFileChooser();
            fileChooser.setFileFilter(new FileNameExtensionFilter("JSimEngine graph (*.json)", "json"));
        }
        fileChooser.setDialogTitle(saving ? "Save graph" : "Open graph");
        int result = saving ? fileChooser.showSaveDialog(this) : fileChooser.showOpenDialog(this);
        return result == JFileChooser.APPROVE_OPTION ? fileChooser.getSelectedFile().toPath() : null;
    }

    boolean confirmReplace(Path path) {
        return JOptionPane.showConfirmDialog(this, "Replace " + path.getFileName() + "?", "Save graph",
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    void showFileError(String title, String message) {
        JOptionPane.showMessageDialog(this, message, title, JOptionPane.ERROR_MESSAGE);
    }

    private void showInspector(GraphNode selected, boolean editable,
                               Map<GraphNode, WorkbenchModel.PortValues> portValues) {
        selection.setText(selected == null ? "Select a block" : selected.kind + " · " + selected.block.getId());
        signals.setText(selected == null ? "" : formatSignals(selected, portValues.get(selected)));
        Map<String, Double> settings = selected == null ? Map.of() : selected.settings();
        Coefficients coefficients = selected != null && selected.block instanceof DigitalFilterBlock filter
                ? filter.getCoefficients() : null;
        List<Double> sequenceValues = selected != null && selected.block instanceof SequenceBlock sequence
                ? sequence.getSamples() : List.of();
        GraphNode.Kind kind = selected == null ? null : selected.kind;
        boolean isGain = kind == GraphNode.Kind.GAIN;
        boolean isSine = kind == GraphNode.Kind.SINE;
        boolean isSquare = kind == GraphNode.Kind.SQUARE;
        boolean isWaveform = isSine || isSquare;
        boolean isStep = kind == GraphNode.Kind.STEP;
        boolean isImpulse = kind == GraphNode.Kind.IMPULSE;
        boolean isTransfer = kind == GraphNode.Kind.TRANSFER_FUNCTION;
        boolean isQuantizer = kind == GraphNode.Kind.QUANTIZER;
        boolean isNoise = kind == GraphNode.Kind.GAUSSIAN_NOISE;
        if (selected != inspectorNode || !settings.equals(inspectorSettings)
                || !Objects.equals(coefficients, inspectorCoefficients) || !sequenceValues.equals(inspectorSequence)) {
            gain.setText(Objects.toString(settings.get("factor"), ""));
            amplitude.setText(Objects.toString(settings.get("amplitude"), ""));
            frequency.setText(Objects.toString(settings.get("frequencyHz"), ""));
            highLevel.setText(Objects.toString(settings.get("highValue"), ""));
            lowLevel.setText(Objects.toString(settings.get("lowValue"), ""));
            startTime.setText(Objects.toString(settings.get("startTimeSeconds"), ""));
            dcGain.setText(Objects.toString(settings.get("gain"), ""));
            timeConstant.setText(Objects.toString(settings.get("timeConstantSeconds"), ""));
            bitDepth.setText(isQuantizer ? Integer.toString(settings.get("bitDepth").intValue()) : "");
            minimum.setText(Objects.toString(settings.get("minValue"), ""));
            maximum.setText(Objects.toString(settings.get("maxValue"), ""));
            numerator.setText(coefficients == null ? "" : formatNumberList(coefficients.numerator()));
            denominator.setText(coefficients == null ? "" : formatNumberList(coefficients.denominator()));
            sequenceInput.setText(formatNumberList(sequenceValues));
            noiseSeed.setText(isNoise ? Integer.toString(settings.get("seed").intValue()) : "");
            noiseMean.setText(Objects.toString(settings.get("mean"), ""));
            noiseDeviation.setText(Objects.toString(settings.get("standardDeviation"), ""));
            inspectorNode = selected;
            inspectorSettings = settings;
            inspectorCoefficients = coefficients;
            inspectorSequence = sequenceValues;
        }
        gainEditor.setVisible(isGain);
        parameterEditor.setVisible(isWaveform || isStep || isImpulse || isTransfer || isQuantizer
                || isNoise || coefficients != null || kind == GraphNode.Kind.SEQUENCE);
        frequencyRow.setVisible(isWaveform);
        amplitudeRow.setVisible(isSine || isStep || isImpulse);
        highLevelRow.setVisible(isSquare);
        lowLevelRow.setVisible(isSquare);
        startTimeRow.setVisible(isStep);
        dcGainRow.setVisible(isTransfer);
        timeConstantRow.setVisible(isTransfer);
        bitDepthRow.setVisible(isQuantizer);
        minimumRow.setVisible(isQuantizer);
        maximumRow.setVisible(isQuantizer);
        numeratorRow.setVisible(coefficients != null);
        denominatorRow.setVisible(kind == GraphNode.Kind.IIR_FILTER);
        sequenceRow.setVisible(kind == GraphNode.Kind.SEQUENCE);
        noiseSeedRow.setVisible(isNoise);
        noiseMeanRow.setVisible(isNoise);
        noiseDeviationRow.setVisible(isNoise);
        applyParameters.setText(kind == null ? "Apply settings" : switch (kind) {
            case SINE -> "Apply sine settings";
            case SQUARE -> "Apply square settings";
            case FIR_FILTER, IIR_FILTER -> "Apply coefficients";
            case SEQUENCE -> "Apply sequence";
            case GAUSSIAN_NOISE -> "Apply and restart";
            default -> "Apply settings";
        });
        gain.setEnabled(editable);
        applyGain.setEnabled(editable);
        for (JTextField field : parameterFields) {
            field.setEnabled(editable);
        }
        applyParameters.setEnabled(editable);
    }

    private static JPanel fieldRow(String text, JTextField input) {
        JPanel row = new JPanel(new BorderLayout(6, 0));
        row.setOpaque(false);
        row.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
        JLabel label = new JLabel(text);
        label.setLabelFor(input);
        int labelWidth = label.getFontMetrics(label.getFont()).stringWidth("Time constant (s)");
        label.setPreferredSize(new Dimension(labelWidth, label.getPreferredSize().height));
        row.add(label, BorderLayout.WEST);
        row.add(input, BorderLayout.CENTER);
        return row;
    }

    private static JPanel listFieldRow(String text, JTextField input) {
        JPanel row = new JPanel(new BorderLayout(0, 3));
        row.setOpaque(false);
        row.setBorder(BorderFactory.createEmptyBorder(0, 0, 6, 0));
        JLabel label = new JLabel(text);
        label.setLabelFor(input);
        input.setToolTipText("Separate numbers with commas or spaces.");
        row.add(label, BorderLayout.NORTH);
        row.add(input, BorderLayout.CENTER);
        return row;
    }

    private static String formatNumberList(List<Double> values) {
        return values.stream().map(Object::toString).collect(Collectors.joining(", "));
    }

    private static String formatSignals(GraphNode node, WorkbenchModel.PortValues values) {
        StringBuilder text = new StringBuilder("<html>");
        for (int index = 0; index < node.inputs.size(); index++) {
            text.append(String.format(Locale.ROOT, "Input %s = %.4g<br>",
                    node.inputs.get(index).getName(), values.inputs().get(index)));
        }
        for (int index = 0; index < node.outputs.size(); index++) {
            text.append(String.format(Locale.ROOT, "Output %s = %.4g<br>",
                    node.outputs.get(index).getName(), values.outputs().get(index)));
        }
        return text.append("</html>").toString();
    }

    private static JPanel card(BorderLayout layout) {
        JPanel panel = new JPanel(layout);
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(12, 12, 12, 12)));
        return panel;
    }

    private static JLabel heading(String text, float size) {
        JLabel label = new JLabel(text);
        label.setForeground(INK);
        label.setFont(label.getFont().deriveFont(Font.BOLD, size));
        return label;
    }

    private static JButton button(String text, Runnable action, boolean primary) {
        JButton button = new JButton(text);
        button.setForeground(primary ? Color.WHITE : INK);
        button.setBackground(primary ? BLUE : new Color(0xE2EAF4));
        button.setOpaque(true);
        button.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(BORDER),
                BorderFactory.createEmptyBorder(7, 11, 7, 11)));
        button.addActionListener(event -> action.run());
        return button;
    }
}
