package jeepsync.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.File;
import java.time.LocalDate;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.filechooser.FileNameExtensionFilter;

import jeepsync.exception.DataStorageException;
import jeepsync.service.ReportGenerator;

/**
 * Shows a daily report as text, with Export (to a .txt file) and Close.
 * The Report Viewer adds Save or Delete buttons when they apply.
 */
public class ReportDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private final String reportText;
    private final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
    private final JLabel message = Theme.messageLabel();

    /** The window that shows a report's text. */
    public ReportDialog(Component parent, String title, String reportText) {

        super(SwingUtilities.getWindowAncestor(parent), title, ModalityType.APPLICATION_MODAL);

        this.reportText = reportText;

        JTextArea text = new JTextArea(reportText);
        text.setEditable(false);
        text.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 14));
        text.setForeground(Theme.NAVY);
        text.setBackground(Theme.LIGHT);
        text.setBorder(new EmptyBorder(16, 20, 16, 20));
        text.setCaretPosition(0);

        JScrollPane scroll = new JScrollPane(text);
        scroll.setBorder(new LineBorder(new Color(0xE3E8F0)));

        JButton export = Theme.primaryButton("Export to File");
        export.addActionListener(e -> export());

        buttons.setOpaque(false);
        buttons.add(export);

        JPanel bottom = new JPanel(new BorderLayout(0, 8));
        bottom.setOpaque(false);
        bottom.add(message, BorderLayout.NORTH);
        bottom.add(buttons, BorderLayout.CENTER);

        JPanel content = new JPanel(new BorderLayout(0, 14));
        content.setBackground(Color.WHITE);
        content.setBorder(new EmptyBorder(20, 22, 18, 22));
        content.add(Theme.sectionTitle(title), BorderLayout.NORTH);
        content.add(scroll, BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);

        setContentPane(content);
        setSize(560, 720);
    }

    /** Adds a button before Close (e.g. "Save Today's Report"). */
    public void addButton(JButton button) {
        buttons.add(button);
    }

    /** Shows a green message. */
    public void showSuccess(String text) {
        Theme.success(message, text);
    }

    /** Shows the window; waits until it is closed. */
    public void open() {

        JButton close = Theme.secondaryButton("Close");
        close.addActionListener(e -> dispose());
        buttons.add(close);

        setLocationRelativeTo(getOwner());
        setVisible(true);
    }

    /** Saves the report to a text file. */
    private void export() {

        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export report");
        chooser.setFileFilter(new FileNameExtensionFilter("Text file (*.txt)", "txt"));
        chooser.setSelectedFile(new File("JeepSync_Report_" + LocalDate.now() + ".txt"));

        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File file = chooser.getSelectedFile();

        if (!file.getName().toLowerCase().endsWith(".txt")) {
            file = new File(file.getParentFile(), file.getName() + ".txt");
        }

        try {
            ReportGenerator.exportToFile(reportText, file);
            Theme.success(message, "Report saved to " + file.getName() + ".");

        } catch (DataStorageException e) {

            Theme.error(message, "Could not export. " + e.getMessage());
        }
    }
}
