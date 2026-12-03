package engine;

public final class SineWaveBlock extends WaveformBlock {
    private double amplitude;
    private double frequencyHz;
    private final double phaseRadians;

    public SineWaveBlock(String id, double amplitude, double frequencyHz, double phaseRadians) {
        super(id, "Sine Wave");
        if (!Double.isFinite(phaseRadians)) {
            throw new IllegalArgumentException("Sine phase must be finite.");
        }
        this.phaseRadians = phaseRadians;
        setParameters(amplitude, frequencyHz);
    }

    /** Updates the parameters between simulation ticks. */
    public void setParameters(double amplitude, double frequencyHz) {
        if (!Double.isFinite(amplitude) || !Double.isFinite(frequencyHz) || frequencyHz < 0.0) {
            throw new IllegalArgumentException("Enter a finite amplitude and a finite, nonnegative frequency.");
        }
        this.amplitude = amplitude;
        this.frequencyHz = frequencyHz;
    }

    public double getAmplitude() {
        return amplitude;
    }

    public double getFrequencyHz() {
        return frequencyHz;
    }

    @Override
    protected double sampleAt(double timeSeconds) {
        double cycles = cyclesAt(frequencyHz, timeSeconds);
        double angle = 2.0 * Math.PI * (cycles % 1.0) + phaseRadians;
        return amplitude * Math.sin(angle);
    }
}
