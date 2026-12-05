package workbench;

import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.event.MouseInputAdapter;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseEvent;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.Path2D;
import java.util.List;

import static workbench.WorkbenchColors.*;

final class GraphCanvas extends JPanel {
    static final int MIN_ZOOM_PERCENT = 25;
    static final int MAX_ZOOM_PERCENT = 200;
    private static final int NODE_WIDTH = 154;
    private static final int NODE_HEIGHT = 104;

    private record PortHit(GraphNode node, int index) {
    }

    private final WorkbenchController controller;
    private List<GraphNode> nodes = List.of();
    private List<WorkbenchModel.Connection> connections = List.of();
    private GraphNode selected;
    private boolean editable;
    private int zoomPercent = 100;
    private GraphNode draggedNode;
    private Point dragOffset;
    private PortHit wireStart;
    private Point wireEnd;
    private WorkbenchModel.Connection liftedWire;

    GraphCanvas(WorkbenchController controller) {
        this.controller = controller;
        setBackground(CANVAS);
        MouseInputAdapter mouse = new MouseInputAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                beginGesture(event);
            }

            @Override
            public void mouseDragged(MouseEvent event) {
                moveGesture(graphPoint(event.getPoint()));
            }

            @Override
            public void mouseReleased(MouseEvent event) {
                finishGesture(event.getPoint());
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    void showGraph(List<GraphNode> nodes, List<WorkbenchModel.Connection> connections,
                   GraphNode selected, boolean editable) {
        if (!editable || !this.nodes.equals(nodes)) {
            clearGesture();
        }
        this.nodes = nodes;
        this.connections = connections;
        this.selected = selected;
        this.editable = editable;
        revalidate();
        repaint();
    }

    int zoomPercent() {
        return zoomPercent;
    }

    void setZoomPercent(int requestedPercent) {
        int next = Math.max(MIN_ZOOM_PERCENT, Math.min(MAX_ZOOM_PERCENT, requestedPercent));
        if (next == zoomPercent) {
            return;
        }

        JViewport viewport = getParent() instanceof JViewport parent ? parent : null;
        Rectangle previousView = viewport == null ? null : viewport.getViewRect();
        int previousZoom = zoomPercent;
        zoomPercent = next;
        clearGesture();
        revalidate();

        if (viewport != null) {
            if (viewport.getParent() instanceof JScrollPane scrollPane) {
                scrollPane.doLayout();
            }
            viewport.doLayout();
            Dimension extent = viewport.getExtentSize();
            double ratio = zoomPercent / (double) previousZoom;
            int x = (int) Math.round(previousView.getCenterX() * ratio - extent.width / 2.0);
            int y = (int) Math.round(previousView.getCenterY() * ratio - extent.height / 2.0);
            viewport.setViewPosition(new Point(
                    Math.max(0, Math.min(x, getWidth() - extent.width)),
                    Math.max(0, Math.min(y, getHeight() - extent.height))));
        }
        repaint();
        firePropertyChange("zoomPercent", previousZoom, zoomPercent);
    }

    void fitToViewport() {
        if (getParent() instanceof JViewport viewport) {
            Dimension extent = viewport.getExtentSize();
            if (extent.width <= 0 || extent.height <= 0) {
                return;
            }
            Dimension size = graphSize();
            double fit = Math.min(extent.width / (double) size.width, extent.height / (double) size.height);
            setZoomPercent(Math.min(100, (int) Math.floor(fit * 100)));
            viewport.setViewPosition(new Point());
        }
    }

    private double scale() {
        return zoomPercent / 100.0;
    }

    private Point graphPoint(Point viewPoint) {
        return new Point((int) Math.rint(viewPoint.x / scale()), (int) Math.rint(viewPoint.y / scale()));
    }

    @Override
    public Dimension getPreferredSize() {
        Dimension size = graphSize();
        return new Dimension((int) Math.ceil(size.width * scale()), (int) Math.ceil(size.height * scale()));
    }

    private Dimension graphSize() {
        int width = 670;
        int height = 265;
        for (GraphNode node : nodes) {
            width = Math.max(width, node.x() + NODE_WIDTH + 40);
            height = Math.max(height, node.y() + NODE_HEIGHT + 48);
        }
        return new Dimension(width, height);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.scale(scale(), scale());
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(BORDER);
            Rectangle clip = g.getClipBounds();
            for (int x = Math.max(0, clip.x / 20) * 20; x < clip.x + clip.width; x += 20) {
                for (int y = Math.max(0, clip.y / 20) * 20; y < clip.y + clip.height; y += 20) {
                    g.fillOval(x, y, 2, 2);
                }
            }

            g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (WorkbenchModel.Connection connection : connections) {
                if (connection.equals(liftedWire)) {
                    continue;
                }
                Point start = portCenter(connection.source(), true, connection.outputIndex());
                Point end = portCenter(connection.target(), false, connection.inputIndex());
                drawWire(g, start, end);
            }
            if (wireStart != null && wireEnd != null) {
                drawWire(g, portCenter(wireStart.node(), true, wireStart.index()), wireEnd);
            }

            for (GraphNode node : nodes) {
                if (node != selected) {
                    drawNode(g, node);
                }
            }
            if (selected != null) {
                drawNode(g, selected);
            }
        } finally {
            g.dispose();
        }
    }

