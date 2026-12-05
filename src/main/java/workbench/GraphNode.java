package workbench;

import engine.AbstractBlock;
import engine.AdderBlock;
import engine.ConstantBlock;
import engine.DelayBlock;
import engine.DigitalFilterBlock;
import engine.DigitalFilterBlock.Coefficients;
import engine.FirFilterBlock;
import engine.GainBlock;
import engine.GaussianNoiseBlock;
import engine.ImpulseBlock;
import engine.InputPort;
import engine.IntegratorBlock;
import engine.IirFilterBlock;
import engine.MultiplierBlock;
import engine.OutputPort;
import engine.QuantizerBlock;
import engine.ScopeBlock;
import engine.SequenceBlock;
import engine.SineWaveBlock;
import engine.SquareWaveBlock;
import engine.StepBlock;
import engine.TransferFunctionBlock;

import java.util.List;
import java.util.Locale;
import java.util.Map;

final class GraphNode {
    enum Kind {
        SINE("Sine Wave", Map.of("amplitude", 1.0, "frequencyHz", 25.0, "phaseRadians", 0.0)),
        SQUARE("Square Wave", Map.of("frequencyHz", 25.0, "highValue", 1.0, "lowValue", -1.0)),
        STEP("Step", Map.of("amplitude", 1.0, "startTimeSeconds", 0.0)),
        IMPULSE("Impulse", Map.of("amplitude", 1.0)),
        SEQUENCE("Sequence", Map.of()),
        GAUSSIAN_NOISE("Gaussian Noise", Map.of("seed", 42.0, "mean", 0.0, "standardDeviation", 1.0)),
        CONSTANT("Constant", Map.of("value", 1.0)),
        ADDER("Adder", Map.of()),
        MULTIPLIER("Multiplier", Map.of()),
        GAIN("Gain", Map.of("factor", 2.0)),
        QUANTIZER("Quantizer", Map.of("bitDepth", 8.0, "minValue", -1.0, "maxValue", 1.0)),
        FIR_FILTER("FIR Filter", Map.of()),
        IIR_FILTER("IIR Filter", Map.of()),
        DELAY("Delay", Map.of("initialValue", 0.0)),
        INTEGRATOR("Integrator", Map.of("initialValue", 0.0)),
        TRANSFER_FUNCTION("Transfer Function", Map.of("gain", 1.0, "timeConstantSeconds", 0.02)),
        SCOPE("Scope", Map.of());

        private final String label;
        final Map<String, Double> defaultSettings;

        Kind(String label, Map<String, Double> defaultSettings) {
            this.label = label;
            this.defaultSettings = defaultSettings;
        }

        String fileType() {
            return name().toLowerCase(Locale.ROOT);
        }

        boolean isDigitalFilter() {
            return this == FIR_FILTER || this == IIR_FILTER;
        }

