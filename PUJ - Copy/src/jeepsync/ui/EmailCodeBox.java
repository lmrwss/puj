package jeepsync.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

import jeepsync.service.EmailCode;
import jeepsync.service.JeepSyncSystem;

/**
 * "Check your email": emails a code to an address and checks the code
 * typed back (the same step as the website's startEmailCodeStep in
 * js/email-code.js). Used by Create Account and by a new email on the
 * Profile page; what happens after the right code is up to them.
 */
public class EmailCodeBox extends StackPanel {

    private static final long serialVersionUID = 1L;

    private static final int CODE_LENGTH = 6;

    private final int textWidth;

    private final JLabel title = Theme.label("Check your email", Font.BOLD, 22, Theme.BLUE);
    private final JLabel text = Theme.label(" ", Font.PLAIN, 14, new Color(0x555555));
    private final JTextField codeField = Theme.textField();
    private final JLabel message = Theme.label(" ", Font.PLAIN, 12, Theme.RED);
    private final JButton verifyButton;
    private final JButton resendButton = Theme.linkButton("Resend code");
    private final JButton backButton;

    private final Timer countdown = new Timer(1000, e -> countDown());
    private int secondsLeft;

    /** which start() the answers belong to: older answers are ignored */
    private int run;
    private boolean busy;

    private EmailCode codes = JeepSyncSystem.getEmailCode();
    private String email = "";
    private String purpose = "";
    private Runnable onVerified;
    private Runnable onBack;
    private Runnable onResize;

    /**
     * verifyButton: the main button ("Verify & Create Account").
     * backLabel: the link that leaves the step ("Use a different email").
     * textWidth: the width the text wraps at.
     */
    public EmailCodeBox(JButton verifyButton, String backLabel, int textWidth) {

        this.verifyButton = verifyButton;
        this.backButton = Theme.linkButton(backLabel);
        this.textWidth = textWidth;

        title.setHorizontalAlignment(SwingConstants.CENTER);
        text.setHorizontalAlignment(SwingConstants.CENTER);

        // big digits in the middle; numbers only ("123 456" pasted from the email is fine)
        codeField.setFont(Theme.font(Font.BOLD, 22));
        codeField.setHorizontalAlignment(JTextField.CENTER);
        codeField.setPreferredSize(new Dimension(120, 48));
        codeField.setToolTipText("The code in the email from JeepSync");
        ((AbstractDocument) codeField.getDocument()).setDocumentFilter(new DigitsOnly());

        Theme.onTextChange(codeField, () -> {
            if (Theme.RED.equals(message.getForeground())) {
                say("", Theme.RED, false);
            }
        });

        resendButton.setBorder(new EmptyBorder(4, 0, 4, 0));
        backButton.setBorder(new EmptyBorder(4, 0, 4, 0));

        JPanel links = new JPanel(new BorderLayout(16, 0));
        links.setOpaque(false);
        links.add(resendButton, BorderLayout.WEST);
        links.add(backButton, BorderLayout.EAST);

        addRow(title);
        addRow(text, 8);
        addRow(Theme.field("Code from the email", codeField), 20);
        addRow(message, 5);
        addRow(verifyButton, 12);
        addRow(links, 18);

        verifyButton.addActionListener(e -> verify());
        codeField.addActionListener(e -> verify());   // Enter key
        resendButton.addActionListener(e -> sendCode());

        backButton.addActionListener(e -> {
            stop();
            if (onBack != null) {
                onBack.run();
            }
        });
    }

    /** Called when the step gets taller or shorter (a message on more lines). */
    public void setOnResize(Runnable onResize) {
        this.onResize = onResize;
    }

    /** Changes the title's color. */
    public void setTitleColor(Color color) {
        title.setForeground(color);
    }

    /** The Verify button. */
    public JButton getVerifyButton() {
        return verifyButton;
    }

    /** Puts the cursor in the code box. */
    public void focusCode() {
        codeField.requestFocusInWindow();
    }

    /**
     * Shows the step for this address and emails it a code (unless one
     * was sent less than a minute ago: that code still works).
     * purpose: the words after "Type it here to", like "create your account".
     */
    public void start(String email, String purpose, Runnable onVerified, Runnable onBack) {

        stop();

        this.codes = JeepSyncSystem.getEmailCode();
        this.email = email.trim();
        this.purpose = purpose;
        this.onVerified = onVerified;
        this.onBack = onBack;

        codeField.setText("");
        say("", Theme.RED, false);

        int wait = codes.secondsUntilResend(this.email);

        if (wait > 0) {
            showSentText();
            waitToResend(wait);
            focusCode();
        } else {
            sendCode();
        }
    }

    /** Stops the Resend countdown; answers still on their way are ignored. */
    public void stop() {

        run++;
        countdown.stop();
        busy = false;
        verifyButton.setEnabled(true);
        setResendEnabled(true);
    }

    // ======================================================
    //  SENDING
    // ======================================================

