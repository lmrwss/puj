package jeepsync.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

/**
 * Profile: a new email is only saved after the code emailed to it is
 * typed back (the same as the website's Profile page).
 */
public class NewEmailDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private static final int DIALOG_WIDTH = 460;
    private static final int SIDE = 28;

    private final EmailCodeBox codeBox =
            new EmailCodeBox(Theme.primaryButton("Verify & Save"), "Cancel", DIALOG_WIDTH - 2 * SIDE);

    private boolean confirmed;

    /** The window that confirms a new email with a code. */
    private NewEmailDialog(Component parent, String email) {

        super(SwingUtilities.getWindowAncestor(parent), "Confirm your new email",
              ModalityType.APPLICATION_MODAL);

        codeBox.setTitleColor(Theme.NAVY);

        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(Color.WHITE);
        content.setBorder(new EmptyBorder(24, SIDE, 22, SIDE));
        content.add(codeBox);

        setContentPane(content);
        setResizable(false);
        getRootPane().setDefaultButton(codeBox.getVerifyButton());

        // closing the window or Esc is the same as Cancel
        setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);

        addWindowListener(new WindowAdapter() {

            // Put the cursor in the code box.
            @Override
            public void windowOpened(WindowEvent e) {
                codeBox.focusCode();
            }

            // Closing the window is the same as Cancel.
            @Override
            public void windowClosing(WindowEvent e) {
                cancel();
            }
        });

        getRootPane().registerKeyboardAction(e -> cancel(),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        codeBox.setOnResize(this::fit);
        codeBox.start(email, "save your new email", this::verified, this::dispose);

        fit();
        setLocationRelativeTo(getOwner());
    }

    /** Emails a code to the new address; true when the right code was typed. */
    public static boolean confirm(Component parent, String email) {

        NewEmailDialog dialog = new NewEmailDialog(parent, email);
        dialog.setVisible(true);   // waits here until the window closes

        return dialog.confirmed;
    }

    /** The code was right: closes as confirmed. */
    private void verified() {
        confirmed = true;
        dispose();
    }

    /** Closes without changing the email. */
    private void cancel() {
        codeBox.stop();   // a code still being checked is ignored
        dispose();
    }

    /** Fixed width; the height follows the step (a message on more lines). */
    private void fit() {

        int height = codeBox.getPreferredSize().height + 24 + 22;

        getContentPane().setPreferredSize(new Dimension(DIALOG_WIDTH, height));
        pack();
    }
}
