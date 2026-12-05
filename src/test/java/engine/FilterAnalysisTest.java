package engine;

import engine.DigitalFilterBlock.Coefficients;
import engine.FilterAnalysis.PoleZeroPlot;
import engine.FilterAnalysis.Root;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FilterAnalysisTest {
    private static final double TOLERANCE = 1e-9;

    @Test
    void notchAnalysisFindsTheExpectedFrequencyAndConjugateZeros() {
        double root = 1.0 / Math.sqrt(2.0);
        Coefficients coefficients = new Coefficients(List.of(1.0, -Math.sqrt(2.0), 1.0), List.of(1.0));
        FilterAnalysis.Result analysis = FilterAnalysis.analyze(coefficients, 400.0);
        FilterAnalysis.Point notch = analysis.response().get(128);
        assertEquals(50.0, notch.frequencyHz());
        assertTrue(notch.gainDb() < -250.0);
        assertTrue(Double.isNaN(notch.phaseDegrees()));

        PoleZeroPlot roots = analysis.poleZeroPlot();
        assertNull(roots.message());
        assertEquals(List.of(new Root(0.0, 0.0), new Root(0.0, 0.0)), roots.poles());
        assertEquals(2, roots.zeros().size());
        assertRoot(roots.zeros(), root, root);
        assertRoot(roots.zeros(), root, -root);
    }

    @Test
    void phaseOfASingleDelayDecreasesByNinetyDegreesAtAQuarterOfTheSampleRate() {
        Coefficients coefficients = new Coefficients(List.of(0.0, 1.0), List.of(1.0));
        FilterAnalysis.Result analysis = FilterAnalysis.analyze(coefficients, 400.0);
        FilterAnalysis.Point point = analysis.response().get(256);
        assertEquals(100.0, point.frequencyHz());
        assertEquals(0.0, point.gainDb(), TOLERANCE);
        assertEquals(-90.0, point.phaseDegrees(), TOLERANCE);
        assertEquals(List.of(new Root(0.0, 0.0)), analysis.poleZeroPlot().poles());
        assertTrue(analysis.poleZeroPlot().zeros().isEmpty());
    }

    @Test
    void findsThePolesAndZerosOfTheSecondOrderExamFilter() {
        Coefficients coefficients = new Coefficients(List.of(1.0, -0.5), List.of(1.0, 1.0 / 6, -1.0 / 6));
        PoleZeroPlot roots = FilterAnalysis.analyze(coefficients, 100.0).poleZeroPlot();
        assertNull(roots.message());
        assertEquals(2, roots.poles().size());
        assertRoot(roots.poles(), -0.5, 0.0);
        assertRoot(roots.poles(), 1.0 / 3, 0.0);
        assertEquals(2, roots.zeros().size());
        assertRoot(roots.zeros(), 0.5, 0.0);
        assertRoot(roots.zeros(), 0.0, 0.0);
    }

    @Test
    void givesAGapAtAPoleAndKeepsTheResponseWhenTheRootPlotIsOutOfRange() {
        FilterAnalysis.Point dc = FilterAnalysis.analyze(
                new Coefficients(List.of(1.0), List.of(1.0, -1.0)), 100.0).response().get(0);
        assertTrue(Double.isNaN(dc.gainDb()));
        assertTrue(Double.isNaN(dc.phaseDegrees()));

        List<Double> longDelay = new ArrayList<>(Collections.nCopies(34, 0.0));
        longDelay.set(33, 1.0);
        FilterAnalysis.Result analysis = FilterAnalysis.analyze(new Coefficients(longDelay, List.of(1.0)), 100.0);
        assertEquals("Degree limit 32", analysis.poleZeroPlot().message());
        assertEquals(0.0, analysis.response().get(0).gainDb(), TOLERANCE);
    }

    private static void assertRoot(List<Root> roots, double real, double imaginary) {
        assertTrue(roots.stream().anyMatch(root -> Math.abs(root.real() - real) <= TOLERANCE
                && Math.abs(root.imaginary() - imaginary) <= TOLERANCE));
    }
}
