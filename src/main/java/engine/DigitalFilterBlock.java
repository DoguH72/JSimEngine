package engine;

import java.util.List;

public abstract class DigitalFilterBlock extends StatefulBlock {
    public record Coefficients(List<Double> numerator, List<Double> denominator) {
        public Coefficients {
            numerator = List.copyOf(numerator);
            denominator = List.copyOf(denominator);
            if (numerator.isEmpty() || denominator.isEmpty() || denominator.get(0) == 0.0) {
                throw new IllegalArgumentException("Enter coefficient lists with a nonzero first denominator coefficient.");
            }
        }
    }

    private final InputPort<Double> input = new InputPort<>("in", 0.0);
    private final OutputPort<Double> output = new OutputPort<>("out", 0.0);
    private Coefficients coefficients;
    private double[] numerator;
    private double[] denominator;
    private double[] pastInputs;
    private double[] pastOutputs;

    DigitalFilterBlock(String id, String title, Coefficients coefficients) {
        super(id, title);
        configure(coefficients);
    }

    final void configure(Coefficients coefficients) {
        double a0 = coefficients.denominator().get(0);
        if (!Double.isFinite(a0)) {
            throw new IllegalArgumentException("The first denominator coefficient must be finite.");
        }
        double[] normalizedNumerator = normalize(coefficients.numerator(), a0);
        double[] normalizedDenominator = normalize(coefficients.denominator(), a0);
        this.coefficients = coefficients;
        numerator = normalizedNumerator;
        denominator = normalizedDenominator;
        pastInputs = new double[numerator.length - 1];
        pastOutputs = new double[denominator.length - 1];
    }

    private static double[] normalize(List<Double> coefficients, double a0) {
        double[] normalized = new double[coefficients.size()];
        for (int i = 0; i < normalized.length; i++) {
            double value = coefficients.get(i) / a0;
            if (!Double.isFinite(value)) {
                throw new IllegalArgumentException("Filter coefficients must be finite after dividing by a[0].");
            }
            normalized[i] = value;
        }
        return normalized;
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
        double result = numerator[0] * input.getValue();
        for (int i = 0; i < pastInputs.length; i++) {
            result = Math.fma(numerator[i + 1], pastInputs[i], result);
        }
        for (int i = 0; i < pastOutputs.length; i++) {
            result = Math.fma(-denominator[i + 1], pastOutputs[i], result);
        }
        if (!Double.isFinite(result)) {
            throw new ArithmeticException("The digital filter output exceeds the finite range.");
        }
        output.setValue(result);
    }

    @Override
    final void commitNextState() {
        remember(input.getValue(), pastInputs);
        remember(output.getValue(), pastOutputs);
    }

    private static void remember(double value, double[] history) {
        if (history.length > 0) {
            System.arraycopy(history, 0, history, 1, history.length - 1);
            history[0] = value;
        }
    }

    public final InputPort<Double> getInput() {
        return input;
    }

    public final OutputPort<Double> getOutput() {
        return output;
    }

    public final Coefficients getCoefficients() {
        return coefficients;
    }
}
