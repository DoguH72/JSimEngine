package engine;

import engine.DigitalFilterBlock.Coefficients;
import org.apache.commons.math3.analysis.solvers.LaguerreSolver;
import org.apache.commons.math3.complex.Complex;
import org.apache.commons.math3.exception.TooManyEvaluationsException;

import java.util.ArrayList;
import java.util.List;

public final class FilterAnalysis {
    private static final int RESPONSE_INTERVALS = 512;
    private static final int MAX_ROOT_DEGREE = 32;
    private static final int ROOT_EVALUATIONS = 20_000;
    private static final double ROOT_ACCURACY = 1e-12;
    private static final double RESPONSE_TOLERANCE = 1e-14;

    public record Point(double frequencyHz, double gainDb, double phaseDegrees) {
    }

    public record Root(double real, double imaginary) {
        public double radius() {
            return Math.hypot(real, imaginary);
        }
    }

    public record PoleZeroPlot(List<Root> poles, List<Root> zeros, String message) {
    }

    public record Result(List<Point> response, PoleZeroPlot poleZeroPlot) {
    }

    private record Polynomial(double[] weights, double scale) {
        int degree() {
            return weights.length - 1;
        }

        Complex evaluate(double cosine, double sine) {
            double real = 0.0;
            double imaginary = 0.0;
            for (int i = weights.length - 1; i >= 0; i--) {
                double nextReal = real * cosine - imaginary * sine + weights[i];
                imaginary = real * sine + imaginary * cosine;
                real = nextReal;
            }
            return new Complex(real, imaginary);
        }
    }

    private FilterAnalysis() {
    }

    public static Result analyze(Coefficients coefficients, double sampleRateHz) {
        if (!Double.isFinite(sampleRateHz) || sampleRateHz <= 0.0) {
            throw new IllegalArgumentException("The sample rate must be positive and finite.");
        }
        Polynomial numerator = scale(coefficients.numerator());
        Polynomial denominator = scale(coefficients.denominator());
        List<Point> points = new ArrayList<>(RESPONSE_INTERVALS + 1);
        for (int i = 0; i <= RESPONSE_INTERVALS; i++) {
            double fraction = i / (double) RESPONSE_INTERVALS;
            double omega = Math.PI * fraction;
            double frequency = sampleRateHz * (fraction / 2.0);
            points.add(measure(numerator, denominator, omega, frequency));
        }
        return new Result(List.copyOf(points), findPolesAndZeros(numerator, denominator));
    }

    private static Polynomial scale(List<Double> values) {
        double scale = 0.0;
        int degree = 0;
        for (int i = 0; i < values.size(); i++) {
            double value = values.get(i);
            if (!Double.isFinite(value)) {
                throw new IllegalArgumentException("Filter coefficients must be finite.");
            }
            if (value != 0.0) {
                degree = i;
            }
            scale = Math.max(scale, Math.abs(value));
        }
        double[] weights = new double[degree + 1];
        if (scale > 0.0) {
            for (int i = 0; i < weights.length; i++) {
                weights[i] = values.get(i) / scale;
            }
        }
        return new Polynomial(weights, scale);
    }

    private static Point measure(Polynomial numerator, Polynomial denominator, double omega, double frequency) {
        double cosine = Math.cos(omega);
        double sine = -Math.sin(omega);
        Complex bottom = denominator.evaluate(cosine, sine);
        double bottomMagnitude = bottom.abs();
        if (bottomMagnitude <= RESPONSE_TOLERANCE) {
            return new Point(frequency, Double.NaN, Double.NaN);
        }
        Complex top = numerator.evaluate(cosine, sine);
        double topMagnitude = top.abs();
        if (topMagnitude == 0.0) {
            return new Point(frequency, Double.NEGATIVE_INFINITY, Double.NaN);
        }
        double gainDb = 20 * (Math.log10(topMagnitude) + Math.log10(numerator.scale())
                - Math.log10(bottomMagnitude) - Math.log10(denominator.scale()));
        double phase = Math.IEEEremainder(top.getArgument() - bottom.getArgument(), 2 * Math.PI);
        return new Point(frequency, gainDb, topMagnitude <= RESPONSE_TOLERANCE ? Double.NaN : Math.toDegrees(phase));
    }

    private static PoleZeroPlot findPolesAndZeros(Polynomial numerator, Polynomial denominator) {
        int commonDegree = Math.max(numerator.degree(), denominator.degree());
        if (commonDegree > MAX_ROOT_DEGREE) {
            return new PoleZeroPlot(List.of(), List.of(), "Degree limit " + MAX_ROOT_DEGREE);
        }
        try {
            List<Root> poles = roots(denominator, commonDegree);
            if (numerator.scale() == 0.0) {
                return new PoleZeroPlot(poles, List.of(), "Zero response");
            }
            return new PoleZeroPlot(poles, roots(numerator, commonDegree), null);
        } catch (TooManyEvaluationsException | ArithmeticException invalidRoots) {
            return new PoleZeroPlot(List.of(), List.of(), "Roots unresolved");
        }
    }

    private static List<Root> roots(Polynomial polynomial, int commonDegree) {
        double[] weights = polynomial.weights();
        List<Root> roots = new ArrayList<>();
        for (int order = polynomial.degree(); order < commonDegree; order++) {
            roots.add(new Root(0.0, 0.0));
        }
        int last = weights.length - 1;
        while (last >= 0 && weights[last] == 0.0) {
            roots.add(new Root(0.0, 0.0));
            last--;
        }
        int first = 0;
        while (first <= last && weights[first] == 0.0) {
            first++;
        }
        if (last > first) {
            double[] ascending = new double[last - first + 1];
            for (int i = 0; i < ascending.length; i++) {
                ascending[i] = weights[last - i];
            }
            LaguerreSolver solver = new LaguerreSolver(ROOT_ACCURACY, ROOT_ACCURACY, ROOT_ACCURACY);
            for (Complex root : solver.solveAllComplex(ascending, 0.0, ROOT_EVALUATIONS)) {
                if (!Double.isFinite(root.abs())) {
                    throw new ArithmeticException("Filter root is outside the finite range.");
                }
                roots.add(new Root(root.getReal(), root.getImaginary()));
            }
        }
        return List.copyOf(roots);
    }
}
