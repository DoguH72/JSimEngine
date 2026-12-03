package engine;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SpectrumTest {
    private static final double TOLERANCE = 1e-12;

    @Test
    void separatesTwoBinCenteredTonesAtTheirOriginalAmplitudes() {
        double[] samples = new double[128];
        for (int tick = 0; tick < samples.length; tick++) {
            double time = tick / 100.0;
            samples[tick] = 2.0 * Math.sin(2.0 * Math.PI * 12.5 * time)
                    + 0.75 * Math.cos(2.0 * Math.PI * 25.0 * time);
        }

        List<Spectrum.Bin> bins = Spectrum.analyze(samples, 100.0);
        assertEquals(65, bins.size());
        assertEquals(12.5, bins.get(16).frequencyHz(), TOLERANCE);
        assertEquals(2.0, bins.get(16).amplitude(), TOLERANCE);
        assertEquals(25.0, bins.get(32).frequencyHz(), TOLERANCE);
        assertEquals(0.75, bins.get(32).amplitude(), TOLERANCE);
        assertEquals(0.0, bins.get(31).amplitude(), TOLERANCE);
    }

    @Test
    void keepsDcAndNyquistAmplitudesAtTheirOriginalScale() {
        List<Spectrum.Bin> bins = Spectrum.analyze(new double[] {5.0, -1.0, 5.0, -1.0}, 100.0);

        assertEquals(2.0, bins.get(0).amplitude(), TOLERANCE);
        assertEquals(0.0, bins.get(1).amplitude(), TOLERANCE);
        assertEquals(50.0, bins.get(2).frequencyHz(), TOLERANCE);
        assertEquals(3.0, bins.get(2).amplitude(), TOLERANCE);
    }
}
