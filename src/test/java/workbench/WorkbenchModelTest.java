package workbench;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorkbenchModelTest {
    private static final double TOLERANCE = 1e-12;

    @Test
    void recordsOnePointPerStepAtTheTimeThatWasJustEvaluated() {
        WorkbenchModel model = new WorkbenchModel();
        GraphNode scope = model.loadExample();

        WorkbenchModel.Snapshot first = model.step();
        WorkbenchModel.Snapshot second = model.step();

        assertEquals(1, first.samplesFor(scope).size());
        assertSample(first.samplesFor(scope).get(0), 0.00, 0.0);
        assertEquals(2, second.samplesFor(scope).size());
        assertSample(second.samplesFor(scope).get(1), 0.01, 2.0);
        assertEquals(0.02, second.nextTimeSeconds(), TOLERANCE);
    }

    @Test
    void aGraphBuiltFromPaletteBlocksMatchesTheExampleAfterMovingAGain() {
        WorkbenchModel model = new WorkbenchModel();
        GraphNode sine = model.addBlock(GraphNode.Kind.SINE, 45, 80);
        GraphNode gain = model.addBlock(GraphNode.Kind.GAIN, 270, 80);
        GraphNode scope = model.addBlock(GraphNode.Kind.SCOPE, 495, 80);
        model.connect(sine, 0, gain, 0);
        model.connect(gain, 0, scope, 0);
        model.moveBlock(gain, 295, 130);

        model.step();
        List<WorkbenchModel.Sample> samples = model.step().samplesFor(scope);
        assertEquals(295, gain.x());
        assertEquals(130, gain.y());
        assertSample(samples.get(0), 0.00, 0.0);
        assertSample(samples.get(1), 0.01, 2.0);
    }

    @Test
    void gainEditPreservesTheClockAndExistingSamples() {
        WorkbenchModel model = new WorkbenchModel();
        GraphNode scope = model.loadExample();
        GraphNode gain = model.nodes().get(1);
        model.step();
        model.step();

        model.changeGain(gain, 3.0);
        model.step();
        List<WorkbenchModel.Sample> samples = model.step().samplesFor(scope);

        assertSample(samples.get(1), 0.01, 2.0);
        assertSample(samples.get(3), 0.03, -3.0);
    }

    @Test
    void rejectsDuplicateInputsAndSameTickCyclesWhileKeepingDelayedFeedback() {
        WorkbenchModel model = new WorkbenchModel();
        GraphNode first = model.addBlock(GraphNode.Kind.GAIN, 0, 0);
        GraphNode second = model.addBlock(GraphNode.Kind.GAIN, 0, 0);
        GraphNode delay = model.addBlock(GraphNode.Kind.DELAY, 0, 0);
        model.connect(first, 0, second, 0);

        assertThrows(IllegalArgumentException.class, () -> model.connect(delay, 0, second, 0));
        assertThrows(IllegalArgumentException.class, () -> model.connect(second, 0, first, 0));
        assertEquals(1, model.connections().size());

        model.connect(second, 0, delay, 0);
        model.connect(delay, 0, first, 0);
        assertEquals(1L, model.step().tick());
    }

    @Test
    void disconnectingOrRemovingABlockClearsTheFormerTargetsInput() {
        WorkbenchModel model = new WorkbenchModel();
        GraphNode scope = model.loadExample();
        GraphNode gain = model.nodes().get(1);
        model.step();
        model.step();

        assertTrue(model.disconnect(scope, 0));
        assertSample(model.step().samplesFor(scope).get(2), 0.02, 0.0);
        model.connect(gain, 0, scope, 0);
        assertSample(model.step().samplesFor(scope).get(3), 0.03, -2.0);

        model.removeBlock(gain);
        assertTrue(model.connections().isEmpty());
        assertSample(model.step().samplesFor(scope).get(4), 0.04, 0.0);
    }

    private static void assertSample(WorkbenchModel.Sample sample, double time, double value) {
        assertEquals(time, sample.timeSeconds(), TOLERANCE);
        assertEquals(value, sample.value(), TOLERANCE);
    }
}
