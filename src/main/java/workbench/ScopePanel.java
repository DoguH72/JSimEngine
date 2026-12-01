package workbench;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.List;
import java.util.Locale;

import static workbench.WorkbenchColors.*;

final class ScopePanel extends JPanel {
    private GraphNode scope;
    private List<WorkbenchModel.Sample> samples = List.of();

    ScopePanel() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(690, 285));
        setMinimumSize(new Dimension(400, 190));
    }

    void showTrace(GraphNode scope, List<WorkbenchModel.Sample> samples) {
        this.scope = scope;
        this.samples = samples;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setFont(getFont().deriveFont(Font.BOLD, 16f));
            g.setColor(INK);
            g.drawString("Scope", 20, 28);
            g.setFont(getFont().deriveFont(12f));
            g.setColor(MUTED);
            if (scope == null || samples.isEmpty()) {
                String hint = scope == null ? "Add a Scope to plot a signal." : "Click Step or Run to collect samples.";
                g.drawString(hint, 20, 53);
                return;
            }

            WorkbenchModel.Sample first = samples.get(0);
            WorkbenchModel.Sample last = samples.get(samples.size() - 1);
            String readout = String.format(Locale.ROOT, "%s  ·  %d samples  ·  Latest %.4g",
                    scope.block.getId(), samples.size(), last.value());
            g.drawString(readout, Math.max(92, getWidth() - 22 - g.getFontMetrics().stringWidth(readout)), 27);

            int left = 62;
            int right = getWidth() - 25;
            int top = 50;
            int bottom = getHeight() - 48;
            if (right <= left || bottom <= top) {
                return;
            }
            double minTime = first.timeSeconds();
            double maxTime = last.timeSeconds() > minTime ? last.timeSeconds() : minTime + 0.01;
            double peak = 1.0;
            for (WorkbenchModel.Sample sample : samples) {
                if (Double.isFinite(sample.value())) {
                    peak = Math.max(peak, Math.abs(sample.value()));
                }
            }

            paintAxes(g, left, right, top, bottom, minTime, maxTime, peak);
            Path2D trace = new Path2D.Double();
            boolean started = false;
            g.setColor(TEAL);
            for (WorkbenchModel.Sample sample : samples) {
                if (!Double.isFinite(sample.value())) {
                    started = false;
                    continue;
                }
                double x = left + (sample.timeSeconds() - minTime) / (maxTime - minTime) * (right - left);
                double y = top + (1.0 - sample.value() / peak) * (bottom - top) / 2.0;
                if (started) {
                    trace.lineTo(x, y);
                } else {
                    trace.moveTo(x, y);
                    started = true;
                }
                if (samples.size() <= 100) {
                    g.fillOval((int) Math.round(x) - 3, (int) Math.round(y) - 3, 6, 6);
                }
            }
            g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(trace);
        } finally {
            g.dispose();
        }
    }

    private void paintAxes(Graphics2D g, int left, int right, int top, int bottom,
                           double minTime, double maxTime, double peak) {
        g.setFont(getFont().deriveFont(11f));
        for (int division = 0; division <= 5; division++) {
            double fraction = division / 5.0;
            int x = left + (int) Math.round(fraction * (right - left));
            g.setColor(BORDER);
            g.drawLine(x, top, x, bottom);
            g.setColor(MUTED);
            String label = String.format(Locale.ROOT, "%.4g", minTime + fraction * (maxTime - minTime));
            g.drawString(label, x - g.getFontMetrics().stringWidth(label) / 2, bottom + 16);
        }
        for (int division = 0; division <= 4; division++) {
            double fraction = division / 4.0;
            int y = top + (int) Math.round(fraction * (bottom - top));
            g.setColor(BORDER);
            g.drawLine(left, y, right, y);
            g.setColor(MUTED);
            String label = String.format(Locale.ROOT, "%.3g", peak * (1.0 - 2.0 * fraction));
            g.drawString(label, left - 8 - g.getFontMetrics().stringWidth(label), y + 4);
        }
        g.drawString("Time (s)", (left + right) / 2 - 20, bottom + 36);
    }
}