        static Kind fromFileType(String type) {
            for (Kind kind : values()) {
                if (kind.fileType().equals(type)) {
                    return kind;
                }
            }
            throw new IllegalArgumentException("Unknown block type '" + type + "'.");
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
    private final Map<String, Double> initialSettings;
    private int x;
    private int y;

    private GraphNode(Kind kind, AbstractBlock block, List<InputPort<Double>> inputs,
                      List<OutputPort<Double>> outputs, int x, int y, Map<String, Double> settings) {
        this.kind = kind;
        this.block = block;
        this.inputs = inputs;
        this.outputs = outputs;
        initialSettings = Map.copyOf(settings);
        moveTo(x, y);
    }

    static GraphNode create(Kind kind, String id, int x, int y, Map<String, Double> settings) {
        if (!settings.keySet().equals(kind.defaultSettings.keySet())
                || settings.values().stream().anyMatch(value -> value == null || !Double.isFinite(value))) {
            throw new IllegalArgumentException(kind + " settings must be finite numbers with these names "
                    + kind.defaultSettings.keySet() + ".");
        }
        return switch (kind) {
            case SINE -> {
                SineWaveBlock block = new SineWaveBlock(id, settings.get("amplitude"),
                        settings.get("frequencyHz"), settings.get("phaseRadians"));
                yield new GraphNode(kind, block, List.of(), List.of(block.getOutput()), x, y, settings);
            }
            case SQUARE -> {
                SquareWaveBlock block = new SquareWaveBlock(id, settings.get("frequencyHz"),
                        settings.get("highValue"), settings.get("lowValue"));
                yield new GraphNode(kind, block, List.of(), List.of(block.getOutput()), x, y, settings);
            }
            case STEP -> {
                StepBlock block = new StepBlock(id, settings.get("amplitude"), settings.get("startTimeSeconds"));
                yield new GraphNode(kind, block, List.of(), List.of(block.getOutput()), x, y, settings);
            }
            case IMPULSE -> {
                ImpulseBlock block = new ImpulseBlock(id, settings.get("amplitude"));
                yield new GraphNode(kind, block, List.of(), List.of(block.getOutput()), x, y, settings);
            }
            case SEQUENCE -> createSequence(id, x, y, List.of(1.0, 0.0, -1.0, 2.0));
            case GAUSSIAN_NOISE -> {
                double seed = settings.get("seed");
                if (seed != (int) seed) {
                    throw new IllegalArgumentException("Enter a whole-number seed in the 32-bit integer range.");
                }
                GaussianNoiseBlock block = new GaussianNoiseBlock(id, (int) seed,
                        settings.get("mean"), settings.get("standardDeviation"));
                yield new GraphNode(kind, block, List.of(), List.of(block.getOutput()), x, y, settings);
            }
            case CONSTANT -> {
                ConstantBlock block = new ConstantBlock(id, settings.get("value"));
                yield new GraphNode(kind, block, List.of(), List.of(block.getOutputPort()), x, y, settings);
            }
            case ADDER -> {
                AdderBlock block = new AdderBlock(id);
                yield new GraphNode(kind, block, List.of(block.getInputA(), block.getInputB()),
                        List.of(block.getOutputSum()), x, y, settings);
            }
            case MULTIPLIER -> {
                MultiplierBlock block = new MultiplierBlock(id);
                yield new GraphNode(kind, block, List.of(block.getInputA(), block.getInputB()),
                        List.of(block.getOutputProduct()), x, y, settings);
            }
            case GAIN -> {
                GainBlock block = new GainBlock(id, settings.get("factor"));
                yield new GraphNode(kind, block, List.of(block.getInput()), List.of(block.getOutput()), x, y, settings);
            }
            case QUANTIZER -> {
                double bitDepth = settings.get("bitDepth");
                if (bitDepth != (int) bitDepth) {
                    throw new IllegalArgumentException("Bit depth must be a whole number from 1 through 16.");
                }
                QuantizerBlock block =
                        new QuantizerBlock(id, (int) bitDepth, settings.get("minValue"), settings.get("maxValue"));
                yield new GraphNode(kind, block, List.of(block.getInput()), List.of(block.getOutput()), x, y, settings);
            }
            case FIR_FILTER -> createFilter(kind, id, x, y, new Coefficients(List.of(0.5, 0.5), List.of(1.0)));
            case IIR_FILTER -> createFilter(kind, id, x, y, new Coefficients(List.of(0.5), List.of(1.0, -0.5)));
            case DELAY -> {
                DelayBlock<Double> block = new DelayBlock<>(id, settings.get("initialValue"));
                yield new GraphNode(kind, block, List.of(block.getInput()), List.of(block.getOutput()), x, y, settings);
            }
            case INTEGRATOR -> {
                IntegratorBlock block = new IntegratorBlock(id, settings.get("initialValue"));
                yield new GraphNode(kind, block, List.of(block.getInput()), List.of(block.getOutput()), x, y, settings);
            }
            case TRANSFER_FUNCTION -> {
                TransferFunctionBlock block =
                        new TransferFunctionBlock(id, settings.get("gain"), settings.get("timeConstantSeconds"));
                yield new GraphNode(kind, block, List.of(block.getInput()), List.of(block.getOutput()), x, y, settings);
            }
            case SCOPE -> {
                ScopeBlock block = new ScopeBlock(id);
                yield new GraphNode(kind, block, List.of(block.getInput()), List.of(), x, y, settings);
            }
        };
    }

    static GraphNode createFilter(Kind kind, String id, int x, int y, Coefficients coefficients) {
        DigitalFilterBlock filter = switch (kind) {
            case FIR_FILTER -> {
                if (!coefficients.denominator().equals(List.of(1.0))) {
                    throw new IllegalArgumentException("The FIR denominator must be [1].");
                }
                yield new FirFilterBlock(id, coefficients.numerator());
            }
            case IIR_FILTER -> new IirFilterBlock(id, coefficients.numerator(), coefficients.denominator());
            default -> throw new IllegalArgumentException("Choose an FIR or IIR filter.");
        };
        return new GraphNode(kind, filter, List.of(filter.getInput()), List.of(filter.getOutput()), x, y, Map.of());
    }

    static GraphNode createSequence(String id, int x, int y, List<Double> samples) {
        SequenceBlock sequence = new SequenceBlock(id, samples);
        return new GraphNode(Kind.SEQUENCE, sequence, List.of(), List.of(sequence.getOutput()), x, y, Map.of());
    }

    GraphNode copyForFreshRun() {
        if (block instanceof DigitalFilterBlock filter) {
            return createFilter(kind, block.getId(), x, y, filter.getCoefficients());
        }
        if (block instanceof SequenceBlock sequence) {
            return createSequence(block.getId(), x, y, sequence.getSamples());
        }
        return create(kind, block.getId(), x, y, settings());
    }

    Map<String, Double> settings() {
        if (block instanceof GainBlock gain) {
            return Map.of("factor", gain.getGainFactor());
        }
        if (block instanceof QuantizerBlock quantizer) {
            return Map.of("bitDepth", (double) quantizer.getBitDepth(),
                    "minValue", quantizer.getMinValue(), "maxValue", quantizer.getMaxValue());
        }
        if (block instanceof SineWaveBlock sine) {
            return Map.of("amplitude", sine.getAmplitude(), "frequencyHz", sine.getFrequencyHz(),
                    "phaseRadians", initialSettings.get("phaseRadians"));
        }
        if (block instanceof SquareWaveBlock square) {
            return Map.of("frequencyHz", square.getFrequencyHz(),
                    "highValue", square.getHighValue(), "lowValue", square.getLowValue());
        }
        if (block instanceof StepBlock step) {
            return Map.of("amplitude", step.getAmplitude(), "startTimeSeconds", step.getStartTimeSeconds());
        }
        if (block instanceof ImpulseBlock impulse) {
            return Map.of("amplitude", impulse.getAmplitude());
        }
        if (block instanceof TransferFunctionBlock transfer) {
            return Map.of("gain", transfer.getGain(), "timeConstantSeconds", transfer.getTimeConstantSeconds());
        }
        return initialSettings;
    }

    void resetInput(int index) {
        double defaultValue = kind == Kind.DELAY ? initialSettings.get("initialValue") : 0.0;
        inputs.get(index).setValue(defaultValue);
    }

    int x() {
        return x;
    }

    int y() {
        return y;
    }

    void moveTo(int x, int y) {
        int maxPosition = Integer.MAX_VALUE - 256;
        if (x < 0 || y < 0 || x > maxPosition || y > maxPosition) {
            throw new IllegalArgumentException("Block position is outside the canvas range.");
        }
        this.x = x;
        this.y = y;
    }

    String detail() {
        return switch (kind) {
            case SINE -> ((SineWaveBlock) block).getFrequencyHz() + " Hz";
            case SQUARE -> ((SquareWaveBlock) block).getFrequencyHz() + " Hz";
            case STEP -> "Starts at " + ((StepBlock) block).getStartTimeSeconds() + " s";
            case IMPULSE -> "Tick 0";
            case SEQUENCE -> "Samples " + ((SequenceBlock) block).getSamples().size();
            case GAUSSIAN_NOISE -> "Seed " + initialSettings.get("seed").intValue();
            case CONSTANT -> initialSettings.get("value").toString();
            case ADDER -> "+";
            case MULTIPLIER -> "×";
            case GAIN -> "×" + ((GainBlock) block).getGainFactor();
            case QUANTIZER -> ((QuantizerBlock) block).getBitDepth() + "-bit";
            case FIR_FILTER ->
                    "Taps " + ((FirFilterBlock) block).getCoefficients().numerator().size();
            case IIR_FILTER ->
                    "Feedback order " + (((IirFilterBlock) block).getCoefficients().denominator().size() - 1);
            case DELAY -> "1 tick";
            case INTEGRATOR -> "Forward Euler";
            case TRANSFER_FUNCTION -> "τ = " + ((TransferFunctionBlock) block).getTimeConstantSeconds() + " s";
            case SCOPE -> block.getId();
        };
    }
}
