package engine;

public final class SimulationClock {
    public static final double DEFAULT_STEP_SIZE_SECONDS = 0.01;

    private final double stepSizeSeconds;
    private long tick;

    public SimulationClock(double stepSizeSeconds) {
        if (!Double.isFinite(stepSizeSeconds) || stepSizeSeconds <= 0.0) {
            throw new IllegalArgumentException("Step size must be positive and finite.");
        }
        this.stepSizeSeconds = stepSizeSeconds;
    }

    public long getTick() {
        return tick;
    }

    public double getTimeSeconds() {
        return tick * stepSizeSeconds;
    }

    public double getStepSizeSeconds() {
        return stepSizeSeconds;
    }

    public void advance() {
        long nextTick = Math.incrementExact(tick);
        if (!Double.isFinite(nextTick * stepSizeSeconds)) {
            throw new ArithmeticException("Simulation time exceeds the finite range.");
        }
        tick = nextTick;
    }
}
