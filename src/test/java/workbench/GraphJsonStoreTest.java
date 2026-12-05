package workbench;

import engine.DigitalFilterBlock;
import engine.DigitalFilterBlock.Coefficients;
import engine.SequenceBlock;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.SwingUtilities;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GraphJsonStoreTest {
    private static final double TOLERANCE = 1e-12;

    @TempDir
    Path directory;

    @Test
    void rcFilterRestoresItsLayoutSettingsAndFeedbackAtTickZero() throws IOException {
        WorkbenchModel original = new WorkbenchModel();
        GraphNode source = original.addBlock(GraphNode.Kind.SQUARE, 30, 60);
        GraphNode difference = original.addBlock(GraphNode.Kind.ADDER, 220, 60);
        GraphNode rate = original.addBlock(GraphNode.Kind.GAIN, 410, 60);
        GraphNode integral = original.addBlock(GraphNode.Kind.INTEGRATOR, 600, 60);
        GraphNode scope = original.addBlock(GraphNode.Kind.SCOPE, 790, 60);
        GraphNode feedback = original.addBlock(GraphNode.Kind.GAIN, 30, 200);
        original.changeGain(rate, 50.0);
        original.changeGain(feedback, -1.0);
        original.connect(source, 0, difference, 0);
        original.connect(feedback, 0, difference, 1);
        original.connect(difference, 0, rate, 0);
        original.connect(rate, 0, integral, 0);
        original.connect(integral, 0, scope, 0);
        original.connect(integral, 0, feedback, 0);
        for (int tick = 0; tick < 7; tick++) {
            original.step();
        }

        Path file = directory.resolve("rc-filter.json");
        GraphJsonStore.save(file, original);
        WorkbenchModel reopened = GraphJsonStore.load(file);
        GraphNode restoredScope = reopened.blockById(scope.block.getId());

        assertEquals(0L, reopened.snapshot().tick());
        assertTrue(reopened.snapshot().samplesFor(restoredScope).isEmpty());
        assertEquals(6, reopened.connections().size());
        assertTrue(Files.readString(file).contains("\"port\": \"inB\""));
        assertEquals(rate.x(), reopened.blockById(rate.block.getId()).x());
        assertEquals(feedback.y(), reopened.blockById(feedback.block.getId()).y());
        assertEquals(50.0, reopened.blockById(rate.block.getId()).settings().get("factor"), TOLERANCE);
        assertEquals(-1.0, reopened.blockById(feedback.block.getId()).settings().get("factor"), TOLERANCE);

        double[] expected = {0.0, 0.50, 0.75, -0.125};
        for (int tick = 0; tick < expected.length; tick++) {
            WorkbenchModel.Sample sample = reopened.step().samplesFor(restoredScope).get(tick);
            assertEquals(tick * 0.01, sample.timeSeconds(), TOLERANCE);
            assertEquals(expected[tick], sample.value(), TOLERANCE);
        }
    }

    @Test
    void keepsNondefaultStepAndBlockParametersAndAvoidsReusingLoadedIds() throws IOException {
        WorkbenchModel original = new WorkbenchModel(0.005);
        GraphNode source = original.addBlock(GraphNode.Kind.CONSTANT, "block-1", 25, 30, Map.of("value", 8.0));
        GraphNode delay = original.addBlock(GraphNode.Kind.DELAY, "memory", 200, 30, Map.of("initialValue", 4.0));
        GraphNode integral = original.addBlock(GraphNode.Kind.INTEGRATOR, "total", 400, 30,
                Map.of("initialValue", 3.0));
        original.addBlock(GraphNode.Kind.SINE, "wave", 600, 30,
                Map.of("amplitude", 2.0, "frequencyHz", 10.0, "phaseRadians", Math.PI / 2));
        original.connect(source, 0, delay, 0);
        original.connect(source, 0, integral, 0);

        Path file = directory.resolve("custom.json");
        GraphJsonStore.save(file, original);
        WorkbenchModel reopened = GraphJsonStore.load(file);
        GraphNode restoredDelay = reopened.blockById("memory");
        GraphNode restoredIntegral = reopened.blockById("total");
        GraphNode restoredSine = reopened.blockById("wave");

        assertEquals("block-2", reopened.addBlock(GraphNode.Kind.GAIN, 25, 175).block.getId());
        assertEquals(0.005, reopened.stepSizeSeconds(), TOLERANCE);
        WorkbenchModel.Snapshot first = reopened.step();
        assertEquals(4.0, first.portValues().get(restoredDelay).outputs().get(0), TOLERANCE);
        assertEquals(3.0, first.portValues().get(restoredIntegral).outputs().get(0), TOLERANCE);
        assertEquals(2.0, first.portValues().get(restoredSine).outputs().get(0), TOLERANCE);
        assertEquals(3.04, reopened.step().portValues().get(restoredIntegral).outputs().get(0), TOLERANCE);

        GraphJsonStore.save(file, reopened);
        assertEquals(0.005, GraphJsonStore.load(file).stepSizeSeconds(), TOLERANCE);
    }

    @Test
    void savesEditedWaveformSettingsAndTheMovedWireEndpoint() throws IOException {
        WorkbenchModel model = new WorkbenchModel();
        model.loadExample();
        GraphNode sine = model.nodes().get(0);
        GraphNode destination = model.addBlock(GraphNode.Kind.SCOPE, 495, 220);
        GraphNode square = model.addBlock(GraphNode.Kind.SQUARE, 45, 220);
        model.changeSine(sine, 1.5, 12.5);
        model.changeSquare(square, 10.0, 2.0, -0.5);
        model.moveConnection(model.connections().get(1), destination, 0);

        Path file = directory.resolve("edited.json");
        GraphJsonStore.save(file, model);
        WorkbenchModel reopened = GraphJsonStore.load(file);
        assertEquals(1.5, reopened.blockById(sine.block.getId()).settings().get("amplitude"), TOLERANCE);
        assertEquals(12.5, reopened.blockById(sine.block.getId()).settings().get("frequencyHz"), TOLERANCE);
        assertEquals(Map.of("frequencyHz", 10.0, "highValue", 2.0, "lowValue", -0.5),
                reopened.blockById(square.block.getId()).settings());
        assertEquals(destination.block.getId(), reopened.connections().get(1).target().block.getId());
    }

    @Test
    void savesEditedResponseBlockSettingsAndReopensAtTickZero() throws IOException {
        WorkbenchModel model = new WorkbenchModel();
        GraphNode step = model.addBlock(GraphNode.Kind.STEP, 0, 0);
        GraphNode impulse = model.addBlock(GraphNode.Kind.IMPULSE, 0, 130);
        GraphNode filter = model.addBlock(GraphNode.Kind.TRANSFER_FUNCTION, 200, 0);
        model.changeStep(step, 3.0, 0.02);
        model.changeImpulse(impulse, 2.0);
        model.changeTransferFunction(filter, 1.5, 0.05);
        model.connect(impulse, 0, filter, 0);
        model.step();

        Path file = directory.resolve("response.json");
        GraphJsonStore.save(file, model);
        WorkbenchModel reopened = GraphJsonStore.load(file);
        assertEquals(0L, reopened.snapshot().tick());
        assertEquals(step.settings(), reopened.blockById(step.block.getId()).settings());
        assertEquals(impulse.settings(), reopened.blockById(impulse.block.getId()).settings());
        GraphNode restoredFilter = reopened.blockById(filter.block.getId());
        assertEquals(filter.settings(), restoredFilter.settings());
        assertEquals(0.0, reopened.step().portValues().get(restoredFilter).outputs().get(0), TOLERANCE);
        assertEquals(0.6, reopened.step().portValues().get(restoredFilter).outputs().get(0), TOLERANCE);
    }

    @Test
    void savesEditedSequenceValuesAfterReconfiguringTheClock() throws IOException {
        WorkbenchModel model = GraphJsonStore.loadExample("sequence-convolution.json");
        model.changeSequence(model.blockById("test-sequence"), List.of(-2.0, 3.0));
        Path file = directory.resolve("sequence.json");
        GraphJsonStore.save(file, model.restartAtSampleRate(200.0));

        WorkbenchModel reopened = GraphJsonStore.load(file);
        SequenceBlock sequence = (SequenceBlock) reopened.blockById("test-sequence").block;
        assertEquals(List.of(-2.0, 3.0), sequence.getSamples());
        assertEquals(0.005, reopened.stepSizeSeconds(), TOLERANCE);
        GraphNode scope = reopened.blockById("input");
        assertEquals(-2.0, reopened.step().samplesFor(scope).get(0).value(), TOLERANCE);
        assertEquals(3.0, reopened.step().samplesFor(scope).get(1).value(), TOLERANCE);
    }

    @Test
    void savesEditedFilterCoefficientsAfterChangingTheSampleRate() throws IOException {
        WorkbenchModel model = GraphJsonStore.loadExample("digital-filter-response.json");
        model.changeFilter(model.blockById("fir"), List.of(0.25, 0.5, 0.25), List.of(1.0));
        model.changeFilter(model.blockById("iir"), List.of(1.0, 0.5), List.of(2.0, -1.0, 0.5));
        Path file = directory.resolve("filters.json");
        GraphJsonStore.save(file, model.restartAtSampleRate(200.0));

        WorkbenchModel reopened = GraphJsonStore.load(file);
        assertEquals(0.005, reopened.stepSizeSeconds(), TOLERANCE);
        DigitalFilterBlock fir = (DigitalFilterBlock) reopened.blockById("fir").block;
        DigitalFilterBlock iir = (DigitalFilterBlock) reopened.blockById("iir").block;
        assertEquals(new Coefficients(List.of(0.25, 0.5, 0.25), List.of(1.0)), fir.getCoefficients());
        assertEquals(new Coefficients(List.of(1.0, 0.5), List.of(2.0, -1.0, 0.5)), iir.getCoefficients());
        assertEquals(4, reopened.connections().size());
        assertEquals(0.25, reopened.step().samplesFor(reopened.blockById("fir-response")).get(0).value(), TOLERANCE);
    }

    @Test
    void savesTheAppliedSampleRateAndEditedQuantizer() throws IOException {
        WorkbenchModel model = GraphJsonStore.loadExample("sampling-and-quantization.json");
        model.changeQuantizer(model.blockById("adc"), 12, -0.75, 0.90);
        Path file = directory.resolve("adc.json");
        GraphJsonStore.save(file, model.restartAtSampleRate(200.0));

        WorkbenchModel reopened = GraphJsonStore.load(file);
        assertEquals(0.005, reopened.stepSizeSeconds(), TOLERANCE);
        GraphNode quantizer = reopened.blockById("adc");
        assertEquals(Map.of("bitDepth", 12.0, "minValue", -0.75, "maxValue", 0.90), quantizer.settings());
        assertEquals(0L, reopened.snapshot().tick());
        assertEquals(3, reopened.connections().size());
    }

    @Test
    void rejectsUnsupportedVersionsAndMalformedJson() throws IOException {
        Path file = directory.resolve("invalid.json");
        Files.writeString(file, """
                {"version":2,"stepSizeSeconds":0.01,"blocks":[],"wires":[]}
                """);
        assertTrue(assertThrows(IOException.class, () -> GraphJsonStore.load(file))
                .getMessage().contains("Unsupported graph version 2"));
        Files.writeString(file, """
                {"version":1,"stepSizeSeconds":0.01,"blocks":[],"wires":[],}
                """);
        assertTrue(assertThrows(IOException.class, () -> GraphJsonStore.load(file))
                .getMessage().contains("Invalid JSON"));
    }

    @Test
    void validatesPortNamesDuplicateIdsAndSameTickLoops() throws IOException {
        Path file = directory.resolve("connections.json");
        String header = """
                {"version":1,"stepSizeSeconds":0.01,"blocks":[
                  {"id":"left","type":"gain","x":0,"y":0,"settings":{"factor":2}},
                  {"id":"right","type":"gain","x":200,"y":0,"settings":{"factor":3}}
                ],"wires":
                """;
        String wire = """
                {"from":{"blockId":"left","port":"out"},"to":{"blockId":"right","port":"in"}}
                """;

        Files.writeString(file, header + "[" + wire.replace("\"out\"", "\"missing\"") + "]}");
        assertTrue(assertThrows(IOException.class, () -> GraphJsonStore.load(file))
                .getMessage().contains("no output port named 'missing'"));
        Files.writeString(file, header.replace("\"right\"", "\"left\"") + "[]}");
        assertTrue(assertThrows(IOException.class, () -> GraphJsonStore.load(file))
                .getMessage().contains("unique"));
        String reverse = wire.replace("\"left\"", "\"temporary\"").replace("\"right\"", "\"left\"")
                .replace("\"temporary\"", "\"right\"");
        Files.writeString(file, header + "[" + wire + "," + reverse + "]}");
        assertTrue(assertThrows(IOException.class, () -> GraphJsonStore.load(file))
                .getMessage().contains("same-tick loop"));
    }

    @Test
    void failedOpenKeepsTheCurrentWorkbenchGraph() throws Exception {
        WorkbenchModel original = new WorkbenchModel();
        original.addBlock(GraphNode.Kind.GAIN, "my-gain", 60, 75, Map.of("factor", 17.0));
        Path valid = directory.resolve("valid.json");
        Path invalid = directory.resolve("broken.json");
        Path afterFailure = directory.resolve("after-failure.json");
        GraphJsonStore.save(valid, original);
        Files.writeString(invalid, "{}");

        SwingUtilities.invokeAndWait(() -> {
            WorkbenchController controller = new WorkbenchController();
            try {
                controller.openGraph(valid);
                assertThrows(IOException.class, () -> controller.openGraph(invalid));
                controller.saveGraph(afterFailure);
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            } finally {
                controller.close();
            }
        });

        assertEquals(17.0, GraphJsonStore.load(afterFailure).blockById("my-gain").settings().get("factor"),
                TOLERANCE);
    }
}
