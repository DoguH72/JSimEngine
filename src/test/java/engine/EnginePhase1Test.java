package engine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

public class EnginePhase1Test {
    private ExecutionGraph graph;

    @BeforeEach
    void setUp() {
        graph = new ExecutionGraph();
    }

    @Test
    void testConstantAdditionPipeline() {
        ConstantBlock constA = new ConstantBlock("c1", 5.0);
        ConstantBlock constB = new ConstantBlock("c2", 3.0);
        AdderBlock adder = new AdderBlock("add1");

        graph.addBlock(constA);
        graph.addBlock(constB);
        graph.addBlock(adder);

        graph.connect(constA.getOutputPort(), adder.getInputA());
        graph.connect(constB.getOutputPort(), adder.getInputB());

        graph.step();

        assertEquals(8.0, adder.getOutputSum().getValue(), 0.0001,
                "Adder output should equal 5.0 + 3.0 = 8.0");
    }

    @Test
    void testCompoundMathPipeline() {
        ConstantBlock constA = new ConstantBlock("c1", 4.0);
        ConstantBlock constB = new ConstantBlock("c2", 2.0);
        AdderBlock adder = new AdderBlock("add1");
        GainBlock gain = new GainBlock("g1", 3.0);

        // Register consumers first to exercise dependency ordering.
        graph.addBlock(gain);
        graph.addBlock(adder);
        graph.addBlock(constA);
        graph.addBlock(constB);

        graph.connect(adder.getOutputSum(), gain.getInput());
        graph.connect(constA.getOutputPort(), adder.getInputA());
        graph.connect(constB.getOutputPort(), adder.getInputB());

        graph.step();

        assertEquals(18.0, gain.getOutput().getValue(), 0.0001,
                "One step should compute (4.0 + 2.0) * 3.0 = 18.0");
    }

    @Test
    void testCycleIsRejected() {
        GainBlock first = new GainBlock("g1", 2.0);
        GainBlock second = new GainBlock("g2", 3.0);
        graph.addBlock(first);
        graph.addBlock(second);
        graph.connect(first.getOutput(), second.getInput());
        graph.connect(second.getOutput(), first.getInput());

        assertThrows(IllegalStateException.class, graph::step);
    }
}