    private void sendCode() {

        if (busy) {
            return;
        }

        busy = true;
        verifyButton.setEnabled(false);
        setResendEnabled(false);

        setText("Sending a code to ", "…");
        say("Sending the code…", Theme.GRAY, false);

        String mail = email;

        inBackground(() -> codes.send(mail), result -> {

            busy = false;
            verifyButton.setEnabled(true);
            setResendEnabled(true);

            switch (result.getAnswer()) {

                case SENT:
                    showSentText();
                    say("", Theme.RED, false);
                    waitToResend(EmailCode.RESEND_SECONDS);
                    focusCode();
                    break;

                case WAIT:
                    // a code from a moment ago is still on its way, or already there
                    setText("A code was sent to ", " a moment ago. Type it here to " + purpose + ".");
                    say(Theme.html(result.problem()), Theme.BLUE, false);
                    waitToResend(result.getSeconds());
                    focusCode();
                    break;

                default:
                    setText("We couldn't send a code to ", " yet.");
                    say(Theme.html(result.problem()), Theme.RED, false);
                    resendButton.setText("Try again");
                    resendButton.requestFocusInWindow();
            }
        });
    }

    /** Says where the code was sent. */
    private void showSentText() {
        setText("We sent a code to ", ". Type it here to " + purpose
                + ". It can take a minute to arrive, so check Spam too.");
    }

    /** "Resend code in 0:59", then "Resend code" again. */
    private void waitToResend(int seconds) {

        countdown.stop();

        secondsLeft = Math.max(1, seconds);
        setResendEnabled(false);
        showCountdown();
        countdown.start();
    }

    /** One second of the countdown. */
    private void countDown() {

        secondsLeft--;

        if (secondsLeft <= 0) {
            countdown.stop();
            setResendEnabled(true);
            resendButton.setText("Resend code");
            return;
        }

        showCountdown();
    }

    /** Shows the seconds left before Resend. */
    private void showCountdown() {
        resendButton.setText(String.format("Resend code in %d:%02d", secondsLeft / 60, secondsLeft % 60));
    }

    // ======================================================
    //  CHECKING
    // ======================================================

    private void verify() {

        if (busy) {
            return;
        }

        String code = codeField.getText().replaceAll("\\D", "");

        if (code.length() < CODE_LENGTH) {
            say("Type the code from the email.", Theme.RED, false);
            focusCode();
            return;
        }

        busy = true;
        verifyButton.setEnabled(false);
        say("Checking the code…", Theme.GRAY, false);

        String mail = email;

        inBackground(() -> codes.check(mail, code), result -> {

            if (result.getAnswer() == EmailCode.Answer.RIGHT) {

                // Segoe UI has no check mark, so it is drawn with Java's Dialog font
                say("<span style='font-family:Dialog'>&#10003;</span> Email confirmed.", Theme.GREEN, true);
                stop();

                if (onVerified != null) {
                    onVerified.run();
                }

                return;
            }

            busy = false;
            verifyButton.setEnabled(true);
            say(Theme.html(result.problem()), Theme.RED, false);

            if (result.getAnswer() == EmailCode.Answer.WRONG) {
                codeField.selectAll();
            }

            focusCode();
        });
    }

    // ======================================================
    //  SMALL HELPERS
    // ======================================================

    /** Asks Supabase away from the Swing thread, then shows the answer (if still wanted). */
    private void inBackground(Supplier<EmailCode.Result> ask, Consumer<EmailCode.Result> show) {

        int myRun = run;

        Thread worker = new Thread(() -> {

            EmailCode.Result result;

            try {
                result = ask.get();
            } catch (RuntimeException e) {
                result = new EmailCode.Result(EmailCode.Answer.ERROR, 0, e.getMessage());
            }

            EmailCode.Result answer = result;

            SwingUtilities.invokeLater(() -> {
                if (myRun == run) {
                    show.accept(answer);
                }
            });

        }, "JeepSync email code");

        worker.setDaemon(true);   // never keeps the program open
        worker.start();
    }

    /** "We sent a code to <b>email</b>. ..." (the words before and after the address). */
    private void setText(String before, String after) {

        Theme.setHtmlNote(text, "<div style='text-align:center'>" + Theme.html(before)
                + "<b style='color:#1D2C57'>" + Theme.html(email) + "</b>"
                + Theme.html(after) + "</div>", textWidth);

        resized();
    }

    /** htmlText is already safe html; "" clears the message. */
    private void say(String htmlText, Color color, boolean bold) {

        message.setForeground(color);
        message.setFont(Theme.font(bold ? Font.BOLD : Font.PLAIN, 12));

        if (htmlText.isEmpty()) {
            message.setText(" ");
        } else {
            Theme.setHtmlNote(message, htmlText, textWidth);
        }

        resized();
    }

    /** Turns the Resend link on or off. */
    private void setResendEnabled(boolean enabled) {

        resendButton.setEnabled(enabled);
        resendButton.setCursor(enabled
                ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)
                : Cursor.getDefaultCursor());
    }

    /** Updates the layout after the box changed size. */
    private void resized() {

        revalidate();

        if (onResize != null) {
            onResize.run();
        }
    }

    /** Lets only digits into the code box (at most 12). */
    private static final class DigitsOnly extends DocumentFilter {

        private static final int MAX = 12;

        /** Typed text goes through replace below. */
        @Override
        public void insertString(FilterBypass fb, int offset, String text, AttributeSet attr)
                throws BadLocationException {
            replace(fb, offset, 0, text, attr);
        }

        /** Keeps only digits, and no more than MAX of them. */
        @Override
        public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
                throws BadLocationException {

            String digits = text == null ? "" : text.replaceAll("\\D", "");
            int room = MAX - (fb.getDocument().getLength() - length);

            if (digits.length() > room) {
                digits = digits.substring(0, Math.max(0, room));
            }

            super.replace(fb, offset, length, digits, attrs);
        }
    }
}
