import javax.swing.*;
import javax.swing.border.*;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;
import java.awt.event.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
public class TodoWidget {

    static final Path FILE = Paths.get(System.getProperty("user.home"), ".todo_widget.txt");
    static final Path BOUNDS_FILE = Paths.get(System.getProperty("user.home"), ".todo_widget_bounds.txt");

    static final Color BG     = new Color(0x121212);
    static final Color CARD   = new Color(0x1E1E1E);
    static final Color HOVER  = new Color(0x2A2A2A);
    static final Color BORDER = new Color(0x2E2E2E);
    static final Color TEXT   = new Color(0xE6E6E6);
    static final Color MUTED  = new Color(0x7A7A7A);
    static final Color ACCENT = new Color(0x8AB4F8);
    static final Color SELECT = new Color(0x2A2F3A);
    static final Font  FONT   = new Font("Segoe UI", Font.PLAIN, 15);

    static final int WINDOW_RADIUS = 28; 
    static final int MIN_W = 240, MIN_H = 260, EDGE = 8;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(TodoWidget::createUI);
    }

    static void smooth(Graphics2D g2) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    static class RoundBorder extends AbstractBorder {
        final Color color; final int radius; final Insets pad;
        RoundBorder(Color color, int radius, Insets pad) {
            this.color = color; this.radius = radius; this.pad = pad;
        }
        @Override public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            Graphics2D g2 = (Graphics2D) g.create();
            smooth(g2);
            g2.setColor(color);
            g2.drawRoundRect(x, y, w - 1, h - 1, radius, radius);
            g2.dispose();
        }
        @Override public Insets getBorderInsets(Component c) {
            return new Insets(pad.top, pad.left, pad.bottom, pad.right);
        }
    }

    static JButton flatButton(String text, Color fg) {
        JButton b = new JButton(text) {
            boolean hover;
            {
                addMouseListener(new MouseAdapter() {
                    @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                    @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                });
            }
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                smooth(g2);
                g2.setColor(hover ? HOVER : CARD);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        b.setFont(new Font("Segoe UI", Font.BOLD, 13));
        b.setForeground(fg);
        b.setOpaque(false);
        b.setContentAreaFilled(false);
        b.setFocusPainted(false);
        b.setBorder(new RoundBorder(BORDER, 16, new Insets(7, 14, 7, 14)));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return b;
    }

    static class SlimScrollBarUI extends BasicScrollBarUI {
        @Override protected void configureScrollBarColors() {
            thumbColor = new Color(0x4A4A4A);
            trackColor = BG;
        }
        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) { }
        @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty() || !scrollbar.isEnabled()) return;
            Graphics2D g2 = (Graphics2D) g.create();
            smooth(g2);
            g2.setColor(isThumbRollover() ? new Color(0x6A6A6A) : thumbColor);
            g2.fillRoundRect(r.x + 1, r.y + 1, r.width - 2, r.height - 2, 8, 8);
            g2.dispose();
        }
        @Override protected JButton createDecreaseButton(int o) { return zero(); }
        @Override protected JButton createIncreaseButton(int o) { return zero(); }
        private JButton zero() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            b.setMinimumSize(new Dimension(0, 0));
            b.setMaximumSize(new Dimension(0, 0));
            return b;
        }
    }

    static class RoundedRoot extends JPanel {
        RoundedRoot() { setOpaque(false); }
        @Override protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            smooth(g2);
            g2.setColor(BG);
            g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, WINDOW_RADIUS, WINDOW_RADIUS);
            g2.setColor(BORDER);
            g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, WINDOW_RADIUS, WINDOW_RADIUS);
            g2.dispose();
        }
    }

    static void createUI() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) { }

        DefaultListModel<String> model = new DefaultListModel<>();
        load(model);

        JFrame frame = new JFrame("Мои задачи");
        frame.setType(Window.Type.UTILITY);
        frame.setUndecorated(true);
        frame.setBackground(new Color(0, 0, 0, 0));
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setAlwaysOnTop(true);

        JList<String> list = new JList<>(model);
        list.setBackground(BG);
        list.setSelectionBackground(SELECT);
        list.setSelectionForeground(TEXT);

        list.setCellRenderer(new DefaultListCellRenderer() {
            boolean selected;
            @Override
            public Component getListCellRendererComponent(JList<?> l, Object value, int index,
                                                          boolean sel, boolean focus) {
                super.getListCellRendererComponent(l, value, index, sel, focus);
                selected = sel;
                String s = (String) value;
                boolean done = s.startsWith("[x] ");
                String text = s.substring(4).replace("&", "&amp;").replace("<", "&lt;");
                int w = Math.max(l.getWidth() - 70, 140); 
                setFont(FONT);
                setOpaque(false);
                setBorder(new EmptyBorder(8, 12, 8, 12));
                if (done) {
                    setForeground(MUTED);
                    setText("<html><div style='width:" + w + "px'>\u2714&nbsp; <strike>" + text + "</strike></div></html>");
                } else {
                    setForeground(TEXT);
                    setText("<html><div style='width:" + w + "px'>\u25CB&nbsp; " + text + "</div></html>");
                }
                return this;
            }
            @Override protected void paintComponent(Graphics g) {
                if (selected) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    smooth(g2);
                    g2.setColor(SELECT);
                    g2.fillRoundRect(2, 1, getWidth() - 4, getHeight() - 2, 14, 14);
                    g2.dispose();
                }
                super.paintComponent(g);
            }
        });

        list.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) {
                list.setCellRenderer(list.getCellRenderer());
            }
        });

        list.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    int i = list.locationToIndex(e.getPoint());
                    if (i >= 0) {
                        String s = model.get(i);
                        model.set(i, s.startsWith("[x] ") ? "[ ] " + s.substring(4) : "[x] " + s.substring(4));
                        save(model);
                    }
                }
            }
        });

        JScrollPane scroll = new JScrollPane(list,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER); 
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setBackground(BG);
        JScrollBar vbar = scroll.getVerticalScrollBar();
        vbar.setUI(new SlimScrollBarUI());
        vbar.setPreferredSize(new Dimension(8, 0));
        vbar.setBackground(BG);
        vbar.setUnitIncrement(16);

        JTextField input = new JTextField() {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                smooth(g2);
                g2.setColor(CARD);
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 16, 16);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        input.setOpaque(false);
        input.setFont(FONT);
        input.setForeground(TEXT);
        input.setCaretColor(ACCENT);
        input.setBorder(new RoundBorder(BORDER, 16, new Insets(8, 12, 8, 12)));

        JButton add = flatButton("+", ACCENT);
        JButton del = flatButton("Удалить выбранную", new Color(0xE57373));

        Runnable addTask = () -> {
            String t = input.getText().trim();
            if (!t.isEmpty()) {
                model.addElement("[ ] " + t);
                input.setText("");
                save(model);
            }
        };
        add.addActionListener(e -> addTask.run());
        input.addActionListener(e -> addTask.run());
        del.addActionListener(e -> {
            int i = list.getSelectedIndex();
            if (i >= 0) {
                model.remove(i);
                save(model);
            }
        });

        JPanel top = new JPanel(new BorderLayout(6, 0));
        top.setOpaque(false);
        top.add(input, BorderLayout.CENTER);
        top.add(add, BorderLayout.EAST);

        JLabel title = new JLabel("Мои задачи");
        title.setForeground(TEXT);
        title.setFont(new Font("Segoe UI", Font.BOLD, 16));

        JLabel close = new JLabel("\u00D7"); 
        close.setForeground(MUTED);
        close.setFont(new Font("Segoe UI", Font.PLAIN, 24));
        close.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        close.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) { frame.dispose(); System.exit(0); }
            @Override public void mouseEntered(MouseEvent e) { close.setForeground(new Color(0xE57373)); }
            @Override public void mouseExited(MouseEvent e) { close.setForeground(MUTED); }
        });

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(title, BorderLayout.WEST);
        header.add(close, BorderLayout.EAST);

        final Point[] drag = new Point[1];
        MouseAdapter dragger = new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) { drag[0] = e.getPoint(); }
            @Override public void mouseDragged(MouseEvent e) {
                Point p = frame.getLocation();
                frame.setLocation(p.x + e.getX() - drag[0].x, p.y + e.getY() - drag[0].y);
            }
        };
        header.addMouseListener(dragger);
        header.addMouseMotionListener(dragger);
        title.addMouseListener(dragger);
        title.addMouseMotionListener(dragger);

        JPanel north = new JPanel(new BorderLayout(0, 10));
        north.setOpaque(false);
        north.add(header, BorderLayout.NORTH);
        north.add(top, BorderLayout.CENTER);

        JPanel root = new RoundedRoot();
        root.setLayout(new BorderLayout(0, 10));
        root.setBorder(new EmptyBorder(14, 14, 14, 14));
        root.add(north, BorderLayout.NORTH);
        root.add(scroll, BorderLayout.CENTER);
        root.add(del, BorderLayout.SOUTH);

        frame.setContentPane(root);
        enableResize(frame, root);

        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        Rectangle saved = loadBounds();
        if (saved != null && screen.intersects(saved)) {
            frame.setBounds(saved);
        } else {
            frame.setSize(320, 440);
            frame.setLocation(screen.x + screen.width - frame.getWidth() - 20, screen.y + 20);
        }

        Timer saveTimer = new Timer(500, e -> saveBounds(frame.getBounds()));
        saveTimer.setRepeats(false);
        frame.addComponentListener(new ComponentAdapter() {
            @Override public void componentResized(ComponentEvent e) { saveTimer.restart(); }
            @Override public void componentMoved(ComponentEvent e) { saveTimer.restart(); }
        });

        frame.setVisible(true);
    }

    static void enableResize(JFrame frame, JComponent root) {
        MouseAdapter ma = new MouseAdapter() {
            int dir;
            Point start;
            Rectangle startBounds;

            int dirAt(Point p) {
                int d = 0;
                if (p.x < EDGE) d |= 1;
                if (p.x >= root.getWidth() - EDGE) d |= 2;
                if (p.y < EDGE) d |= 4;
                if (p.y >= root.getHeight() - EDGE) d |= 8;
                return d;
            }

            Cursor cursorFor(int d) {
                switch (d) {
                    case 1:  return Cursor.getPredefinedCursor(Cursor.W_RESIZE_CURSOR);
                    case 2:  return Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR);
                    case 4:  return Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR);
                    case 8:  return Cursor.getPredefinedCursor(Cursor.S_RESIZE_CURSOR);
                    case 5:  return Cursor.getPredefinedCursor(Cursor.NW_RESIZE_CURSOR);
                    case 6:  return Cursor.getPredefinedCursor(Cursor.NE_RESIZE_CURSOR);
                    case 9:  return Cursor.getPredefinedCursor(Cursor.SW_RESIZE_CURSOR);
                    case 10: return Cursor.getPredefinedCursor(Cursor.SE_RESIZE_CURSOR);
                    default: return Cursor.getDefaultCursor();
                }
            }

            @Override public void mouseMoved(MouseEvent e) { root.setCursor(cursorFor(dirAt(e.getPoint()))); }
            @Override public void mouseExited(MouseEvent e) { root.setCursor(Cursor.getDefaultCursor()); }

            @Override public void mousePressed(MouseEvent e) {
                dir = dirAt(e.getPoint());
                start = e.getLocationOnScreen();
                startBounds = frame.getBounds();
            }

            @Override public void mouseDragged(MouseEvent e) {
                if (dir == 0) return;
                int dx = e.getLocationOnScreen().x - start.x;
                int dy = e.getLocationOnScreen().y - start.y;
                Rectangle r = new Rectangle(startBounds);
                if ((dir & 1) != 0) { r.x += dx; r.width -= dx; }
                if ((dir & 2) != 0) { r.width += dx; }
                if ((dir & 4) != 0) { r.y += dy; r.height -= dy; }
                if ((dir & 8) != 0) { r.height += dy; }
                if (r.width < MIN_W) { if ((dir & 1) != 0) r.x -= MIN_W - r.width; r.width = MIN_W; }
                if (r.height < MIN_H) { if ((dir & 4) != 0) r.y -= MIN_H - r.height; r.height = MIN_H; }
                frame.setBounds(r);
            }
        };
        root.addMouseListener(ma);
        root.addMouseMotionListener(ma);
    }

    static void saveBounds(Rectangle r) {
        try {
            Files.write(BOUNDS_FILE, (r.x + " " + r.y + " " + r.width + " " + r.height).getBytes(StandardCharsets.UTF_8));
        } catch (IOException ignored) { }
    }

    static Rectangle loadBounds() {
        try {
            if (Files.exists(BOUNDS_FILE)) {
                String[] p = new String(Files.readAllBytes(BOUNDS_FILE), StandardCharsets.UTF_8).trim().split(" ");
                Rectangle r = new Rectangle(Integer.parseInt(p[0]), Integer.parseInt(p[1]),
                        Integer.parseInt(p[2]), Integer.parseInt(p[3]));
                if (r.width >= MIN_W && r.height >= MIN_H) return r;
            }
        } catch (Exception ignored) { }
        return null;
    }

    static void load(DefaultListModel<String> model) {
        try {
            if (Files.exists(FILE)) {
                for (String line : Files.readAllLines(FILE, StandardCharsets.UTF_8)) {
                    if (line.startsWith("[x] ") || line.startsWith("[ ] ")) model.addElement(line);
                }
            }
        } catch (IOException ignored) { }
    }

    static void save(DefaultListModel<String> model) {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < model.size(); i++) lines.add(model.get(i));
        try {
            Files.write(FILE, lines, StandardCharsets.UTF_8);
        } catch (IOException ignored) { }
    }
}
