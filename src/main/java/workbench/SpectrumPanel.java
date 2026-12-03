package workbench;

import engine.Spectrum;

import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import static workbench.WorkbenchColors.*;

/** Displays the one-sided FFT of the latest power-of-two window in a scope trace. */
final class SpectrumPanel extends JPanel {
    private GraphNode scope;
    private List<WorkbenchModel.Sample> samples = List.of();
    private List<Spectrum.Bin> bins = List.of();
    private Spectrum.Bin peak;
    private String message;
    private double sampleRateHz;
    private int sampleCount;

    SpectrumPanel() {
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(690, 285));
        setMinimumSize(new Dimension(400, 190));
    }

    void showTrace(GraphNode scope, List<WorkbenchModel.Sample> samples, double stepSizeSeconds) {
        double newRate = 1.0 / stepSizeSeconds;
        if (scope == this.scope && newRate == sampleRateHz && this.samples.equals(samples)) {
            return;
        }
        this.scope = scope;
        this.samples = samples;
        sampleRateHz = newRate;
        sampleCount = Integer.highestOneBit(samples.size());
        bins = List.of();
        peak = null;
        message = null;

        if (scope == null) {
            message = "Add a Scope to analyze a signal.";
        } else if (sampleCount < 2) {
            message = "Collect at least two samples with Step or Run.";
        } else {
            double[] values = new double[sampleCount];
            int start = samples.size() - sampleCount;
            for (int index = 0; index < sampleCount; index++) {
                values[index] = samples.get(start + index).value();
            }
            try {
                bins = Spectrum.analyze(values, sampleRateHz);
                peak = bins.stream().max(Comparator.comparingDouble(Spectrum.Bin::amplitude)).orElseThrow();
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
            g.setFont(getFont().deriveFont(Font.BOLD, 16f));
            g.drawString("Amplitude spectrum", 20, 25);
            g.setFont(getFont().deriveFont(12f));
            g.setColor(MUTED);
            if (message != null || peak == null) {
                g.drawString(message == null ? "Add a Scope to analyze a signal." : message, 20, 48);
                return;
            }

            String window = String.format(Locale.ROOT, "%d samples  ·  Rate %.4g Hz  ·  Bin width %.4g Hz",
                    sampleCount, sampleRateHz, sampleRateHz / sampleCount);
            g.drawString(window, 20, 46);
            String peakLabel = peak.amplitude() == 0.0 ? "Zero signal"
                    : String.format(Locale.ROOT, "Peak %.4g Hz  ·  Amplitude %.4g",
                            peak.frequencyHz(), peak.amplitude());
            g.drawString(peakLabel, getWidth() - 20 - g.getFontMetrics().stringWidth(peakLabel), 25);

            int left = 62;
            int right = getWidth() - 26;
            int top = 60;
            int bottom = getHeight() - 44;
            if (right <= left || bottom <= top) {
                return;
            }
            double maxAmplitude = peak.amplitude() > 0.0 ? peak.amplitude() : 1.0;
            double nyquist = sampleRateHz / 2.0;
            paintAxes(g, left, right, top, bottom, maxAmplitude, nyquist);

            g.setStroke(new BasicStroke(2f));
            for (Spectrum.Bin bin : bins) {
                int x = left + (int) Math.round(bin.frequencyHz() / nyquist * (right - left));
                int y = bottom - (int) Math.round(bin.amplitude() / maxAmplitude * (bottom - top));
                g.setColor(bin == peak ? BLUE : TEAL);
                g.drawLine(x, bottom, x, y);
                if (y < bottom) {
                    g.fillOval(x - 2, y - 2, 4, 4);
                }
            }
        } finally {
            g.dispose();
        }
    }

    private void paintAxes(Graphics2D g, int left, int right, int top, int bottom,
                           double maxAmplitude, double nyquist) {
        g.setFont(getFont().deriveFont(11f));
        for (int division = 0; division <= 5; division++) {
            double fraction = division / 5.0;
            int x = left + (int) Math.round(fraction * (right - left));
            g.setColor(BORDER);
            g.drawLine(x, top, x, bottom);
            g.setColor(MUTED);
            String label = String.format(Locale.ROOT, "%.4g", fraction * nyquist);
            g.drawString(label, x - g.getFontMetrics().stringWidth(label) / 2, bottom + 15);
        }
        for (int division = 0; division <= 4; division++) {
            double fraction = division / 4.0;
            int y = bottom - (int) Math.round(fraction * (bottom - top));
            g.setColor(BORDER);
            g.drawLine(left, y, right, y);
            g.setColor(MUTED);
            String label = String.format(Locale.ROOT, "%.3g", fraction * maxAmplitude);
            g.drawString(label, left - 8 - g.getFontMetrics().stringWidth(label), y + 4);
        }
        String title = "Frequency (Hz)";
        g.drawString(title, (left + right - g.getFontMetrics().stringWidth(title)) / 2, bottom + 33);
    }
}
