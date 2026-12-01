package engine;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EnginePhase4Test {
    private static final double TOLERANCE = 1e-12;

    @Test
    void schedulesIndependentBranchesTogetherAndAddsTheirFreshOutputs() {
        ExecutionGraph graph = new ExecutionGraph();
        ConstantBlock left = new ConstantBlock("left", 4.0);
        ConstantBlock right = new ConstantBlock("right", 2.0);
        GainBlock leftGain = new GainBlock("leftGain", 3.0);
        GainBlock rightGain = new GainBlock("rightGain", 5.0);
        AdderBlock sum = new AdderBlock("sum");
        graph.addBlock(sum);
        graph.addBlock(leftGain);
        graph.addBlock(rightGain);
        graph.addBlock(left);
        graph.addBlock(right);
        graph.connect(left.getOutputPort(), leftGain.getInput());
        graph.connect(right.getOutputPort(), rightGain.getInput());
        graph.connect(leftGain.getOutput(), sum.getInputA());
        graph.connect(rightGain.getOutput(), sum.getInputB());

        assertEquals(List.of(List.of(left, right), List.of(leftGain, rightGain), List.of(sum)),
                graph.getExecutionBatches());
        assertEquals(List.of(left, right, leftGain, rightGain, sum), graph.getTopologicallySortedBlocks());

        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            graph.step(workers);
            assertEquals(22.0, sum.getOutputSum().getValue(), TOLERANCE);
            assertEquals(1L, graph.getTick());
        } finally {
            workers.shutdown();
        }
    }

    @Test
    void deliversTheSameFreshSampleToBothBranches() {
        ExecutionGraph graph = new ExecutionGraph();
        SineWaveBlock sine = new SineWaveBlock("sine", 1.0, 25.0, 0.0);
        GainBlock left = new GainBlock("left", 2.0);
        GainBlock right = new GainBlock("right", -3.0);
        graph.addBlock(left);
        graph.addBlock(right);
        graph.addBlock(sine);
        graph.connect(sine.getOutput(), left.getInput());
        graph.connect(sine.getOutput(), right.getInput());

        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            graph.step(workers);
            graph.step(workers);
            assertEquals(2.0, left.getOutput().getValue(), TOLERANCE);
            assertEquals(-3.0, right.getOutput().getValue(), TOLERANCE);
        } finally {
            workers.shutdown();
        }
    }

    @Test
    void parallelAndSerialStepsAgreeOnTimingAndDelayedFeedback() {
        FeedbackGraph serial = newFeedbackGraph();
        FeedbackGraph parallel = newFeedbackGraph();
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            for (double expected : new double[] {1.0, 3.0, 4.0, 4.0}) {
                serial.graph().step();
                parallel.graph().step(workers);

                assertEquals(expected, parallel.sum().getOutputSum().getValue(), TOLERANCE);
                assertEquals(serial.sum().getOutputSum().getValue(),
                        parallel.sum().getOutputSum().getValue(), TOLERANCE);
                assertEquals(serial.delay().getOutput().getValue(),
                        parallel.delay().getOutput().getValue(), TOLERANCE);
                assertEquals(serial.graph().getTick(), parallel.graph().getTick());
                assertEquals(serial.graph().getTimeSeconds(), parallel.graph().getTimeSeconds(), TOLERANCE);
            }
        } finally {
            workers.shutdown();
        }
    }

    @Test
    void twoWorkersCanStartBeforeEitherFinishes() throws Exception {
        ExecutionGraph graph = new ExecutionGraph();
        CountDownLatch started = new CountDownLatch(2);
        CountDownLatch release = new CountDownLatch(1);
        Runnable waitForRelease = () -> {
            started.countDown();
            await(release);
        };
        TestSource left = new TestSource("left", 12.0, waitForRelease);
        TestSource right = new TestSource("right", 10.0, waitForRelease);
        AdderBlock sum = new AdderBlock("sum");
        graph.addBlock(left);
        graph.addBlock(right);
        graph.addBlock(sum);
        graph.connect(left.output, sum.getInputA());
        graph.connect(right.output, sum.getInputB());

        ExecutorService coordinator = Executors.newSingleThreadExecutor();
        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            Future<?> tick = coordinator.submit(() -> graph.step(workers));

            assertTrue(started.await(5, TimeUnit.SECONDS), "Both workers should be in the first batch");
            assertThrows(IllegalStateException.class, graph::step);

            release.countDown();
            tick.get(5, TimeUnit.SECONDS);
            assertEquals(22.0, sum.getOutputSum().getValue(), TOLERANCE);
            assertEquals(1L, graph.getTick());
        } finally {
            release.countDown();
            workers.shutdown();
            coordinator.shutdown();
        }
    }

    @Test
    void workerFailureLeavesClockAndMemoryReadyToRetry() {
        ExecutionGraph graph = new ExecutionGraph();
        DelayBlock<Double> delay = new DelayBlock<>("delay", 0.0);
        IllegalStateException workerFailure = new IllegalStateException("Test worker failed");
        AtomicBoolean failFirstTick = new AtomicBoolean(true);
        TestSource source = new TestSource("source", 10.0, () -> {
            if (failFirstTick.getAndSet(false)) {
                throw workerFailure;
            }
        });
        graph.addBlock(delay);
        graph.addBlock(source);
        graph.connect(source.output, delay.getInput());

        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            CompletionException failure = assertThrows(CompletionException.class, () -> graph.step(workers));
            assertSame(workerFailure, failure.getCause());
            assertEquals(0L, graph.getTick());

            graph.step(workers);
            assertEquals(0.0, delay.getOutput().getValue(), TOLERANCE);
            graph.step(workers);
            assertEquals(10.0, delay.getOutput().getValue(), TOLERANCE);
        } finally {
            workers.shutdown();
        }
    }

    private static FeedbackGraph newFeedbackGraph() {
        ExecutionGraph graph = new ExecutionGraph();
        ConstantBlock one = new ConstantBlock("one", 1.0);
        SineWaveBlock sine = new SineWaveBlock("sine", 1.0, 25.0, 0.0);
        AdderBlock input = new AdderBlock("input");
        AdderBlock sum = new AdderBlock("sum");
        DelayBlock<Double> delay = new DelayBlock<>("delay", 0.0);
        for (AbstractBlock block : List.of(one, sine, input, sum, delay)) {
            graph.addBlock(block);
        }
        graph.connect(one.getOutputPort(), input.getInputA());
        graph.connect(sine.getOutput(), input.getInputB());
        graph.connect(input.getOutputSum(), sum.getInputA());
        graph.connect(delay.getOutput(), sum.getInputB());
        graph.connect(sum.getOutputSum(), delay.getInput());
        return new FeedbackGraph(graph, sum, delay);
    }

    private static void await(CountDownLatch latch) {
        try {
            if (!latch.await(5, TimeUnit.SECONDS)) {
                throw new IllegalStateException("Timed out waiting for the test to release the workers.");
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Test worker was interrupted.", interrupted);
        }
    }

    private record FeedbackGraph(ExecutionGraph graph, AdderBlock sum, DelayBlock<Double> delay) {
    }

    private static final class TestSource extends AbstractBlock {
        private final OutputPort<Double> output = new OutputPort<>("out", 0.0);
        private final double value;
        private final Runnable beforeOutput;

        TestSource(String id, double value, Runnable beforeOutput) {
            super(id, "Test source");
            this.value = value;
            this.beforeOutput = beforeOutput;
        }

        @Override
        public List<InputPort<?>> getInputPorts() {
            return List.of();
        }

        @Override
        public List<OutputPort<?>> getOutputPorts() {
            return List.of(output);
        }

        @Override
        public void evaluate() {
            beforeOutput.run();
            output.setValue(value);
        }
    }
}
