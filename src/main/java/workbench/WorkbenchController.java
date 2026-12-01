package workbench;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Translates Swing actions into graph edits or requests for a single simulation tick. */
final class WorkbenchController {
    private final WorkbenchModel model = new WorkbenchModel();
    private boolean playing;
    private final ExecutorService simulationThread = Executors.newSingleThreadExecutor(
            action -> new Thread(action, "jsimengine-simulation"));
    private final Timer playbackTimer = new Timer(35, event -> {
        if (playing) {
            requestTick();
        }
    });
    private final WorkbenchPanel view;

    private WorkbenchModel.Snapshot snapshot;
    private GraphNode selected;
    private GraphNode activeScope;
    private boolean tickPending;
    private boolean closed;
    private String status = "Example ready.";

    WorkbenchController() {
        view = new WorkbenchPanel(this);
        loadExample();
    }

    WorkbenchPanel view() {
        return view;
    }

    boolean canEdit() {
        return !playing && !tickPending && !closed;
    }

    void newGraph() {
        if (canEdit()) {
            model.clear();
            selected = null;
            activeScope = null;
            updateGraph("Choose blocks from the palette to start.");
        }
    }

    void loadExample() {
        if (canEdit()) {
            activeScope = model.loadExample();
            selected = activeScope;
            updateGraph("Example ready.");
        }
    }

    void addBlock(GraphNode.Kind kind) {
        if (canEdit() && kind != null) {
            int index = model.nodes().size();
            GraphNode node = model.addBlock(kind, 45 + index % 3 * 225, 70 + index / 3 * 130);
            selected = node;
            if (node.kind == GraphNode.Kind.SCOPE) {
                activeScope = node;
            }
            updateGraph("Added " + kind + ".");
        }
    }

    void select(GraphNode node) {
        selected = node;
        if (node != null && node.kind == GraphNode.Kind.SCOPE) {
            activeScope = node;
        }
        render();
    }

    void move(GraphNode node, int x, int y) {
        if (canEdit()) {
            model.moveBlock(node, x, y);
            render();
        }
    }

    void connect(GraphNode source, int outputIndex, GraphNode target, int inputIndex) {
        if (canEdit()) {
            try {
                model.connect(source, outputIndex, target, inputIndex);
                status = "Connected " + source.kind + " to " + target.kind + ".";
            } catch (IllegalArgumentException invalid) {
                status = invalid.getMessage();
            }
            render();
        }
    }

    void disconnect(GraphNode target, int inputIndex) {
        if (canEdit() && model.disconnect(target, inputIndex)) {
            status = "Disconnected " + target.kind + " input.";
            render();
        }
    }

    void removeSelected() {
        if (canEdit() && selected != null) {
            model.removeBlock(selected);
            if (activeScope == selected) {
                activeScope = model.nodes().stream()
                        .filter(node -> node.kind == GraphNode.Kind.SCOPE)
                        .findFirst().orElse(null);
            }
            selected = null;
            updateGraph("Removed the selected block.");
        }
    }

    void changeGain(String value) {
        if (canEdit() && selected != null) {
            try {
                model.changeGain(selected, Double.parseDouble(value.trim()));
                status = "Gain updated for the next tick.";
            } catch (IllegalArgumentException invalid) {
                status = "Enter a finite gain, such as 2.5.";
            }
            render();
        }
    }

    void step() {
        if (canEdit()) {
            status = "Stepping…";
            requestTick();
        }
    }

    void run() {
        if (canEdit()) {
            playing = true;
            status = "Running";
            playbackTimer.start();
            requestTick();
        }
    }

    void pause() {
        playing = false;
        playbackTimer.stop();
        status = tickPending ? "Finishing the current tick…" : "Paused";
        render();
    }

    void close() {
        closed = true;
        playing = false;
        playbackTimer.stop();
        simulationThread.shutdown();
    }

    private void requestTick() {
        if (tickPending || closed) {
            return;
        }
        tickPending = true;
        render();
        simulationThread.execute(() -> {
            try {
                WorkbenchModel.Snapshot result = model.step();
                SwingUtilities.invokeLater(() -> finishTick(result, null));
            } catch (RuntimeException failure) {
                SwingUtilities.invokeLater(() -> finishTick(null, failure));
            }
        });
    }

    private void finishTick(WorkbenchModel.Snapshot result, RuntimeException failure) {
        if (closed) {
            return;
        }
        tickPending = false;
        if (failure == null) {
            snapshot = result;
            status = playing ? "Running" : "Paused";
        } else {
            playing = false;
            playbackTimer.stop();
            String message = failure.getMessage();
            status = "Simulation stopped. " + (message == null ? failure.getClass().getSimpleName() : message);
        }
        render();
    }

    private void updateGraph(String message) {
        snapshot = model.snapshot();
        status = message;
        render();
    }

    private void render() {
        view.showState(model.nodes(), model.connections(), selected, activeScope,
                snapshot, canEdit(), playing, status);
    }
}
