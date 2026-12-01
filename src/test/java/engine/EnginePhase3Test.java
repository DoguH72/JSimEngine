package engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EnginePhase3Test {
    private static final double TOLERANCE = 1e-12;

    @Test
    void sineSamplesReachTheGainOnTheSameTick() {
        ExecutionGraph graph = new ExecutionGraph();
        SineWaveBlock sine = new SineWaveBlock("sine", 1.0, 25.0, 0.0);
        GainBlock gain = new GainBlock("gain", 2.0);
        graph.addBlock(gain);
        graph.addBlock(sine);
        graph.connect(sine.getOutput(), gain.getInput());

        double[] expectedSamples = {0.0, 1.0, 0.0, -1.0};
        for (int tick = 0; tick < expectedSamples.length; tick++) {
            assertEquals(tick * 0.01, graph.getTimeSeconds(), TOLERANCE);
            graph.step();
            assertEquals(expectedSamples[tick], sine.getOutput().getValue(), TOLERANCE);
            assertEquals(2.0 * expectedSamples[tick], gain.getOutput().getValue(), TOLERANCE);
        }
        assertEquals(4L, graph.getTick());
        assertEquals(0.04, graph.getTimeSeconds(), TOLERANCE);
    }

    @Test
    void squareWaveSwitchesAtTheHalfAndFullPeriods() {
        ExecutionGraph graph = new ExecutionGraph();
        SquareWaveBlock square = new SquareWaveBlock("square", 25.0, 2.0, -1.0);
        graph.addBlock(square);

        for (double expectedSample : new double[] {2.0, 2.0, -1.0, -1.0, 2.0}) {
            graph.step();
            assertEquals(expectedSample, square.getOutput().getValue(), TOLERANCE);
        }
    }

    @Test
    void delayPublishesItsInitialValueThenThePreviousSample() {
        ExecutionGraph graph = new ExecutionGraph();
        OutputPort<Double> source = new OutputPort<>("source", 0.0);
        GainBlock upstreamGain = new GainBlock("upstream", 2.0);
        DelayBlock<Double> delay = new DelayBlock<>("delay", 0.0);
        graph.addBlock(delay);
        graph.addBlock(upstreamGain);
        graph.connect(source, upstreamGain.getInput());
        graph.connect(upstreamGain.getOutput(), delay.getInput());

        for (int tick = 0; tick < 3; tick++) {
            source.setValue(5.0 * (tick + 1));
            graph.step();
            assertEquals(10.0 * tick, delay.getOutput().getValue(), TOLERANCE);
        }
    }

    @Test
    void aDelayInTheFeedbackLoopMakesAnAccumulator() {
        ExecutionGraph graph = new ExecutionGraph();
        ConstantBlock one = new ConstantBlock("one", 1.0);
        AdderBlock adder = new AdderBlock("adder");
        DelayBlock<Double> delay = new DelayBlock<>("delay", 0.0);
        graph.addBlock(adder);
        graph.addBlock(one);
        graph.addBlock(delay);
        graph.connect(one.getOutputPort(), adder.getInputA());
        graph.connect(delay.getOutput(), adder.getInputB());
        graph.connect(adder.getOutputSum(), delay.getInput());

        for (int tick = 0; tick < 4; tick++) {
            graph.step();
            assertEquals(tick, delay.getOutput().getValue(), TOLERANCE);
            assertEquals(tick + 1.0, adder.getOutputSum().getValue(), TOLERANCE);
        }
    }

    @Test
    void twoDelaysExchangePreviousValuesEveryTick() {
        ExecutionGraph graph = new ExecutionGraph();
        DelayBlock<String> first = new DelayBlock<>("first", "A");
        DelayBlock<String> second = new DelayBlock<>("second", "B");
        graph.addBlock(first);
        graph.addBlock(second);
        graph.connect(first.getOutput(), second.getInput());
        graph.connect(second.getOutput(), first.getInput());

        graph.step();
        assertEquals("A", first.getOutput().getValue());
        assertEquals("B", second.getOutput().getValue());

        graph.step();
        assertEquals("B", first.getOutput().getValue());
        assertEquals("A", second.getOutput().getValue());
    }

    @Test
    void integratorUsesTheGraphsStepSizeAndPreservesTheInitialValue() {
        ExecutionGraph graph = new ExecutionGraph(0.25);
        ConstantBlock rate = new ConstantBlock("rate", 2.0);
        IntegratorBlock integrator = new IntegratorBlock("integral", 1.0);
        graph.addBlock(integrator);
        graph.addBlock(rate);
        graph.connect(rate.getOutputPort(), integrator.getInput());

        for (double expectedTotal : new double[] {1.0, 1.5, 2.0, 2.5}) {
            graph.step();
            assertEquals(expectedTotal, integrator.getOutput().getValue(), TOLERANCE);
        }
    }

    @Test
    void aFailedStateUpdateLeavesTheTickAndStoredSamplesReadyToRetry() {
        ExecutionGraph graph = new ExecutionGraph();
        DelayBlock<Double> delay = new DelayBlock<>("delay", 0.0);
        IntegratorBlock integrator = new IntegratorBlock("integral", 0.0);
        graph.addBlock(delay);
        graph.addBlock(integrator);
        delay.getInput().setValue(10.0);
        integrator.getInput().setValue(Double.POSITIVE_INFINITY);

        assertThrows(ArithmeticException.class, graph::step);
        assertEquals(0L, graph.getTick());

        integrator.getInput().setValue(2.0);
        graph.step();
        assertEquals(0.0, delay.getOutput().getValue(), TOLERANCE);
        assertEquals(0.0, integrator.getOutput().getValue(), TOLERANCE);

        graph.step();
        assertEquals(10.0, delay.getOutput().getValue(), TOLERANCE);
        assertEquals(0.02, integrator.getOutput().getValue(), TOLERANCE);
    }
}
