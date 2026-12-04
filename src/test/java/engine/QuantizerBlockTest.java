package engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class QuantizerBlockTest {
    private static final double TOLERANCE = 1e-12;

    @Test
    void roundsToAllFourLevelsAndClipsAtBothEndpoints() {
        QuantizerBlock block = new QuantizerBlock("adc", 2, -1.0, 1.0);
        assertEquals(-1.0, sample(block, -1.2), TOLERANCE);
        assertEquals(-1.0 / 3, sample(block, -0.5), TOLERANCE);
        assertEquals(1.0 / 3, sample(block, 0.0), TOLERANCE);
        assertEquals(1.0 / 3, sample(block, 0.5), TOLERANCE);
        assertEquals(1.0, sample(block, 1.2), TOLERANCE);
    }

    @Test
    void acceptsHigherResolutionAndPreservesSettingsAfterInvalidEdits() {
        QuantizerBlock block = new QuantizerBlock("adc", 2, -1.0, 1.0);
        block.setParameters(8, -1.0, 1.0);
        assertThrows(IllegalArgumentException.class, () -> block.setParameters(17, -2.0, 2.0));
        assertThrows(IllegalArgumentException.class, () -> block.setParameters(4, 1.0, -1.0));
        assertThrows(IllegalArgumentException.class, () -> block.setParameters(4, 0.0, Double.POSITIVE_INFINITY));
        assertEquals(8, block.getBitDepth());
        assertEquals(25.0 / 255, sample(block, 0.10), TOLERANCE);
        assertThrows(ArithmeticException.class, () -> sample(block, Double.NaN));
    }

    private static double sample(QuantizerBlock block, double input) {
        block.getInput().setValue(input);
        block.evaluate();
        return block.getOutput().getValue();
    }
}
