package jeepsync.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.border.Border;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.border.MatteBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.text.JTextComponent;

import jeepsync.util.Format;

/**
 * Colors, fonts and ready-made components, so every window
 * looks like the JeepSync website (blue, red and yellow).
 */
public final class Theme {

    public static final Color BLUE = new Color(0x0038A8);
    public static final Color BLUE_HOVER = new Color(0x1A4DB3);
    public static final Color BLUE_LIGHT = new Color(0xEAF0FF);
    public static final Color RED = new Color(0xCE1126);
    public static final Color RED_LIGHT = new Color(0xFDECEE);
    public static final Color YELLOW = new Color(0xFCD116);
    public static final Color NAVY = new Color(0x1D2C57);
    public static final Color GRAY = new Color(0x6B7280);
    public static final Color TEXT = new Color(0x333333);
    public static final Color LIGHT = new Color(0xF7F9FC);
    public static final Color LIGHT_GRAY = new Color(0xEEF1F5);
    public static final Color BORDER = new Color(0xDDDDDD);
    public static final Color GREEN = new Color(0x198754);
    public static final Color GREEN_LIGHT = new Color(0xE7F6EC);
    /** thin gray outline of every box (same as the website's --line) */
    public static final Color LINE = new Color(0xE2E6EE);
    /** a darker gray rule above a total line */
    public static final Color LINE_STRONG = new Color(0xC9D0DB);

    private static final String FONT_NAME = pickFontName();
    private static final String PLACEHOLDER = "jeepsync.placeholder";

    /** No objects: only static helpers. */
    private Theme() {
        // only static helpers
    }

    /** The first of the app's fonts found on this computer. */
    private static String pickFontName() {

        List<String> installed = Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());

        for (String name : new String[] { "Segoe UI", "Poppins", "Arial" }) {

            if (installed.contains(name)) {
                return name;
            }
        }

