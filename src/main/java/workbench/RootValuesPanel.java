package workbench;

import engine.FilterAnalysis.PoleZeroPlot;
import engine.FilterAnalysis.Root;

import javax.swing.BorderFactory;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class RootValuesPanel extends JPanel {
    record Entry(String kind, Root root, int multiplicity) {
        private String title() {
            return multiplicity == 1 ? kind : kind + " ×" + multiplicity;
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "%s   %.5g %+.5gj", title(), root.real(), root.imaginary());
        }

        String details() {
            double radius = root.radius();
            String header = title() + "\n\n"
                    + "Real          " + root.real() + "\n"
                    + "Imaginary     " + root.imaginary() + "\n"
                    + "Radius |z|    " + radius + "\n";
            if (radius == 0.0) {
                return header + "Angle         Undefined at the origin";
            }
            double angle = Math.atan2(root.imaginary(), root.real());
            return header
                    + "Angle (rad)   " + angle + "\n"
                    + "Angle (deg)   " + Math.toDegrees(angle) + "\n"
                    + "Angle / π     " + angle / Math.PI;
        }
    }

    RootValuesPanel(List<Entry> entries, Entry selected) {
        super(new BorderLayout(8, 0));
        JList<Entry> roots = new JList<>(entries.toArray(Entry[]::new));
        roots.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        roots.getAccessibleContext().setAccessibleName("Poles and zeros");
        JScrollPane list = new JScrollPane(roots);
        list.setPreferredSize(new Dimension(222, 164));

        JTextArea details = new JTextArea(9, 41);
        details.setEditable(false);
        details.setFont(new Font(Font.MONOSPACED, Font.PLAIN, details.getFont().getSize()));
        details.setBorder(BorderFactory.createEmptyBorder(7, 8, 7, 8));
        details.getAccessibleContext().setAccessibleName("Computed root values");
        roots.addListSelectionListener(event -> {
            Entry entry = roots.getSelectedValue();
            details.setText(entry == null ? "" : entry.details());
            details.setCaretPosition(0);
        });
        roots.setSelectedValue(selected == null ? entries.get(0) : selected, true);

        add(list, BorderLayout.WEST);
        add(new JScrollPane(details), BorderLayout.CENTER);
    }

    static List<Entry> entries(PoleZeroPlot plot) {
        List<Entry> entries = new ArrayList<>();
        addEntries(entries, "Zero", plot.zeros());
        addEntries(entries, "Pole", plot.poles());
        return List.copyOf(entries);
    }

    private static void addEntries(List<Entry> entries, String kind, List<Root> roots) {
        Map<Root, Integer> counts = new LinkedHashMap<>();
        for (Root root : roots) {
            Root coordinate = new Root(root.real() == 0.0 ? 0.0 : root.real(),
                    root.imaginary() == 0.0 ? 0.0 : root.imaginary());
            counts.merge(coordinate, 1, Integer::sum);
        }
        counts.forEach((root, count) -> entries.add(new Entry(kind, root, count)));
    }
}
