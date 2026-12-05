package workbench;

import engine.ExecutionGraph;
import engine.DigitalFilterBlock.Coefficients;
import engine.FirFilterBlock;
import engine.GainBlock;
import engine.ImpulseBlock;
import engine.IirFilterBlock;
import engine.InputPort;
import engine.OutputPort;
import engine.QuantizerBlock;
import engine.ScopeBlock;
import engine.SequenceBlock;
import engine.SimulationClock;
import engine.SineWaveBlock;
import engine.SquareWaveBlock;
import engine.StepBlock;
import engine.TransferFunctionBlock;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class WorkbenchModel {
    private static final int SCOPE_CAPACITY = 512;

    record Connection(GraphNode source, int outputIndex, GraphNode target, int inputIndex) {
    }

    record Sample(long tick, double timeSeconds, double value) {
    }

    record PortValues(List<Double> inputs, List<Double> outputs) {
    }

    record Snapshot(long tick, double nextTimeSeconds, Map<GraphNode, List<Sample>> traces,
                    Map<GraphNode, PortValues> portValues) {
        List<Sample> samplesFor(GraphNode scope) {
            return scope == null ? List.of() : traces.getOrDefault(scope, List.of());
        }
    }

    private ExecutionGraph graph;
    private final Map<String, GraphNode> nodes = new LinkedHashMap<>();
    private final List<Connection> connections = new ArrayList<>();
    private final Map<GraphNode, ArrayDeque<Sample>> scopeSamples = new HashMap<>();
    private int nextBlockId = 1;

    WorkbenchModel() {
        this(SimulationClock.DEFAULT_STEP_SIZE_SECONDS);
    }

    WorkbenchModel(double stepSizeSeconds) {
        graph = new ExecutionGraph(stepSizeSeconds);
    }

    double stepSizeSeconds() {
        return graph.getStepSizeSeconds();
    }

    WorkbenchModel restartAtSampleRate(double sampleRateHz) {
        double newStepSize = 1.0 / sampleRateHz;
        if (!Double.isFinite(sampleRateHz) || sampleRateHz <= 0.0 || !Double.isFinite(newStepSize)) {
            throw new IllegalArgumentException("Enter a positive, finite sample rate with a finite step size.");
        }
        if (sampleRateHz == 1.0 / stepSizeSeconds() || newStepSize == stepSizeSeconds()) {
            return this;
        }

        return restartAtStepSize(newStepSize);
    }

    WorkbenchModel restart() {
        return restartAtStepSize(stepSizeSeconds());
    }

    private WorkbenchModel restartAtStepSize(double newStepSize) {
        return restartAtStepSize(newStepSize, null, null);
    }

    WorkbenchModel restartWithNoiseSettings(GraphNode node, int seed, double mean, double standardDeviation) {
        requireNode(node);
        if (node.kind != GraphNode.Kind.GAUSSIAN_NOISE) {
            throw new IllegalArgumentException("Select a Gaussian Noise block to edit its settings.");
        }
        GraphNode replacement = GraphNode.create(node.kind, node.block.getId(), node.x(), node.y(),
                Map.of("seed", (double) seed, "mean", mean, "standardDeviation", standardDeviation));
        return restartAtStepSize(stepSizeSeconds(), node, replacement);
    }

    private WorkbenchModel restartAtStepSize(double newStepSize, GraphNode edited, GraphNode replacement) {
        WorkbenchModel restarted = new WorkbenchModel(newStepSize);
        for (GraphNode node : nodes.values()) {
            restarted.addNode(node == edited ? replacement : node.copyForFreshRun());
        }
        for (Connection wire : connections) {
            restarted.connect(restarted.blockById(wire.source().block.getId()), wire.outputIndex(),
                    restarted.blockById(wire.target().block.getId()), wire.inputIndex());
        }
        restarted.nextBlockId = nextBlockId;
        return restarted;
    }

    List<GraphNode> nodes() {
        return List.copyOf(nodes.values());
    }

    List<Connection> connections() {
        return List.copyOf(connections);
    }

    void clear() {
        graph = new ExecutionGraph(stepSizeSeconds());
        nodes.clear();
        connections.clear();
        scopeSamples.clear();
        nextBlockId = 1;
    }

    GraphNode loadExample() {
        clear();
        GraphNode sine = addBlock(GraphNode.Kind.SINE, 45, 80);
        GraphNode gain = addBlock(GraphNode.Kind.GAIN, 270, 80);
        GraphNode scope = addBlock(GraphNode.Kind.SCOPE, 495, 80);
        connect(sine, 0, gain, 0);
        connect(gain, 0, scope, 0);
        return scope;
    }

    GraphNode addBlock(GraphNode.Kind kind, int x, int y) {
        String id;
        do {
            id = "block-" + nextBlockId++;
        } while (nodes.containsKey(id));
        return addBlock(kind, id, x, y, kind.defaultSettings);
    }

    GraphNode addBlock(GraphNode.Kind kind, String id, int x, int y, Map<String, Double> settings) {
        return addNode(GraphNode.create(kind, id, x, y, settings));
    }

    void addFilter(GraphNode.Kind kind, String id, int x, int y, Coefficients coefficients) {
        addNode(GraphNode.createFilter(kind, id, x, y, coefficients));
    }

    void addSequence(String id, int x, int y, List<Double> samples) {
        addNode(GraphNode.createSequence(id, x, y, samples));
    }

    private GraphNode addNode(GraphNode node) {
        String id = node.block.getId();
        if (id.isBlank() || nodes.containsKey(id)) {
            throw new IllegalArgumentException("Block IDs must be nonblank and unique. Invalid ID '" + id + "'.");
        }
        graph.addBlock(node.block);
        nodes.put(id, node);
        if (node.block instanceof ScopeBlock) {
            scopeSamples.put(node, new ArrayDeque<>());
        }
        return node;
    }

    GraphNode blockById(String id) {
        GraphNode node = nodes.get(id);
        if (node == null) {
            throw new IllegalArgumentException("Unknown block ID '" + id + "'.");
        }
        return node;
    }

    void connect(GraphNode source, int outputIndex, GraphNode target, int inputIndex) {
        requireNode(source);
        requireNode(target);
        InputPort<Double> input = target.inputs.get(inputIndex);
        for (Connection connection : connections) {
            if (connection.target() == target && connection.inputIndex() == inputIndex) {
                throw new IllegalArgumentException("That input already has a wire.");
            }
        }

        graph.connect(source.outputs.get(outputIndex), input);
        try {
            graph.getTopologicallySortedBlocks();
        } catch (IllegalStateException cycle) {
            graph.disconnect(input);
            throw new IllegalArgumentException("This connection forms a same-tick loop.", cycle);
        }
        connections.add(new Connection(source, outputIndex, target, inputIndex));
    }

    boolean moveConnection(Connection wire, GraphNode target, int inputIndex) {
        if (!connections.contains(wire)) {
            throw new IllegalArgumentException("That wire is no longer connected.");
        }
        if (wire.target() == target && wire.inputIndex() == inputIndex) {
            return false;
        }
        connect(wire.source(), wire.outputIndex(), target, inputIndex);
        disconnect(wire.target(), wire.inputIndex());
        return true;
    }

    boolean disconnect(GraphNode target, int inputIndex) {
        requireNode(target);
        if (!connections.removeIf(wire -> wire.target() == target && wire.inputIndex() == inputIndex)) {
            return false;
        }
        InputPort<Double> input = target.inputs.get(inputIndex);
        graph.disconnect(input);
        target.resetInput(inputIndex);
        return true;
    }

    void removeBlock(GraphNode node) {
        requireNode(node);
        for (Connection wire : connections) {
            if (wire.source() == node) {
                wire.target().resetInput(wire.inputIndex());
            }
        }
        graph.removeBlock(node.block);
        connections.removeIf(wire -> wire.source() == node || wire.target() == node);
        scopeSamples.remove(node);
        nodes.remove(node.block.getId());
    }

    void moveBlock(GraphNode node, int x, int y) {
        requireNode(node);
        node.moveTo(x, y);
    }

    void changeGain(GraphNode node, double factor) {
        requireNode(node);
        if (!(node.block instanceof GainBlock gain) || !Double.isFinite(factor)) {
            throw new IllegalArgumentException("Enter a finite gain value.");
        }
        gain.setGainFactor(factor);
    }

    void changeFilter(GraphNode node, List<Double> numerator, List<Double> denominator) {
        requireNode(node);
        if (node.block instanceof FirFilterBlock fir) {
            fir.setCoefficients(numerator);
        } else if (node.block instanceof IirFilterBlock iir) {
            iir.setCoefficients(numerator, denominator);
        } else {
            throw new IllegalArgumentException("Select an FIR or IIR filter to edit its coefficients.");
        }
    }

    void changeSequence(GraphNode node, List<Double> samples) {
        requireNode(node);
        if (!(node.block instanceof SequenceBlock sequence)) {
            throw new IllegalArgumentException("Select a sequence to edit its samples.");
        }
        sequence.setSamples(samples);
    }

    void changeQuantizer(GraphNode node, int bitDepth, double minValue, double maxValue) {
        requireNode(node);
        if (!(node.block instanceof QuantizerBlock quantizer)) {
            throw new IllegalArgumentException("Select a quantizer to edit its settings.");
        }
        quantizer.setParameters(bitDepth, minValue, maxValue);
    }

    void changeSine(GraphNode node, double amplitude, double frequencyHz) {
        requireNode(node);
        if (!(node.block instanceof SineWaveBlock sine)) {
            throw new IllegalArgumentException("Select a sine wave to edit its settings.");
        }
        sine.setParameters(amplitude, frequencyHz);
    }

    void changeSquare(GraphNode node, double frequencyHz, double highValue, double lowValue) {
        requireNode(node);
        if (!(node.block instanceof SquareWaveBlock square)) {
            throw new IllegalArgumentException("Select a square wave to edit its settings.");
        }
        square.setParameters(frequencyHz, highValue, lowValue);
    }

    void changeStep(GraphNode node, double amplitude, double startTimeSeconds) {
        requireNode(node);
        if (!(node.block instanceof StepBlock step)) {
            throw new IllegalArgumentException("Select a step to edit its settings.");
        }
        step.setParameters(amplitude, startTimeSeconds);
    }

    void changeImpulse(GraphNode node, double amplitude) {
        requireNode(node);
        if (!(node.block instanceof ImpulseBlock impulse)) {
            throw new IllegalArgumentException("Select an impulse to edit its amplitude.");
        }
        impulse.setAmplitude(amplitude);
    }

    void changeTransferFunction(GraphNode node, double gain, double timeConstantSeconds) {
        requireNode(node);
        if (!(node.block instanceof TransferFunctionBlock transfer)) {
            throw new IllegalArgumentException("Select a transfer function to edit its settings.");
        }
        transfer.setParameters(gain, timeConstantSeconds);
    }

    void clearSamples(GraphNode scope) {
        scopeSamples.get(scope).clear();
    }

    Snapshot step() {
        long tick = graph.getTick();
        double sampleTime = graph.getTimeSeconds();
        graph.step();
        for (Map.Entry<GraphNode, ArrayDeque<Sample>> entry : scopeSamples.entrySet()) {
            ScopeBlock scope = (ScopeBlock) entry.getKey().block;
            ArrayDeque<Sample> samples = entry.getValue();
            if (samples.size() == SCOPE_CAPACITY) {
                samples.removeFirst();
            }
            samples.addLast(new Sample(tick, sampleTime, scope.getSample()));
        }
        return snapshot();
    }

    Snapshot snapshot() {
        Map<GraphNode, List<Sample>> traces = new HashMap<>();
        scopeSamples.forEach((node, samples) -> traces.put(node, List.copyOf(samples)));
        Map<GraphNode, PortValues> portValues = new HashMap<>();
        for (GraphNode node : nodes.values()) {
            portValues.put(node, new PortValues(node.inputs.stream().map(InputPort::getValue).toList(),
                    node.outputs.stream().map(OutputPort::getValue).toList()));
        }
        return new Snapshot(graph.getTick(), graph.getTimeSeconds(), Map.copyOf(traces), Map.copyOf(portValues));
    }

    private void requireNode(GraphNode node) {
        if (nodes.get(node.block.getId()) != node) {
            throw new IllegalArgumentException("Choose a block from the current graph.");
        }
    }
}
