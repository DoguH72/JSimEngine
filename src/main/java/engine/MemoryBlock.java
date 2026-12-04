package engine;

import java.util.List;

abstract class MemoryBlock<T> extends StatefulBlock {
    private final InputPort<T> input;
    private final OutputPort<T> output;
    private T state;
    private T nextState;

    MemoryBlock(String id, String title, T initialValue, T defaultInputValue) {
        super(id, title);
        input = new InputPort<>("in", defaultInputValue);
        output = new OutputPort<>("out", initialValue);
        state = initialValue;
    }

    @Override
    public final List<InputPort<?>> getInputPorts() {
        return List.of(input);
    }

    @Override
    public final List<OutputPort<?>> getOutputPorts() {
        return List.of(output);
    }

    @Override
    public final void evaluate() {
        output.setValue(state);
    }

    public final InputPort<T> getInput() {
        return input;
    }

    public final OutputPort<T> getOutput() {
        return output;
    }

    @Override
    final void prepareNextState(double stepSizeSeconds) {
        nextState = computeNextState(state, input.getValue(), stepSizeSeconds);
    }

    @Override
    final void commitNextState() {
        state = nextState;
    }

    protected abstract T computeNextState(T state, T input, double stepSizeSeconds);
}
