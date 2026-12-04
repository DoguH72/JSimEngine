package engine;

import java.util.List;

public final class QuantizerBlock extends AbstractBlock {
    private final InputPort<Double> input = new InputPort<>("in", 0.0);
    private final OutputPort<Double> output = new OutputPort<>("out", 0.0);
    private int bitDepth;
    private double minValue;
    private double maxValue;

    public QuantizerBlock(String id, int bitDepth, double minValue, double maxValue) {
        super(id, "Quantizer");
        setParameters(bitDepth, minValue, maxValue);
    }

    public void setParameters(int bitDepth, double minValue, double maxValue) {
        if (bitDepth < 1 || bitDepth > 16) {
            throw new IllegalArgumentException("Bit depth must be a whole number from 1 through 16.");
        }
        double span = maxValue - minValue;
        if (!Double.isFinite(span) || span <= 0.0) {
            throw new IllegalArgumentException("Enter a finite range with minimum less than maximum.");
        }
        if (span / ((1 << bitDepth) - 1) == 0.0) {
            throw new IllegalArgumentException("The range is too small for this bit depth.");
        }
        this.bitDepth = bitDepth;
        this.minValue = minValue;
        this.maxValue = maxValue;
    }

    @Override
    public List<InputPort<?>> getInputPorts() {
        return List.of(input);
    }

    @Override
    public List<OutputPort<?>> getOutputPorts() {
        return List.of(output);
    }

    @Override
    public void evaluate() {
        double value = input.getValue();
        if (!Double.isFinite(value)) {
            throw new ArithmeticException("The quantizer input must be finite.");
        }
        double clipped = Math.max(minValue, Math.min(maxValue, value));
        double span = maxValue - minValue;
        int lastCode = (1 << bitDepth) - 1;
        long code = Math.round((clipped - minValue) / span * lastCode);
        double level = code == lastCode ? maxValue : Math.fma(code / (double) lastCode, span, minValue);
        output.setValue(level);
    }

    public InputPort<Double> getInput() {
        return input;
    }

    public OutputPort<Double> getOutput() {
        return output;
    }

    public int getBitDepth() {
        return bitDepth;
    }

    public double getMinValue() {
        return minValue;
    }

    public double getMaxValue() {
        return maxValue;
    }
}
