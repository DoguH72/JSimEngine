package engine;

/** Emits a single discrete-time sample at tick zero. */
public final class ImpulseBlock extends WaveformBlock {
    private double amplitude;

    public ImpulseBlock(String id, double amplitude) {
        super(id, "Impulse");
        setAmplitude(amplitude);
    }

    /** Updates the amplitude between simulation ticks. */
    public void setAmplitude(double amplitude) {
        if (!Double.isFinite(amplitude)) {
            throw new IllegalArgumentException("The impulse amplitude must be finite.");
        }
        this.amplitude = amplitude;
    }

    public double getAmplitude() {
        return amplitude;
    }

    @Override
    protected double sampleAt(double timeSeconds) {
        return timeSeconds == 0.0 ? amplitude : 0.0;
    }
}
