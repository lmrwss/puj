package jeepsync.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Rectangle;

import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Scrollable;
import javax.swing.border.EmptyBorder;

import jeepsync.exception.InvalidInputException;
import jeepsync.model.User;

/**
 * The parent of every page (Dashboard, Trip Viewer, ...).
 *
 * It draws the page title and subtitle, stacks the page's sections so they
 * all share the same width, and leaves refresh() to each page
 * (inheritance + abstraction).
 */
public abstract class BasePanel extends JPanel implements Refreshable, Scrollable {

    private static final long serialVersionUID = 1L;

    /** Width (pixels) of wrapped notes that span a whole page (fits the smallest window). */
    protected static final int PAGE_TEXT_WIDTH = 680;

    /** Width (pixels) of wrapped notes inside a half-width box. */
    protected static final int HALF_TEXT_WIDTH = 300;

    private final StackPanel body = new StackPanel();
    private final JLabel subtitle;
    private final JPanel pageError;
    private final JLabel pageErrorText = Theme.note("", PAGE_TEXT_WIDTH);

    /** A page with a title and a subtitle. */
    protected BasePanel(String title, String subtitleText) {

        super(new BorderLayout());

        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(28, 32, 36, 32));

        subtitle = Theme.muted(subtitleText);

        pageError = new JPanel(new BorderLayout());
        pageError.setBackground(Theme.RED_LIGHT);
        pageError.setBorder(new EmptyBorder(12, 16, 12, 16));
        pageErrorText.setForeground(Theme.RED);
        pageError.add(pageErrorText);
        pageError.setVisible(false);

        body.addRow(Theme.pageTitle(title));
        body.addRow(subtitle, 4);
        body.addRow(pageError, 12);

        add(body, BorderLayout.NORTH);
    }

    /** Adds a box below the previous one, full width. */
    protected final void addSection(JComponent section) {
        body.addRow(section, 20);
    }

    /** Changes the text under the title. */
    protected final void setSubtitle(String text) {
        subtitle.setText(text);
    }

    /** Shows a red strip at the top, e.g. when a data file could not be read. */
    protected final void showPageError(String text) {
        Theme.setNote(pageErrorText, text, PAGE_TEXT_WIDTH);
        pageError.setVisible(true);
    }

    /** Hides the page's error message. */
    protected final void clearPageError() {
        pageError.setVisible(false);
    }

    /** Guests see a notice that what they enter is temporary. */
    protected final void addGuestNotice(User user, String text) {

        if (user.isGuest()) {
            addSection(Theme.banner(text, PAGE_TEXT_WIDTH));
        }
    }

    /** The chosen option, or an InvalidInputException with the given message. */
    protected static String requireChoice(JComboBox<String> box, String message)
            throws InvalidInputException {

        String value = Theme.valueOf(box);

        if (value == null) {
            throw new InvalidInputException(message);
        }

        return value;
    }

    /** Reloads the page's figures; called every time the page is opened. */
    @Override
    public abstract void refresh();

    // ======================================================
    //  SCROLLING: the page follows the window's width
    // ======================================================

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    /** Scroll speed for the mouse wheel and arrows. */
    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return 18;
    }

    /** Scroll speed for Page Up and Page Down. */
    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return Math.max(visible.height - 40, 40);
    }

    /** The page always fits the window's width. */
    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    /** The page may be taller than the window (it scrolls). */
    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }
}
