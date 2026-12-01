package workbench;

import engine.GainBlock;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

import static workbench.WorkbenchColors.*;

final class WorkbenchPanel extends JPanel {
    private final GraphCanvas canvas;
    private final ScopePanel scopePlot = new ScopePanel();
    private final JList<GraphNode.Kind> palette = new JList<>(GraphNode.Kind.values());
    private final JLabel clock = new JLabel();
    private final JLabel status = new JLabel();
    private final JLabel selection = new JLabel("Select a block");
    private final JLabel signals = new JLabel();
    private final JTextField gain = new JTextField(6);
    private final JPanel gainEditor = new JPanel(new BorderLayout(6, 6));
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
    private GraphNode inspectorNode;
    private Double inspectorGain;
    private JFileChooser fileChooser;

    WorkbenchPanel(WorkbenchController controller) {
        super(new BorderLayout(12, 12));
        setBackground(BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(15, 16, 12, 16));
        canvas = new GraphCanvas(controller);
        addBlock = button("Add block", () -> controller.addBlock(palette.getSelectedValue()), true);
        removeBlock = button("Remove block", controller::removeSelected, false);
        newGraph = button("New graph", controller::newGraph, false);
        loadExample = button("Load example", controller::loadExample, false);
        openJson = button("Open JSON", controller::openJson, false);
        saveJson = button("Save JSON", controller::saveJson, false);
        step = button("Step", controller::step, true);
        run = button("Run", controller::run, false);
        pause = button("Pause", controller::pause, false);
        applyGain = button("Apply", () -> controller.changeGain(gain.getText()), false);
        gain.addActionListener(event -> controller.changeGain(gain.getText()));

        add(toolbar(), BorderLayout.NORTH);
        add(sidebar(), BorderLayout.WEST);
        add(workspace(), BorderLayout.CENTER);
        status.setForeground(MUTED);
        add(status, BorderLayout.SOUTH);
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
        inspector.add(gainEditor, BorderLayout.CENTER);
        inspector.add(removeBlock, BorderLayout.SOUTH);
        JPanel inspectorHolder = new JPanel(new BorderLayout());
        inspectorHolder.setOpaque(false);
        inspectorHolder.add(inspector, BorderLayout.NORTH);
        sidebar.add(inspectorHolder, BorderLayout.CENTER);
        return sidebar;
    }

    private JSplitPane workspace() {
        JPanel graph = new JPanel(new BorderLayout());
        graph.setBackground(Color.WHITE);
        graph.setBorder(BorderFactory.createLineBorder(BORDER));

        JPanel graphHeader = new JPanel(new BorderLayout(0, 5));
        graphHeader.setOpaque(false);
        graphHeader.setBorder(BorderFactory.createEmptyBorder(10, 14, 9, 14));
        graphHeader.add(heading("Signal graph", 16f), BorderLayout.NORTH);
        JLabel hint = new JLabel("Drag blocks to move them. Drag an output to an input. Right-click an input to disconnect.");
        hint.setForeground(MUTED);
        graphHeader.add(hint, BorderLayout.CENTER);
        graph.add(graphHeader, BorderLayout.NORTH);

        JScrollPane viewport = new JScrollPane(canvas);
        viewport.setBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, BORDER));
        viewport.getViewport().setBackground(CANVAS);
        graph.add(viewport, BorderLayout.CENTER);
        graph.setMinimumSize(new Dimension(440, 220));

        scopePlot.setBorder(BorderFactory.createLineBorder(BORDER));
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, graph, scopePlot);
        split.setResizeWeight(0.52);
        split.setDividerSize(9);
        split.setBorder(BorderFactory.createEmptyBorder());
        split.setBackground(BACKGROUND);
        return split;
    }

    void showState(List<GraphNode> nodes, List<WorkbenchModel.Connection> connections,
                   GraphNode selected, GraphNode activeScope, WorkbenchModel.Snapshot snapshot,
                   boolean editable, boolean playing, String message) {
        canvas.showGraph(nodes, connections, selected, editable);
        scopePlot.showTrace(activeScope, snapshot.samplesFor(activeScope));
        clock.setText(String.format(Locale.ROOT, "Tick %d  ·  Next t %.4g s",
                snapshot.tick(), snapshot.nextTimeSeconds()));
        status.setText(message);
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
        showInspector(selected, editable, snapshot.portValues());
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
                               java.util.Map<GraphNode, WorkbenchModel.PortValues> portValues) {
        selection.setText(selected == null ? "Select a block" : selected.kind + " · " + selected.block.getId());
        signals.setText(selected == null ? "" : formatSignals(selected, portValues.get(selected)));
        Double currentGain = selected != null && selected.block instanceof GainBlock block
                ? block.getGainFactor() : null;
        if (selected != inspectorNode || !Objects.equals(inspectorGain, currentGain)) {
            gain.setText(currentGain == null ? "" : currentGain.toString());
            inspectorNode = selected;
            inspectorGain = currentGain;
        }
        gainEditor.setVisible(currentGain != null);
        gain.setEnabled(editable);
        applyGain.setEnabled(editable);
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
