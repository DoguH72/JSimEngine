package engine;

/** Simulates H(s) = gain / (1 + timeConstantSeconds * s) using Forward Euler. */
public final class TransferFunctionBlock extends MemoryBlock<Double> {
    private double gain;
    private double timeConstantSeconds;

    public TransferFunctionBlock(String id, double gain, double timeConstantSeconds) {
        super(id, "Transfer Function", 0.0, 0.0);
        setParameters(gain, timeConstantSeconds);
    }

    /** Updates the parameters between ticks without resetting the output state. */
    public void setParameters(double gain, double timeConstantSeconds) {
        if (!Double.isFinite(gain)) {
            throw new IllegalArgumentException("The DC gain must be finite.");
        }
        if (!Double.isFinite(timeConstantSeconds) || timeConstantSeconds <= 0.0) {
            throw new IllegalArgumentException("The time constant must be positive and finite.");
        }
        this.gain = gain;
        this.timeConstantSeconds = timeConstantSeconds;
    }

    public double getGain() {
        return gain;
    }

    public double getTimeConstantSeconds() {
        return timeConstantSeconds;
    }

    @Override
    protected Double computeNextState(Double state, Double input, double stepSizeSeconds) {
        double rateOfChange = (gain * input - state) / timeConstantSeconds;
        double next = Math.fma(rateOfChange, stepSizeSeconds, state);
        if (!Double.isFinite(next)) {
            throw new ArithmeticException("The transfer function output exceeds the finite range.");
        }
        return next;
    }
}
