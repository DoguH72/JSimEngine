package engine;

public final class DelayBlock<T> extends MemoryBlock<T> {
    public DelayBlock(String id, T initialValue) {
        super(id, "Delay", initialValue, initialValue);
    }

    @Override
    protected T computeNextState(T state, T input, double stepSizeSeconds) {
        return input;
    }
}
