package engine;

import java.util.Random;

public final class GaussianNoiseBlock extends WaveformBlock {
    private final Random random;
    private final double mean;
    private final double standardDeviation;
    private long lastTick = -1;

    public GaussianNoiseBlock(String id, int seed, double mean, double standardDeviation) {
        super(id, "Gaussian Noise");
        if (!Double.isFinite(mean) || !Double.isFinite(standardDeviation) || standardDeviation < 0.0) {
            throw new IllegalArgumentException("Enter a finite mean and a finite, nonnegative standard deviation.");
        }
        random = new Random(seed);
        this.mean = mean;
        this.standardDeviation = standardDeviation;
    }

    @Override
    void evaluateAtTick(long tick, double timeSeconds) {
        if (lastTick != tick) {
            evaluate(timeSeconds);
            lastTick = tick;
        }
    }

    @Override
    protected double sampleAt(double timeSeconds) {
        double sample = Math.fma(standardDeviation, random.nextGaussian(), mean);
        if (!Double.isFinite(sample)) {
            throw new ArithmeticException("The Gaussian noise sample exceeds the finite range.");
        }
        return sample;
    }
}
