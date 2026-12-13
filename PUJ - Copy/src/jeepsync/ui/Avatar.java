package jeepsync.ui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.JComponent;

/**
 * A red circle with the user's initials, e.g. "JC".
 * The same avatar is used in the sidebar and on the Profile page.
 */
public class Avatar extends JComponent {

    private static final long serialVersionUID = 1L;

    private final int size;
    private String initials;

    /** A round picture with the user's initials. */
    public Avatar(String initials, int size) {

        this.initials = initials;
        this.size = size;

        Dimension dimension = new Dimension(size, size);
        setPreferredSize(dimension);
        setMinimumSize(dimension);
        setMaximumSize(dimension);
    }

    /** Changes the letters shown. */
    public void setInitials(String initials) {
        this.initials = initials;
        repaint();
    }

    /** Draws the circle and the letters. */
    @Override
    protected void paintComponent(Graphics g) {

        Graphics2D g2 = (Graphics2D) g.create();

        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        g2.setColor(Theme.RED);
        g2.fillOval(0, 0, size - 1, size - 1);

        g2.setColor(Color.WHITE);
        g2.setFont(Theme.font(Font.BOLD, Math.max(12, (int) (size * 0.38))));

        FontMetrics metrics = g2.getFontMetrics();
        int x = (size - metrics.stringWidth(initials)) / 2;
        int y = (size - metrics.getHeight()) / 2 + metrics.getAscent();

        g2.drawString(initials, x, y);
        g2.dispose();
    }
}
