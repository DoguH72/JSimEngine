package engine;

public final class SquareWaveBlock extends WaveformBlock {
    private double frequencyHz;
    private double highValue;
    private double lowValue;

    /** Generates a 50% duty-cycle wave, starting with the high half of the period. */
    public SquareWaveBlock(String id, double frequencyHz, double highValue, double lowValue) {
        super(id, "Square Wave");
        setParameters(frequencyHz, highValue, lowValue);
    }

    /** Updates the parameters between simulation ticks. */
    public void setParameters(double frequencyHz, double highValue, double lowValue) {
        if (!Double.isFinite(frequencyHz) || frequencyHz <= 0.0) {
            throw new IllegalArgumentException("Square wave frequency must be positive and finite.");
        }
        if (!Double.isFinite(highValue) || !Double.isFinite(lowValue) || highValue < lowValue) {
            throw new IllegalArgumentException("Square wave levels must be finite and high must be at least low.");
        }
        this.frequencyHz = frequencyHz;
        this.highValue = highValue;
        this.lowValue = lowValue;
    }

    public double getFrequencyHz() {
        return frequencyHz;
    }

    public double getHighValue() {
        return highValue;
    }

    public double getLowValue() {
        return lowValue;
    }

    @Override
    protected double sampleAt(double timeSeconds) {
        double cycles = cyclesAt(frequencyHz, timeSeconds);
        double positionInCycle = cycles - Math.floor(cycles);
        return positionInCycle < 0.5 ? highValue : lowValue;
    }
}
