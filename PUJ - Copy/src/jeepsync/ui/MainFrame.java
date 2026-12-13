package jeepsync.ui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.EnumMap;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

import jeepsync.exception.AccessDeniedException;
import jeepsync.model.SystemModule;
import jeepsync.model.User;
import jeepsync.service.JeepSyncSystem;

/**
 * The main window: the blue sidebar on the left and the open page on the right.
 *
 * The sidebar shows only the modules the user's role allows
 * (user.getAllowedModules()), in the same order as the website.
 */
public class MainFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    private static final int SIDEBAR_WIDTH = 250;
    private static final Color MENU_ACTIVE_TEXT = Theme.BLUE;

    private final User user;
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel pages = new JPanel(cardLayout);
    private final Map<SystemModule, BasePanel> panels = new EnumMap<>(SystemModule.class);
    private final Map<SystemModule, JButton> menuButtons = new EnumMap<>(SystemModule.class);
    private final Map<SystemModule, JScrollPane> pageScrolls = new EnumMap<>(SystemModule.class);

    private final Avatar avatar;
    private final JLabel nameLabel;
    private SystemModule currentModule;

    /** the step-by-step look at the pages, over the whole window */
    private final AppTour tour;

    /** The main window for this user. */
    public MainFrame(User user) {

        super("JeepSync \u2013 " + user.getRole());

        this.user = user;
        this.avatar = new Avatar(user.getInitials(), 46);
        this.nameLabel = Theme.label(user.getUsername(), Font.BOLD, 15, Color.WHITE);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        Theme.useLogoAsIcon(this);

        for (SystemModule module : user.getAllowedModules()) {

            BasePanel panel = createPanel(module);
            panels.put(module, panel);

            JScrollPane scroll = new JScrollPane(panel);
            scroll.setBorder(null);
            scroll.getViewport().setBackground(Color.WHITE);
            scroll.getVerticalScrollBar().setUnitIncrement(18);

            pages.add(scroll, module.name());
            pageScrolls.put(module, scroll);
        }

        JPanel root = new JPanel(new BorderLayout());
        root.add(buildSidebar(), BorderLayout.WEST);
        root.add(pages, BorderLayout.CENTER);

        setContentPane(root);
        setSize(1320, 860);
        setMinimumSize(new Dimension(1100, 680));
        setLocationRelativeTo(null);

        // everyone starts on the Dashboard
        showModule(SystemModule.DASHBOARD);

        tour = new AppTour(this, user);
        setGlassPane(tour);
    }

    // ======================================================
    //  APP TOUR
    // ======================================================

    /** After signing in: the tour's Welcome box, unless this account already finished or skipped it. */
    public void offerTour() {
        SwingUtilities.invokeLater(tour::offer);
    }

    /** About -> "Start the tour again". */
    private void startTour() {
        tour.restart();
    }

    /** The page that is open now. */
    SystemModule getCurrentModule() {
        return currentModule;
    }

    /** A page's button in the sidebar (null if this role doesn't have it). */
    JButton menuButtonOf(SystemModule module) {
        return menuButtons.get(module);
    }

    /** The scroll box a page is shown in (null if this role doesn't have it). */
    JScrollPane pageScrollOf(SystemModule module) {
        return pageScrolls.get(module);
    }

    @Override
    public void dispose() {

        if (tour != null) {
            tour.dispose();
        }

        super.dispose();
    }

    /** Makes the page for a sidebar item. */
    private BasePanel createPanel(SystemModule module) {

        switch (module) {

            case DASHBOARD:
                return new DashboardPanel(user);

            case FARE_CALCULATOR:
                return new FareCalculatorPanel();

            case TRIP_VIEWER:
                return new TripViewerPanel(user);

            case EXPENSE_VIEWER:
                return new ExpenseViewerPanel(user);

            case REPORT_VIEWER:
                return new ReportViewerPanel(user);

            case PROFILE:
                return new ProfilePanel(user, this::updateUserBox, this::logout);

            case ABOUT:
                return new AboutPanel(user, this::startTour);

            default:
                throw new IllegalArgumentException("Unknown module: " + module);
        }
    }

    /** Opens a page; pages outside the user's role can never be opened. */
    public void showModule(SystemModule module) {

        if (!user.canAccess(module)) {
            throw new AccessDeniedException(user.getRole() + " accounts cannot open " + module + ".");
        }

        currentModule = module;
        panels.get(module).refresh();
        cardLayout.show(pages, module.name());

        for (Map.Entry<SystemModule, JButton> entry : menuButtons.entrySet()) {
            styleMenuButton(entry.getValue(), entry.getKey() == module);
        }
    }

    // ======================================================
    //  SIDEBAR
    // ======================================================

    private JPanel buildSidebar() {

        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(Theme.BLUE);
        sidebar.setPreferredSize(new Dimension(SIDEBAR_WIDTH, 100));
        sidebar.setBorder(new EmptyBorder(24, 16, 18, 16));

        StackPanel top = new StackPanel();

        // the small logo beside "JeepSync" (just the name if icons/logo.png is missing)
        JLabel logo = Theme.label("JeepSync", Font.BOLD, 26, Color.WHITE);
        logo.setIcon(Theme.logoIcon(36));
        logo.setIconTextGap(10);
        logo.setBorder(new EmptyBorder(0, 6, 0, 0));
        top.addRow(logo);

        int gap = 22;

        for (SystemModule module : user.getAllowedModules()) {

            JButton button = AppTour.mark(menuButton(module), "menu");
            menuButtons.put(module, button);
            top.addRow(button, gap);
            gap = 8;
        }

        StackPanel bottom = AppTour.mark(new StackPanel(), "account");
        bottom.addRow(buildUserBox());

        JButton logout = AppTour.mark(Theme.dangerButton("Logout"), "logout");
        logout.addActionListener(e -> logout());
        bottom.addRow(logout, 14);

        sidebar.add(top, BorderLayout.NORTH);
        sidebar.add(bottom, BorderLayout.SOUTH);

        return sidebar;
    }

    /** A sidebar button for one page. */
    private JButton menuButton(SystemModule module) {

        JButton button = new JButton(module.getLabel());

        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setFocusPainted(false);
        button.setBorder(new EmptyBorder(13, 18, 13, 18));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.addActionListener(e -> showModule(module));

        button.addMouseListener(new MouseAdapter() {

            // Hover color, unless it is the page being shown.
            @Override
            public void mouseEntered(MouseEvent e) {

                if (module != currentModule) {
                    button.setBackground(Theme.BLUE_HOVER);
                }
            }

            // Back to its normal color.
            @Override
            public void mouseExited(MouseEvent e) {
                styleMenuButton(button, module == currentModule);
            }
        });

        styleMenuButton(button, false);

        return button;
    }

    /** The open page is yellow with blue text, like the website. */
    private static void styleMenuButton(JButton button, boolean active) {

        button.setBackground(active ? Theme.YELLOW : Theme.BLUE);
        button.setForeground(active ? MENU_ACTIVE_TEXT : Color.WHITE);
        button.setFont(Theme.font(active ? Font.BOLD : Font.PLAIN, 15));
    }

    /** The box with the user's picture, name and role. */
    private JPanel buildUserBox() {

        JPanel box = new JPanel(new BorderLayout(12, 0));
        box.setBackground(new Color(0x2A57B6));
        box.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        StackPanel text = new StackPanel();
        text.addRow(nameLabel);
        text.addRow(Theme.label(user.getRole().toLowerCase(), Font.PLAIN, 13, new Color(0xDDDDDD)), 2);

        JPanel textBox = new JPanel(new BorderLayout());
        textBox.setOpaque(false);
        textBox.add(text, BorderLayout.CENTER);

        box.add(avatar, BorderLayout.WEST);
        box.add(textBox, BorderLayout.CENTER);

        return box;
    }

    /** After the Profile page changes the name, the sidebar initials follow. */
    private void updateUserBox() {
        avatar.setInitials(user.getInitials());
        nameLabel.setText(user.getUsername());
    }

    /** Signs out and goes back to the Welcome box. */
    private void logout() {

        // a guest's temporary records are thrown away here
        JeepSyncSystem.signOut();

        dispose();
        new LoginFrame().setVisible(true);
    }
}
