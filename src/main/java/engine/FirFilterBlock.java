package engine;

import java.util.List;

public final class FirFilterBlock extends DigitalFilterBlock {
    public FirFilterBlock(String id, List<Double> numerator) {
        super(id, "FIR Filter", new Coefficients(numerator, List.of(1.0)));
    }

    public void setCoefficients(List<Double> numerator) {
        configure(new Coefficients(numerator, List.of(1.0)));
    }
}
