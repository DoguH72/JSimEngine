package engine;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

public class ExecutionGraph {
    private final List<AbstractBlock> blocks = new ArrayList<>();
    private final List<Wire<?>> wires = new ArrayList<>();
    private final SimulationClock clock;
    private final AtomicBoolean stepping = new AtomicBoolean();

    public ExecutionGraph() {
        this(SimulationClock.DEFAULT_STEP_SIZE_SECONDS);
    }

    public ExecutionGraph(double stepSizeSeconds) {
        clock = new SimulationClock(stepSizeSeconds);
    }

    /** Returns the tick index that the next call to step will evaluate. */
    public long getTick() {
        return clock.getTick();
    }

    /** Returns the simulation time that the next call to step will evaluate. */
    public double getTimeSeconds() {
        return clock.getTimeSeconds();
    }

    public double getStepSizeSeconds() {
        return clock.getStepSizeSeconds();
    }

    public void addBlock(AbstractBlock block) {
        blocks.add(block);
    }

    public <T> void connect(OutputPort<T> source, InputPort<T> target) {
        Wire<T> wire = new Wire<>(source, target);
        wires.add(wire);
    }

    public void disconnect(InputPort<?> target) {
        wires.removeIf(wire -> wire.getTarget() == target);
    }

    public void removeBlock(AbstractBlock block) {
        if (blocks.remove(block)) {
            List<InputPort<?>> inputs = block.getInputPorts();
            List<OutputPort<?>> outputs = block.getOutputPorts();
            wires.removeIf(wire -> inputs.contains(wire.getTarget()) || outputs.contains(wire.getSource()));
        }
    }

    /** Orders blocks by the values they need from other blocks on this tick. */
    public List<AbstractBlock> getTopologicallySortedBlocks() {
        List<AbstractBlock> sortedBlocks = new ArrayList<>(blocks.size());
        for (List<AbstractBlock> batch : getExecutionBatches()) {
            sortedBlocks.addAll(batch);
        }
        return sortedBlocks;
    }

    /** Groups blocks that can evaluate together with the inputs available in each batch. */
    public List<List<AbstractBlock>> getExecutionBatches() {
        return getExecutionBatches(indexOutputPorts());
    }

    private List<List<AbstractBlock>> getExecutionBatches(
            Map<OutputPort<?>, AbstractBlock> outputPortToBlockMap) {
        Map<AbstractBlock, Integer> inDegree = new HashMap<>();
        Map<AbstractBlock, List<AbstractBlock>> adjacencyList = new HashMap<>();

        for (AbstractBlock block : blocks) {
            inDegree.put(block, 0);
            adjacencyList.put(block, new ArrayList<>());
        }

        Map<InputPort<?>, AbstractBlock> inputPortToBlockMap = new HashMap<>();
        for (AbstractBlock block : blocks) {
            for (InputPort<?> port : block.getInputPorts()) {
                inputPortToBlockMap.put(port, block);
            }
        }

        for (Wire<?> wire : wires) {
            AbstractBlock sourceBlock = outputPortToBlockMap.get(wire.getSource());
            AbstractBlock targetBlock = inputPortToBlockMap.get(wire.getTarget());

            // A memory block's input only affects its output on a later tick.
            if (sourceBlock != null && targetBlock != null && !(targetBlock instanceof MemoryBlock<?>)) {
                adjacencyList.get(sourceBlock).add(targetBlock);
                inDegree.put(targetBlock, inDegree.get(targetBlock) + 1);
            }
        }

        Queue<AbstractBlock> queue = new ArrayDeque<>();
        for (AbstractBlock block : blocks) {
            if (inDegree.get(block) == 0) {
                queue.add(block);
            }
        }

        List<List<AbstractBlock>> batches = new ArrayList<>();
        int scheduledBlocks = 0;
        while (!queue.isEmpty()) {
            // Blocks unlocked by this batch join the queue for the next one.
            int batchSize = queue.size();
            List<AbstractBlock> batch = new ArrayList<>(batchSize);
            for (int position = 0; position < batchSize; position++) {
                AbstractBlock current = queue.remove();
                batch.add(current);
                for (AbstractBlock neighbor : adjacencyList.get(current)) {
                    int remainingDependencies = inDegree.get(neighbor) - 1;
                    inDegree.put(neighbor, remainingDependencies);
                    if (remainingDependencies == 0) {
                        queue.add(neighbor);
                    }
                }
            }
            batches.add(batch);
            scheduledBlocks += batchSize;
        }

        if (scheduledBlocks != blocks.size()) {
            throw new IllegalStateException("Cyclic dependency detected in execution graph!");
        }

        return batches;
    }

