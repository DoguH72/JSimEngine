package examples;

import engine.AdderBlock;
import engine.ConstantBlock;
import engine.DelayBlock;
import engine.ExecutionGraph;
import engine.GainBlock;
import engine.IntegratorBlock;
import engine.SineWaveBlock;
import engine.SquareWaveBlock;

import java.util.Locale;

public final class Phase3Demo {
    private Phase3Demo() {
    }

    public static void main(String[] args) {
        printWaveforms();
        printDelayedFeedback();
        printIntegral();
    }

    private static void printWaveforms() {
        ExecutionGraph graph = new ExecutionGraph();
        SineWaveBlock sine = new SineWaveBlock("sine", 1.0, 5.0, 0.0);
        SquareWaveBlock square = new SquareWaveBlock("square", 5.0, 1.0, -1.0);
        GainBlock gain = new GainBlock("gain", 2.0);
        graph.addBlock(sine);
        graph.addBlock(square);
        graph.addBlock(gain);
        graph.connect(sine.getOutput(), gain.getInput());

        System.out.println("Waveforms");
        System.out.println("Time (s)\tSine\tSine x 2\tSquare");
        for (int sample = 0; sample <= 40; sample++) {
            double time = graph.getTimeSeconds();
            graph.step();
            System.out.printf(Locale.ROOT, "%.2f\t%.6f\t%.6f\t%.1f%n",
                    time, sine.getOutput().getValue(), gain.getOutput().getValue(), square.getOutput().getValue());
        }
    }

    private static void printDelayedFeedback() {
        ExecutionGraph graph = new ExecutionGraph();
        ConstantBlock one = new ConstantBlock("one", 1.0);
        AdderBlock adder = new AdderBlock("adder");
        DelayBlock<Double> delay = new DelayBlock<>("delay", 0.0);
        graph.addBlock(one);
        graph.addBlock(adder);
        graph.addBlock(delay);
        graph.connect(one.getOutputPort(), adder.getInputA());
        graph.connect(delay.getOutput(), adder.getInputB());
        graph.connect(adder.getOutputSum(), delay.getInput());

        System.out.println("\nDelayed feedback");
        System.out.println("Tick\tDelay\tSum");
        for (int sample = 0; sample < 8; sample++) {
            long tick = graph.getTick();
            graph.step();
            System.out.printf(Locale.ROOT, "%d\t%.0f\t%.0f%n",
                    tick, delay.getOutput().getValue(), adder.getOutputSum().getValue());
        }
    }

    private static void printIntegral() {
        ExecutionGraph graph = new ExecutionGraph();
        ConstantBlock rate = new ConstantBlock("rate", 2.0);
        IntegratorBlock integral = new IntegratorBlock("integral", 0.0);
        graph.addBlock(rate);
        graph.addBlock(integral);
        graph.connect(rate.getOutputPort(), integral.getInput());

        System.out.println("\nIntegration");
        System.out.println("Time (s)\tRate (L/s)\tTotal (L)");
        for (int sample = 0; sample <= 10; sample++) {
            double time = graph.getTimeSeconds();
            graph.step();
            System.out.printf(Locale.ROOT, "%.2f\t%.1f\t%.2f%n",
                    time, rate.getOutputPort().getValue(), integral.getOutput().getValue());
        }
    }
}
