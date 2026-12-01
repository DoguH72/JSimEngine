package engine;

public class Wire<T> {
    private final OutputPort<T> source;
    private final InputPort<T> target;

    public Wire(OutputPort<T> source, InputPort<T> target){
        this.source = source;
        this.target = target;
    }

    public void transmit(){
        target.setValue(source.getValue());
    }

    public OutputPort<T> getSource() {return source;}
    public InputPort<T> getTarget() {return target;}

}