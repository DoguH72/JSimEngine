package engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SignalStatisticsTest {
    @Test
    void measuresShortCaptureAndLeavesConstantCorrelationUndefined() {
        SignalStatistics.Result result = SignalStatistics.analyze(new double[]{1, 2, 3}, 100);
        assertEquals(2.0, result.mean());
        assertEquals(2.0 / 3.0, result.variance(), 1e-12);
        assertEquals(1.0, result.correlations().get(0).coefficient());
        assertEquals(0.0, result.correlations().get(1).coefficient(), 1e-12);
        assertEquals(-0.5, result.correlations().get(2).coefficient(), 1e-12);
        assertEquals(-1.0 / 3.0, result.correlations().get(2).covariance(), 1e-12);
        assertTrue(result.powerDensity().isEmpty());

        SignalStatistics.Result constant = SignalStatistics.analyze(new double[]{7, 7, 7}, 100);
        assertEquals(7.0, constant.mean());
        assertEquals(0.0, constant.variance());
        assertTrue(constant.correlations().isEmpty());
    }

    @Test
    void oneSidedPsdRecoversPowerIncludingTheNyquistBin() {
        double[] samples = new double[128];
        for (int index = 0; index < samples.length; index++) {
            double nyquist = index % 2 == 0 ? 1.0 : -1.0;
            samples[index] = 4.0 + 2.0 * Math.cos(Math.PI * index / 4) + nyquist;
        }

        SignalStatistics.Result result = SignalStatistics.analyze(samples, 128);
        assertEquals(4.0, result.mean(), 1e-12);
        assertEquals(3.0, result.variance(), 1e-12);
        assertEquals(33, result.powerDensity().size());
        assertEquals(16.0, result.powerDensity().get(8).frequencyHz());
        assertEquals(2.0 / 3.0, result.powerDensity().get(8).density(), 1e-12);
        assertEquals(1.0 / 3.0, result.powerDensity().get(32).density(), 1e-12);
        double binWidth = result.powerDensity().get(1).frequencyHz();
        double power = result.powerDensity().stream().mapToDouble(bin -> bin.density() * binWidth).sum();
        assertEquals(3.0, power, 1e-12);
    }
}
