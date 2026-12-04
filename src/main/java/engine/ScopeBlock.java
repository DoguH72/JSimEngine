package engine;

import java.util.List;

public final class ScopeBlock extends AbstractBlock {
    private final InputPort<Double> input = new InputPort<>("in", 0.0);
    private double sample;

    public ScopeBlock(String id) {
        super(id, "Scope");
    }

    @Override
    public List<InputPort<?>> getInputPorts() {
        return List.of(input);
    }

    @Override
    public List<OutputPort<?>> getOutputPorts() {
        return List.of();
    }

    @Override
    public void evaluate() {
        sample = input.getValue();
    }

    public InputPort<Double> getInput() {
        return input;
    }

    public double getSample() {
        return sample;
    }
}
