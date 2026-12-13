package jeepsync.ui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import jeepsync.model.User;

/**
 * About: what JeepSync is and who it is for, the App Tour box and
 * Download the app. Same text as the website's About page; every
 * role can open it.
 */
public class AboutPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final User user;

    /** Starts the app tour again (MainFrame). */
    private final Runnable onStartTour;

    /** Width (pixels) of the text in one of three boxes side by side (fits the smallest window). */
    private static final int THIRD_TEXT_WIDTH = 180;

    /** Width (pixels) of the Download the app text, beside the 64-pixel app icon. */
    private static final int INSTALL_TEXT_WIDTH = PAGE_TEXT_WIDTH - 100;

    /** Title and text of each Core Features box. */
    private static final String[][] FEATURES = {
            {"Fare Calculator",   "Instantly calculate jeepney fares using the Tanauan–Lipa fare matrix."},
            {"Driver Dashboard",  "Monitor collections, expenses, and daily earnings."},
            {"Owner Dashboard",   "Track driver performance, collections, and settlements."},
            {"Financial Reports", "Generate daily operational and boundary settlement reports."}
    };

    /** Title and text of each Platform Objectives box. */
    private static final String[][] OBJECTIVES = {
            {"Commuters", "Quick and accurate fare computation based on route distance and passenger category."},
            {"Drivers",   "Record passenger collections and operational fuel expenses."},
            {"Owners",    "Monitor boundary settlements, trip records, and financial reports."}
    };

    /**
     * Title, contact and text of each LTFRB box (numbers from LTFRB
     * announcements, 2026; the same as the website's About page).
     */
    private static final String[][] HOTLINES = {
            {"24/7 Hotline",  "1342",                    "Call any time, day or night."},
            {"Text or Viber", "0956 761 0739",           "Send photos or videos of what happened."},
            {"Email",         "complaints@ltfrb.gov.ph", "For a written complaint."}
    };

    /** The JeepSync website, where the app can be installed on phones and computers. */
    private static final String WEBSITE = "https://jeepsync-tanauan.netlify.app/";

    /** The About page for this user (the App Tour box says which pages the tour shows). */
    public AboutPanel(User user, Runnable onStartTour) {

        super("About", "What JeepSync is and who it is for.");

        this.user = user;
        this.onStartTour = onStartTour;

        // same order as the website's About page
        addSection(buildIntro());
        addSection(buildHotline());
        addSection(AppTour.mark(buildBoxes("Platform Objectives", OBJECTIVES, 3, THIRD_TEXT_WIDTH), "objectives"));
        addSection(AppTour.mark(buildBoxes("Core Features", FEATURES, 2, HALF_TEXT_WIDTH), "features"));
        addSection(buildTourReplay());   // guests get the tour too
        addSection(buildInstall());

        // the small print at the bottom (the Privacy Policy is on the website)
        addSection(centeredText(
                "JeepSync © 2026 · Tanauan–Lipa Route Management Platform"
                        + " · The Privacy Policy is on the JeepSync website.",
                13, Theme.GRAY, Font.PLAIN));
    }

    /** The logo beside "JeepSync", the tagline and a short description. */
    private JPanel buildIntro() {

        StackPanel content = new StackPanel();

        // the picture is a little taller than the 40-point name (like Sign In)
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        brand.setOpaque(false);

        ImageIcon picture = Theme.logoIcon(58);

        if (picture != null) {
            brand.add(new JLabel(picture));
        }

        brand.add(Theme.label("JeepSync", Font.BOLD, 40, Theme.BLUE));

        content.addRow(brand);
        content.addRow(centeredText(
                "Public Utility Jeepney Fare Calculation and Boundary-Based Management Platform",
                16, Theme.TEXT, Font.BOLD), 10);
        content.addRow(centeredText(
                "A platform for commuters, drivers, and jeepney owners"
                        + " operating along the Tanauan–Lipa route.",
                14, new Color(0x555555), Font.PLAIN), 8);

        return Theme.card(content);
    }

    /** A titled card with small boxes in a grid (title in red, text under it). */
    private static JPanel buildBoxes(String title, String[][] items, int columns, int textWidth) {

        JPanel grid = new JPanel(new GridLayout(0, columns, 16, 16));
        grid.setOpaque(false);

        for (String[] item : items) {

            StackPanel text = new StackPanel();
            text.addRow(Theme.label(item[0], Font.BOLD, 16, Theme.RED));
            text.addRow(Theme.note(item[1], textWidth), 6);

            // a light box with a thin border, like the website's
            JPanel box = new JPanel(new BorderLayout());
            box.setBackground(Theme.LIGHT);
            box.setBorder(Theme.outline(16, 18, 16, 18));
            box.add(text, BorderLayout.NORTH);

            grid.add(box);
        }

        StackPanel content = new StackPanel();
        content.addRow(Theme.sectionTitle(title));
        content.addRow(grid, 16);

        return Theme.card(content);
    }

    /** Where to report a jeepney: the LTFRB hotline, text / Viber number and email. */
    private static JPanel buildHotline() {

        // the marks name the parts the app tour points at (AppTour)
        JPanel grid = AppTour.mark(new JPanel(new GridLayout(0, 3, 16, 16)), "hotlineGrid");
        grid.setOpaque(false);

        for (String[] hotline : HOTLINES) {

            // the long email address is smaller so it fits the box
            boolean email = hotline[1].contains("@");

            StackPanel text = new StackPanel();
            text.addRow(Theme.label(hotline[0], Font.BOLD, 16, Theme.RED));
            text.addRow(Theme.label(hotline[1], Font.BOLD, email ? 14 : 22, Theme.BLUE), 6);
            text.addRow(Theme.note(hotline[2], THIRD_TEXT_WIDTH), 6);

            JPanel box = new JPanel(new BorderLayout());
            box.setBackground(Theme.LIGHT);
            box.setBorder(Theme.outline(16, 18, 16, 18));
            box.add(text, BorderLayout.NORTH);

            grid.add(box);
        }

        JLabel lead = Theme.note(
                "For overcharging, refusal to take passengers, reckless driving or any other"
                        + " complaint about a jeepney, contact the Land Transportation Franchising"
                        + " and Regulatory Board (LTFRB). Have the plate number, route, date and"
                        + " time ready.",
                PAGE_TEXT_WIDTH);
        lead.setForeground(new Color(0x555555));

        StackPanel content = new StackPanel();
        content.addRow(AppTour.mark(Theme.sectionTitle("LTFRB Official Hotline"), "hotlineTitle"));
        content.addRow(lead, 10);
        content.addRow(grid, 16);
        content.addRow(Theme.label(
                "If a number doesn't connect, check ltfrb.gov.ph for the latest contacts.",
                Font.PLAIN, 13, Theme.GRAY), 14);

        return Theme.card(content);
    }

    /** The App Tour box, above Download the app: "Start the tour again". */
    private JPanel buildTourReplay() {

        JButton start = AppTour.mark(Theme.primaryButton("Start the tour again"), "replayButton");
        start.setIcon(AppTour.restartArrow());
        start.setIconTextGap(8);
        start.addActionListener(e -> onStartTour.run());

        // a row of its own, so the button keeps its size
        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttonRow.setOpaque(false);
        buttonRow.add(start);

        String pages = user.isGuest() ? "the pages you can try as a guest"
                : "the pages in your " + user.getRole().toLowerCase() + " account";

        StackPanel text = new StackPanel();
        text.addRow(Theme.sectionTitle("App Tour"));
        text.addRow(Theme.note("A step-by-step look at " + pages + ". It takes a few minutes.",
                PAGE_TEXT_WIDTH), 6);
        text.addRow(buttonRow, 16);

        JPanel iconBox = new JPanel(new BorderLayout());
        iconBox.setOpaque(false);
        iconBox.add(new JLabel(AppTour.mapIcon()), BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(20, 0));
        content.setOpaque(false);
        content.add(iconBox, BorderLayout.WEST);
        content.add(text, BorderLayout.CENTER);

        // the app tour points at this box and its button (AppTour)
        return AppTour.mark(Theme.card(content), "tourCard");
    }

    /**
     * Download the app (like the website's box): the app icon beside the
     * title and text, then the Download app button. This desktop program is
     * already installed, so the button opens the JeepSync website, where a
     * phone or computer browser can install the web app.
     */
    private static JPanel buildInstall() {

        JLabel message = Theme.messageLabel();

        // the marks name the parts the app tour points at (AppTour)
        JButton download = AppTour.mark(Theme.primaryButton("Download app"), "downloadButton");
        download.setIcon(downloadArrow());
        download.setIconTextGap(8);
        download.addActionListener(e -> openWebsite(message));

        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttonRow.setOpaque(false);
        buttonRow.add(download);

        JLabel text = Theme.note(
                "Install JeepSync on your phone. The button opens the JeepSync website,"
                        + " where you can install it. It opens like a normal app and works offline.",
                INSTALL_TEXT_WIDTH);
        text.setForeground(new Color(0x555555));

        StackPanel words = new StackPanel();
        words.addRow(Theme.label("Download the app", Font.BOLD, 20, Theme.BLUE));
        words.addRow(text, 4);

        // the app icon on the left, centred beside the title and text
        JPanel head = new JPanel(new BorderLayout(16, 0));
        head.setOpaque(false);

        ImageIcon icon = appIcon();

        if (icon != null) {
            head.add(new JLabel(icon), BorderLayout.WEST);
        }

        head.add(words, BorderLayout.CENTER);

        StackPanel content = new StackPanel();
        content.addRow(head);
        content.addRow(buttonRow, 18);
        content.addRow(message, 10);

        return AppTour.mark(Theme.card(content), "install");
    }

    /** The logo in a light blue rounded square, like an app icon (null without the logo). */
    private static ImageIcon appIcon() {

        ImageIcon logo = Theme.logoIcon(56);

        if (logo == null) {
            return null;
        }

        int size = 64;

        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);

        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Theme.BLUE_LIGHT);
        g.fillRoundRect(0, 0, size - 1, size - 1, 30, 30);
        g.setColor(Theme.LINE);
        g.drawRoundRect(0, 0, size - 1, size - 1, 30, 30);
        g.drawImage(logo.getImage(), 4, 4, null);
        g.dispose();

        return new ImageIcon(image);
    }

    /** The download arrow on the button, drawn in the button's text colour. */
    private static Icon downloadArrow() {

        return new Icon() {

            @Override
            public int getIconWidth() {
                return 16;
            }

            @Override
            public int getIconHeight() {
                return 16;
            }

            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {

                // the website's arrow (24 x 24) drawn at 16 x 16
                Path2D arrow = new Path2D.Float();
                arrow.moveTo(8, 2.7);           // the stem
                arrow.lineTo(8, 10);
                arrow.moveTo(4.7, 6.7);         // the arrow head
                arrow.lineTo(8, 10);
                arrow.lineTo(11.3, 6.7);
                arrow.moveTo(3.3, 13.3);        // the line it lands on
                arrow.lineTo(12.7, 13.3);

                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.setColor(c.getForeground());
                g2.translate(x, y);
                g2.draw(arrow);
                g2.dispose();
            }
        };
    }

    /** Opens the website in the computer's browser (or says the address). */
    private static void openWebsite(JLabel message) {

        try {

            if (Desktop.isDesktopSupported()
                    && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {

                Desktop.getDesktop().browse(new URI(WEBSITE));

                Theme.success(message,
                        "The website opened in your browser. Install JeepSync from there.");
                return;
            }

        } catch (IOException | URISyntaxException | UnsupportedOperationException
                 | SecurityException e) {
            // no browser could be opened: say the address instead (below)
        }

        Theme.info(message, "Open " + WEBSITE + " in your browser to install JeepSync.");
    }

    /** Centred text that wraps inside the page's width. */
    private static JComponent centeredText(String text, int size, Color color, int style) {

        // Swing's html draws a CSS "px" 1.3 times wider (see Theme.setHtmlNote)
        int cssWidth = Math.round(PAGE_TEXT_WIDTH / 1.3f);

        JLabel label = Theme.label(
                "<html><div style='text-align:center;width:" + cssWidth + "px'>"
                        + Theme.html(text) + "</div></html>",
                style, size, color);
        label.setHorizontalAlignment(SwingConstants.CENTER);

        return label;
    }

    /** Nothing to reload: the text never changes while this user is signed in. */
    @Override
    public void refresh() {
        // the page is made again for each sign-in (MainFrame)
    }
}
