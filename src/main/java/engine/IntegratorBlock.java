package engine;

public final class IntegratorBlock extends MemoryBlock<Double> {
    public IntegratorBlock(String id, double initialValue) {
        super(id, "Integrator", initialValue, 0.0);
        if (!Double.isFinite(initialValue)) {
            throw new IllegalArgumentException("The initial integral must be finite.");
        }
    }

    @Override
    protected Double computeNextState(Double state, Double input, double stepSizeSeconds) {
        double integral = Math.fma(input, stepSizeSeconds, state);
        if (!Double.isFinite(integral)) {
            throw new ArithmeticException("The integral exceeds the finite range.");
        }
        return integral;
    }
}
