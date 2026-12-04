package engine;

/** Outputs zero until the configured start time, then holds the amplitude. */
public final class StepBlock extends WaveformBlock {
    private double amplitude;
    private double startTimeSeconds;

    public StepBlock(String id, double amplitude, double startTimeSeconds) {
        super(id, "Step");
        setParameters(amplitude, startTimeSeconds);
    }

    /** Updates the parameters between simulation ticks. */
    public void setParameters(double amplitude, double startTimeSeconds) {
        if (!Double.isFinite(amplitude)) {
            throw new IllegalArgumentException("The step amplitude must be finite.");
        }
        if (!Double.isFinite(startTimeSeconds) || startTimeSeconds < 0.0) {
            throw new IllegalArgumentException("The step start time must be finite and nonnegative.");
        }
        this.amplitude = amplitude;
        this.startTimeSeconds = startTimeSeconds;
    }

    public double getAmplitude() {
        return amplitude;
    }

    public double getStartTimeSeconds() {
        return startTimeSeconds;
    }

    @Override
    protected double sampleAt(double timeSeconds) {
        return timeSeconds >= startTimeSeconds ? amplitude : 0.0;
    }
}
