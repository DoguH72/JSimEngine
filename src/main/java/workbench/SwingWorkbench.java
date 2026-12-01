package workbench;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import java.awt.Dimension;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public final class SwingWorkbench {
    private SwingWorkbench() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            WorkbenchController controller = new WorkbenchController();
            JFrame frame = new JFrame("JSimEngine");
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setContentPane(controller.view());
            frame.setPreferredSize(new Dimension(1180, 790));
            frame.setMinimumSize(new Dimension(940, 630));
            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosed(WindowEvent event) {
                    controller.close();
                }
            });
            frame.pack();
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }
}