    private void drawWire(Graphics2D g, Point start, Point end) {
        g.setColor(BLUE);
        if (end.x > start.x + 30) {
            double bend = (end.x - start.x) / 2.0;
            g.draw(new CubicCurve2D.Double(start.x, start.y, start.x + bend, start.y,
                    end.x - bend, end.y, end.x, end.y));
        } else {
            int lane = Math.max(start.y, end.y) + 52;
            Path2D line = new Path2D.Double();
            line.moveTo(start.x, start.y);
            line.lineTo(start.x + 22, start.y);
            line.lineTo(start.x + 22, lane);
            line.lineTo(end.x - 22, lane);
            line.lineTo(end.x - 22, end.y);
            line.lineTo(end.x, end.y);
            g.draw(line);
        }
    }

    private void drawNode(Graphics2D g, GraphNode node) {
        int x = node.x();
        int y = node.y();
        g.setColor(new Color(0xE2E9F3));
        g.fillRoundRect(x, y + 3, NODE_WIDTH, NODE_HEIGHT, 15, 15);
        g.setColor(Color.WHITE);
        g.fillRoundRect(x, y, NODE_WIDTH, NODE_HEIGHT, 15, 15);
        g.setStroke(new BasicStroke(node == selected ? 2f : 1f));
        g.setColor(node == selected ? BLUE : BORDER);
        g.drawRoundRect(x, y, NODE_WIDTH, NODE_HEIGHT, 15, 15);

        g.setColor(node.kind == GraphNode.Kind.SCOPE ? TEAL : BLUE);
        g.fillRoundRect(x + 12, y + 14, 4, 31, 4, 4);
        Graphics2D labels = (Graphics2D) g.create();
        try {
            labels.clipRect(x + 24, y, NODE_WIDTH - 31, 51);
            labels.setFont(getFont().deriveFont(Font.BOLD, 14f));
            labels.setColor(INK);
            labels.drawString(node.kind.toString(), x + 24, y + 27);
            labels.setColor(MUTED);
            labels.setFont(getFont().deriveFont(11f));
            labels.drawString(node.detail(), x + 24, y + 43);
        } finally {
            labels.dispose();
        }
        for (int index = 0; index < node.inputs.size(); index++) {
            drawPort(g, portCenter(node, false, index), node.inputs.get(index).getName(), false);
        }
        for (int index = 0; index < node.outputs.size(); index++) {
            drawPort(g, portCenter(node, true, index), node.outputs.get(index).getName(), true);
        }
    }

