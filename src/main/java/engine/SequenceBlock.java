package engine;

import java.util.List;

public final class SequenceBlock extends AbstractBlock {
    private final OutputPort<Double> output = new OutputPort<>("out", 0.0);
    private List<Double> samples;

    public SequenceBlock(String id, List<Double> samples) {
        super(id, "Sequence");
        setSamples(samples);
    }

    public void setSamples(List<Double> samples) {
        List<Double> copy = List.copyOf(samples);
        if (copy.isEmpty() || copy.stream().anyMatch(value -> !Double.isFinite(value))) {
            throw new IllegalArgumentException("Enter a nonempty sequence containing only finite samples.");
        }
        this.samples = copy;
    }

    public List<Double> getSamples() {
        return samples;
    }

    @Override
    public List<InputPort<?>> getInputPorts() {
        return List.of();
    }

    @Override
    public List<OutputPort<?>> getOutputPorts() {
        return List.of(output);
    }

    public OutputPort<Double> getOutput() {
        return output;
    }

    @Override
    public void evaluate() {
        evaluateAtTick(0, 0.0);
    }

    @Override
    void evaluateAtTick(long tick, double timeSeconds) {
        output.setValue(tick < samples.size() ? samples.get((int) tick) : 0.0);
    }
}
