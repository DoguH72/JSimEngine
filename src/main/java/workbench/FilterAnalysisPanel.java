package workbench;

import engine.DigitalFilterBlock;
import engine.DigitalFilterBlock.Coefficients;
import engine.FilterAnalysis;

import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.ToDoubleFunction;
import java.util.stream.Stream;

import static workbench.WorkbenchColors.*;

final class FilterAnalysisPanel extends JPanel {
    private record Plot(int left, int top, int right, int bottom) {
    }

    private record Plane(int centerX, int centerY, int radius, double range) {
        double x(double real) {
            return centerX + real / range * radius;
        }

        double y(double imaginary) {
            return centerY - imaginary / range * radius;
        }
    }

    private Coefficients coefficients;
    private GraphNode selected;
    private double sampleRateHz;
    private FilterAnalysis.Result analysis;
    private List<RootValuesPanel.Entry> rootEntries = List.of();
    private final JButton rootValues = new JButton("Root values");
    private String message = "Select an FIR or IIR filter on the graph.";

    FilterAnalysisPanel() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(690, 285));
        setMinimumSize(new Dimension(400, 190));
        setToolTipText("");
        setLayout(null);
        rootValues.setVisible(false);
        rootValues.addActionListener(event -> showRootValues(null));
        add(rootValues);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event)) {
                    RootValuesPanel.Entry hit = rootAt(event);
                    if (hit != null) {
                        showRootValues(hit);
                    }
                }
            }
        });
    }

    void showFilter(GraphNode node, double stepSizeSeconds) {
        Coefficients next = node != null && node.block instanceof DigitalFilterBlock filter
                ? filter.getCoefficients() : null;
        double rate = 1.0 / stepSizeSeconds;
        if (selected == node && Objects.equals(next, coefficients) && sampleRateHz == rate) {
            return;
        }
        selected = node;
        coefficients = next;
        sampleRateHz = rate;
        analysis = null;
        message = "Select an FIR or IIR filter on the graph.";
        if (coefficients != null) {
            try {
                analysis = FilterAnalysis.analyze(coefficients, sampleRateHz);
            } catch (IllegalArgumentException invalid) {
                message = invalid.getMessage();
            }
        }
        rootEntries = analysis == null ? List.of() : RootValuesPanel.entries(analysis.poleZeroPlot());
        rootValues.setVisible(!rootEntries.isEmpty());
        revalidate();
        repaint();
    }

    @Override
    public void doLayout() {
        Dimension size = rootValues.getPreferredSize();
        rootValues.setBounds(getWidth() - size.width - 11, getHeight() - size.height - 5, size.width, size.height);
    }

    private void showRootValues(RootValuesPanel.Entry selected) {
        if (!rootEntries.isEmpty()) {
            RootValuesPanel values = new RootValuesPanel(rootEntries, selected);
            JOptionPane.showMessageDialog(this, values, "Pole and zero values", JOptionPane.PLAIN_MESSAGE);
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(INK);
            g.setFont(getFont().deriveFont(Font.BOLD, 14f));
            if (analysis == null) {
                g.drawString(message, 15, 24);
                return;
            }
            int divider = dividerX();
            Graphics2D title = (Graphics2D) g.create();
            try {
                title.clipRect(14, 0, divider - 24, 28);
                title.drawString(selected.kind + " · " + selected.block.getId(), 15, 21);
            } finally {
                title.dispose();
            }
            g.drawString("Poles and zeros", divider + 13, 21);
            g.setColor(BORDER);
            g.drawLine(divider, 9, divider, getHeight() - 9);
            paintResponse(g, divider - 16);
            paintPlane(g, divider);
        } finally {
            g.dispose();
        }
    }

    private void paintResponse(Graphics2D g, int right) {
        int bottom = getHeight() - 37;
        int chartHeight = (bottom - 44 - 25) / 2;
        if (right <= 55 || chartHeight < 15) {
            return;
        }
        Plot gain = new Plot(55, 44, right, 44 + chartHeight);
        Plot phase = new Plot(55, bottom - chartHeight, right, bottom);
        List<FilterAnalysis.Point> points = analysis.response();
        double maxGain = points.stream().mapToDouble(FilterAnalysis.Point::gainDb)
                .filter(Double::isFinite).max().orElse(0.0);
        double gainTop = Math.ceil(maxGain / 20) * 20;
        paintCurve(g, gain, "Gain (dB)", gainTop - 100, gainTop, FilterAnalysis.Point::gainDb, false);
        paintCurve(g, phase, "Phase (°)", -180.0, 180.0, FilterAnalysis.Point::phaseDegrees, true);

        FilterAnalysis.Point minimum = points.stream().filter(point -> !Double.isNaN(point.gainDb()))
                .min(Comparator.comparingDouble(FilterAnalysis.Point::gainDb)).orElse(null);
        if (minimum != null) {
            String label = String.format(Locale.ROOT, "Minimum at %.4g Hz", minimum.frequencyHz());
            int labelX = gain.right() - g.getFontMetrics().stringWidth(label);
            if (labelX > gain.left() + 70) {
                g.setColor(MUTED);
                g.drawString(label, labelX, gain.top() - 6);
            }
        }
        g.setColor(MUTED);
        centered(g, "Frequency (Hz)", (phase.left() + phase.right()) / 2, getHeight() - 7);
    }

    private void paintCurve(Graphics2D g, Plot plot, String label, double low, double high,
                            ToDoubleFunction<FilterAnalysis.Point> value, boolean phase) {
        g.setFont(getFont().deriveFont(11f));
        for (int line = 0; line <= 2; line++) {
            int y = plot.top() + line * (plot.bottom() - plot.top()) / 2;
            g.setColor(BORDER);
            g.drawLine(plot.left(), y, plot.right(), y);
            g.setColor(MUTED);
            String tick = String.format(Locale.ROOT, "%.0f", high - (high - low) * line / 2);
            g.drawString(tick, plot.left() - g.getFontMetrics().stringWidth(tick) - 7, y + 4);
        }
        for (int line = 0; line <= 4; line++) {
            int x = plot.left() + line * (plot.right() - plot.left()) / 4;
            g.setColor(BORDER);
            g.drawLine(x, plot.top(), x, plot.bottom());
            if (phase) {
                g.setColor(MUTED);
                centered(g, String.format(Locale.ROOT, "%.4g", sampleRateHz * (line / 8.0)), x, plot.bottom() + 15);
            }
        }
        g.setColor(INK);
        g.drawString(label, plot.left(), plot.top() - 6);

        Path2D curve = new Path2D.Double();
        double previous = Double.NaN;
        List<FilterAnalysis.Point> points = analysis.response();
        for (int i = 0; i < points.size(); i++) {
            double current = value.applyAsDouble(points.get(i));
            if (Double.isNaN(current)) {
                previous = Double.NaN;
                continue;
            }
            double x = plot.left() + i / (double) (points.size() - 1) * (plot.right() - plot.left());
            double clamped = Math.max(low, Math.min(high, current));
            double y = plot.bottom() - (clamped - low) / (high - low) * (plot.bottom() - plot.top());
            if (Double.isNaN(previous) || (phase && Math.abs(current - previous) > 180)) {
                curve.moveTo(x, y);
            } else {
                curve.lineTo(x, y);
            }
            previous = current;
        }
        g.setColor(phase ? TEAL : BLUE);
        g.setStroke(new BasicStroke(1.7f));
        g.draw(curve);
        g.setStroke(new BasicStroke(1f));
    }

    private void paintPlane(Graphics2D g, int left) {
        Plane plane = plane();
        FilterAnalysis.PoleZeroPlot roots = analysis.poleZeroPlot();
        g.setFont(getFont().deriveFont(11f));
        if (plane.radius() < 15) {
            return;
        }
        int cx = plane.centerX();
        int cy = plane.centerY();
        int radius = plane.radius();
        g.setColor(BORDER);
        g.drawLine(cx - radius, cy, cx + radius, cy);
        g.drawLine(cx, cy - radius, cx, cy + radius);
        g.setColor(MUTED);
        g.drawString("Re", cx + radius - 14, cy + 14);
        g.drawString("Im", cx + 4, cy - radius + 9);
        int unit = (int) Math.round(radius / plane.range());
        g.drawOval(cx - unit, cy - unit, 2 * unit, 2 * unit);

        g.setStroke(new BasicStroke(2f));
        g.setColor(TEAL);
        for (FilterAnalysis.Root zero : roots.zeros()) {
            int x = (int) Math.round(plane.x(zero.real()));
            int y = (int) Math.round(plane.y(zero.imaginary()));
            g.drawOval(x - 5, y - 5, 10, 10);
        }
        g.setColor(BLUE);
        for (FilterAnalysis.Root pole : roots.poles()) {
            int x = (int) Math.round(plane.x(pole.real()));
            int y = (int) Math.round(plane.y(pole.imaginary()));
            g.drawLine(x - 4, y - 4, x + 4, y + 4);
            g.drawLine(x - 4, y + 4, x + 4, y - 4);
        }
        g.setColor(MUTED);
        g.drawString("○ " + roots.zeros().size() + " zeros   × " + roots.poles().size() + " poles",
                left + 13, getHeight() - 33);
        String hint = roots.message() == null ? "Click a marker" : roots.message();
        int right = rootValues.isVisible() ? rootValues.getX() - 7 : getWidth() - 10;
        if (left + 13 + g.getFontMetrics().stringWidth(hint) <= right) {
            g.drawString(hint, left + 13, getHeight() - 13);
        }
    }

    private int dividerX() {
        return getWidth() - Math.max(168, getWidth() / 3);
    }

    private Plane plane() {
        int divider = dividerX();
        int radius = Math.max(0, Math.min(getWidth() - divider - 36, getHeight() - 76) / 2);
        FilterAnalysis.PoleZeroPlot roots = analysis.poleZeroPlot();
        double maxRadius = Stream.concat(roots.poles().stream(), roots.zeros().stream())
                .mapToDouble(FilterAnalysis.Root::radius).max().orElse(1.0);
        return new Plane((divider + getWidth()) / 2, (getHeight() - 13) / 2, radius,
                Math.max(1.2, Math.min(Double.MAX_VALUE, maxRadius * 1.15)));
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        RootValuesPanel.Entry hit = rootAt(event);
        return hit == null ? null : hit + " · click for coordinates";
    }

    RootValuesPanel.Entry rootAt(MouseEvent event) {
        if (rootEntries.isEmpty() || event.getX() <= dividerX()) {
            return null;
        }
        Plane plane = plane();
        return rootEntries.stream()
                .filter(entry -> markerDistance(event, plane, entry) <= 8)
                .min(Comparator.comparingDouble(entry -> markerDistance(event, plane, entry)))
                .orElse(null);
    }

    private static double markerDistance(MouseEvent event, Plane plane, RootValuesPanel.Entry entry) {
        return event.getPoint().distance(plane.x(entry.root().real()), plane.y(entry.root().imaginary()));
    }

    private static void centered(Graphics2D g, String text, int x, int y) {
        g.drawString(text, x - g.getFontMetrics().stringWidth(text) / 2, y);
    }
}
