package engine;


import java.util.*;

public class ExecutionGraph {
    private final List<AbstractBlock> blocks = new ArrayList<>();
    private final List<Wire<?>> wires = new ArrayList<>();
    private final SimulationClock clock;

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

    public <T> void connect(OutputPort<T> source, InputPort<T> target){
        Wire<T> wire = new Wire<>(source,target);
        wires.add(wire);
    }

    /** Orders blocks by the values they need from other blocks on this tick. */
    public List<AbstractBlock> getTopologicallySortedBlocks() {
        return getTopologicallySortedBlocks(indexOutputPorts());
    }

    private List<AbstractBlock> getTopologicallySortedBlocks(
            Map<OutputPort<?>, AbstractBlock> outputPortToBlockMap) {
        Map<AbstractBlock, Integer> inDegree = new HashMap<>();
        Map<AbstractBlock, List<AbstractBlock>> adjacencyList = new HashMap<>();

        for (AbstractBlock block : blocks) {
            inDegree.put(block,0);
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

        
        Queue<AbstractBlock> queue = new LinkedList<>();
        for (AbstractBlock block : blocks) {
            if (inDegree.get(block) == 0) {
                queue.add(block);
            }
        }

        List<AbstractBlock> sortedList = new ArrayList<>();

        
        while (!queue.isEmpty()) {
            AbstractBlock current = queue.poll();
            sortedList.add(current);

            for (AbstractBlock neighbor : adjacencyList.get(current)) {
                inDegree.put(neighbor, inDegree.get(neighbor) - 1);
                if (inDegree.get(neighbor) == 0) {
                    queue.add(neighbor);
                }
            }
        }

        
        if (sortedList.size() != blocks.size()) {
            throw new IllegalStateException("Cyclic dependency detected in execution graph!");
        }

        return sortedList;
    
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
        Map<OutputPort<?>, AbstractBlock> outputPortToBlockMap = indexOutputPorts();
        List<AbstractBlock> sortedBlocks = getTopologicallySortedBlocks(outputPortToBlockMap);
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
        for (AbstractBlock block : sortedBlocks) {
            block.evaluate(timeSeconds);
            for (Wire<?> wire : outgoingWiresByBlock.getOrDefault(block, List.of())) {
                wire.transmit();
            }
            if (block instanceof MemoryBlock<?> memoryBlock) {
                memoryBlocks.add(memoryBlock);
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

    public List<AbstractBlock> getBlocks() {return blocks;}
    public List<Wire<?>> getWires() {return wires;}

}
