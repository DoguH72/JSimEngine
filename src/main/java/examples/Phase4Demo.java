package examples;

import engine.AbstractBlock;
import engine.AdderBlock;
import engine.ConstantBlock;
import engine.ExecutionGraph;
import engine.GainBlock;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class Phase4Demo {
    private Phase4Demo() {
    }

    public static void main(String[] args) {
        ExecutionGraph graph = new ExecutionGraph();
        ConstantBlock left = new ConstantBlock("left source", 4.0);
        ConstantBlock right = new ConstantBlock("right source", 2.0);
        GainBlock leftGain = new GainBlock("left gain", 3.0);
        GainBlock rightGain = new GainBlock("right gain", 5.0);
        AdderBlock sum = new AdderBlock("adder");
        for (AbstractBlock block : List.of(left, right, leftGain, rightGain, sum)) {
            graph.addBlock(block);
        }
        graph.connect(left.getOutputPort(), leftGain.getInput());
        graph.connect(right.getOutputPort(), rightGain.getInput());
        graph.connect(leftGain.getOutput(), sum.getInputA());
        graph.connect(rightGain.getOutput(), sum.getInputB());

        int batchNumber = 1;
        for (List<AbstractBlock> batch : graph.getExecutionBatches()) {
            List<String> names = batch.stream().map(AbstractBlock::getId).toList();
            System.out.printf("Batch %d  %s%n", batchNumber++, String.join(" | ", names));
        }

        ExecutorService workers = Executors.newFixedThreadPool(2);
        try {
            graph.step(workers);
            System.out.println("Parallel tick output  " + sum.getOutputSum().getValue());
            graph.step();
            System.out.println("Serial tick output    " + sum.getOutputSum().getValue());
        } finally {
            workers.shutdown();
        }
    }
}
