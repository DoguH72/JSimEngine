package workbench;

import engine.SignalStatistics;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NoiseExperimentTest {
    @Test
    void examplePredictsVarianceAndOppositeLagOneCorrelation() throws IOException {
        WorkbenchModel model = GraphJsonStore.loadExample("noise-and-filtering.json");
        WorkbenchModel.Snapshot capture = capture(model, 512);
        SignalStatistics.Result unfiltered = measure(model, capture, "unfiltered");
        SignalStatistics.Result averaged = measure(model, capture, "averaged");
        SignalStatistics.Result differenced = measure(model, capture, "differenced");

        assertEquals(1.0, unfiltered.variance(), 0.18);
        assertEquals(0.5, averaged.variance(), 0.12);
        assertEquals(0.5, differenced.variance(), 0.12);
        assertEquals(0.0, unfiltered.correlations().get(1).coefficient(), 0.12);
        assertEquals(0.5, averaged.correlations().get(1).coefficient(), 0.12);
        assertEquals(-0.5, differenced.correlations().get(1).coefficient(), 0.12);
        assertTrue(averaged.powerDensity().get(5).density() > averaged.powerDensity().get(27).density());
        assertTrue(differenced.powerDensity().get(5).density() < differenced.powerDensity().get(27).density());
    }

    @Test
    void firstPsdAppearsAtExactly64ScopeSamples() throws IOException {
        WorkbenchModel model = GraphJsonStore.loadExample("noise-and-filtering.json");
        WorkbenchModel.Snapshot before = capture(model, 63);
        assertTrue(measure(model, before, "unfiltered").powerDensity().isEmpty());

        var bins = measure(model, model.step(), "unfiltered").powerDensity();
        assertEquals(33, bins.size());
        assertEquals(0.0, bins.get(0).frequencyHz());
        assertEquals(50.0, bins.get(32).frequencyHz());
        assertTrue(bins.stream().anyMatch(bin -> bin.density() > 0.0));
    }

    @Test
    void noiseWithZeroDeviationHasNoPowerInItsFluctuations() throws IOException {
        WorkbenchModel model = GraphJsonStore.loadExample("noise-and-filtering.json");
        WorkbenchModel edited = model.restartWithNoiseSettings(model.blockById("noise"), 42, 2.5, 0.0);
        SignalStatistics.Result result = measure(edited, capture(edited, 64), "unfiltered");

        assertEquals(2.5, result.mean());
        assertEquals(0.0, result.variance());
        assertTrue(result.correlations().isEmpty());
        assertEquals(33, result.powerDensity().size());
        assertTrue(result.powerDensity().stream().allMatch(bin -> bin.density() == 0.0));
    }

    @Test
    void bothFiltersStartWithZeroHistoryAfterRestart() throws IOException {
        WorkbenchModel model = GraphJsonStore.loadExample("noise-and-filtering.json");
        capture(model, 12);
        WorkbenchModel restarted = model.restart();
        WorkbenchModel.Snapshot startup = capture(restarted, 4);
        var input = startup.samplesFor(restarted.blockById("unfiltered"));
        var averaged = startup.samplesFor(restarted.blockById("averaged"));
        var differenced = startup.samplesFor(restarted.blockById("differenced"));

        double previousInput = 0.0;
        for (int tick = 0; tick < 4; tick++) {
            double currentInput = input.get(tick).value();
            assertEquals(0.5 * (currentInput + previousInput), averaged.get(tick).value(), 1e-12);
            assertEquals(0.5 * (currentInput - previousInput), differenced.get(tick).value(), 1e-12);
            previousInput = currentInput;
        }
    }

    @Test
    void replayAndJsonRestoreTheSeedAndEditsStartAFreshCapture(@TempDir Path temp) throws IOException {
        WorkbenchModel model = GraphJsonStore.loadExample("noise-and-filtering.json");
        GraphNode noise = model.blockById("noise");
        capture(model, 12);
        assertThrows(IllegalArgumentException.class, () -> model.restartWithNoiseSettings(noise, 7, -2, -1));
        assertEquals(12, model.snapshot().tick());

        WorkbenchModel edited = model.restartWithNoiseSettings(noise, 7, -2, 3);
        GraphNode editedScope = edited.blockById("unfiltered");
        assertEquals(0, edited.snapshot().tick());
        assertTrue(edited.snapshot().samplesFor(editedScope).isEmpty());
        Path file = temp.resolve("noise.json");
        GraphJsonStore.save(file, edited);
        WorkbenchModel reopened = GraphJsonStore.load(file);
        WorkbenchModel replay = edited.restart();
        assertEquals(edited.blockById("noise").settings(), reopened.blockById("noise").settings());
        for (int index = 0; index < 16; index++) {
            var expected = edited.step().samplesFor(editedScope);
            assertEquals(expected, reopened.step().samplesFor(reopened.blockById("unfiltered")));
            assertEquals(expected, replay.step().samplesFor(replay.blockById("unfiltered")));
        }
    }

    private static WorkbenchModel.Snapshot capture(WorkbenchModel model, int sampleCount) {
        WorkbenchModel.Snapshot snapshot = model.snapshot();
        for (int index = 0; index < sampleCount; index++) {
            snapshot = model.step();
        }
        return snapshot;
    }

    private static SignalStatistics.Result measure(WorkbenchModel model, WorkbenchModel.Snapshot capture, String id) {
        double[] values = capture.samplesFor(model.blockById(id)).stream()
                .mapToDouble(WorkbenchModel.Sample::value).toArray();
        return SignalStatistics.analyze(values, 1.0 / model.stepSizeSeconds());
    }
}
