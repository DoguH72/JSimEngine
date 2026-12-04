package engine;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DigitalFilterBlockTest {
    private static final double TOLERANCE = 1e-12;

    @Test
    void iirNormalizesByTheFirstDenominatorCoefficientAndKeepsBothHistories() {
        ExecutionGraph graph = new ExecutionGraph();
        ImpulseBlock impulse = new ImpulseBlock("impulse", 1.0);
        IirFilterBlock iir = new IirFilterBlock("iir", List.of(1.0, 0.5), List.of(2.0, -1.0, 0.5));
        graph.addBlock(iir);
        graph.addBlock(impulse);
        graph.connect(impulse.getOutput(), iir.getInput());

        graph.step();
        assertEquals(0.5, iir.getOutput().getValue(), TOLERANCE);
        assertThrows(IllegalArgumentException.class,
                () -> iir.setCoefficients(List.of(1.0), List.of(0.0, -1.0)));
        assertThrows(IllegalArgumentException.class,
                () -> iir.setCoefficients(List.of(Double.NaN), List.of(1.0)));
        assertThrows(IllegalArgumentException.class,
                () -> iir.setCoefficients(List.of(1.0), List.of(Double.MIN_VALUE)));

        for (double value : new double[] {0.5, 0.125, -0.0625}) {
            graph.step();
            assertEquals(value, iir.getOutput().getValue(), TOLERANCE);
        }
    }

    @Test
    void failedTickLeavesTheFirHistoryAvailableForRetry() {
        ExecutionGraph graph = new ExecutionGraph();
        ImpulseBlock impulse = new ImpulseBlock("impulse", 3.0);
        FirFilterBlock fir = new FirFilterBlock("fir", List.of(0.5, 0.25, 0.25));
        GainBlock gain = new GainBlock("gain", Double.MAX_VALUE);
        IntegratorBlock integral = new IntegratorBlock("integral", 0.0);
        graph.addBlock(integral);
        graph.addBlock(gain);
        graph.addBlock(fir);
        graph.addBlock(impulse);
        graph.connect(impulse.getOutput(), fir.getInput());
        graph.connect(fir.getOutput(), gain.getInput());
        graph.connect(gain.getOutput(), integral.getInput());

        assertThrows(ArithmeticException.class, graph::step);
        assertEquals(0L, graph.getTick());
        gain.setGainFactor(1.0);
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            for (double value : new double[] {1.5, 0.75, 0.75, 0.0}) {
                graph.step(workers);
                assertEquals(value, fir.getOutput().getValue(), TOLERANCE);
            }
        } finally {
            workers.shutdownNow();
        }
    }

    @Test
    void filterHistoryDoesNotBreakASameTickConnectionCycle() {
        ExecutionGraph graph = new ExecutionGraph();
        IirFilterBlock iir = new IirFilterBlock("iir", List.of(1.0), List.of(1.0, -0.5));
        graph.addBlock(iir);
        graph.connect(iir.getOutput(), iir.getInput());
        assertThrows(IllegalStateException.class, graph::step);
    }
}
