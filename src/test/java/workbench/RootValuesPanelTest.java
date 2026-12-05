package workbench;

import engine.FilterAnalysis.PoleZeroPlot;
import engine.FilterAnalysis.Root;
import org.junit.jupiter.api.Test;

import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RootValuesPanelTest {
    @Test
    void showsSignedAnglesAndGroupsRepeatedPolesAtTheOrigin() {
        double coordinate = 1.0 / Math.sqrt(2);
        PoleZeroPlot plot = new PoleZeroPlot(List.of(new Root(0, 0), new Root(-0.0, 0)),
                List.of(new Root(coordinate, coordinate), new Root(coordinate, -coordinate)), null);
        List<RootValuesPanel.Entry> entries = RootValuesPanel.entries(plot);

        assertEquals(3, entries.size());
        assertTrue(entries.get(0).details().contains("Angle / π     0.25"));
        assertTrue(entries.get(1).details().contains("Angle / π     -0.25"));
        assertEquals(2, entries.get(2).multiplicity());
        assertTrue(entries.get(2).details().contains("Undefined at the origin"));
    }

    @Test
    void identifiesNotchMarkersAfterThePlotIsLaidOut() throws IOException {
        WorkbenchModel model = GraphJsonStore.loadExample("notch-filter.json");
        FilterAnalysisPanel panel = new FilterAnalysisPanel();
        panel.setSize(900, 260);
        panel.showFilter(model.blockById("50-hz-notch"), model.stepSizeSeconds());
        panel.doLayout();

        RootValuesPanel.Entry zero = panel.rootAt(click(panel, 804, 69));
        assertNotNull(zero);
        assertEquals("Zero", zero.kind());
        assertTrue(zero.root().imaginary() > 0);

        RootValuesPanel.Entry pole = panel.rootAt(click(panel, 750, 123));
        assertNotNull(pole);
        assertEquals("Pole", pole.kind());
        assertEquals(2, pole.multiplicity());
        assertNull(panel.rootAt(click(panel, 750, 75)));

        panel.showFilter(null, model.stepSizeSeconds());
        assertNull(panel.rootAt(click(panel, 750, 123)));
    }

    private static MouseEvent click(FilterAnalysisPanel panel, int x, int y) {
        return new MouseEvent(panel, MouseEvent.MOUSE_CLICKED, 0, 0, x, y, 1, false, MouseEvent.BUTTON1);
    }
}
