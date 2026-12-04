package engine;

import java.util.List;

public final class IirFilterBlock extends DigitalFilterBlock {
    public IirFilterBlock(String id, List<Double> numerator, List<Double> denominator) {
        super(id, "IIR Filter", new Coefficients(numerator, denominator));
    }

    public void setCoefficients(List<Double> numerator, List<Double> denominator) {
        configure(new Coefficients(numerator, denominator));
    }
}
