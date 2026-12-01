package workbench;

import engine.AbstractBlock;
import engine.AdderBlock;
import engine.ConstantBlock;
import engine.DelayBlock;
import engine.GainBlock;
import engine.InputPort;
import engine.IntegratorBlock;
import engine.MultiplierBlock;
import engine.OutputPort;
import engine.ScopeBlock;
import engine.SineWaveBlock;
import engine.SquareWaveBlock;

import java.util.List;

/** A block and its layout on the canvas, with the numeric ports offered by the editor. */
final class GraphNode {
    enum Kind {
        SINE("Sine Wave", "25 Hz"),
        SQUARE("Square Wave", "25 Hz"),
        CONSTANT("Constant", "1.0"),
        ADDER("Adder", "+"),
        MULTIPLIER("Multiplier", "×"),
        GAIN("Gain", ""),
        DELAY("Delay", "1 tick"),
        INTEGRATOR("Integrator", "Forward Euler"),
        SCOPE("Scope", "Waveform");

        private final String label;
        private final String detail;

        Kind(String label, String detail) {
            this.label = label;
            this.detail = detail;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    final Kind kind;
    final AbstractBlock block;
    final List<InputPort<Double>> inputs;
    final List<OutputPort<Double>> outputs;
    private int x;
    private int y;

    private GraphNode(Kind kind, AbstractBlock block, List<InputPort<Double>> inputs,
                      List<OutputPort<Double>> outputs, int x, int y) {
        this.kind = kind;
        this.block = block;
        this.inputs = inputs;
        this.outputs = outputs;
        moveTo(x, y);
    }

    static GraphNode create(Kind kind, String id, int x, int y) {
        return switch (kind) {
            case SINE -> {
                SineWaveBlock block = new SineWaveBlock(id, 1.0, 25.0, 0.0);
                yield new GraphNode(kind, block, List.of(), List.of(block.getOutput()), x, y);
            }
            case SQUARE -> {
                SquareWaveBlock block = new SquareWaveBlock(id, 25.0, 1.0, -1.0);
                yield new GraphNode(kind, block, List.of(), List.of(block.getOutput()), x, y);
            }
            case CONSTANT -> {
                ConstantBlock block = new ConstantBlock(id, 1.0);
                yield new GraphNode(kind, block, List.of(), List.of(block.getOutputPort()), x, y);
            }
            case ADDER -> {
                AdderBlock block = new AdderBlock(id);
                yield new GraphNode(kind, block, List.of(block.getInputA(), block.getInputB()),
                        List.of(block.getOutputSum()), x, y);
            }
            case MULTIPLIER -> {
                MultiplierBlock block = new MultiplierBlock(id);
                yield new GraphNode(kind, block, List.of(block.getInputA(), block.getInputB()),
                        List.of(block.getOutputProduct()), x, y);
            }
            case GAIN -> {
                GainBlock block = new GainBlock(id, 2.0);
                yield new GraphNode(kind, block, List.of(block.getInput()), List.of(block.getOutput()), x, y);
            }
            case DELAY -> {
                DelayBlock<Double> block = new DelayBlock<>(id, 0.0);
                yield new GraphNode(kind, block, List.of(block.getInput()), List.of(block.getOutput()), x, y);
            }
            case INTEGRATOR -> {
                IntegratorBlock block = new IntegratorBlock(id, 0.0);
                yield new GraphNode(kind, block, List.of(block.getInput()), List.of(block.getOutput()), x, y);
            }
            case SCOPE -> {
                ScopeBlock block = new ScopeBlock(id);
                yield new GraphNode(kind, block, List.of(block.getInput()), List.of(), x, y);
            }
        };
    }

    int x() {
        return x;
    }

    int y() {
        return y;
    }

    void moveTo(int x, int y) {
        this.x = x;
        this.y = y;
    }

    String detail() {
        if (block instanceof GainBlock gain) {
            return "×" + gain.getGainFactor();
        }
        return kind.detail;
    }
}
