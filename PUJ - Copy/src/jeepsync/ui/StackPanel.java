package jeepsync.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.JComponent;
import javax.swing.JPanel;

/**
 * Stacks components from top to bottom, each stretched to the full width,
 * so boxes in a column always line up and have equal widths.
 */
public class StackPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private int row;

    /** A panel that stacks its parts from top to bottom. */
    public StackPanel() {
        super(new GridBagLayout());
        setOpaque(false);
    }

    /** Adds a component below the previous one, with a gap above it. */
    public StackPanel addRow(JComponent component, int gapAbove) {

        GridBagConstraints c = new GridBagConstraints();

        c.gridx = 0;
        c.gridy = row++;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.NORTHWEST;
        c.insets = new Insets(gapAbove, 0, 0, 0);

        add(new FitToWidth(component), c);

        return this;
    }

    /** Overloaded: adds a component with no gap. */
    public StackPanel addRow(JComponent component) {
        return addRow(component, 0);
    }

    /**
     * Holds a row so it takes the width it is given instead of asking for more.
     * Without this, one row wider than a small window makes GridBagLayout fall
     * back to minimum sizes for every row (squashed tables and empty gaps).
     */
    private static class FitToWidth extends JPanel {

        private static final long serialVersionUID = 1L;

        FitToWidth(JComponent content) {
            super(new BorderLayout());
            setOpaque(false);
            add(content, BorderLayout.CENTER);
        }

        /** Lets the width follow the window; only the height counts. */
        @Override
        public Dimension getPreferredSize() {
            return new Dimension(0, super.getPreferredSize().height);
        }
    }
}
