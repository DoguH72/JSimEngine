package engine;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SequenceBlockTest {
    @Test
    void usesTheGraphTickEvenWhenAddedAfterStartAndEvaluatedInParallel() {
        List<Double> values = new ArrayList<>(List.of(1.0, 0.0, -1.0, 2.0));
        SequenceBlock sequence = new SequenceBlock("sequence", values);
        values.set(2, 7.0);
        assertThrows(IllegalArgumentException.class, () -> sequence.setSamples(List.of()));
        assertThrows(IllegalArgumentException.class, () -> sequence.setSamples(List.of(Double.NaN)));

        ExecutionGraph graph = new ExecutionGraph(0.005);
        graph.step();
        graph.addBlock(sequence);
        graph.addBlock(new ConstantBlock("constant", 1.0));
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            for (double expected : new double[] {0.0, -1.0, 2.0, 0.0}) {
                graph.step(workers);
                assertEquals(expected, sequence.getOutput().getValue());
            }
        } finally {
            workers.shutdownNow();
        }
    }
}
