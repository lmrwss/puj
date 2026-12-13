package jeepsync.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.util.Arrays;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

import jeepsync.exception.DataStorageException;
import jeepsync.exception.InvalidInputException;
import jeepsync.model.Expense;
import jeepsync.service.ExpenseManager;
import jeepsync.service.JeepSyncSystem;
import jeepsync.util.Format;

/** The Add Expense / Edit Expense window. */
public class ExpenseDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private final Expense expense;   // null when adding a new one

    private final JTextField dateField = Theme.textField();
    private final JTextField description = Theme.textField();
    private final JComboBox<String> payment = Theme.combo(null, Arrays.asList(Expense.PAYMENT_METHODS));
    private final JTextField amount = Theme.textField();
    private final JLabel message = Theme.messageLabel();

    private boolean saved;

    /** The window to add or edit an expense. */
    private ExpenseDialog(Component parent, Expense expense) {

        super(SwingUtilities.getWindowAncestor(parent),
              expense == null ? "Add New Expense" : "Edit Expense",
              ModalityType.APPLICATION_MODAL);

        this.expense = expense;

        dateField.setEditable(false);
        dateField.setBackground(Theme.LIGHT);

        if (expense == null) {
            dateField.setText(Format.longDate(LocalDate.now()));
        } else {
            dateField.setText(expense.getDateText());
            description.setText(expense.getDescription());
            payment.setSelectedItem(expense.getPaymentMethod());
            amount.setText(String.format("%.2f", expense.getAmount()));
        }

        JButton save = Theme.primaryButton("Save Expense");
        JButton cancel = Theme.secondaryButton("Cancel");

        save.addActionListener(e -> save());
        cancel.addActionListener(e -> dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        buttons.setOpaque(false);
        buttons.add(cancel);
        buttons.add(save);

        StackPanel form = new StackPanel();
        form.addRow(Theme.sectionTitle(getTitle()));
        form.addRow(Theme.field("Date", dateField), 16);
        form.addRow(Theme.field("Expense Description", description), 12);
        form.addRow(Theme.field("Payment Method", payment), 12);
        form.addRow(Theme.field("Amount (PHP)", amount), 12);
        form.addRow(message, 8);
        form.addRow(buttons, 10);

        JPanel content = new JPanel(new BorderLayout());
        content.setBackground(Color.WHITE);
        content.setBorder(new EmptyBorder(24, 28, 22, 28));
        content.add(form);

        setContentPane(content);
        getRootPane().setDefaultButton(save);
        setSize(520, 500);
        setLocationRelativeTo(getOwner());
    }

    /** Opens an empty form; true when a new expense was saved. */
    public static boolean addNew(Component parent) {

        ExpenseDialog dialog = new ExpenseDialog(parent, null);
        dialog.setVisible(true);

        return dialog.saved;
    }

    /** Opens the form filled with an expense; true when it was changed. */
    public static boolean edit(Component parent, Expense expense) {

        ExpenseDialog dialog = new ExpenseDialog(parent, expense);
        dialog.setVisible(true);

        return dialog.saved;
    }

    /** Checks the form and saves the expense. */
    private void save() {

        Theme.clear(message);

        ExpenseManager manager = JeepSyncSystem.getExpenseManager();

        try {
            if (expense == null) {
                manager.addExpense(description.getText(),
                        (String) payment.getSelectedItem(), amount.getText());
            } else {
                manager.updateExpense(expense.getReferenceNo(), description.getText(),
                        (String) payment.getSelectedItem(), amount.getText());
            }

            saved = true;
            dispose();

        } catch (InvalidInputException e) {

            Theme.error(message, e.getMessage());

        } catch (DataStorageException e) {

            Theme.error(message, "Could not save. " + e.getMessage());
        }
    }
}
