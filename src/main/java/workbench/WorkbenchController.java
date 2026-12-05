package workbench;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

final class WorkbenchController {
    private WorkbenchModel model = new WorkbenchModel();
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
        loadSineExample();
    }

    WorkbenchPanel view() {
        return view;
    }

    boolean canEdit() {
        return !playing && !tickPending && !closed;
    }

    void newGraph() {
        if (canEdit()) {
            showGraph(new WorkbenchModel(), "Choose blocks from the palette to start.");
        }
    }

    void loadSineExample() {
        if (canEdit()) {
            WorkbenchModel example = new WorkbenchModel();
            example.loadExample();
            showGraph(example, "Example ready.");
        }
    }

    void loadRcExample() {
        loadBundledExample("rc-step-response.json", "RC step response ready.");
    }

    void loadAdcExample() {
        loadBundledExample("sampling-and-quantization.json", "Sampling and quantization example ready.");
    }

    void loadFilterExample() {
        loadBundledExample("digital-filter-response.json", "FIR and IIR impulse responses ready.");
    }

    void loadSequenceExample() {
        loadBundledExample("sequence-convolution.json", "Sequence and convolution example ready.");
    }

    void loadNotchExample() {
        loadBundledExample("notch-filter.json", "Select the FIR filter and open Filter analysis.");
    }

    void loadNoiseExample() {
        loadBundledExample("noise-and-filtering.json", "Open Statistics and run, then compare the three Scopes.");
    }

    private void loadBundledExample(String filename, String message) {
        if (!canEdit()) {
            return;
        }
        try {
            showGraph(GraphJsonStore.loadExample(filename), message);
        } catch (IOException failure) {
            view.showFileError("Could not load example", failure.getMessage());
        }
    }

    void openJson() {
        if (!canEdit()) {
            return;
        }
        Path path = view.chooseJsonFile(false);
        if (path == null) {
            return;
        }
        try {
            openGraph(path);
        } catch (IOException failure) {
            view.showFileError("Could not open graph", failure.getMessage());
        }
    }

    void saveJson() {
        if (!canEdit()) {
            return;
        }
        Path path = view.chooseJsonFile(true);
        if (path == null) {
            return;
        }
        String name = path.getFileName().toString();
        if (!name.toLowerCase(Locale.ROOT).endsWith(".json")) {
            path = path.resolveSibling(name + ".json");
        }
        if (Files.exists(path) && !view.confirmReplace(path)) {
            return;
        }
        try {
            saveGraph(path);
        } catch (IOException failure) {
            view.showFileError("Could not save graph", failure.getMessage());
        }
    }

    void openGraph(Path path) throws IOException {
        showGraph(GraphJsonStore.load(path), "Opened " + path.getFileName() + ".");
    }

    private void showGraph(WorkbenchModel loaded, String message) {
        model = loaded;
        activeScope = model.nodes().stream()
                .filter(node -> node.kind == GraphNode.Kind.SCOPE)
                .findFirst().orElse(null);
        selected = activeScope;
        view.showSampleRate(model.stepSizeSeconds());
        updateGraph(message);
    }

    void saveGraph(Path path) throws IOException {
        GraphJsonStore.save(path, model);
        status = "Saved " + path.getFileName() + ".";
        render();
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
            updateGraph("Disconnected " + target.kind + " input.");
        }
    }

    void moveConnection(WorkbenchModel.Connection wire, GraphNode target, int inputIndex) {
        if (canEdit()) {
            try {
                if (model.moveConnection(wire, target, inputIndex)) {
                    updateGraph("Moved wire to " + target.kind + " " + target.inputs.get(inputIndex).getName() + ".");
                }
            } catch (IllegalArgumentException invalid) {
                status = invalid.getMessage();
                render();
            }
        }
    }

    void clearSamples() {
        if (canEdit() && activeScope != null) {
            model.clearSamples(activeScope);
            updateGraph("Scope samples cleared.");
        }
    }

    void changeSampleRate(String value) {
        if (!canEdit()) {
            return;
        }
        try {
            WorkbenchModel restarted = model.restartAtSampleRate(Double.parseDouble(value.trim()));
            if (restarted == model) {
                view.showSampleRate(model.stepSizeSeconds());
                status = "Sample rate is already set.";
                render();
                return;
            }
            useRestartedRun(restarted, "Sample rate applied. Simulation restarted at tick zero.");
        } catch (NumberFormatException invalid) {
            status = "Enter a sample rate in Hz, such as 200.";
            render();
        } catch (IllegalArgumentException invalid) {
            status = invalid.getMessage();
            render();
        }
    }

    void restartRun() {
        if (canEdit()) {
            useRestartedRun(model.restart(), "Simulation restarted at tick zero.");
        }
    }

    private void useRestartedRun(WorkbenchModel restarted, String message) {
        selected = selected == null ? null : restarted.blockById(selected.block.getId());
        activeScope = activeScope == null ? null : restarted.blockById(activeScope.block.getId());
        model = restarted;
        view.showSampleRate(model.stepSizeSeconds());
        updateGraph(message);
    }

    void changeSine(String amplitude, String frequencyHz) {
        if (canEdit() && selected != null) {
            try {
                model.changeSine(selected, Double.parseDouble(amplitude.trim()), Double.parseDouble(frequencyHz.trim()));
                status = "Sine settings updated for the next tick.";
            } catch (IllegalArgumentException invalid) {
                status = "Enter a finite amplitude and a finite, nonnegative frequency.";
            }
            render();
        }
    }

    void changeSquare(String frequencyHz, String highValue, String lowValue) {
        if (canEdit() && selected != null) {
            try {
                model.changeSquare(selected, Double.parseDouble(frequencyHz.trim()),
                        Double.parseDouble(highValue.trim()), Double.parseDouble(lowValue.trim()));
                status = "Square wave settings updated for the next tick.";
            } catch (NumberFormatException invalid) {
                status = "Enter numbers for the frequency and signal levels.";
            } catch (IllegalArgumentException invalid) {
                status = invalid.getMessage();
            }
            render();
        }
    }

    void changeStep(String amplitude, String startTimeSeconds) {
        applyBlockSettings(node -> model.changeStep(node, Double.parseDouble(amplitude.trim()),
                Double.parseDouble(startTimeSeconds.trim())));
    }

    void changeImpulse(String amplitude) {
        applyBlockSettings(node -> model.changeImpulse(node, Double.parseDouble(amplitude.trim())));
    }

    void changeTransferFunction(String gain, String timeConstantSeconds) {
        applyBlockSettings(node -> model.changeTransferFunction(node, Double.parseDouble(gain.trim()),
                Double.parseDouble(timeConstantSeconds.trim())));
    }

    void changeQuantizer(String bitDepth, String minimum, String maximum) {
        applyBlockSettings(node -> model.changeQuantizer(node, Integer.parseInt(bitDepth.trim()),
                Double.parseDouble(minimum.trim()), Double.parseDouble(maximum.trim())));
    }

    void changeFilter(String numerator, String denominator) {
        applyBlockSettings(node -> model.changeFilter(node, parseNumberList(numerator),
                node.kind == GraphNode.Kind.IIR_FILTER ? parseNumberList(denominator) : List.of(1.0)));
    }

    void changeSequence(String values) {
        applyBlockSettings(node -> model.changeSequence(node, parseNumberList(values)));
    }

    void changeNoise(String seed, String mean, String standardDeviation) {
        if (canEdit() && selected != null) {
            try {
                WorkbenchModel restarted = model.restartWithNoiseSettings(selected, Integer.parseInt(seed.strip()),
                        Double.parseDouble(mean.strip()), Double.parseDouble(standardDeviation.strip()));
                useRestartedRun(restarted, "Noise settings applied. Simulation restarted at tick zero.");
            } catch (NumberFormatException invalid) {
                status = "Enter a whole-number seed and numbers for the mean and standard deviation.";
                render();
            } catch (IllegalArgumentException invalid) {
                status = invalid.getMessage();
                render();
            }
        }
    }

    private static List<Double> parseNumberList(String text) {
        return Arrays.stream(text.strip().replace('−', '-').split("\\s*,\\s*|\\s+", -1))
                .map(Double::parseDouble).toList();
    }

    private void applyBlockSettings(Consumer<GraphNode> edit) {
        if (canEdit() && selected != null) {
            try {
                edit.accept(selected);
                status = selected.kind + " settings updated for the next tick.";
            } catch (NumberFormatException invalid) {
                status = "Enter numbers for the block settings.";
            } catch (IllegalArgumentException invalid) {
                status = invalid.getMessage();
            }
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
                snapshot, model.stepSizeSeconds(), canEdit(), playing, status);
    }
}