        return Font.SANS_SERIF;
    }

    /** The app's font in this style and size. */
    public static Font font(int style, int size) {
        return new Font(FONT_NAME, style, size);
    }

    /** Called once at start-up, before any window is made. */
    public static void install() {

        UIManager.put("swing.boldMetal", Boolean.FALSE);

        try {
            // the plain cross-platform look lets our colors show on every computer
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());

        } catch (ClassNotFoundException | InstantiationException
                 | IllegalAccessException | UnsupportedLookAndFeelException e) {

            // the default look still works, just less styled
        }

        Font base = font(Font.PLAIN, 14);

        String[] fontKeys = {
                "Label.font", "Button.font", "ToggleButton.font", "TextField.font",
                "PasswordField.font", "TextArea.font", "ComboBox.font", "Table.font",
                "TableHeader.font", "CheckBox.font", "List.font", "ToolTip.font",
                "OptionPane.messageFont", "OptionPane.buttonFont", "FileChooser.listFont"
        };

        for (String key : fontKeys) {
            UIManager.put(key, base);
        }

        UIManager.put("Panel.background", Color.WHITE);
        UIManager.put("OptionPane.background", Color.WHITE);
        UIManager.put("Viewport.background", Color.WHITE);
        UIManager.put("ComboBox.background", Color.WHITE);
        UIManager.put("ComboBox.selectionBackground", BLUE_LIGHT);
        UIManager.put("ComboBox.selectionForeground", NAVY);

        // the peso sign needs a font that has it; otherwise money shows as "PHP 1,000.00"
        Format.setCurrencySymbol(base.canDisplay('\u20B1') ? "\u20B1" : "PHP ");
    }

    // ======================================================
    //  TEXT
    // ======================================================

    public static JLabel label(String text, int style, int size, Color color) {

        JLabel label = new JLabel(text);
        label.setFont(font(style, size));
        label.setForeground(color);

        return label;
    }

    /** A page title label. */
    public static JLabel pageTitle(String text) {
        return label(text, Font.BOLD, 32, BLUE);
    }

    /** A section title label. */
    public static JLabel sectionTitle(String text) {
        return label(text, Font.BOLD, 20, BLUE);
    }

    /** A gray label. */
    public static JLabel muted(String text) {
        return label(text, Font.PLAIN, 14, GRAY);
    }

    /** A label above a field. */
    public static JLabel fieldLabel(String text) {
        return label(text, Font.BOLD, 14, TEXT);
    }

    /** Text that wraps at the given width (in pixels). */
    public static JLabel note(String text, int width) {

        JLabel label = label("", Font.PLAIN, 14, TEXT);
        setNote(label, text, width);

        return label;
    }

    /** Shows note text in a label, wrapped to this width. */
    public static void setNote(JLabel label, String text, int width) {
        setHtmlNote(label, html(text), width);
    }

    /** Like setNote, for text that already is html (made safe with html()). */
    public static void setHtmlNote(JLabel label, String htmlText, int width) {

        // Swing's html draws a CSS "px" 1.3 times wider than a screen pixel,
        // so the width is converted to keep the text inside its box
        int cssWidth = Math.round(width / 1.3f);

        label.setText("<html><div style='width:" + cssWidth + "px'>" + htmlText + "</div></html>");
    }

    /**
     * Java's "Dialog" font falls back to other installed fonts,
     * so it can draw symbols such as check marks that Segoe UI lacks.
     */
    public static Font symbolFont(int style, int size) {
        return new Font(Font.DIALOG, style, size);
    }

    /** Makes text safe to show inside an html label. */
    public static String html(String text) {

        return text == null ? "" : text
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    // ======================================================
    //  MESSAGES UNDER BUTTONS
    // ======================================================

    public static JLabel messageLabel() {
        return label(" ", Font.BOLD, 14, GREEN);
    }

    /** Shows a green message. */
    public static void success(JLabel label, String text) {
        label.setForeground(GREEN);
        label.setText(text);
    }

    /** Shows a red message. */
    public static void error(JLabel label, String text) {
        label.setForeground(RED);
        label.setText(text);
    }

    /** Shows a blue message. */
    public static void info(JLabel label, String text) {
        label.setForeground(GRAY);
        label.setText(text);
    }

    /** Hides the message. */
    public static void clear(JLabel label) {
        label.setText(" ");
    }

    // ======================================================
    //  BUTTONS
    // ======================================================

    public static JButton button(String text, Color background, Color foreground) {

        JButton button = new JButton(text);

        button.setFont(font(Font.BOLD, 14));
        button.setBackground(background);
        button.setForeground(foreground);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(11, 20, 11, 20));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        Color hover = darker(background);

        button.addMouseListener(new MouseAdapter() {

            // Hover: a darker color.
            @Override
            public void mouseEntered(MouseEvent e) {

                if (button.isEnabled()) {
                    button.setBackground(hover);
                }
            }

            // Back to its normal color.
            @Override
            public void mouseExited(MouseEvent e) {
                button.setBackground(background);
            }
        });

        return button;
    }

    /** A blue button with white text. */
    public static JButton primaryButton(String text) {
        return button(text, BLUE, Color.WHITE);
    }

    /** A red button with white text (for deleting). */
    public static JButton dangerButton(String text) {
        return button(text, RED, Color.WHITE);
    }

    /** A yellow button with blue text. */
    public static JButton accentButton(String text) {
        return button(text, YELLOW, BLUE);
    }

    /** A light gray button. */
    public static JButton secondaryButton(String text) {
        return button(text, LIGHT_GRAY, new Color(0x444444));
    }

    /** A button that looks like a link (e.g. "Create Account"). */
    public static JButton linkButton(String text) {

        JButton button = new JButton(text);

        button.setFont(font(Font.BOLD, 14));
        button.setForeground(BLUE);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(4, 4, 4, 4));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        return button;
    }

    /** A slightly darker color, for hover. */
    private static Color darker(Color color) {

        return new Color(
                (int) (color.getRed() * 0.85),
                (int) (color.getGreen() * 0.85),
                (int) (color.getBlue() * 0.85));
    }

    // ======================================================
    //  BOXES
    // ======================================================

    /** The thin gray outline used around boxes, plus inner spacing. */
    public static Border outline(int top, int left, int bottom, int right) {

        return new CompoundBorder(
                new LineBorder(LINE),
                new EmptyBorder(top, left, bottom, right));
    }

    /** A white box with a thin gray border, like the website's sections. */
    public static JPanel card() {

        JPanel card = new JPanel();

        card.setBackground(Color.WHITE);
        card.setBorder(outline(22, 24, 22, 24));

        return card;
    }

    /**
     * Overloaded: a card holding one component (usually a StackPanel).
     * The content stays at the top, even when a taller card sits beside it.
     */
    public static JPanel card(JComponent content) {

        JPanel card = card();
        card.setLayout(new BorderLayout());
        card.add(content, BorderLayout.NORTH);

        return card;
    }

    // ======================================================
    //  LOGO (icons/logo.png, the same file the website uses)
    // ======================================================

    private static final File LOGO_FILE = new File("icons", "logo.png");

    private static BufferedImage logo;
    private static boolean logoLoaded;

    /** The JeepSync logo, or null when icons/logo.png is missing. */
    public static BufferedImage logoImage() {

        if (!logoLoaded) {

            logoLoaded = true;

            try {
                logo = ImageIO.read(LOGO_FILE);   // null if the file is not an image
            } catch (IOException e) {
                logo = null;                      // JeepSync still works without it
            }
        }

        return logo;
    }

    /** The logo smoothly scaled to a square of the given size, or null when missing. */
    public static ImageIcon logoIcon(int size) {

        BufferedImage source = logoImage();

        if (source == null) {
            return null;
        }

        BufferedImage scaled = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);

        Graphics2D g = scaled.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(source, 0, 0, size, size, null);
        g.dispose();

        return new ImageIcon(scaled);
    }

    /** Shows the logo in the window's title bar and on the taskbar. */
    public static void useLogoAsIcon(Window window) {

        BufferedImage image = logoImage();

        if (image != null) {
            window.setIconImage(image);
        }
    }

    /** A light notice box, e.g. for guests. */
    public static JPanel banner(String text, int width) {

        JPanel banner = new JPanel(new BorderLayout());

        banner.setBackground(LIGHT);
        banner.setBorder(outline(12, 16, 12, 16));

        JLabel label = note(text, width);
        label.setForeground(NAVY);
        banner.add(label);

        return banner;
    }

    /** The small title of a stat card. */
    public static JLabel statTitle(String text) {

        JLabel label = label(text, Font.BOLD, 15, GRAY);
        label.setHorizontalAlignment(SwingConstants.CENTER);

        return label;
    }

    /** The big number of a stat card. */
    public static JLabel statValue(String text) {

        JLabel label = label(text, Font.BOLD, 30, RED);
        label.setHorizontalAlignment(SwingConstants.CENTER);

        return label;
    }

    /** The small note under a stat. */
    public static JLabel statNote(String text) {

        JLabel label = label(text, Font.PLAIN, 13, GRAY);
        label.setHorizontalAlignment(SwingConstants.CENTER);

        return label;
    }

    /** A summary card: title, big value, small note (all centered). */
    public static JPanel statCard(JComponent title, JComponent value, JComponent note) {

        JPanel card = card();
        card.setLayout(new GridLayout(3, 1, 0, 4));

        card.add(title);
        card.add(value);
        card.add(note);

        return card;
    }

    /** Puts a component in the middle of a row (e.g. a status badge in a card). */
    public static JPanel centered(JComponent component) {

        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        row.setOpaque(false);
        row.add(component);

        return row;
    }

    /** A rounded-looking label for SETTLED / UNSETTLED. */
    public static JLabel badge() {

        JLabel badge = label(" ", Font.BOLD, 14, GRAY);

        badge.setOpaque(true);
        badge.setBackground(LIGHT_GRAY);
        badge.setHorizontalAlignment(SwingConstants.CENTER);
        badge.setBorder(new EmptyBorder(5, 16, 5, 16));

        return badge;
    }

    /** Colors a status badge, e.g. SETTLED or UNSETTLED. */
    public static void setStatus(JLabel badge, String status) {

        badge.setText(status);

        if ("SETTLED".equals(status)) {
            badge.setBackground(GREEN_LIGHT);
            badge.setForeground(GREEN);
        } else if ("UNSETTLED".equals(status)) {
            badge.setBackground(RED_LIGHT);
            badge.setForeground(RED);
        } else {
            badge.setBackground(LIGHT_GRAY);
            badge.setForeground(GRAY);
        }
    }

    // ======================================================
    //  INPUTS
    // ======================================================

    public static JTextField textField() {

        JTextField field = new JTextField();
        styleInput(field);

        return field;
    }

    /**
     * Last name, first name and middle initial side by side, each with its
     * label above it. The two names share the width; the middle initial box
     * is as wide as its label, "Middle Initial (Optional)".
     */
    public static JPanel nameRow(JTextField lastName, JTextField firstName,
                                 JTextField middleInitial) {

        JPanel names = new JPanel(new GridLayout(1, 2, 10, 0));
        names.setOpaque(false);
        names.add(field("Last Name", lastName));
        names.add(field("First Name", firstName));

        // "Middle Initial (Optional)": the "(Optional)" in lighter text
        JPanel initialLabel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        initialLabel.setOpaque(false);
        initialLabel.add(fieldLabel("Middle Initial "));
        initialLabel.add(label("(Optional)", Font.PLAIN, 14, GRAY));

        JPanel initial = new JPanel(new BorderLayout(0, 6));
        initial.setOpaque(false);
        initial.add(initialLabel, BorderLayout.NORTH);
        initial.add(middleInitial, BorderLayout.CENTER);

        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.add(names, BorderLayout.CENTER);
        row.add(initial, BorderLayout.EAST);

        return row;
    }

    /** A styled password box. */
    public static JPasswordField passwordField() {

        JPasswordField field = new JPasswordField();
        styleInput(field);

        return field;
    }

    /** Gives a text field the app's look. */
    public static void styleInput(JComponent input) {

        input.setFont(font(Font.PLAIN, 14));
        input.setBackground(Color.WHITE);
        input.setBorder(new CompoundBorder(
                new LineBorder(BORDER, 1, true),
                new EmptyBorder(8, 12, 8, 12)));
        input.setPreferredSize(new Dimension(120, 40));
    }

    /** A password field with a Show / Hide button inside it. */
    public static JPanel passwordWithToggle(JPasswordField field) {

        char hiddenChar = field.getEchoChar();

        JToggleButton toggle = new JToggleButton("Show");

        toggle.setFont(font(Font.BOLD, 13));
        toggle.setForeground(BLUE);
        toggle.setContentAreaFilled(false);
        toggle.setFocusPainted(false);
        toggle.setBorder(new EmptyBorder(0, 12, 0, 12));
        toggle.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        toggle.setToolTipText("Show or hide the password");

        toggle.addActionListener(e -> {

            boolean show = toggle.isSelected();

            field.setEchoChar(show ? (char) 0 : hiddenChar);
            toggle.setText(show ? "Hide" : "Show");
            field.requestFocusInWindow();
        });

        JPanel box = new JPanel(new BorderLayout());

        box.setBackground(Color.WHITE);
        box.setBorder(new LineBorder(BORDER, 1, true));
        box.setPreferredSize(new Dimension(120, 40));

        field.setBorder(new EmptyBorder(8, 12, 8, 4));
        box.add(field, BorderLayout.CENTER);
        box.add(toggle, BorderLayout.EAST);

        return box;
    }

    /** A drop-down list; the placeholder (if any) means "nothing chosen". */
    public static JComboBox<String> combo(String placeholder, List<String> options) {

        JComboBox<String> box = new JComboBox<>();

        if (placeholder != null) {
            box.addItem(placeholder);
            box.putClientProperty(PLACEHOLDER, Boolean.TRUE);
        }

        for (String option : options) {
            box.addItem(option);
        }

        styleCombo(box);

        return box;
    }

    /** Gives a drop-down the app's look. */
    public static void styleCombo(JComboBox<?> box) {

        box.setFont(font(Font.PLAIN, 14));
        box.setBackground(Color.WHITE);
        box.setBorder(new LineBorder(BORDER, 1, true));
        box.setPreferredSize(new Dimension(120, 40));
        box.setMaximumRowCount(12);
    }

    /** The chosen option, or null when the placeholder is still showing. */
    public static String valueOf(JComboBox<String> box) {

        int index = box.getSelectedIndex();
        boolean hasPlaceholder = Boolean.TRUE.equals(box.getClientProperty(PLACEHOLDER));

        if (index < 0 || (hasPlaceholder && index == 0)) {
            return null;
        }

        return (String) box.getSelectedItem();
    }

    /** Refills a list, leaving out one option (e.g. the stop the passenger is already at). */
    public static void setOptions(JComboBox<String> box, String placeholder,
                                  List<String> options, String leaveOut) {

        String chosen = valueOf(box);

        box.removeAllItems();
        box.addItem(placeholder);

        for (String option : options) {

            if (!option.equals(leaveOut)) {
                box.addItem(option);
            }
        }

        if (chosen != null && !chosen.equals(leaveOut)) {
            box.setSelectedItem(chosen);
        } else {
            box.setSelectedIndex(0);
        }
    }

    // ======================================================
    //  LISTENERS USED ON SEVERAL PAGES
    // ======================================================

    /** Runs the action every time the field's text changes (typing, pasting, deleting). */
    public static void onTextChange(JTextComponent field, Runnable action) {

        field.getDocument().addDocumentListener(new DocumentListener() {

            // Text was added.
            @Override
            public void insertUpdate(DocumentEvent e) {
                action.run();
            }

            // Text was removed.
            @Override
            public void removeUpdate(DocumentEvent e) {
                action.run();
            }

            // The text's style changed.
            @Override
            public void changedUpdate(DocumentEvent e) {
                action.run();
            }
        });
    }

    /** Runs the action when the component (e.g. a table row) is double-clicked. */
    public static void onDoubleClick(JComponent component, Runnable action) {

        component.addMouseListener(new MouseAdapter() {

            // Two clicks run the action.
            @Override
            public void mouseClicked(MouseEvent e) {

                if (e.getClickCount() == 2) {
                    action.run();
                }
            }
        });
    }

    /** A label above an input. */
    public static JPanel field(String labelText, JComponent input) {

        JPanel field = new JPanel(new BorderLayout(0, 6));

        field.setOpaque(false);
        field.add(fieldLabel(labelText), BorderLayout.NORTH);
        field.add(input, BorderLayout.CENTER);

        return field;
    }

    // ======================================================
    //  TABLES
    // ======================================================

    public static void styleTable(JTable table) {

        table.setFont(font(Font.PLAIN, 14));
        table.setRowHeight(34);
        table.setGridColor(BORDER);
        table.setShowGrid(true);
        table.setSelectionBackground(BLUE_LIGHT);
        table.setSelectionForeground(NAVY);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setPreferredSize(new Dimension(0, 40));
        table.getTableHeader().setDefaultRenderer(new HeaderRenderer());
        table.setDefaultRenderer(Object.class, new CellRenderer(SwingConstants.CENTER));
    }

    /** Left-aligns these table columns. */
    public static void alignLeft(JTable table, int... columns) {

        for (int column : columns) {
            table.getColumnModel().getColumn(column)
                 .setCellRenderer(new CellRenderer(SwingConstants.LEFT));
        }
    }

    /** Colors a column's SETTLED / UNSETTLED text green or red. */
    public static void statusColumn(JTable table, int column) {
        table.getColumnModel().getColumn(column).setCellRenderer(new StatusRenderer());
    }

    /** A table that scrolls inside a box showing about this many rows. */
    public static JScrollPane scrollTable(JTable table, int visibleRows) {

        JScrollPane scroll = new JScrollPane(table);

        scroll.setBorder(new LineBorder(BORDER));
        scroll.getViewport().setBackground(Color.WHITE);
        scroll.setPreferredSize(new Dimension(200, 42 + visibleRows * table.getRowHeight()));

        return scroll;
    }

    /** A table shown at full height, without its own scroll bar. */
    public static JPanel fullTable(JTable table) {

        JPanel box = new JPanel(new BorderLayout());

        box.setBorder(new LineBorder(BORDER));
        box.add(table.getTableHeader(), BorderLayout.NORTH);
        box.add(table, BorderLayout.CENTER);

        return box;
    }

    /** Draws the table headers. */
    private static class HeaderRenderer extends DefaultTableCellRenderer {

        private static final long serialVersionUID = 1L;

        /** Styles one header cell. */
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean focused, int row, int column) {

            super.getTableCellRendererComponent(table, value, selected, focused, row, column);

            setBackground(BLUE);
            setForeground(Color.WHITE);
            setFont(font(Font.BOLD, 14));
            setHorizontalAlignment(SwingConstants.CENTER);
            setBorder(new MatteBorder(0, 0, 0, 1, BLUE_HOVER));

            return this;
        }
    }

    /** Draws the normal table cells. */
    private static class CellRenderer extends DefaultTableCellRenderer {

        private static final long serialVersionUID = 1L;

        CellRenderer(int alignment) {
            setHorizontalAlignment(alignment);
        }

        /** Styles one cell. */
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean focused, int row, int column) {

            super.getTableCellRendererComponent(table, value, selected, false, row, column);
            setBorder(new EmptyBorder(0, 12, 0, 12));

            return this;
        }
    }

    /** Draws status cells in color. */
    private static class StatusRenderer extends CellRenderer {

        private static final long serialVersionUID = 1L;

        StatusRenderer() {
            super(SwingConstants.CENTER);
        }

        /** Colors the cell by its status. */
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean selected, boolean focused, int row, int column) {

            super.getTableCellRendererComponent(table, value, selected, focused, row, column);

            setFont(font(Font.BOLD, 13));
            setForeground("SETTLED".equals(value) ? GREEN : RED);

            return this;
        }
    }
}
