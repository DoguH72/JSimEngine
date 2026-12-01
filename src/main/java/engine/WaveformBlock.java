package engine;

import java.util.List;

abstract class WaveformBlock extends AbstractBlock {
    private final OutputPort<Double> output = new OutputPort<>("out", 0.0);

    WaveformBlock(String id, String title) {
        super(id, title);
    }

    @Override
    public final List<InputPort<?>> getInputPorts() {
        return List.of();
    }

    @Override
    public final List<OutputPort<?>> getOutputPorts() {
        return List.of(output);
    }

    @Override
    public final void evaluate() {
        evaluate(0.0);
    }

    @Override
    public final void evaluate(double timeSeconds) {
        output.setValue(sampleAt(timeSeconds));
    }

    public final OutputPort<Double> getOutput() {
        return output;
    }

    protected static double cyclesAt(double frequencyHz, double timeSeconds) {
        double cycles = frequencyHz * timeSeconds;
        if (!Double.isFinite(cycles)) {
            throw new ArithmeticException("Waveform cycle count must be finite.");
        }
        return cycles;
    }

    protected abstract double sampleAt(double timeSeconds);
}
