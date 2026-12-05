package workbench;

import engine.SignalStatistics;
import engine.SignalStatistics.Correlation;
import engine.SignalStatistics.PowerBin;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.util.List;
import java.util.Locale;

import static workbench.WorkbenchColors.*;

final class StatisticsPanel extends JPanel {
    private record Plot(int left, int top, int right, int bottom) {
        int x(double fraction) {
            return (int) Math.round(left + fraction * (right - left));
        }

        int y(double fraction) {
            return (int) Math.round(bottom - fraction * (bottom - top));
        }

        int indexAt(MouseEvent event, int count) {
            if (count < 2 || right <= left || event.getX() < left || event.getX() > right
                    || event.getY() < top || event.getY() > bottom) {
                return -1;
            }
            return (int) Math.round((count - 1.0) * (event.getX() - left) / (right - left));
        }
    }

    private GraphNode scope;
    private List<WorkbenchModel.Sample> samples = List.of();
    private double sampleRateHz;
    private SignalStatistics.Result statistics;
    private String message = "Add a Scope to measure a signal.";

    StatisticsPanel() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(690, 285));
        setMinimumSize(new Dimension(400, 190));
        setToolTipText("");
    }

    void showTrace(GraphNode scope, List<WorkbenchModel.Sample> samples, double stepSizeSeconds) {
        double rate = 1.0 / stepSizeSeconds;
        if (scope == this.scope && rate == sampleRateHz && this.samples.equals(samples)) {
            return;
        }
        this.scope = scope;
        this.samples = samples;
        sampleRateHz = rate;
        statistics = null;
        if (scope == null) {
            message = "Add a Scope to measure a signal.";
        } else if (samples.size() < 2) {
            message = "Collect at least two samples with Step or Run.";
        } else {
            try {
                double[] values = samples.stream().mapToDouble(WorkbenchModel.Sample::value).toArray();
                statistics = SignalStatistics.analyze(values, sampleRateHz);
            } catch (IllegalArgumentException invalid) {
                message = invalid.getMessage();
            }
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(INK);
            g.setFont(getFont().deriveFont(Font.BOLD, 14f));
            g.clipRect(0, 0, getWidth() - 8, getHeight());
            g.drawString(scope == null ? "Scope statistics" : "Scope · " + scope.block.getId(), 15, 22);
            g.setColor(MUTED);
            g.setFont(getFont().deriveFont(12f));
            if (statistics == null) {
                g.drawString(message, 15, 43);
                return;
            }
            g.drawString(String.format(Locale.ROOT, "%d samples  ·  Mean %.4g  ·  Variance %.4g",
                    samples.size(), statistics.mean(), statistics.variance()), 15, 43);
            g.setColor(BORDER);
            g.drawLine(getWidth() / 2, 55, getWidth() / 2, getHeight() - 9);
            paintCorrelation(g, correlationPlot());
            paintDensity(g, densityPlot());
        } finally {
            g.dispose();
        }
    }

    private Plot correlationPlot() {
        return new Plot(38, 82, getWidth() / 2 - 18, getHeight() - 35);
    }

    private Plot densityPlot() {
        return new Plot(getWidth() / 2 + 55, 82, getWidth() - 25, getHeight() - 35);
    }

    private void paintCorrelation(Graphics2D g, Plot plot) {
        title(g, "Autocorrelation (ρ)", 15);
        List<Correlation> points = statistics.correlations();
        if (points.isEmpty()) {
            g.setColor(MUTED);
            g.drawString("Undefined for constant samples.", 15, 96);
            return;
        }
        int lastLag = points.size() - 1;
        axes(g, plot, -1.0, 1.0, "Lag (samples)");
        int labelStep = lastLag <= 4 ? 1 : (lastLag + 3) / 4;
        for (int lag = 0; lag <= lastLag; lag += labelStep) {
            centered(g, Integer.toString(lag), plot.x((double) lag / lastLag), plot.bottom() + 14);
        }
        g.setColor(TEAL);
        g.setStroke(new BasicStroke(2f));
        for (Correlation point : points) {
            int x = plot.x((double) point.lag() / lastLag);
            int y = plot.y((point.coefficient() + 1.0) / 2.0);
            g.drawLine(x, plot.y(0.5), x, y);
            g.fillOval(x - 2, y - 2, 5, 5);
        }
        g.setStroke(new BasicStroke(1f));
    }

    private void paintDensity(Graphics2D g, Plot plot) {
        int left = getWidth() / 2 + 13;
        title(g, getWidth() < 510 ? "PSD (value²/Hz)" : "Power spectral density (value²/Hz)", left);
        List<PowerBin> bins = statistics.powerDensity();
        if (bins.isEmpty()) {
            g.setColor(MUTED);
            g.drawString("Collect " + SignalStatistics.PSD_SEGMENT_LENGTH + " samples for PSD.", left, 96);
            return;
        }
        double peak = bins.stream().mapToDouble(PowerBin::density).max().orElse(0.0);
        double top = peak > 0.0 ? peak : 1.0;
        double nyquist = bins.get(bins.size() - 1).frequencyHz();
        axes(g, plot, 0.0, top, "Frequency (Hz)");
        for (int division = 0; division <= 4; division++) {
            double fraction = division / 4.0;
            centered(g, number(fraction * nyquist), plot.x(fraction), plot.bottom() + 14);
        }
        Path2D line = new Path2D.Double();
        line.moveTo(plot.left(), plot.y(bins.get(0).density() / top));
        for (int index = 1; index < bins.size(); index++) {
            line.lineTo(plot.x(index / (bins.size() - 1.0)), plot.y(bins.get(index).density() / top));
        }
        g.setColor(BLUE);
        g.setStroke(new BasicStroke(1.7f));
        g.draw(line);
    }

    private void title(Graphics2D g, String title, int x) {
        g.setFont(getFont().deriveFont(Font.BOLD, 12f));
        g.setColor(INK);
        g.drawString(title, x, 72);
        g.setFont(getFont().deriveFont(11f));
    }

    private static void axes(Graphics2D g, Plot plot, double low, double high, String label) {
        g.setColor(BORDER);
        g.drawRect(plot.left(), plot.top(), plot.right() - plot.left(), plot.bottom() - plot.top());
        g.drawLine(plot.left(), plot.y(0.5), plot.right(), plot.y(0.5));
        g.setColor(MUTED);
        for (int division = 0; division <= 2; division++) {
            double fraction = division / 2.0;
            String tick = number(low + (high - low) * fraction);
            g.drawString(tick, plot.left() - g.getFontMetrics().stringWidth(tick) - 6, plot.y(fraction) + 4);
        }
        centered(g, label, plot.x(0.5), plot.bottom() + 29);
    }

    private static String number(double value) {
        if (value == (int) value) {
            return Integer.toString((int) value);
        }
        return String.format(Locale.ROOT, "%.3g", value);
    }

    private static void centered(Graphics2D g, String label, int x, int y) {
        g.drawString(label, x - g.getFontMetrics().stringWidth(label) / 2, y);
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        if (statistics == null) {
            return null;
        }
        List<Correlation> correlations = statistics.correlations();
        int lag = correlationPlot().indexAt(event, correlations.size());
        if (lag >= 0) {
            Correlation value = correlations.get(lag);
            return String.format(Locale.ROOT, "Lag %d   ρ = %.6g   Covariance = %.6g",
                    lag, value.coefficient(), value.covariance());
        }
        List<PowerBin> bins = statistics.powerDensity();
        int bin = densityPlot().indexAt(event, bins.size());
        if (bin >= 0) {
            PowerBin value = bins.get(bin);
            return String.format(Locale.ROOT, "%.6g Hz   PSD = %.6g value²/Hz", value.frequencyHz(), value.density());
        }
        return null;
    }
}