    private void drawPort(Graphics2D g, Point point, String name, boolean output) {
        g.setColor(output ? BLUE : TEAL);
        g.fillOval(point.x - 6, point.y - 6, 12, 12);
        g.setStroke(new BasicStroke(1.5f));
        g.setColor(Color.WHITE);
        g.drawOval(point.x - 6, point.y - 6, 12, 12);
        g.setColor(MUTED);
        int start = output ? point.x - 12 - g.getFontMetrics().stringWidth(name) : point.x + 12;
        g.drawString(name, start, point.y + 4);
    }

    static Point portCenter(GraphNode node, boolean output, int index) {
        return new Point(node.x() + (output ? NODE_WIDTH : 0), node.y() + 67 + 19 * index);
    }

    private void beginGesture(MouseEvent event) {
        Point point = graphPoint(event.getPoint());
        if (SwingUtilities.isRightMouseButton(event) && editable) {
            PortHit input = findPort(point, false);
            if (input != null) {
                controller.disconnect(input.node(), input.index());
            }
            return;
        }
        if (!SwingUtilities.isLeftMouseButton(event)) {
            return;
        }
        PortHit output = editable ? findPort(point, true) : null;
        if (output != null) {
            controller.select(output.node());
            wireStart = output;
            wireEnd = point;
            repaint();
            return;
        }
        PortHit input = editable ? findPort(point, false) : null;
        if (input != null) {
            for (WorkbenchModel.Connection connection : connections) {
                if (connection.target() == input.node() && connection.inputIndex() == input.index()) {
                    controller.select(input.node());
                    liftedWire = connection;
                    wireStart = new PortHit(connection.source(), connection.outputIndex());
                    wireEnd = portCenter(input.node(), false, input.index());
                    repaint();
                    return;
                }
            }
        }
        GraphNode node = findNode(point);
        controller.select(node);
        if (node != null && editable) {
            draggedNode = node;
            dragOffset = new Point(point.x - node.x(), point.y - node.y());
        }
    }

    private void moveGesture(Point point) {
        if (wireStart != null) {
            wireEnd = point;
            repaint();
        } else if (draggedNode != null) {
            int x = Math.max(18, point.x - dragOffset.x);
            int y = Math.max(18, point.y - dragOffset.y);
            controller.move(draggedNode, x, y);
        }
    }

    private void finishGesture(Point viewPoint) {
        PortHit start = wireStart;
        WorkbenchModel.Connection original = liftedWire;
        clearGesture();
        if (start != null) {
            Point point = graphPoint(viewPoint);
            PortHit input = findPort(point, false);
            if (input != null) {
                if (original == null) {
                    controller.connect(start.node(), start.index(), input.node(), input.index());
                } else {
                    controller.moveConnection(original, input.node(), input.index());
                }
            } else if (original != null && getVisibleRect().contains(viewPoint) && findNode(point) == null
                    && findPort(point, true) == null) {
                controller.disconnect(original.target(), original.inputIndex());
            }
        }
        repaint();
    }

    private void clearGesture() {
        wireStart = null;
        wireEnd = null;
        liftedWire = null;
        draggedNode = null;
        dragOffset = null;
    }

    private PortHit findPort(Point point, boolean output) {
        for (int nodeIndex = nodes.size() - 1; nodeIndex >= 0; nodeIndex--) {
            GraphNode node = nodes.get(nodeIndex);
            int portCount = output ? node.outputs.size() : node.inputs.size();
            for (int index = 0; index < portCount; index++) {
                if (portCenter(node, output, index).distanceSq(point) <= 100) {
                    return new PortHit(node, index);
                }
            }
        }
        return null;
    }

    private GraphNode findNode(Point point) {
        if (selected != null && boundsOf(selected).contains(point)) {
            return selected;
        }
        for (int index = nodes.size() - 1; index >= 0; index--) {
            GraphNode node = nodes.get(index);
            if (boundsOf(node).contains(point)) {
                return node;
            }
        }
        return null;
    }

    private Rectangle boundsOf(GraphNode node) {
        return new Rectangle(node.x(), node.y(), NODE_WIDTH, NODE_HEIGHT);
    }
}
