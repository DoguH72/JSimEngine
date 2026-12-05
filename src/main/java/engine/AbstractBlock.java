package engine;

import java.util.List;

public abstract class AbstractBlock {
    private final String id;
    private final String title;

    public AbstractBlock(String id, String title){
        this.id = id;
        this.title = title;
    }

    public abstract List<InputPort<?>> getInputPorts();

    public abstract List<OutputPort<?>> getOutputPorts();

    public abstract void evaluate();

    public void evaluate(double timeSeconds) {
        evaluate();
    }

    void evaluateAtTick(long tick, double timeSeconds) {
        evaluate(timeSeconds);
    }


    public String getId() {return id;}
    public String getTitle() {return title;}

    

}
