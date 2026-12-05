package workbench;

import engine.Spectrum;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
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
    void movingAnInputEndKeepsBothBlocksAndRedirectsTheNextSample() {
        WorkbenchModel model = new WorkbenchModel();
        GraphNode source = model.addBlock(GraphNode.Kind.CONSTANT, 0, 0);
        GraphNode first = model.addBlock(GraphNode.Kind.SCOPE, 200, 0);
        GraphNode second = model.addBlock(GraphNode.Kind.SCOPE, 200, 120);
        model.connect(source, 0, first, 0);
        model.step();

        assertTrue(model.moveConnection(model.connections().get(0), second, 0));
        WorkbenchModel.Snapshot afterMove = model.step();
        assertEquals(List.of(source, first, second), model.nodes());
        assertEquals(1, model.connections().size());
        assertSample(afterMove.samplesFor(first).get(1), 0.01, 0.0);
        assertSample(afterMove.samplesFor(second).get(1), 0.01, 1.0);
    }

    @Test
    void aRejectedWireMoveKeepsBothOriginalConnections() {
        WorkbenchModel model = new WorkbenchModel();
        GraphNode first = model.addBlock(GraphNode.Kind.GAIN, 0, 0);
        GraphNode second = model.addBlock(GraphNode.Kind.GAIN, 200, 0);
        GraphNode scope = model.addBlock(GraphNode.Kind.SCOPE, 400, 0);
        model.connect(first, 0, second, 0);
        model.connect(second, 0, scope, 0);
        List<WorkbenchModel.Connection> originals = model.connections();

        assertThrows(IllegalArgumentException.class, () -> model.moveConnection(originals.get(0), scope, 0));
        assertThrows(IllegalArgumentException.class, () -> model.moveConnection(originals.get(1), first, 0));
        assertEquals(originals, model.connections());
        assertEquals(1L, model.step().tick());
    }

    @Test
    void scopeSpectrumFollowsTheSineAfterAnEditAndFreshCapture() {
        WorkbenchModel model = new WorkbenchModel();
        GraphNode scope = model.loadExample();
        GraphNode sine = model.nodes().get(0);
        for (int tick = 0; tick < 128; tick++) {
            model.step();
        }

        assertPeak(model, scope, 25.0, 2.0);
        model.changeSine(sine, 1.5, 12.5);
        model.clearSamples(scope);
        assertTrue(model.snapshot().samplesFor(scope).isEmpty());
        assertEquals(128L, model.snapshot().tick());
        for (int tick = 0; tick < 128; tick++) {
            model.step();
        }
        assertPeak(model, scope, 12.5, 3.0);
    }

    @Test
    void squareEditsChangeItsPeriodAndLevelsWithoutResettingTheClock() {
        WorkbenchModel model = new WorkbenchModel();
        GraphNode square = model.addBlock(GraphNode.Kind.SQUARE, 0, 0);
        GraphNode scope = model.addBlock(GraphNode.Kind.SCOPE, 200, 0);
        model.connect(square, 0, scope, 0);
        model.step();
        model.step();

        model.changeSquare(square, 10.0, 2.0, -0.5);
        assertThrows(IllegalArgumentException.class, () -> model.changeSquare(square, 8.0, -2.0, 2.0));
        for (int tick = 2; tick <= 5; tick++) {
            double expected = tick < 5 ? 2.0 : -0.5;
            assertSample(model.step().samplesFor(scope).get(tick), tick * 0.01, expected);
        }
        assertSample(model.snapshot().samplesFor(scope).get(1), 0.01, 1.0);
    }

    @Test
    void stepHoldsItsValueFromTheFirstSampleAfterTheRequestedStart() {
        WorkbenchModel model = new WorkbenchModel();
        GraphNode source = model.addBlock(GraphNode.Kind.STEP, 0, 0);
        GraphNode scope = model.addBlock(GraphNode.Kind.SCOPE, 200, 0);
        model.connect(source, 0, scope, 0);
        model.changeStep(source, 2.0, 0.015);
        assertThrows(IllegalArgumentException.class, () -> model.changeStep(source, 3.0, -0.01));

        assertSample(model.step().samplesFor(scope).get(0), 0.00, 0.0);
        assertSample(model.step().samplesFor(scope).get(1), 0.01, 0.0);
        assertSample(model.step().samplesFor(scope).get(2), 0.02, 2.0);
        assertSample(model.step().samplesFor(scope).get(3), 0.03, 2.0);
    }

    @Test
    void impulseAppearsOnceAndTheFilterUsesTheGraphsStepSize() {
        WorkbenchModel model = new WorkbenchModel(0.005);
        GraphNode impulse = model.addBlock(GraphNode.Kind.IMPULSE, 0, 0);
        GraphNode filter = model.addBlock(GraphNode.Kind.TRANSFER_FUNCTION, 200, 0);
        GraphNode scope = model.addBlock(GraphNode.Kind.SCOPE, 400, 0);
        model.changeImpulse(impulse, 2.0);
        model.changeTransferFunction(filter, 2.0, 0.02);
        model.connect(impulse, 0, filter, 0);
        model.connect(filter, 0, scope, 0);

        WorkbenchModel.Snapshot first = model.step();
        assertEquals(2.0, first.portValues().get(impulse).outputs().get(0), TOLERANCE);
        assertSample(first.samplesFor(scope).get(0), 0.0, 0.0);
        WorkbenchModel.Snapshot second = model.step();
        assertEquals(0.0, second.portValues().get(impulse).outputs().get(0), TOLERANCE);
        assertSample(second.samplesFor(scope).get(1), 0.005, 1.0);
        assertThrows(IllegalArgumentException.class, () -> model.changeTransferFunction(filter, 3.0, 0.0));
        assertSample(model.step().samplesFor(scope).get(2), 0.010, 0.75);
        assertSample(model.step().samplesFor(scope).get(3), 0.015, 0.5625);
    }

    @Test
    void bundledExampleMatchesTheWiredAndFirstOrderStepResponses() throws IOException {
        WorkbenchModel model = GraphJsonStore.loadExample("rc-step-response.json");
        GraphNode transferScope = model.blockById("transfer-output");
        GraphNode wiredScope = model.blockById("wired-output");
        double[] expected = {0.0, 0.5, 0.75, 0.875};
        for (int tick = 0; tick < expected.length; tick++) {
            WorkbenchModel.Snapshot snapshot = model.step();
            assertSample(snapshot.samplesFor(transferScope).get(tick), tick * 0.01, expected[tick]);
            assertSample(snapshot.samplesFor(wiredScope).get(tick), tick * 0.01, expected[tick]);
        }
    }

    @Test
    void notchExampleCancelsTheToneAfterStartup() throws IOException {
        WorkbenchModel model = GraphJsonStore.loadExample("notch-filter.json");
        GraphNode input = model.blockById("input");
        GraphNode output = model.blockById("output");
        assertEquals(0.0025, model.stepSizeSeconds(), TOLERANCE);
        model.step();
        model.step();
        for (int tick = 2; tick < 32; tick++) {
            WorkbenchModel.Snapshot snapshot = model.step();
            assertSample(snapshot.samplesFor(input).get(tick), tick * 0.0025, Math.sin(Math.PI * tick / 4));
            assertSample(snapshot.samplesFor(output).get(tick), tick * 0.0025, 0.0);
        }
    }

    @Test
    void digitalFilterExampleMatchesThePredictedResponsesAndReplaysWithEdits() throws IOException {
        WorkbenchModel model = GraphJsonStore.loadExample("digital-filter-response.json");
        GraphNode firScope = model.blockById("fir-response");
        GraphNode iirScope = model.blockById("iir-response");
        double[] firExpected = {0.5, 0.5, 0.0, 0.0};
        double[] iirExpected = {0.5, 0.25, 0.125, 0.0625};
        for (int tick = 0; tick < firExpected.length; tick++) {
            WorkbenchModel.Snapshot snapshot = model.step();
            assertSample(snapshot.samplesFor(firScope).get(tick), tick * 0.01, firExpected[tick]);
            assertSample(snapshot.samplesFor(iirScope).get(tick), tick * 0.01, iirExpected[tick]);
        }

        model.changeFilter(model.blockById("iir"), List.of(0.5), List.of(1.0, -0.8));
        WorkbenchModel restarted = model.restart();
        GraphNode replayScope = restarted.blockById("iir-response");
        assertEquals(0L, restarted.snapshot().tick());
        assertTrue(restarted.snapshot().samplesFor(replayScope).isEmpty());
        assertEquals(4, restarted.connections().size());
        assertSample(restarted.step().samplesFor(replayScope).get(0), 0.0, 0.5);
        assertSample(restarted.step().samplesFor(replayScope).get(1), 0.01, 0.4);
    }

    @Test
    void adcExampleShowsAliasingAndRetainsItsLayoutAtTheNewRate() throws IOException {
        WorkbenchModel model = GraphJsonStore.loadExample("sampling-and-quantization.json");
        GraphNode source = model.blockById("test-sine");
        GraphNode quantizer = model.blockById("adc");
        model.moveBlock(source, 60, 130);
        for (int tick = 0; tick < 128; tick++) {
            model.step();
        }
        assertPeak(model, model.blockById("unquantized"), 25.0, 1.0);
        List<WorkbenchModel.Sample> quantized = model.snapshot().samplesFor(model.blockById("quantized"));
        assertSample(quantized.get(0), 0.00, 1.0 / 3);
        assertSample(quantized.get(1), 0.01, -1.0);
        assertSample(quantized.get(2), 0.02, -1.0 / 3);
        assertSample(quantized.get(3), 0.03, 1.0);
        assertSame(model, model.restartAtSampleRate(100.0));
        assertThrows(IllegalArgumentException.class, () -> model.restartAtSampleRate(0.0));
        assertThrows(IllegalArgumentException.class, () -> model.restartAtSampleRate(Double.MIN_VALUE));
        assertEquals(128L, model.snapshot().tick());

        model.changeQuantizer(quantizer, 8, -1.0, 1.0);
        WorkbenchModel restarted = model.restartAtSampleRate(200.0);
        GraphNode scope = restarted.blockById("unquantized");
        assertEquals(0L, restarted.snapshot().tick());
        assertTrue(restarted.snapshot().samplesFor(scope).isEmpty());
        assertTrue(restarted.snapshot().samplesFor(restarted.blockById("quantized")).isEmpty());
        assertEquals(0.005, restarted.stepSizeSeconds(), TOLERANCE);
        assertEquals(60, restarted.blockById("test-sine").x());
        assertEquals(130, restarted.blockById("test-sine").y());
        assertEquals(quantizer.settings(), restarted.blockById("adc").settings());
        assertEquals(3, restarted.connections().size());
        for (int tick = 0; tick < 128; tick++) {
            restarted.step();
        }
        assertPeak(restarted, scope, 75.0, 1.0);
    }

    @Test
    void changingSampleRateRestoresTheConfiguredIntegratorState() {
        WorkbenchModel model = new WorkbenchModel();
        GraphNode source = model.addBlock(GraphNode.Kind.CONSTANT, 0, 0);
        GraphNode integral = model.addBlock(GraphNode.Kind.INTEGRATOR, "integral", 200, 0,
                java.util.Map.of("initialValue", 3.0));
        GraphNode scope = model.addBlock(GraphNode.Kind.SCOPE, 400, 0);
        model.connect(source, 0, integral, 0);
        model.connect(integral, 0, scope, 0);
        model.step();
        assertSample(model.step().samplesFor(scope).get(1), 0.01, 3.01);

        WorkbenchModel restarted = model.restartAtSampleRate(200.0);
        GraphNode restartedScope = restarted.blockById(scope.block.getId());
        assertSample(restarted.step().samplesFor(restartedScope).get(0), 0.0, 3.0);
        assertSample(restarted.step().samplesFor(restartedScope).get(1), 0.005, 3.005);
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

    private static void assertPeak(WorkbenchModel model, GraphNode scope, double frequency, double amplitude) {
        double[] samples = model.snapshot().samplesFor(scope).stream()
                .mapToDouble(WorkbenchModel.Sample::value).toArray();
        Spectrum.Bin peak = Spectrum.analyze(samples, 1.0 / model.stepSizeSeconds()).stream()
                .max(Comparator.comparingDouble(Spectrum.Bin::amplitude)).orElseThrow();
        assertEquals(frequency, peak.frequencyHz(), TOLERANCE);
        assertEquals(amplitude, peak.amplitude(), TOLERANCE);
    }
}
