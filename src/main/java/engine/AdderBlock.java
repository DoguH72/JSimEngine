package engine;

import java.util.List;

public class AdderBlock extends AbstractBlock {

    private final InputPort<Double> inputA;
    private final InputPort<Double> inputB;
    private final OutputPort<Double> outputSum;

    public AdderBlock(String id) {
        super(id, "Adder");
        this.inputA = new InputPort<>("inA",0.0);
        this.inputB = new InputPort<>("inB",0.0);
        this.outputSum = new OutputPort<>("sum",0.0);
    }

    @Override 
    public List<InputPort<?>> getInputPorts(){
        return List.of(inputA, inputB);
    }

    @Override 
    public List<OutputPort<?>> getOutputPorts(){
        return List.of(outputSum);
    }

    @Override 
    public void evaluate(){
        double sum = inputA.getValue() + inputB.getValue();
        outputSum.setValue(sum);
    }

    public InputPort<Double> getInputA() {return inputA;}
    public InputPort<Double> getInputB() {return inputB;}
    public OutputPort<Double> getOutputSum() {return outputSum;}

}