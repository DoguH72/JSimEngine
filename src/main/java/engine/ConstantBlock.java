package engine;

import java.util.List;
import java.util.Collections;

public class ConstantBlock extends AbstractBlock {
    private final OutputPort<Double> outputPort;
    private final double constantValue;

    public ConstantBlock(String id, double constantValue){
        super(id, "Constant (" + constantValue + ")");
        this.constantValue = constantValue;
        this.outputPort = new OutputPort<>("out", constantValue);
        
    }

    @Override 
    public List<InputPort<?>> getInputPorts(){
        return Collections.emptyList();
    }

    @Override 
    public List<OutputPort<?>> getOutputPorts(){
        return List.of(outputPort);
    }

    @Override 
    public void evaluate(){
        outputPort.setValue(constantValue);
    }

    public OutputPort<Double> getOutputPort(){
        return outputPort;
    }

}
