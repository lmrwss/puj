package jeepsync.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.border.CompoundBorder;
import javax.swing.border.EmptyBorder;
import javax.swing.border.MatteBorder;

import jeepsync.exception.DataStorageException;
import jeepsync.exception.InvalidInputException;
import jeepsync.model.Driver;
import jeepsync.model.Owner;
import jeepsync.model.PersonName;
import jeepsync.model.SystemModule;
import jeepsync.model.User;
import jeepsync.service.JeepSyncSystem;
import jeepsync.service.UserManager;
import jeepsync.util.Format;

/** Profile: account details, the pages this role can open, edit details, change password, delete account. */
public class ProfilePanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final User user;
    private final Runnable onProfileChanged;

    // ---------- summary ----------
    private final Avatar avatar;
    private final JLabel nameLabel = Theme.label(" ", Font.BOLD, 26, Theme.NAVY);
    private final JLabel usernameLabel = Theme.muted(" ");

    // ---------- account information ----------
    private final JLabel infoName = infoValue();
    private final JLabel infoUsername = infoValue();
    private final JLabel infoEmail = infoValue();
    private final JLabel infoRole = infoValue();
    private final JLabel infoCreated = infoValue();
    private final JLabel infoStorage = infoValue();

    // ---------- edit profile ----------
    private final JTextField lastNameField = Theme.textField();
    private final JTextField firstNameField = Theme.textField();
    private final JTextField middleInitialField = Theme.textField();
    private final JTextField emailField = Theme.textField();
    private final JLabel profileMessage = Theme.messageLabel();

    // ---------- change password ----------
    private final JPasswordField currentPassword = Theme.passwordField();
    private final JPasswordField newPassword = Theme.passwordField();
    private final JPasswordField confirmPassword = Theme.passwordField();
    private final JLabel passwordMessage = Theme.messageLabel();

    // ---------- delete account ----------
    private final Runnable onAccountDeleted;
    private final JPasswordField deletePassword = Theme.passwordField();
    private final JLabel deleteMessage = Theme.messageLabel();

    /** The Profile page (the App Tour box is on the About page). */
    public ProfilePanel(User user, Runnable onProfileChanged, Runnable onAccountDeleted) {

        super("My Profile", "View and manage your JeepSync account.");

        this.user = user;
        this.onProfileChanged = onProfileChanged;
        this.onAccountDeleted = onAccountDeleted;
        this.avatar = new Avatar(user.getInitials(), 96);

        addSection(buildSummary());

        JPanel row = new JPanel(new GridLayout(1, 2, 20, 0));
        row.setOpaque(false);
        row.add(buildAccountInfo());
        row.add(user.isGuest() ? buildGuestNotice() : buildEditProfile());
        addSection(row);

        if (!user.isGuest()) {
            addSection(buildChangePassword());
            addSection(buildDeleteAccount());
        }
    }

    // ======================================================
    //  LAYOUT
    // ======================================================

    private JPanel buildSummary() {

        JLabel role = Theme.label(user.getRole(), Font.BOLD, 13, Theme.BLUE);
        role.setOpaque(true);
        role.setBackground(Theme.YELLOW);
        role.setBorder(new EmptyBorder(4, 14, 4, 14));

        JPanel roleRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        roleRow.setOpaque(false);
        roleRow.add(role);

        StackPanel text = new StackPanel();
        text.addRow(nameLabel);
        text.addRow(usernameLabel, 2);
        text.addRow(roleRow, 10);

        JPanel content = new JPanel(new BorderLayout(24, 0));
        content.setOpaque(false);
        content.add(avatar, BorderLayout.WEST);
        content.add(text, BorderLayout.CENTER);

        return Theme.card(content);
    }

    /** The account details box. */
    private JPanel buildAccountInfo() {

        StackPanel rows = new StackPanel();
        rows.addRow(infoRow("Full Name", infoName));
        rows.addRow(infoRow("Username", infoUsername));
        rows.addRow(infoRow("Email", infoEmail));
        rows.addRow(infoRow("Account Type", infoRole));
        rows.addRow(infoRow("Member Since", infoCreated));
        rows.addRow(infoRow("Records Saved In", infoStorage));

        // the same list as the sidebar
        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        chips.setOpaque(false);

        for (SystemModule module : user.getAllowedModules()) {

            JLabel chip = Theme.label(module.getLabel(), Font.BOLD, 12, Theme.BLUE);
            chip.setOpaque(true);
            chip.setBackground(new Color(0xDBEAFE));
            chip.setBorder(new EmptyBorder(4, 12, 4, 12));
            chips.add(chip);
        }

        StackPanel content = new StackPanel();
        content.addRow(Theme.sectionTitle("Account Information"));
        content.addRow(rows, 10);
        content.addRow(Theme.label("PAGES YOU CAN ACCESS", Font.BOLD, 13, Theme.GRAY), 18);
        content.addRow(chips, 4);

        return Theme.card(content);
    }

    /** The form to change the name and email. */
    private JPanel buildEditProfile() {

        JTextField usernameField = Theme.textField();
        usernameField.setText(user.getUsername());
        usernameField.setEditable(false);
        usernameField.setBackground(Theme.LIGHT_GRAY);

        JButton save = Theme.primaryButton("Save Changes");
        save.addActionListener(e -> saveProfile());

        StackPanel content = new StackPanel();
        content.addRow(Theme.sectionTitle("Edit Profile"));
        content.addRow(Theme.nameRow(lastNameField, firstNameField, middleInitialField), 14);
        content.addRow(Theme.field("Email Address", emailField), 12);
        content.addRow(Theme.field("Username", usernameField), 12);
        content.addRow(Theme.muted("Your username can't be changed."), 4);
        content.addRow(save, 16);
        content.addRow(profileMessage, 8);

        return Theme.card(content);
    }

    /** The note shown to guests. */
    private JPanel buildGuestNotice() {

        StackPanel content = new StackPanel();
        content.addRow(Theme.sectionTitle("You're browsing as a guest"));
        content.addRow(Theme.note("Create a JeepSync account to save your profile details and "
                + "keep your records under your name. Log out, then choose Create Account "
                + "on the sign-in window.", HALF_TEXT_WIDTH), 10);

        return Theme.card(content);
    }

    /** The Change Password form. */
    private JPanel buildChangePassword() {

        JPanel newPasswords = new JPanel(new GridLayout(1, 2, 16, 0));
        newPasswords.setOpaque(false);
        newPasswords.add(Theme.field("New Password", Theme.passwordWithToggle(newPassword)));
        newPasswords.add(Theme.field("Confirm New Password", Theme.passwordWithToggle(confirmPassword)));

        // the rules turn green as the new password meets them
        PasswordRulesBox rules = new PasswordRulesBox();
        rules.follow(newPassword);

        JButton update = AppTour.mark(Theme.primaryButton("Update Password"), "updatePassword");
        update.addActionListener(e -> changePassword());

        StackPanel content = new StackPanel();
        content.addRow(Theme.sectionTitle("Change Password"));
        content.addRow(Theme.field("Current Password", Theme.passwordWithToggle(currentPassword)), 14);
        content.addRow(newPasswords, 12);
        content.addRow(rules, 14);
        content.addRow(update, 16);
        content.addRow(passwordMessage, 8);

        return AppTour.mark(Theme.card(content), "password");
    }

    /** The Delete Account box. */
    private JPanel buildDeleteAccount() {

        String what = "This permanently deletes your account";

        if (user instanceof Owner) {
            what += ". Drivers who chose you will have no owner until they choose a new one;"
                  + " the reports they saved stay with them.";
        } else if (user instanceof Driver) {
            what += ", your trips, your expenses and the daily reports you saved.";
        } else {
            what += ".";
        }

        JButton delete = AppTour.mark(Theme.dangerButton("Delete My Account"), "deleteButton");
        delete.addActionListener(e -> deleteAccount());

        StackPanel content = new StackPanel();
        content.addRow(Theme.sectionTitle("Delete Account"));
        content.addRow(Theme.note(what + " This cannot be undone.", PAGE_TEXT_WIDTH), 6);
        content.addRow(Theme.field("Enter Your Password to Confirm",
                Theme.passwordWithToggle(deletePassword)), 14);
        content.addRow(delete, 16);
        content.addRow(deleteMessage, 8);

        return AppTour.mark(Theme.card(content), "deleteAccount");
    }

    // ======================================================
    //  ACTIONS
    // ======================================================

    private void saveProfile() {

        Theme.clear(profileMessage);

        PersonName name = new PersonName(lastNameField.getText(), firstNameField.getText(),
                                         middleInitialField.getText());
        String email = emailField.getText();

        try {
            JeepSyncSystem.getUserManager().checkProfile(user, name, email);
        } catch (InvalidInputException e) {
            Theme.error(profileMessage, e.getMessage());
            return;
        }

        // a new email is saved after the code emailed to it is typed back
        if (UserManager.isNewEmail(user, email) && JeepSyncSystem.getEmailCode().isSetUp()) {

            if (NewEmailDialog.confirm(this, email.trim())) {
                saveProfile(name, email, "Profile updated. Your new email is confirmed.");
            } else {
                Theme.error(profileMessage, "Your email wasn't changed.");
            }

            return;
        }

        saveProfile(name, email, "Profile updated.");
    }

    /** Saves the name and email. */
    private void saveProfile(PersonName name, String email, String done) {

        try {
            JeepSyncSystem.getUserManager().updateProfile(user, name, email);

            refresh();
            onProfileChanged.run();   // new initials in the sidebar too
            Theme.success(profileMessage, done);

        } catch (InvalidInputException e) {

            Theme.error(profileMessage, e.getMessage());

        } catch (DataStorageException e) {

            Theme.error(profileMessage, "Your profile could not be saved. " + e.getMessage());
        }
    }

    /** Checks and saves the new password. */
    private void changePassword() {

        Theme.clear(passwordMessage);

        try {
            JeepSyncSystem.getUserManager().changePassword(user,
                    new String(currentPassword.getPassword()),
                    new String(newPassword.getPassword()),
                    new String(confirmPassword.getPassword()));

            currentPassword.setText("");
            newPassword.setText("");
            confirmPassword.setText("");
            Theme.success(passwordMessage, "Password updated.");

        } catch (InvalidInputException e) {

            Theme.error(passwordMessage, e.getMessage());

        } catch (DataStorageException e) {

            Theme.error(passwordMessage, "Your new password could not be saved. " + e.getMessage());
        }
    }

    /** Asks, then deletes the account. */
    private void deleteAccount() {

        Theme.clear(deleteMessage);

        String password = new String(deletePassword.getPassword());

        // a wrong password is shown here, before asking "are you sure?"
        try {
            JeepSyncSystem.getUserManager().checkPassword(user, password);
        } catch (InvalidInputException e) {
            Theme.error(deleteMessage, e.getMessage());
            return;
        }

        int answer = JOptionPane.showConfirmDialog(this,
                "Delete the account @" + user.getUsername() + " for good?\n"
                        + "This cannot be undone.",
                "Delete account?", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);

        if (answer != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            JeepSyncSystem.deleteAccount(password);

        } catch (InvalidInputException e) {

            Theme.error(deleteMessage, e.getMessage());
            return;

        } catch (DataStorageException e) {

            Theme.error(deleteMessage, "Your account could not be deleted. " + e.getMessage());
            return;
        }

        JOptionPane.showMessageDialog(this, "Your account was deleted.",
                "Account deleted", JOptionPane.INFORMATION_MESSAGE);

        onAccountDeleted.run();   // back to the sign-in window
    }

    /** Shows the latest account details. */
    @Override
    public void refresh() {

        avatar.setInitials(user.getInitials());
        nameLabel.setText(user.getFullName());
        usernameLabel.setText("@" + user.getUsername());

        infoName.setText(user.getFullName());
        infoUsername.setText(user.getUsername());
        infoEmail.setText(user.getEmail().isEmpty() ? "Not provided" : user.getEmail());
        infoRole.setText(user.getRole());
        infoCreated.setText(user.isGuest() ? "N/A" : Format.longDate(user.getCreatedAt()));

        // the database, or the text files when the database driver is missing
        infoStorage.setText(user.isGuest()
                ? "Not saved (guest)"
                : JeepSyncSystem.getStorageDescription());

        if (!user.isGuest()) {
            PersonName name = user.getName();
            lastNameField.setText(name.getLastName());
            firstNameField.setText(name.getFirstName());
            middleInitialField.setText(name.getMiddleInitial());
            emailField.setText(user.getEmail());
        }
    }

    // ======================================================
    //  SMALL HELPERS
    // ======================================================

    private static JLabel infoValue() {
        return Theme.label(" ", Font.BOLD, 14, Theme.NAVY);
    }

    /** A row with a label and its value. */
    private static JPanel infoRow(String label, JLabel value) {

        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setOpaque(false);
        row.setBorder(new CompoundBorder(
                new MatteBorder(0, 0, 1, 0, Theme.BORDER),
                new EmptyBorder(10, 0, 10, 0)));
        row.add(Theme.muted(label), BorderLayout.WEST);
        row.add(value, BorderLayout.EAST);

        return row;
    }
}
