package engine;

import java.util.ArrayList;
import java.util.List;

/** Computes the one-sided amplitude spectrum of uniformly spaced real samples. */
public final class Spectrum {
    public record Bin(double frequencyHz, double amplitude) {
    }

    private Spectrum() {
    }

    /** The sample count must be a power of two and at least two. */
    public static List<Bin> analyze(double[] samples, double sampleRateHz) {
        int count = samples.length;
        if (count < 2 || Integer.bitCount(count) != 1) {
            throw new IllegalArgumentException("The FFT needs a power-of-two sample count.");
        }
        if (!Double.isFinite(sampleRateHz) || sampleRateHz <= 0.0) {
            throw new IllegalArgumentException("The sample rate must be positive and finite.");
        }

        double[] real = new double[count];
        double[] imaginary = new double[count];
        int indexBits = Integer.numberOfTrailingZeros(count);
        for (int index = 0; index < count; index++) {
            if (!Double.isFinite(samples[index])) {
                throw new IllegalArgumentException("The spectrum needs finite sample values.");
            }
            // Bit reversal puts the samples in the order used by the iterative FFT.
            int reversedIndex = Integer.reverse(index) >>> (Integer.SIZE - indexBits);
            real[reversedIndex] = samples[index] / count;
        }

        for (int half = 1; half < count; half *= 2) {
            int width = 2 * half;
            for (int offset = 0; offset < half; offset++) {
                double angle = -2.0 * Math.PI * offset / width;
                double cosine = Math.cos(angle);
                double sine = Math.sin(angle);
                for (int first = offset; first < count; first += width) {
                    int second = first + half;
                    double rotatedReal = real[second] * cosine - imaginary[second] * sine;
                    double rotatedImaginary = real[second] * sine + imaginary[second] * cosine;
                    real[second] = real[first] - rotatedReal;
                    imaginary[second] = imaginary[first] - rotatedImaginary;
                    real[first] += rotatedReal;
                    imaginary[first] += rotatedImaginary;
                }
            }
        }

        List<Bin> bins = new ArrayList<>(count / 2 + 1);
        for (int index = 0; index <= count / 2; index++) {
            double amplitude = Math.hypot(real[index], imaginary[index]);
            // Interior bins have a matching negative-frequency bin.
            if (index > 0 && index < count / 2) {
                amplitude *= 2;
            }
            if (!Double.isFinite(amplitude)) {
                throw new IllegalArgumentException("A spectral amplitude exceeds the finite range.");
            }
            bins.add(new Bin(sampleRateHz * ((double) index / count), amplitude));
        }
        return List.copyOf(bins);
    }
}
