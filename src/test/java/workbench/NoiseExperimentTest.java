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
        WorkbenchModel.Snapshot capture = model.snapshot();
        for (int index = 0; index < 512; index++) {
            capture = model.step();
        }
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
    void replayAndJsonRestoreTheSeedAndEditsStartAFreshCapture(@TempDir Path temp) throws IOException {
        WorkbenchModel model = GraphJsonStore.loadExample("noise-and-filtering.json");
        GraphNode noise = model.blockById("noise");
        for (int index = 0; index < 12; index++) {
            model.step();
        }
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

    private static SignalStatistics.Result measure(WorkbenchModel model, WorkbenchModel.Snapshot capture, String id) {
        double[] values = capture.samplesFor(model.blockById(id)).stream()
                .mapToDouble(WorkbenchModel.Sample::value).toArray();
        return SignalStatistics.analyze(values, 1.0 / model.stepSizeSeconds());
    }
}
