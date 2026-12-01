package engine;

public final class SquareWaveBlock extends WaveformBlock {
    private final double frequencyHz;
    private final double highValue;
    private final double lowValue;

    /** Generates a 50% duty-cycle wave, starting with the high half of the period. */
    public SquareWaveBlock(String id, double frequencyHz, double highValue, double lowValue) {
        super(id, "Square Wave");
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

    @Override
    protected double sampleAt(double timeSeconds) {
        double cycles = cyclesAt(frequencyHz, timeSeconds);
        double positionInCycle = cycles - Math.floor(cycles);
        return positionInCycle < 0.5 ? highValue : lowValue;
    }
}
