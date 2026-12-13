package jeepsync;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import jeepsync.exception.DataStorageException;
import jeepsync.service.JeepSyncSystem;
import jeepsync.ui.LoginFrame;
import jeepsync.ui.Theme;

/**
 * JeepSync - Public Utility Jeepney Fare Calculation and
 * Boundary-Based Management Platform (Java Swing version).
 *
 * Starts the program: opens the database (data/jeepsync.db), loads the
 * saved accounts and reports, then opens the sign-in window.
 */
public class Main {

    /** Starts the app with the sign-in window. */
    public static void main(String[] args) {

        // Swing windows must be created on the event dispatch thread
        SwingUtilities.invokeLater(() -> {

            Theme.install();

            try {
                JeepSyncSystem.start();

            } catch (DataStorageException e) {

                JOptionPane.showMessageDialog(null,
                        e.getMessage() + "\nJeepSync will start without the saved records.",
                        "Could not load saved data", JOptionPane.WARNING_MESSAGE);
            }

            // the database could not be used: say so once, JeepSync still works
            if (!JeepSyncSystem.getStorageNotice().isEmpty()) {

                JOptionPane.showMessageDialog(null,
                        JeepSyncSystem.getStorageNotice(),
                        "Saving to text files", JOptionPane.INFORMATION_MESSAGE);
            }

            new LoginFrame().setVisible(true);
        });
    }
}
