package engine;

public final class SineWaveBlock extends WaveformBlock {
    private final double amplitude;
    private final double frequencyHz;
    private final double phaseRadians;

    public SineWaveBlock(String id, double amplitude, double frequencyHz, double phaseRadians) {
        super(id, "Sine Wave");
        if (!Double.isFinite(amplitude) || !Double.isFinite(phaseRadians)
                || !Double.isFinite(frequencyHz) || frequencyHz < 0.0) {
            throw new IllegalArgumentException("Sine parameters must be finite and frequency nonnegative.");
        }
        this.amplitude = amplitude;
        this.frequencyHz = frequencyHz;
        this.phaseRadians = phaseRadians;
    }

    @Override
    protected double sampleAt(double timeSeconds) {
        double cycles = cyclesAt(frequencyHz, timeSeconds);
        double angle = 2.0 * Math.PI * (cycles % 1.0) + phaseRadians;
        return amplitude * Math.sin(angle);
    }
}
