package engine;

abstract class StatefulBlock extends AbstractBlock {
    StatefulBlock(String id, String title) {
        super(id, title);
    }

    void prepareNextState(double stepSizeSeconds) {
    }

    abstract void commitNextState();
}
