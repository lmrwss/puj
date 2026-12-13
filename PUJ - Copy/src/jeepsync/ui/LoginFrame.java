package jeepsync.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Arrays;

import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

import jeepsync.exception.AuthenticationException;
import jeepsync.exception.DataStorageException;
import jeepsync.exception.InvalidInputException;
import jeepsync.model.Guest;
import jeepsync.model.PersonName;
import jeepsync.model.User;
import jeepsync.service.EmailCheck;
import jeepsync.service.JeepSyncSystem;
import jeepsync.service.UserManager;

/**
 * The first window: the Welcome box (Sign In, Create Account, or
 * Continue as Guest), then the Sign In and Create Account boxes
 * (same choices as the website's welcome, login and register pages;
 * Google and Facebook sign-in are on the website only).
 * Logout and Delete Account open this window again, on the Welcome box.
 */
public class LoginFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    // the white page; it shows the welcome box, the sign-in box,
    // the create-account box, or the "Check your email" box
    private final JPanel page = new JPanel(new GridBagLayout());
    private final JPanel welcomeBox;
    private final JPanel signInBox;
    private final JPanel registerBox;
    private final JPanel codeBox;

    // where Create Account was opened from (its Back button returns there)
    private JPanel registerOpenedFrom;

    // ---------- sign in ----------
    private final JTextField loginUsername = Theme.textField();
    private final JPasswordField loginPassword = Theme.passwordField();
    private final JLabel loginMessage = Theme.messageLabel();
    private final JButton signInButton = Theme.dangerButton("Sign In");

    // ---------- create account ----------
    private final JTextField regLastName = Theme.textField();
    private final JTextField regFirstName = Theme.textField();
    private final JTextField regMiddleInitial = Theme.textField();
    private final JTextField regEmail = Theme.textField();
    private final JLabel regEmailMessage = Theme.label(" ", Font.PLAIN, 12, Theme.RED);
    private final JTextField regUsername = Theme.textField();

    // the email is checked a moment after typing stops (see showEmailCheck)
    private final Timer emailTimer = new Timer(600, e -> showEmailCheck(false));
    private String emailState = "";         // what the message under the email is about
    private Runnable emailMessageClick;     // "Did you mean ...?" and "Sign in instead" can be clicked
    private final JPasswordField regPassword = Theme.passwordField();
    private final JPasswordField regConfirm = Theme.passwordField();
    private final JComboBox<String> regRole =
            Theme.combo("Select User Type", Arrays.asList(UserManager.ROLES));
    private final PasswordRulesBox passwordRules = new PasswordRulesBox();
    private final JLabel registerMessage = Theme.messageLabel();
    private final JButton registerButton = Theme.dangerButton("Create Account");

    // ---------- check your email (the account is made after the right code) ----------
    private final JButton verifyButton = Theme.dangerButton("Verify & Create Account");
    private final EmailCodeBox emailCode =
            new EmailCodeBox(verifyButton, "Use a different email", BOX_CONTENT_WIDTH);

    /** The sign-in window; it starts on the Welcome box. */
    public LoginFrame() {

        super("JeepSync");

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        Theme.useLogoAsIcon(this);

        // build every box once; showBox() swaps them
        welcomeBox = buildWelcome();
        signInBox = buildSignIn();
        registerBox = buildRegister();
        codeBox = buildCodeBox();
        registerOpenedFrom = welcomeBox;

        page.setBackground(Color.WHITE);
        page.setBorder(new EmptyBorder(24, 24, 24, 24));

        JScrollPane scroll = new JScrollPane(page);
        scroll.setBorder(null);
        scroll.getVerticalScrollBar().setUnitIncrement(18);

        setContentPane(scroll);
        setSize(620, 860);
        setMinimumSize(new Dimension(520, 600));
        setLocationRelativeTo(null);

        // the app (and Logout) always start on the Welcome box
        showWelcome();
    }

    // ======================================================
    //  WELCOME (same choices as the website's welcome.html)
    // ======================================================

    private JPanel buildWelcome() {

        StackPanel content = new StackPanel();

        // the logo beside "JeepSync", then the tagline
        content.addRow(logo("Public Utility Jeepney Fare Calculation and Boundary-Based Management Platform", 48));

        // blue Sign In, yellow Create Account (like the website)
        JButton signIn = Theme.primaryButton("Sign In");
        signIn.addActionListener(e -> showSignIn());
        content.addRow(signIn, 26);

        JButton register = Theme.accentButton("Create Account");
        register.setForeground(Color.BLACK);
        register.addActionListener(e -> showRegister(welcomeBox));
        content.addRow(register, 12);

        // "or", then the guest link
        JLabel or = Theme.muted("or");
        or.setHorizontalAlignment(SwingConstants.CENTER);
        content.addRow(or, 18);

        JButton guest = Theme.linkButton("Continue as Guest");
        guest.addActionListener(e -> continueAsGuest());

        JPanel guestRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        guestRow.setOpaque(false);
        guestRow.add(guest);
        content.addRow(guestRow, 6);

        // Google and Facebook need a web browser: say where they are
        content.addRow(centeredText("Continue with Google or Facebook on the JeepSync website.",
                13, Theme.GRAY), 10);

        return box(content);
    }

    /** "← Back" at the top left of a box. */
    private static JPanel backRow(Runnable action) {

        JButton back = Theme.linkButton("← Back");
        back.setFont(Theme.symbolFont(Font.BOLD, 14));   // draws the arrow
        back.addActionListener(e -> action.run());

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        row.setOpaque(false);
        row.add(back);

        return row;
    }

    // ======================================================
    //  SIGN IN
    // ======================================================

    private JPanel buildSignIn() {

        StackPanel form = new StackPanel();

        // Back: always to the Welcome box (never back into the app)
        form.addRow(backRow(this::showWelcome));
        form.addRow(logo("Welcome Back"), 6);
        form.addRow(Theme.field("Username", loginUsername), 24);
        form.addRow(Theme.field("Password", Theme.passwordWithToggle(loginPassword)), 16);
        form.addRow(loginMessage, 8);
        form.addRow(signInButton, 8);

        JButton toRegister = Theme.linkButton("Create Account");
        toRegister.addActionListener(e -> showRegister(signInBox));

        form.addRow(linkRow("Don't have an account?", toRegister), 18);

        JLabel or = Theme.muted("or");
        or.setHorizontalAlignment(SwingConstants.CENTER);
        form.addRow(or, 6);

        JButton guest = Theme.linkButton("Continue as Guest");
        guest.addActionListener(e -> continueAsGuest());

        JPanel guestRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        guestRow.setOpaque(false);
        guestRow.add(guest);
        form.addRow(guestRow, 2);

        signInButton.addActionListener(e -> signIn());
        loginPassword.addActionListener(e -> signIn());   // Enter key
        loginUsername.addActionListener(e -> loginPassword.requestFocusInWindow());

        return box(form);
    }

    /** Checks the username and password, then opens the app. */
    private void signIn() {

        Theme.clear(loginMessage);

        try {
            User user = JeepSyncSystem.getUserManager().login(
                    loginUsername.getText(), new String(loginPassword.getPassword()));

            openMainWindow(user);

        } catch (AuthenticationException e) {

            Theme.error(loginMessage, e.getMessage());
        }
    }

    /** Opens the app as a guest. */
    private void continueAsGuest() {
        openMainWindow(new Guest());   // a new guest always starts with empty records
    }

    /** Closes this window and opens the main window. */
    private void openMainWindow(User user) {

        try {
            JeepSyncSystem.signIn(user);

        } catch (DataStorageException e) {

            JOptionPane.showMessageDialog(this,
                    "Some of your saved records could not be loaded:\n" + e.getMessage(),
                    "JeepSync", JOptionPane.WARNING_MESSAGE);
        }

        MainFrame main = new MainFrame(user);
        main.setVisible(true);

        // the app tour, the first time this account signs in (every guest session)
        main.offerTour();

        dispose();
    }

    // ======================================================
    //  CREATE ACCOUNT
    // ======================================================

    private JPanel buildRegister() {

        StackPanel form = new StackPanel();

        // Back: to the box that opened Create Account (Welcome or Sign In)
        form.addRow(backRow(this::leaveRegister));
        form.addRow(logo("Create Account"), 6);
        form.addRow(Theme.nameRow(regLastName, regFirstName, regMiddleInitial), 24);
        form.addRow(Theme.field("Email Address", regEmail), 14);
        form.addRow(regEmailMessage, 5);
        form.addRow(Theme.field("Username", regUsername), 9);
        form.addRow(Theme.field("Password", Theme.passwordWithToggle(regPassword)), 14);
        form.addRow(Theme.field("Confirm Password", Theme.passwordWithToggle(regConfirm)), 14);
        form.addRow(passwordRules, 14);
        form.addRow(Theme.field("Register As", regRole), 14);
        form.addRow(registerMessage, 8);
        form.addRow(registerButton, 8);

        JButton toSignIn = Theme.linkButton("Sign In");
        toSignIn.addActionListener(e -> showSignIn());

        form.addRow(linkRow("Already have an account?", toSignIn), 18);

        registerButton.addActionListener(e -> register());

        // the rules turn green as the password meets them
        passwordRules.follow(regPassword);

        // the email is checked while typing and when leaving the box
        emailTimer.setRepeats(false);
        Theme.onTextChange(regEmail, this::emailChanged);

        regEmail.addFocusListener(new FocusAdapter() {
            // Check the email when leaving the box.
            @Override
            public void focusLost(FocusEvent e) {
                if (!regEmail.getText().trim().isEmpty()) {
                    showEmailCheck(true);
                }
            }
        });

        regEmailMessage.addMouseListener(new MouseAdapter() {
            // Run the action of the message's link.
            @Override
            public void mouseClicked(MouseEvent e) {
                if (emailMessageClick != null) {
                    emailMessageClick.run();
                }
            }
        });

        return box(form);
    }

    // ---------- the email box (same checks as the website's js/email-check.js) ----------

    private void emailChanged() {

        emailTimer.stop();

        EmailCheck.Status quick = EmailCheck.of(regEmail.getText(), users()).getStatus();

        // "already has an account" right away; the rest after a short pause
        if (quick == EmailCheck.Status.TAKEN || quick == EmailCheck.Status.EMPTY) {
            showEmailCheck(false);
            return;
        }

        // a message about another case or address would be out of date: clear it now
        if (!quick.name().equals(emailState)) {
            emailState = "";
            emailMessage("", Theme.RED, false);
        }

        emailTimer.restart();
    }

    /**
     * Shows what the email check found under the email box.
     * strict: also complain about a half-typed address (leaving the box).
     * Returns true when the email can be used now.
     */
    private boolean showEmailCheck(boolean strict) {

        emailTimer.stop();

        EmailCheck check = EmailCheck.of(regEmail.getText(), users());

        emailState = check.getStatus().name();

        switch (check.getStatus()) {

            case TYPO:
                String better = check.getDetail();
                emailMessage("Did you mean <u>" + Theme.html(better) + "</u>?", Theme.RED, false);
                clickableEmailMessage(() -> {
                    regEmail.setText(better);
                    showEmailCheck(false);
                    regEmail.requestFocusInWindow();
                });
                return false;

            case INVALID:
                emailMessage(strict ? "Enter a valid email address, like juan@gmail.com." : "", Theme.RED, false);
                return false;

            case TAKEN:
                emailMessage(Theme.html(UserManager.EMAIL_TAKEN) + " <u>Sign in instead</u>", Theme.RED, false);
                clickableEmailMessage(this::showSignIn);
                return false;

            case GMAIL_RULES:
                emailMessage(Theme.html(check.getDetail()), Theme.RED, false);
                return false;

            case GMAIL:
            case OK:
                // that it is really the person's own is checked with a code (EmailCodeBox)
                emailMessage("", Theme.RED, false);
                return true;

            default:   // EMPTY
                emailMessage("", Theme.RED, false);
                return false;
        }
    }

    /** htmlText is already safe html; "" clears the message. */
    private void emailMessage(String htmlText, Color color, boolean bold) {

        emailMessageClick = null;
        regEmailMessage.setCursor(Cursor.getDefaultCursor());
        regEmailMessage.setForeground(color);
        regEmailMessage.setFont(Theme.font(bold ? Font.BOLD : Font.PLAIN, 12));

        if (htmlText.isEmpty()) {
            regEmailMessage.setText(" ");
        } else {
            Theme.setHtmlNote(regEmailMessage, htmlText, BOX_CONTENT_WIDTH);
        }

        // a message on two lines makes the box taller
        if (registerBox != null) {
            fitToContent(registerBox);
        }
    }

    /** Makes the email message clickable. */
    private void clickableEmailMessage(Runnable action) {

        emailMessageClick = action;
        regEmailMessage.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    /** The accounts manager. */
    private static UserManager users() {
        return JeepSyncSystem.getUserManager();
    }

    // ---------- Create Account button ----------

    private void register() {

        Theme.clear(registerMessage);

        // no account yet, no misspelling, Gmail's rules (same as the website);
        // empty: UserManager names the first box left empty
        boolean emailEmpty = EmailCheck.of(regEmail.getText(), users()).getStatus() == EmailCheck.Status.EMPTY;

        if (!emailEmpty && !showEmailCheck(true)) {
            regEmail.requestFocusInWindow();   // the message under the email box says what to fix
            return;
        }

        try {
            users().checkNewAccount(
                    registerName(), regEmail.getText(), regUsername.getText(),
                    new String(regPassword.getPassword()), new String(regConfirm.getPassword()),
                    Theme.valueOf(regRole));

        } catch (InvalidInputException e) {

            Theme.error(registerMessage, e.getMessage());
            return;
        }

        // no Supabase project yet: the account is made right away, as before
        if (!JeepSyncSystem.getEmailCode().isSetUp()) {
            createAccount();
            return;
        }

        showCodeStep();
    }

    /** The name typed in the three boxes (the middle initial may be empty). */
    private PersonName registerName() {

        return new PersonName(regLastName.getText(), regFirstName.getText(),
                              regMiddleInitial.getText());
    }

    /** True when the account was made (then Sign In is showing). */
    private boolean createAccount() {

        try {
            User user = JeepSyncSystem.getUserManager().register(
                    registerName(), regEmail.getText(), regUsername.getText(),
                    new String(regPassword.getPassword()), new String(regConfirm.getPassword()),
                    Theme.valueOf(regRole));

            clearRegisterForm();

            // same as the website: back to Sign In, username filled in
            showSignIn();
            loginUsername.setText(user.getUsername());
            loginPassword.setText("");
            Theme.success(loginMessage, "Account created successfully! You can now sign in.");
            loginPassword.requestFocusInWindow();

            return true;

        } catch (InvalidInputException e) {

            Theme.error(registerMessage, e.getMessage());

        } catch (DataStorageException e) {

            Theme.error(registerMessage, "Your account could not be saved. " + e.getMessage());
        }

        return false;
    }

    // ---------- Check your email ----------

    private JPanel buildCodeBox() {

        StackPanel content = new StackPanel();

        content.addRow(logo("Create Account"));
        content.addRow(emailCode, 24);

        JPanel box = box(content);

        // a message on two lines makes the box taller
        emailCode.setOnResize(() -> fitToContent(box));

        return box;
    }

    /** Emails a code to the address; the account is saved after the right code. */
    private void showCodeStep() {

        showBox(codeBox);
        getRootPane().setDefaultButton(verifyButton);

        emailCode.start(regEmail.getText(), "create your account",
                this::codeConfirmed, this::useDifferentEmail);

        fitToContent(codeBox);
    }

    /** The code was right: creates the account. */
    private void codeConfirmed() {

        if (!createAccount()) {

            // e.g. the username was taken meanwhile: the message says what to fix
            showEmailCheck(true);
            showRegisterBox();
        }
    }

    /** Goes back to the form to type another email. */
    private void useDifferentEmail() {

        showRegisterBox();
        regEmail.requestFocusInWindow();
        regEmail.selectAll();
    }

    /** Empties the Create Account form. */
    private void clearRegisterForm() {

        regLastName.setText("");
        regFirstName.setText("");
        regMiddleInitial.setText("");
        regEmail.setText("");
        regUsername.setText("");
        regPassword.setText("");
        regConfirm.setText("");
        regRole.setSelectedIndex(0);
        Theme.clear(registerMessage);
    }

    // ======================================================
    //  SWITCHING AND LAYOUT
    // ======================================================

    /** The Welcome box (no Enter-key button there). */
    private void showWelcome() {

        Theme.clear(loginMessage);
        showBox(welcomeBox);
        getRootPane().setDefaultButton(null);
    }

    /** Shows the Sign In box. */
    private void showSignIn() {

        showBox(signInBox);
        getRootPane().setDefaultButton(signInButton);
        loginUsername.requestFocusInWindow();
    }

    /** Create Account, remembering which box opened it (for its Back button). */
    private void showRegister(JPanel openedFrom) {

        registerOpenedFrom = openedFrom;
        Theme.clear(loginMessage);
        showRegisterBox();
        regLastName.requestFocusInWindow();
    }

    /** Create Account's Back button. */
    private void leaveRegister() {

        Theme.clear(registerMessage);

        if (registerOpenedFrom == signInBox) {
            showSignIn();
        } else {
            showWelcome();
        }
    }

    /** The form as it was left (Use a different email, or a problem saving). */
    private void showRegisterBox() {

        emailCode.stop();
        showBox(registerBox);
        getRootPane().setDefaultButton(registerButton);
    }

    /** Puts one box in the middle of the page (each box keeps its own height). */
    private void showBox(JPanel box) {

        page.removeAll();
        page.add(box);
        page.revalidate();
        page.repaint();
    }

    /** The Sign In / Create Account heading: 40-point "JeepSync". */
    private static JPanel logo(String subtitle) {
        return logo(subtitle, 40);
    }

    /**
     * The logo beside "JeepSync" in big blue letters (one centred row,
     * like the website), and a subtitle under them.
     */
    private static JPanel logo(String subtitle, int titleSize) {

        StackPanel logo = new StackPanel();

        // the row: picture on the left, the name on the right
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        brand.setOpaque(false);

        // the picture is a little taller than the letters
        ImageIcon picture = Theme.logoIcon(Math.round(titleSize * 1.45f));

        if (picture != null) {
            brand.add(new JLabel(picture));
        }

        brand.add(Theme.label("JeepSync", Font.BOLD, titleSize, Theme.BLUE));

        logo.addRow(brand);

        // the subtitle wraps onto more lines when it is long (the welcome tagline)
        logo.addRow(centeredText(subtitle, 16, new Color(0x555555)), 6);

        return logo;
    }

    /** Centred text that wraps inside the box. */
    private static JLabel centeredText(String text, int size, Color color) {

        // Swing's html draws a CSS "px" 1.3 times wider (see Theme.setHtmlNote)
        int cssWidth = Math.round((BOX_CONTENT_WIDTH - 20) / 1.3f);

        JLabel label = Theme.label(
                "<html><div style='text-align:center;width:" + cssWidth + "px'>"
                        + Theme.html(text) + "</div></html>",
                Font.PLAIN, size, color);
        label.setHorizontalAlignment(SwingConstants.CENTER);

        return label;
    }

    /** A line of text followed by a link. */
    private static JPanel linkRow(String text, JButton link) {

        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 0));
        row.setOpaque(false);
        row.add(Theme.muted(text));
        row.add(link);

        return row;
    }

    /** Width of the form inside a box (460 minus the 36 + 36 border). */
    private static final int BOX_CONTENT_WIDTH = 388;

    /** The white box with a blue top and red bottom edge (like the website). */
    private static JPanel box(JPanel content) {

        JPanel box = new JPanel(new BorderLayout());

        box.setBackground(Color.WHITE);
        box.setBorder(Theme.outline(32, 36, 32, 36));

        box.add(content);
        fitToContent(box);

        return box;
    }

    /** Fixed width; the height follows the form (+ border and spacing). */
    private static void fitToContent(JPanel box) {

        int height = box.getComponent(0).getPreferredSize().height + 66;

        box.setPreferredSize(new Dimension(460, height));
        box.revalidate();
    }
}
