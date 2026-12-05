package workbench;

import javax.swing.table.AbstractTableModel;
import java.util.Comparator;
import java.util.List;

final class SampleTableModel extends AbstractTableModel {
    private WorkbenchModel.Snapshot snapshot;
    private List<GraphNode> scopes = List.of();
    private List<WorkbenchModel.Sample> timeline = List.of();

    boolean showSamples(List<GraphNode> nodes, WorkbenchModel.Snapshot snapshot) {
        if (this.snapshot == snapshot) {
            return false;
        }
        List<GraphNode> nextScopes = nodes.stream().filter(node -> node.kind == GraphNode.Kind.SCOPE).toList();
        boolean columnsChanged = !scopes.equals(nextScopes);
        this.snapshot = snapshot;
        scopes = nextScopes;
        timeline = scopes.stream().map(snapshot::samplesFor)
                .max(Comparator.comparingInt(List::size)).orElse(List.of());
        if (columnsChanged) {
            fireTableStructureChanged();
        } else {
            fireTableDataChanged();
        }
        return columnsChanged;
    }

    @Override
    public int getRowCount() {
        return timeline.size();
    }

    @Override
    public int getColumnCount() {
        return 2 + scopes.size();
    }

    @Override
    public String getColumnName(int column) {
        return switch (column) {
            case 0 -> "Tick";
            case 1 -> "Time (s)";
            default -> scopes.get(column - 2).block.getId();
        };
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return column == 0 ? Long.class : Double.class;
    }

    @Override
    public Object getValueAt(int row, int column) {
        WorkbenchModel.Sample sample = timeline.get(row);
        return switch (column) {
            case 0 -> sample.tick();
            case 1 -> sample.timeSeconds();
            default -> valueAtTick(snapshot.samplesFor(scopes.get(column - 2)), sample.tick());
        };
    }

    private static Double valueAtTick(List<WorkbenchModel.Sample> samples, long tick) {
        if (samples.isEmpty()) {
            return null;
        }
        long offset = tick - samples.get(0).tick();
        return offset >= 0 && offset < samples.size() ? samples.get((int) offset).value() : null;
    }
}
