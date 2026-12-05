package workbench;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.Strictness;
import engine.DigitalFilterBlock;
import engine.DigitalFilterBlock.Coefficients;
import engine.InputPort;
import engine.OutputPort;
import engine.SequenceBlock;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

final class GraphJsonStore {
    private static final int VERSION = 1;
    private static final Gson JSON = new GsonBuilder()
            .setStrictness(Strictness.STRICT)
            .setPrettyPrinting()
            .create();

    private GraphJsonStore() {
    }

    static void save(Path path, WorkbenchModel model) throws IOException {
        Path destination = path.toAbsolutePath().normalize();
        if (destination.getFileName() == null || Files.isDirectory(destination)) {
            throw new IOException("Choose a JSON file.");
        }
        Path temporary = Files.createTempFile(destination.getParent(), ".jsimengine-", ".tmp");
        try {
            Files.writeString(temporary, JSON.toJson(encode(model)) + "\n", StandardCharsets.UTF_8);
            try {
                Files.move(temporary, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    static WorkbenchModel load(Path path) throws IOException {
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            return read(reader);
        }
    }

    static WorkbenchModel loadExample(String filename) throws IOException {
        try (InputStream input = GraphJsonStore.class.getResourceAsStream("/examples/" + filename)) {
            if (input == null) {
                throw new IOException("Missing bundled example " + filename + ".");
            }
            return read(new InputStreamReader(input, StandardCharsets.UTF_8));
        }
    }

    private static WorkbenchModel read(Reader reader) throws IOException {
        try {
            JsonElement document = JSON.fromJson(reader, JsonElement.class);
            return decode(object(document, "Graph document"));
        } catch (JsonParseException invalid) {
            throw new IOException("Invalid JSON. " + invalid.getMessage(), invalid);
        } catch (IllegalArgumentException invalid) {
            throw new IOException("Invalid graph. " + invalid.getMessage(), invalid);
        }
    }

    private static JsonObject encode(WorkbenchModel model) {
        JsonObject document = new JsonObject();
        document.addProperty("version", VERSION);
        document.addProperty("stepSizeSeconds", model.stepSizeSeconds());

        JsonArray blocks = new JsonArray();
        for (GraphNode node : model.nodes()) {
            JsonObject block = new JsonObject();
            block.addProperty("id", node.block.getId());
            block.addProperty("type", node.kind.fileType());
            block.addProperty("x", node.x());
            block.addProperty("y", node.y());
            JsonObject settings = new JsonObject();
            if (node.block instanceof DigitalFilterBlock filter) {
                Coefficients coefficients = filter.getCoefficients();
                settings.add("numerator", JSON.toJsonTree(coefficients.numerator()));
                settings.add("denominator", JSON.toJsonTree(coefficients.denominator()));
            } else if (node.block instanceof SequenceBlock sequence) {
                settings.add("samples", JSON.toJsonTree(sequence.getSamples()));
            } else {
                new TreeMap<>(node.settings()).forEach(settings::addProperty);
            }
            block.add("settings", settings);
            blocks.add(block);
        }
        document.add("blocks", blocks);

        JsonArray wires = new JsonArray();
        for (WorkbenchModel.Connection connection : model.connections()) {
            JsonObject wire = new JsonObject();
            String sourcePort = connection.source().outputs.get(connection.outputIndex()).getName();
            String targetPort = connection.target().inputs.get(connection.inputIndex()).getName();
            wire.add("from", endpoint(connection.source(), sourcePort));
            wire.add("to", endpoint(connection.target(), targetPort));
            wires.add(wire);
        }
        document.add("wires", wires);
        return document;
    }

    private static JsonObject endpoint(GraphNode node, String portName) {
        JsonObject endpoint = new JsonObject();
        endpoint.addProperty("blockId", node.block.getId());
        endpoint.addProperty("port", portName);
        return endpoint;
    }

    private static WorkbenchModel decode(JsonObject document) {
        int version = integer(document, "version");
        if (version != VERSION) {
            throw new IllegalArgumentException("Unsupported graph version " + version + ".");
        }
        WorkbenchModel model = new WorkbenchModel(number(document.get("stepSizeSeconds"), "stepSizeSeconds"));
        for (JsonElement element : array(document, "blocks")) {
            JsonObject block = object(element, "Block");
            String id = string(block, "id");
            GraphNode.Kind kind = GraphNode.Kind.fromFileType(string(block, "type"));
            int x = integer(block, "x");
            int y = integer(block, "y");
            JsonObject settings = object(block.get("settings"), "Block settings");
            if (kind.isDigitalFilter()) {
                if (!settings.keySet().equals(Set.of("numerator", "denominator"))) {
                    throw new IllegalArgumentException("A digital filter needs numerator and denominator coefficient lists.");
                }
                model.addFilter(kind, id, x, y,
                        new Coefficients(numberList(settings, "numerator"), numberList(settings, "denominator")));
            } else if (kind == GraphNode.Kind.SEQUENCE) {
                if (!settings.keySet().equals(Set.of("samples"))) {
                    throw new IllegalArgumentException("A sequence needs a samples list.");
                }
                model.addSequence(id, x, y, numberList(settings, "samples"));
            } else {
                Map<String, Double> values = new HashMap<>();
                for (Map.Entry<String, JsonElement> setting : settings.entrySet()) {
                    values.put(setting.getKey(), number(setting.getValue(), setting.getKey()));
                }
                model.addBlock(kind, id, x, y, values);
            }
        }

        for (JsonElement element : array(document, "wires")) {
            JsonObject wire = object(element, "Wire");
            JsonObject from = object(wire.get("from"), "Wire source");
            JsonObject to = object(wire.get("to"), "Wire target");
            GraphNode source = model.blockById(string(from, "blockId"));
            GraphNode target = model.blockById(string(to, "blockId"));
            int output = portIndex(source, source.outputs.stream().map(OutputPort::getName).toList(),
                    string(from, "port"), "output");
            int input = portIndex(target, target.inputs.stream().map(InputPort::getName).toList(),
                    string(to, "port"), "input");
            model.connect(source, output, target, input);
        }
        return model;
    }

    private static int portIndex(GraphNode node, List<String> names, String name, String direction) {
        int index = names.indexOf(name);
        if (index < 0) {
            throw new IllegalArgumentException("Block '" + node.block.getId() + "' has no " + direction
                    + " port named '" + name + "'.");
        }
        return index;
    }

    private static JsonObject object(JsonElement value, String label) {
        if (value == null || !value.isJsonObject()) {
            throw new IllegalArgumentException(label + " must be an object.");
        }
        return value.getAsJsonObject();
    }

    private static JsonArray array(JsonObject parent, String name) {
        JsonElement value = parent.get(name);
        if (value == null || !value.isJsonArray()) {
            throw new IllegalArgumentException("'" + name + "' must be an array.");
        }
        return value.getAsJsonArray();
    }

    private static String string(JsonObject parent, String name) {
        JsonElement value = parent.get(name);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()
                || value.getAsString().isBlank()) {
            throw new IllegalArgumentException("'" + name + "' must be a nonblank string.");
        }
        return value.getAsString();
    }

    private static List<Double> numberList(JsonObject settings, String name) {
        List<Double> values = new ArrayList<>();
        for (JsonElement value : array(settings, name)) {
            values.add(number(value, name));
        }
        return values;
    }

    private static double number(JsonElement value, String name) {
        requireNumber(value, name);
        double number = value.getAsDouble();
        if (!Double.isFinite(number)) {
            throw new IllegalArgumentException("'" + name + "' must be finite.");
        }
        return number;
    }

    private static int integer(JsonObject parent, String name) {
        JsonElement value = parent.get(name);
        requireNumber(value, name);
        try {
            return value.getAsBigDecimal().intValueExact();
        } catch (ArithmeticException outOfRange) {
            throw new IllegalArgumentException("'" + name + "' must be a 32-bit integer.", outOfRange);
        }
    }

    private static void requireNumber(JsonElement value, String name) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("'" + name + "' must be a number.");
        }
    }
}
