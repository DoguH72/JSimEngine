package engine;

import java.util.List;

public class MultiplierBlock extends AbstractBlock{
    private final InputPort<Double> inputA;
    private final InputPort<Double> inputB;
    private final OutputPort<Double> outputProduct;

    public MultiplierBlock(String id){
        super(id, "Multiplier");
        this.inputA = new InputPort<>("inA",0.0);
        this.inputB = new InputPort<>("inB",0.0);
        this.outputProduct = new OutputPort<>("product",0.0);
    }

    @Override 
    public List<InputPort<?>> getInputPorts(){
        return List.of(inputA, inputB);

    }

    @Override 
    public List<OutputPort<?>> getOutputPorts(){
        return List.of(outputProduct);

    }

    @Override 
    public void evaluate() {
        double product = inputA.getValue() * inputB.getValue();
        outputProduct.setValue(product);

    }

    public InputPort<Double> getInputA() { return inputA;}
    public InputPort<Double> getInputB() { return inputB;}
    public OutputPort<Double> getOutputProduct() {return outputProduct;}

}