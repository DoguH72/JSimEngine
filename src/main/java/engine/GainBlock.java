package engine;

import java.util.List;

public class GainBlock extends AbstractBlock {
    private final InputPort<Double> input;
    private final OutputPort<Double> output;
    private final double gainFactor;

    public GainBlock(String id, double gainFactor){
        super(id, "Gain (" + gainFactor +"x)");
        this.gainFactor = gainFactor;
        this.input = new InputPort<>("in",0.0);
        this.output = new OutputPort<>("out",0.0);
    }
    @Override
    public List<InputPort<?>> getInputPorts() {
        return List.of(input);
    }

    @Override
    public List<OutputPort<?>> getOutputPorts() {
        return List.of(output);
    }

    @Override
    public void evaluate() {
        // Multiply incoming signal by the fixed gain factor
        double result = input.getValue() * gainFactor;
        output.setValue(result);
    }

    public InputPort<Double> getInput() { return input; }
    public OutputPort<Double> getOutput() { return output; }
}