    private Map<OutputPort<?>, AbstractBlock> indexOutputPorts() {
        Map<OutputPort<?>, AbstractBlock> outputPortToBlockMap = new HashMap<>();
        for (AbstractBlock block : blocks) {
            for (OutputPort<?> port : block.getOutputPorts()) {
                outputPortToBlockMap.put(port, block);
            }
        }
        return outputPortToBlockMap;
    }

    /** Evaluates one tick and advances the clock after preparing all state updates. */
    public void step() {
        stepUsing(null);
    }

    /**
     * Evaluates one tick, using the supplied executor for batches with multiple blocks.
     * Call from outside the worker pool and keep the executor running until the step returns.
     * Blocks may read their inputs and update their own outputs without mutating shared signals.
     * Graph edits and calls to step belong between completed ticks.
     *
     * @throws java.util.concurrent.CompletionException if a worker fails or a task is rejected
     */
    public void step(ExecutorService executor) {
        stepUsing(Objects.requireNonNull(executor, "executor"));
    }

    private void stepUsing(ExecutorService executor) {
        if (!stepping.compareAndSet(false, true)) {
            throw new IllegalStateException("This graph is already evaluating a tick.");
        }
        try {
            evaluateTick(executor);
        } finally {
            stepping.set(false);
        }
    }

    private void evaluateTick(ExecutorService executor) {
        Map<OutputPort<?>, AbstractBlock> outputPortToBlockMap = indexOutputPorts();
        List<List<AbstractBlock>> batches = getExecutionBatches(outputPortToBlockMap);
        Map<AbstractBlock, List<Wire<?>>> outgoingWiresByBlock = new HashMap<>();

        for (Wire<?> wire : wires) {
            AbstractBlock sourceBlock = outputPortToBlockMap.get(wire.getSource());
            if (sourceBlock == null) {
                // A source outside the graph already holds the value for this step.
                wire.transmit();
            } else {
                outgoingWiresByBlock.computeIfAbsent(sourceBlock, ignored -> new ArrayList<>()).add(wire);
            }
        }

        double timeSeconds = clock.getTimeSeconds();
        List<MemoryBlock<?>> memoryBlocks = new ArrayList<>();
        for (List<AbstractBlock> batch : batches) {
            boolean parallel = executor != null && batch.size() > 1;
            if (parallel) {
                evaluateInParallel(batch, timeSeconds, executor);
            }
            for (AbstractBlock block : batch) {
                if (!parallel) {
                    block.evaluate(timeSeconds);
                }
                for (Wire<?> wire : outgoingWiresByBlock.getOrDefault(block, List.of())) {
                    wire.transmit();
                }
                if (block instanceof MemoryBlock<?> memoryBlock) {
                    memoryBlocks.add(memoryBlock);
                }
            }
        }

        for (MemoryBlock<?> memoryBlock : memoryBlocks) {
            memoryBlock.prepareNextState(clock.getStepSizeSeconds());
        }
        // Check the clock can advance before committing the prepared state.
        clock.advance();
        for (MemoryBlock<?> memoryBlock : memoryBlocks) {
            memoryBlock.commitNextState();
        }
    }

    private static void evaluateInParallel(List<AbstractBlock> batch, double timeSeconds, ExecutorService executor) {
        List<CompletableFuture<Void>> tasks = new ArrayList<>(batch.size());
        try {
            for (AbstractBlock block : batch) {
                tasks.add(CompletableFuture.runAsync(() -> block.evaluate(timeSeconds), executor));
            }
        } catch (RejectedExecutionException failure) {
            tasks.add(CompletableFuture.failedFuture(failure));
        }
        // Wait for every submitted worker even when a worker or submission fails.
        CompletableFuture.allOf(tasks.toArray(CompletableFuture<?>[]::new)).join();
    }

    public List<AbstractBlock> getBlocks() {return blocks;}
    public List<Wire<?>> getWires() {return wires;}
}
