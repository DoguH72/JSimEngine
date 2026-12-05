package workbench;

import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class SampleTableModelTest {
    @Test
    void showsTheExampleConvolutionAndAlignsScopesAfterOneCaptureIsCleared() throws IOException {
        WorkbenchModel model = GraphJsonStore.loadExample("sequence-convolution.json");
        SampleTableModel table = new SampleTableModel();
        double[] input = {1.0, 0.0, -1.0, 2.0, 0.0, 0.0};
        double[] output = {0.5, 0.5, -0.5, 0.5, 1.0, 0.0};
        for (int tick = 0; tick < input.length; tick++) {
            model.step();
        }
        table.showSamples(model.nodes(), model.snapshot());
        assertEquals(6, table.getRowCount());
        assertEquals("input", table.getColumnName(2));
        assertEquals("output", table.getColumnName(3));
        for (int tick = 0; tick < input.length; tick++) {
            assertEquals((long) tick, table.getValueAt(tick, 0));
            assertEquals(tick * 0.01, table.getValueAt(tick, 1));
            assertEquals(input[tick], table.getValueAt(tick, 2));
            assertEquals(output[tick], table.getValueAt(tick, 3));
        }

        model.clearSamples(model.blockById("input"));
        table.showSamples(model.nodes(), model.step());
        assertEquals(7, table.getRowCount());
        assertNull(table.getValueAt(0, 2));
        assertEquals(0.5, table.getValueAt(0, 3));
        assertEquals(6L, table.getValueAt(6, 0));
        assertEquals(0.0, table.getValueAt(6, 2));
        assertEquals(0.0, table.getValueAt(6, 3));
    }
}
