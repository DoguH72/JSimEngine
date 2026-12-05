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

    public long getTick() {
        return clock.getTick();
    }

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

    public List<AbstractBlock> getTopologicallySortedBlocks() {
        List<AbstractBlock> sortedBlocks = new ArrayList<>(blocks.size());
        for (List<AbstractBlock> batch : getExecutionBatches()) {
            sortedBlocks.addAll(batch);
        }
        return sortedBlocks;
    }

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

    public void step() {
        stepUsing(null);
    }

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
                wire.transmit();
            } else {
                outgoingWiresByBlock.computeIfAbsent(sourceBlock, ignored -> new ArrayList<>()).add(wire);
            }
        }

        long tick = clock.getTick();
        double timeSeconds = clock.getTimeSeconds();
        List<StatefulBlock> statefulBlocks = new ArrayList<>();
        for (List<AbstractBlock> batch : batches) {
            boolean parallel = executor != null && batch.size() > 1;
            if (parallel) {
                evaluateInParallel(batch, tick, timeSeconds, executor);
            }
            for (AbstractBlock block : batch) {
                if (!parallel) {
                    block.evaluateAtTick(tick, timeSeconds);
                }
                for (Wire<?> wire : outgoingWiresByBlock.getOrDefault(block, List.of())) {
                    wire.transmit();
                }
                if (block instanceof StatefulBlock statefulBlock) {
                    statefulBlocks.add(statefulBlock);
                }
            }
        }

        for (StatefulBlock statefulBlock : statefulBlocks) {
            statefulBlock.prepareNextState(clock.getStepSizeSeconds());
        }
        clock.advance();
        for (StatefulBlock statefulBlock : statefulBlocks) {
            statefulBlock.commitNextState();
        }
    }

    private static void evaluateInParallel(List<AbstractBlock> batch, long tick, double timeSeconds,
                                           ExecutorService executor) {
        List<CompletableFuture<Void>> tasks = new ArrayList<>(batch.size());
        try {
            for (AbstractBlock block : batch) {
                tasks.add(CompletableFuture.runAsync(() -> block.evaluateAtTick(tick, timeSeconds), executor));
            }
        } catch (RejectedExecutionException failure) {
            tasks.add(CompletableFuture.failedFuture(failure));
        }
        CompletableFuture.allOf(tasks.toArray(CompletableFuture<?>[]::new)).join();
    }

    public List<AbstractBlock> getBlocks() {return blocks;}
    public List<Wire<?>> getWires() {return wires;}
}
