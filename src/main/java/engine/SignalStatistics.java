package engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class SignalStatistics {
    public static final int PSD_SEGMENT_LENGTH = 64;
    private static final int MAX_LAG = 16;

    public record Correlation(int lag, double covariance, double coefficient) {
    }

    public record PowerBin(double frequencyHz, double density) {
    }

    public record Result(double mean, double variance, List<Correlation> correlations, List<PowerBin> powerDensity) {
    }

    private SignalStatistics() {
    }

    public static Result analyze(double[] samples, double sampleRateHz) {
        if (samples.length < 2 || !Double.isFinite(sampleRateHz) || sampleRateHz <= 0.0) {
            throw new IllegalArgumentException("Statistics need at least two samples and a positive, finite rate.");
        }
        double maxAmplitude = 0.0;
        for (double sample : samples) {
            if (!Double.isFinite(sample)) {
                throw new IllegalArgumentException("Statistics need finite sample values.");
            }
            maxAmplitude = Math.max(maxAmplitude, Math.abs(sample));
        }
        double scale = maxAmplitude == 0.0 ? 1.0 : maxAmplitude;
        double normalizedMean = Arrays.stream(samples).map(sample -> sample / scale).average().orElseThrow();
        double[] centered = Arrays.stream(samples).map(sample -> sample / scale - normalizedMean).toArray();
        double sumSquares = Arrays.stream(centered).map(sample -> sample * sample).sum();
        double variance = sumSquares / samples.length * scale * scale;
        if (!Double.isFinite(variance)) {
            throw new IllegalArgumentException("Variance exceeds the finite range.");
        }
        return new Result(normalizedMean * scale, variance, correlations(centered, sumSquares, scale),
                powerDensity(centered, scale, sampleRateHz));
    }

    private static List<Correlation> correlations(double[] centered, double sumSquares, double scale) {
        if (sumSquares == 0.0) {
            return List.of();
        }
        List<Correlation> correlations = new ArrayList<>();
        for (int lag = 0; lag <= Math.min(MAX_LAG, centered.length - 1); lag++) {
            double sumProducts = lag == 0 ? sumSquares : 0.0;
            if (lag > 0) {
                for (int index = lag; index < centered.length; index++) {
                    sumProducts += centered[index] * centered[index - lag];
                }
            }
            correlations.add(new Correlation(lag, sumProducts / centered.length * scale * scale,
                    sumProducts / sumSquares));
        }
        return List.copyOf(correlations);
    }

    private static List<PowerBin> powerDensity(double[] centered, double scale, double sampleRateHz) {
        int length = PSD_SEGMENT_LENGTH;
        double binWidth = sampleRateHz / length;
        if (centered.length < length || binWidth == 0.0) {
            return List.of();
        }
        double[] window = new double[length];
        double windowPower = 0.0;
        for (int index = 0; index < length; index++) {
            double weight = 0.5 - 0.5 * Math.cos(2.0 * Math.PI * index / length);
            window[index] = weight;
            windowPower += weight * weight / length;
        }

        double[] segment = new double[length];
        double[] density = new double[length / 2 + 1];
        int hop = length / 2;
        int segments = (centered.length - length) / hop + 1;
        int first = centered.length - length - (segments - 1) * hop;
        for (int start = first; start <= centered.length - length; start += hop) {
            for (int index = 0; index < length; index++) {
                segment[index] = centered[start + index] * window[index];
            }
            List<Spectrum.Bin> bins = Spectrum.analyze(segment, sampleRateHz);
            for (int bin = 0; bin < density.length; bin++) {
                double amplitude = bins.get(bin).amplitude();
                double foldingFactor = bin == 0 || bin == length / 2 ? 1.0 : 2.0;
                density[bin] += amplitude * amplitude / (windowPower * foldingFactor * segments);
            }
        }

        List<PowerBin> bins = new ArrayList<>(density.length);
        for (int bin = 0; bin < density.length; bin++) {
            double amplitudePerRootHertz = Math.sqrt(density[bin]) * scale / Math.sqrt(binWidth);
            double value = amplitudePerRootHertz * amplitudePerRootHertz;
            if (!Double.isFinite(value)) {
                throw new IllegalArgumentException("Power spectral density exceeds the finite range.");
            }
            bins.add(new PowerBin(bin * binWidth, value));
        }
        return List.copyOf(bins);
    }
}
