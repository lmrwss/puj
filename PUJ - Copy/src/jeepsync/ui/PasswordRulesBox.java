package jeepsync.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;

import jeepsync.util.PasswordUtil;

/**
 * The "Password Requirements" box, used on Create Account and on the Profile
 * page. Each rule turns green with a check mark once the password meets it.
 */
public class PasswordRulesBox extends JPanel {

    private static final long serialVersionUID = 1L;

    private final JLabel[] ruleLabels = new JLabel[PasswordUtil.RULES.length];

    /** The list of password rules. */
    public PasswordRulesBox() {

        super(new BorderLayout());

        StackPanel rules = new StackPanel();
        rules.addRow(Theme.label("Password Requirements", Font.BOLD, 14, Theme.TEXT));

        for (int i = 0; i < ruleLabels.length; i++) {

            ruleLabels[i] = Theme.label(" ", Font.PLAIN, 14, Theme.RED);
            ruleLabels[i].setFont(Theme.symbolFont(Font.PLAIN, 14));   // has check marks
            rules.addRow(ruleLabels[i], 4);
        }

        setBackground(new Color(0xF8F9FA));
        setBorder(Theme.outline(12, 14, 12, 14));
        add(rules);

        showRulesFor("");
    }

    /** Updates the rules every time the password field changes. */
    public void follow(JPasswordField field) {

        Theme.onTextChange(field, () -> showRulesFor(new String(field.getPassword())));
        showRulesFor(new String(field.getPassword()));
    }

    /** Marks each rule as met (green check) or not yet (red cross). */
    public void showRulesFor(String password) {

        boolean[] passed = PasswordUtil.checkRules(password);
        Font font = ruleLabels[0].getFont();
        boolean hasMarks = font.canDisplay('\u2713') && font.canDisplay('\u2717');

        for (int i = 0; i < ruleLabels.length; i++) {

            String mark = passed[i]
                    ? (hasMarks ? "\u2713 " : "[ok] ")
                    : (hasMarks ? "\u2717 " : "[  ] ");

            ruleLabels[i].setText(mark + PasswordUtil.RULES[i]);
            ruleLabels[i].setForeground(passed[i] ? Theme.GREEN : Theme.RED);
        }
    }
}
