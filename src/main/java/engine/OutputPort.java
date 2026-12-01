package engine;

public class OutputPort<T> {
    private final String name;
    private T value;

    public OutputPort(String name, T defaultValue){
        this.name = name;
        this.value = defaultValue;
    }

    public T getValue(){
        return value;
    }

    public void setValue(T value){
        this.value = value;
    }

    public final String getName(){
        return name;
    }


}

