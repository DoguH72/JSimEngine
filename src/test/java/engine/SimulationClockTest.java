package engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class SimulationClockTest {
    @Test
    void startsAtZeroAndAdvancesByTheConfiguredStep() {
        SimulationClock clock = new SimulationClock(0.01);
        assertEquals(0L, clock.getTick());
        assertEquals(0.0, clock.getTimeSeconds());

        clock.advance();
        clock.advance();

        assertEquals(2L, clock.getTick());
        assertEquals(0.02, clock.getTimeSeconds(), 1e-12);
    }

    @Test
    void rejectsStepSizesThatDoNotDefineAClock() {
        for (double stepSize : new double[] {0.0, -0.01, Double.NaN, Double.POSITIVE_INFINITY}) {
            assertThrows(IllegalArgumentException.class, () -> new SimulationClock(stepSize));
        }
    }
}
