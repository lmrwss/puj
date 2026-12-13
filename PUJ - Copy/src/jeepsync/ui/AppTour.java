package jeepsync.ui;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.font.TextAttribute;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.function.Supplier;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.table.JTableHeader;

import jeepsync.exception.DataStorageException;
import jeepsync.model.Driver;
import jeepsync.model.Owner;
import jeepsync.model.SystemModule;
import jeepsync.model.User;
import jeepsync.service.JeepSyncSystem;

/**
 * THE APP TOUR: a step-by-step look at the pages in the signed-in
 * account's menu (commuter, driver, owner or guest), with the same
 * steps and words as the website's tour (js/tutorial.js).
 *
 * It lies over the main window (its "glass pane"): a dark layer with a
 * spotlight on each part, a pointer that moves to it, and a box that
 * explains it, with Step X of Y, a progress bar, and Next, Previous and
 * Skip tour. The window under it can't be used until the tour closes.
 *
 * WHEN IT OPENS
 * - By itself after a successful Sign In or Continue as Guest, if this
 *   account hasn't finished (or skipped) the tour yet (LoginFrame).
 *   Creating an account never opens it: Create Account goes back to
 *   Sign In first.
 * - About -> "Start the tour again", any time.
 *
 * SAVED
 * - Finishing or skipping saves the account in the "finished_tours"
 *   table (JeepSyncSystem.finishTour). A guest's is only remembered until
 *   Logout, so every new guest session gets the tour again.
 *
 * Pages name the parts the tour points at with AppTour.mark(component, name).
 */
public final class AppTour extends JComponent {

    private static final long serialVersionUID = 1L;

    /** the client property that names a part of a page for the tour */
    private static final String MARK = "jeepsync.tour";

    // the website's tour colours
    private static final Color DIM = new Color(6, 18, 46);
    private static final double DIM_ALPHA = 0.7;
    private static final Color TEXT_GRAY = new Color(0x555555);
    private static final Color NEXT_HOVER = new Color(0x002A80);
    private static final Color ROLE_BACK = new Color(0xFFF6CC);
    private static final Color ROLE_TEXT = new Color(0x7A5B00);
    private static final Color[] FLAG = { Theme.BLUE, Theme.RED, Theme.YELLOW };

    private static final int TIP_WIDTH = 360;
    private static final int TIP_MIN_WIDTH = 280;
    private static final int CARD_WIDTH = 440;

    /** the pointer (the website's arrow, drawn in a 32 x 32 box, shown 34 px wide) */
    private static final Path2D ARROW = new Path2D.Double();

    static {
        ARROW.moveTo(5, 3);
        ARROW.lineTo(5, 25.5);
        ARROW.lineTo(11, 20);
        ARROW.lineTo(15.2, 29);
        ARROW.lineTo(19.4, 27.1);
        ARROW.lineTo(15.3, 18.4);
        ARROW.lineTo(23.5, 18.4);
        ARROW.closePath();
    }

    /** what the tour is showing */
    private enum Mode { OFF, CARD, SPOT }

    private enum Kind { NEXT, PREV, SKIP }

    /** Names a part of a page, so a tour step can find it. */
    public static <T extends JComponent> T mark(T component, String name) {
        component.putClientProperty(MARK, name);
        return component;
    }

    // ======================================================
    //  THE STEPS
    // ======================================================

    /** One part of a page: a whole component, or an area inside it (table rows). */
    private static final class Part {

        final Component component;
        final Rectangle area;

        Part(Component component, Rectangle area) {
            this.component = component;
            this.area = area;
        }
    }

    /** One step: the page it is on, what the spotlight goes around, and its words. */
    private static final class Step {

        final SystemModule page;
        final boolean sidebar;
        final String title;
        final String text;
        final Supplier<List<Part>> target;
        final Supplier<List<Part>> point;   // where the pointer taps (default: the target)

        Step(SystemModule page, boolean sidebar, String title, String text,
             Supplier<List<Part>> target, Supplier<List<Part>> point) {

            this.page = page;
            this.sidebar = sidebar;
            this.title = title;
            this.text = text;
            this.target = target;
            this.point = point;
        }
    }

    private final MainFrame frame;
    private final User user;
    private final boolean guest;
    private final String role;   // "driver", "guest", ...
    private final List<Step> steps;

    // ---------- where the tour is ----------
    private Mode mode = Mode.OFF;
    private int current = -1;
    private int run;               // bumped to cancel a step that is still moving
    private boolean asking;        // the Skip question is open
    private boolean keyboardUsed;  // focus rings only after a key was pressed

    // ---------- moving parts ----------
    private final Timer ticker = new Timer(15, e -> tick());
    private final Tween spot = new Tween(5, false);       // x, y, width, height, corner radius
    private final Tween pointer = new Tween(2, false);    // the arrow's tip
    private final Tween spotShown = new Tween(1, true);
    private final Tween dimShown = new Tween(1, true);
    private final Tween tipShown = new Tween(1, true);
    private final Tween cardShown = new Tween(1, true);
    private final Tween progress = new Tween(1, false);
    private final Tween scroll = new Tween(1, false);
    private JViewport scrolling;   // the page being scrolled by "scroll"
    private long tapStart = -1;
    private long checkStart = -1;  // the done box's check mark draws itself
    private final List<Bit> confetti = new ArrayList<>();
    private final Random random = new Random();
    private long lastTick;

    // ---------- the step box and the two cards ----------
    private final TipBox tip = new TipBox();
    private String tipSideName = "dock";   // where the step box is: bottom, top, right, left or dock
    private int tipX;
    private int tipY;
    private int caretAt;

    private final CardBox welcome = new CardBox();
    private final CardBox done = new CardBox();
    private final JLabel welcomeTitle = centered(Font.BOLD, 24, Theme.BLUE);
    private final JLabel welcomeText = centered(Font.PLAIN, 15, TEXT_GRAY);
    private final JLabel welcomeMeta = centered(Font.PLAIN, 13, Theme.GRAY);
    private final JLabel doneTitle = centered(Font.BOLD, 24, Theme.BLUE);
    private final JLabel doneText = centered(Font.PLAIN, 15, TEXT_GRAY);
    private final TourButton welcomeSkip = new TourButton("Skip for now", Kind.PREV, true);
    private final TourButton welcomeStart = new TourButton("Start tour", Kind.NEXT, true);
    private final TourButton restart = new TourButton("Restart tour", Kind.PREV, true);
    private final TourButton home = new TourButton("Go to Dashboard", Kind.NEXT, true);
    private final CheckMark check = new CheckMark();

    private final Timer resizeTimer = new Timer(150, e -> afterResize());

    /** The tour for this window and account (hidden until it starts). */
    AppTour(MainFrame frame, User user) {

        this.frame = frame;
        this.user = user;
        this.guest = user.isGuest();
        this.role = guest ? "guest" : user.getRole().toLowerCase(Locale.ROOT);
        this.steps = buildSteps();

        setLayout(null);
        setOpaque(false);
        setVisible(false);
        setFocusable(true);
        setFocusCycleRoot(true);

        buildCards();

        tip.setVisible(false);
        add(tip);
        add(welcome);
        add(done);

        tip.next.addActionListener(e -> {
            if (current >= steps.size() - 1) {
                finish();
            } else {
                goTo(current + 1, 1);
            }
        });
        tip.prev.addActionListener(e -> {
            if (current > 0) {
                goTo(current - 1, -1);
            }
        });
        tip.skip.addActionListener(e -> askSkip());
        welcomeSkip.addActionListener(e -> askSkip());
        welcomeStart.addActionListener(e -> startTour(0));
        restart.addActionListener(e -> startTour(0));
        home.addActionListener(e -> goHome());

        // the window under the tour can't be clicked; the mouse wheel still scrolls the page
        MouseAdapter blocker = new MouseAdapter() {

            @Override
            public void mousePressed(MouseEvent e) {
                keyboardUsed = false;
            }

            @Override
            public void mouseWheelMoved(MouseWheelEvent e) {
                wheel(e);
            }
        };
        addMouseListener(blocker);
        addMouseMotionListener(blocker);
        addMouseWheelListener(blocker);

        addComponentListener(new ComponentAdapter() {

            // a new window size measures the step again
            @Override
            public void componentResized(ComponentEvent e) {
                if (mode != Mode.OFF) {
                    resizeTimer.restart();
                }
            }
        });

        resizeTimer.setRepeats(false);

        KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(keys);
    }

    /** Stops listening to the keyboard when the window closes. */
    void dispose() {
        close();
        KeyboardFocusManager.getCurrentKeyboardFocusManager().removeKeyEventDispatcher(keys);
    }

    /**
     * Each role's tour goes through every part of its pages, in the order of its menu
     * (same as the website, without its file transfer).
     */
    private List<Step> buildSteps() {

        SystemModule dashboard = SystemModule.DASHBOARD;
        SystemModule fare = SystemModule.FARE_CALCULATOR;
        SystemModule trip = SystemModule.TRIP_VIEWER;
        SystemModule expense = SystemModule.EXPENSE_VIEWER;
        SystemModule report = SystemModule.REPORT_VIEWER;
        SystemModule profile = SystemModule.PROFILE;
        SystemModule about = SystemModule.ABOUT;

        Step menu = new Step(dashboard, true, "Your menu",
                (guest ? "Every page you can try as a guest is listed here."
                       : "Every page your " + role + " account can open is listed here.")
                        + " The page you're on is shown in yellow.",
                () -> marked("menu"), this::activeMenu);

        Step matrix = new Step(dashboard, false, "Route Fare Matrix",
                "The official fares for every stop, from km 0 to km 17, for Regular and for "
                        + "Senior/Student/PWD passengers. Use Route Direction to switch between "
                        + "Lipa → Tanauan and Tanauan → Lipa.",
                () -> join(marked("matrixTitle"), marked("matrixDirection"), rows("matrixTable", 4)),
                () -> marked("routeDirection"));

        Step fareStep = new Step(fare, false, "Fare Calculator",
                "Choose where the trip starts (From), where it ends (To) and the passenger type, "
                        + "then click Calculate Fare.",
                () -> marked("fareForm"), () -> marked("calculate"));

        Step fareResult = new Step(fare, false, "Computed Fare",
                "The fare for the trip you chose, taken from the official fare matrix. Students, "
                        + "senior citizens and PWDs pay the lower discounted fare.",
                () -> marked("fareResult"), null);

        Step tripSummary = new Step(trip, false, "Trip totals",
                "Total Passengers counts the trips you've recorded and Total Collection adds up "
                        + "their fares. Both change as you record, edit or delete trips.",
                () -> marked("tripSummary"), null);

        Step recordTrip = new Step(trip, false, "Record a passenger trip",
                "Pick the passenger's current location, destination and passenger type. "
                        + "The fare fills in by itself; click Record Trip to save it.",
                () -> marked("recordTrip"), () -> marked("recordButton"));

        Step tripRecords = new Step(trip, false, "Your trip records",
                "Every trip you've recorded. Search by place, filter by passenger type or "
                        + "change the order. Edit Selected fixes a mistake; Delete Selected removes a trip.",
                () -> join(marked("tripTitle"), marked("tripToolbar"), rows("tripTable", 2)),
                () -> marked("tripSearch"));

        Step clearTrips = new Step(trip, false, "Clear all trips",
                "The count shows how many trips are listed. Clear All Trips deletes every trip "
                        + "and resets the totals. It asks you first, because it can't be undone.",
                () -> marked("tripFooter"), () -> marked("clearTrips"));

        Step expenseSummary = new Step(expense, false, "Expense totals",
                "Total Expenses adds up every expense you've entered, with today's amount under it. "
                        + "Total Transactions counts the entries.",
                () -> marked("expenseSummary"), null);

        Step expenses = new Step(expense, false, "Add your expenses",
                "Click + Add Expense for fuel, maintenance and other costs: the date, what it was "
                        + "for, how you paid and the amount. Export CSV saves the list as a "
                        + "spreadsheet file.",
                () -> marked("expenseHeader"), () -> marked("addExpense"));

        Step expenseRecords = new Step(expense, false, "Your expense records",
                "Every expense you've entered. Search by description or change the order. Select "
                        + "a row, then click Edit Selected to fix it or Delete Selected to remove it.",
                () -> join(marked("expenseToolbar"), rows("expenseTable", 2)),
                () -> marked("expenseSearch"));

        Step reportCards = new Step(report, false, "Today's report",
                guest
                    ? "The day at a glance from the trips and expenses you try: passengers, collection, "
                      + "expenses, the boundary fee and the driver's income. Settlement Status shows "
                      + "whether the boundary is covered."
                    : "Your day at a glance: passengers, collection, expenses, the boundary fee and "
                      + "your income. Settlement Status shows whether today's boundary is covered.",
                () -> marked("reportCards"), null);

        Step settlement = new Step(report, false, "Boundary settlement",
                "Choose the owner you drive for. Your expenses and the owner's boundary fee "
                        + "are taken from the collection; what's left is your income.",
                () -> marked("settlement"), () -> marked("ownerSelect"));

        Step guestSettlement = new Step(report, false, "Try a boundary settlement",
                "Type any boundary fee and click Update Boundary Fee. The expenses and the "
                        + "boundary fee are taken from the collection; what's left is the driver's "
                        + "income. It's cleared when you log out.",
                () -> marked("settlement"), () -> marked("feeField"));

        Step ownerCards = new Step(report, false, "All your jeepneys today",
                "Passengers, collection, expenses and boundary fees of every jeepney that "
                        + "drives for you, added together. Settlement Status shows how many have "
                        + "covered their boundary.",
                () -> marked("reportCards"), null);

        Step jeepneys = new Step(report, false, "Reports by jeepney",
                "One row for each driver who chose you as their owner, with today's figures "
                        + "and status. Select a row and click View Selected Receipt to see that "
                        + "driver's full report.",
                () -> marked("jeepneys"), () -> marked("viewJeepney"));

        Step ownerFee = new Step(report, false, "Your boundary fee",
                "Set the fixed amount each driver pays you per day, then click Update Boundary Fee.",
                () -> marked("settlement"), () -> marked("feeField"));

        Step typeTable = new Step(report, false, "Collection by passenger type",
                (user instanceof Owner
                    ? "Today's passengers of all your jeepneys by type: Regular, Student, Senior Citizen and PWD."
                    : "Today's passengers by type: Regular, Student, Senior Citizen and PWD.")
                        + " Collected is what each group paid; Discount Given is how much less than "
                        + "the regular fare they paid.",
                () -> marked("typeTable"), null);

        Step receipt = new Step(report, false, "Today's receipt",
                guest
                    ? "View Receipt shows today's full breakdown from what you entered, ready to "
                      + "export to a file."
                    : user instanceof Owner
                    ? "View Receipt shows today's full breakdown for all your jeepneys, ready to "
                      + "export to a file."
                    : "View Receipt shows today's full breakdown, ready to export to a file. At the "
                      + "end of your shift, click Save Today's Report to keep it under Saved Reports.",
                () -> marked("receipt"), () -> marked("viewReceipt"));

        Step savedReports = new Step(report, false, "Saved reports",
                guest
                    ? "Drivers keep their saved daily reports here. Guests can't save reports: "
                      + "create a driver account to keep yours."
                    : (user instanceof Owner ? "The daily reports your drivers saved."
                                             : "The daily reports you've saved.")
                      + " Select one and click View Selected to open it, or Delete Selected to "
                      + "remove one you no longer need.",
                () -> marked("savedReports"), () -> marked("viewSaved"));

        // Profile: only the password and delete boxes (registered accounts)
        Step password = new Step(profile, false, "Change your password",
                "Type your current password, then the new one twice. The rules under them turn "
                        + "green as the new password meets each one.",
                () -> marked("password"), () -> marked("updatePassword"));

        Step deleteAccount = new Step(profile, false, "Delete your account",
                "Deletes your account for good; it can't be undone."
                        + (user instanceof Driver ? " Your trips, expenses and saved reports go with it."
                           : user instanceof Owner ? " Drivers who chose you will need to choose a new owner."
                           : "")
                        + " Type your password to confirm.",
                () -> marked("deleteAccount"), () -> marked("deleteButton"));

        Step aboutStep = new Step(about, false, "About and the LTFRB hotline",
                "Report overcharging, refusal to take passengers or reckless driving to the "
                        + "LTFRB using these numbers.",
                () -> join(marked("hotlineTitle"), marked("hotlineGrid")), null);

        Step objectives = new Step(about, false, "Who JeepSync is for",
                "Commuters get quick, accurate fares. Drivers record their collections and "
                        + "expenses. Owners monitor boundary settlements, trips and reports.",
                () -> marked("objectives"), null);

        Step features = new Step(about, false, "Core features",
                "What JeepSync does: the Fare Calculator, the driver and owner dashboards, and "
                        + "the daily boundary settlement reports.",
                () -> marked("features"), null);

        // on About, under Core Features (above Download the app)
        Step replay = new Step(about, false, "See this tour again",
                "Forgot where something is? Click Start the tour again here any time.",
                () -> marked("tourCard"), () -> marked("replayButton"));

        Step install = new Step(about, false, "Download the app",
                "Install JeepSync on your phone: the Download app button opens the JeepSync "
                        + "website, where you can install it. It opens like a normal app and works offline.",
                () -> marked("install"), () -> marked("downloadButton"));

        Step account = new Step(about, true, "Your account",
                guest
                    ? "You're using JeepSync as a guest. Click Logout when you're done: "
                      + "everything you entered as a guest is removed."
                    : "Your username and account type are shown here. Click Logout when you're "
                      + "done, especially on a shared computer.",
                () -> marked("account"), () -> marked("logout"));

        // every page from top to bottom; About ends with the account box in the sidebar
        List<Step> list = new ArrayList<>(Arrays.asList(menu, matrix, fareStep, fareResult));

        if (guest || user instanceof Driver) {
            list.addAll(Arrays.asList(tripSummary, recordTrip, tripRecords, clearTrips,
                    expenseSummary, expenses, expenseRecords,
                    reportCards, guest ? guestSettlement : settlement, typeTable, receipt, savedReports));
        } else if (user instanceof Owner) {
            list.addAll(Arrays.asList(ownerCards, jeepneys, ownerFee, typeTable, receipt, savedReports));
        }

        // Profile: guests have no password and no account to delete, so no steps there
        if (!guest) {
            list.add(password);
            list.add(deleteAccount);
        }

        list.addAll(Arrays.asList(aboutStep, objectives, features, replay, install, account));

        return list;
    }

    /** How many steps this account's tour has. */
    int stepCount() {
        return steps.size();
    }

    // ======================================================
    //  FINDING THE PARTS
    // ======================================================

    /** Every part marked with this name that is on screen, in page order. */
    private List<Part> marked(String name) {

        List<Part> parts = new ArrayList<>();
        collect(frame.getContentPane(), name, parts);

        return parts;
    }

    private static void collect(Component component, String name, List<Part> parts) {

        if (!component.isShowing()) {
            return;
        }

        if (component instanceof JComponent
                && name.equals(((JComponent) component).getClientProperty(MARK))
                && component.getWidth() > 0 && component.getHeight() > 0) {

            parts.add(new Part(component, null));
        }

        if (component instanceof Container) {

            for (Component child : ((Container) component).getComponents()) {
                collect(child, name, parts);
            }
        }
    }

    /** A marked table's header and its first rows. */
    private List<Part> rows(String name, int count) {

        List<Part> parts = new ArrayList<>();

        for (Part part : marked(name)) {

            if (!(part.component instanceof JTable)) {
                continue;
            }

            JTable table = (JTable) part.component;
            JTableHeader header = table.getTableHeader();

            if (header != null && header.isShowing()) {
                parts.add(new Part(header, null));
            }

            int last = Math.min(count, table.getRowCount()) - 1;

            if (last >= 0 && table.getColumnCount() > 0) {

                Rectangle area = table.getCellRect(0, 0, true)
                        .union(table.getCellRect(last, table.getColumnCount() - 1, true));

                parts.add(new Part(table, area));
            }
        }

        return parts;
    }

    /** The open page's button in the sidebar. */
    private List<Part> activeMenu() {

        JButton button = frame.menuButtonOf(frame.getCurrentModule());

        return button == null ? Collections.<Part>emptyList()
                              : Collections.singletonList(new Part(button, null));
    }

    @SafeVarargs
    private static List<Part> join(List<Part>... lists) {

        List<Part> all = new ArrayList<>();

        for (List<Part> list : lists) {
            all.addAll(list);
        }

        return all;
    }

    // ======================================================
    //  MEASURING AND PLACING
    //  Everything is in tour pixels: the tour covers the window.
    // ======================================================

    /** Where a part is on the tour; scroll boxes inside the page cut it to what they show. */
    private Rectangle rectOf(Part part, JViewport page) {

        Component component = part.component;
        Rectangle area = part.area != null ? part.area
                : new Rectangle(0, 0, component.getWidth(), component.getHeight());

        Rectangle rect = SwingUtilities.convertRectangle(component, area, this);

        for (Container parent = component.getParent(); parent != null; parent = parent.getParent()) {

            if (parent instanceof JViewport && parent != page) {

                Rectangle shown = SwingUtilities.convertRectangle(parent,
                        new Rectangle(0, 0, parent.getWidth(), parent.getHeight()), this);

                rect = rect.intersection(shown);
            }
        }

        return rect;
    }

    private Rectangle unionOf(List<Part> parts, JViewport page) {

        Rectangle all = null;

        for (Part part : parts) {

            Rectangle rect = rectOf(part, page);

            if (rect.width > 0 && rect.height > 0) {
                all = all == null ? rect : all.union(rect);
            }
        }

        return all;
    }

    /** The part of the tour the page's spotlight may use (the visible page, or the whole window). */
    private Rectangle boundsFor(JViewport page) {

        if (page == null) {
            return new Rectangle(6, 6, getWidth() - 12, getHeight() - 12);
        }

        Rectangle shown = SwingUtilities.convertRectangle(page,
                new Rectangle(0, 0, page.getWidth(), page.getHeight()), this);

        return new Rectangle(shown.x, shown.y + 6, shown.width, shown.height - 12);
    }

    /** Where the targets will be after scrolling the page down by "delta". */
    private double[] spotRect(Rectangle targets, int delta, Rectangle bounds) {

        int pad = 8;

        double left = Math.max(targets.x - pad, 6);
        double right = Math.min(targets.x + targets.width + pad, getWidth() - 6);
        double top = Math.max(targets.y - delta - pad, bounds.y);
        double bottom = Math.max(Math.min(targets.y + targets.height - delta + pad,
                bounds.y + bounds.height), top + 24);

        return new double[] { left, top, right - left, bottom - top };
    }

    private Point pointFor(Rectangle at, int delta, double[] r) {

        double x = at.x + Math.min(at.width / 2.0, 56);
        double y = at.y - delta + Math.min(at.height / 2.0, 26);

        return new Point(
                (int) Math.round(clamp(x, r[0] + 6, r[0] + r[2] - 10)),
                (int) Math.round(clamp(y, r[1] + 6, r[1] + r[3] - 10)));
    }

    /** How far to scroll the page so the target (and the step box) are in view. */
    private int scrollDelta(Rectangle targets, int tipHeight, JViewport page) {

        Rectangle shown = SwingUtilities.convertRectangle(page,
                new Rectangle(0, 0, page.getWidth(), page.getHeight()), this);

        int top = targets.y - shown.y;
        int h = targets.height;
        int minTop = 24;
        int room = shown.height - 24 - minTop;
        int pair = h + 26 + tipHeight;

        int want = pair <= room ? minTop + (room - pair) / 2
                 : h <= room ? minTop + (room - h) / 2
                 : minTop;

        int scrollTop = page.getViewPosition().y;
        int max = Math.max(0, page.getViewSize().height - page.getExtentSize().height);

        return (int) clamp(top - want, -scrollTop, max - scrollTop);
    }

    /** Beside the spotlight when there is room; otherwise in a corner. */
    private void placeTip(double[] r, Point p, boolean inSidebar) {

        int w = getWidth();
        int h = getHeight();
        int m = 12;
        int gap = 18;
        int minTop = 12;

        int tw = Math.min(TIP_WIDTH, w - 24);
        int th = tip.heightFor(tw);

        double rTop = r[1];
        double rLeft = r[0];
        double rRight = r[0] + r[2];
        double rBottom = r[1] + r[3];

        String side = null;
        int left = 0;
        int top = 0;

        String[] order = inSidebar
                ? new String[] { "right", "bottom", "top", "left" }
                : new String[] { "bottom", "top", "right", "left" };

        for (String option : order) {

            if (option.equals("bottom") && rBottom + gap + th <= h - m) {

                side = option;
                top = (int) (rBottom + gap);
                left = (int) clamp(p.x - 44, m, w - tw - m);

            } else if (option.equals("top") && rTop - gap - th >= minTop) {

                side = option;
                top = (int) (rTop - gap - th);
                left = (int) clamp(p.x - 44, m, w - tw - m);

            } else if (option.equals("right") || option.equals("left")) {

                int room = option.equals("right")
                        ? (int) (w - m - (rRight + gap))
                        : (int) (rLeft - gap - m);

                int sideWidth = Math.min(TIP_WIDTH, room);

                if (sideWidth >= TIP_MIN_WIDTH) {

                    tw = sideWidth;
                    th = tip.heightFor(tw);
                    side = option;
                    left = option.equals("right") ? (int) (rRight + gap) : (int) (rLeft - gap - tw);
                    top = (int) clamp(p.y - 44, minTop, h - th - m);
                }
            }

            if (side != null) {
                break;
            }
        }

        if (side == null) {

            tw = Math.min(TIP_WIDTH, w - 24);
            th = tip.heightFor(tw);

            boolean lower = rTop + r[3] / 2 > h / 2.0;

            side = "dock";
            top = lower ? minTop : h - th - m;
            left = w - tw - 20;
        }

        tipSideName = side;
        tipX = left;
        tipY = top;
        tip.setSize(tw, th);

        if (side.equals("bottom") || side.equals("top")) {
            caretAt = (int) clamp(p.x - left - 8, 20, tw - 36);
        } else {
            caretAt = (int) clamp(p.y - top - 8, 20, th - 36);
        }

        moveTip();
    }

    /** The step box slides up a little as it appears. */
    private void moveTip() {
        tip.setLocation(tipX, tipY + (int) Math.round((1 - tipShown.get(0)) * 8));
    }

    private static double clamp(double n, double lo, double hi) {
        return Math.max(lo, Math.min(n, Math.max(lo, hi)));
    }

    // ======================================================
    //  OPENING AND CLOSING
    // ======================================================

    /** After a sign-in: the Welcome box, unless this account already finished or skipped the tour. */
    void offer() {

        if (!JeepSyncSystem.hasFinishedTour(user)) {
            showWelcome();
        }
    }

    /** About -> "Start the tour again". */
    void restart() {
        startTour(0);
    }

    /** true while the tour is on screen */
    boolean isOpen() {
        return mode != Mode.OFF;
    }

    private void open() {

        if (mode == Mode.OFF) {

            setVisible(true);
            lastTick = clock();
            ticker.start();
            requestFocusInWindow();
        }
    }

    private void close() {

        run++;
        mode = Mode.OFF;
        current = -1;
        scrolling = null;
        tip.setVisible(false);
        welcome.setVisible(false);
        done.setVisible(false);
        confetti.clear();
        ticker.stop();
        setVisible(false);
    }

    /** The box after a first sign-in. */
    private void showWelcome() {

        open();

        setCenteredText(welcomeTitle, guest ? "Welcome to JeepSync!"
                : "Welcome to JeepSync, " + firstName() + "!");
        setCenteredText(welcomeText, guest
                ? "Here's a quick look at the pages you can try as a guest. It takes a few minutes."
                : "Here's a quick look at the pages in your " + role + " account. It takes a few minutes.");
        setCenteredText(welcomeMeta, steps.size() + " steps · You can skip at any time");

        showCard(welcome, welcomeStart);
    }

    /** The box after the last step. */
    private void finish() {

        run++;
        markDone();

        setCenteredText(doneTitle, guest ? "You're all set!" : "You're all set, " + firstName() + "!");
        setCenteredText(doneText, (guest
                ? "You've seen every page you can try as a guest."
                : "You've seen every page in your " + role + " account.")
                + " To see this tour again, open About and click Start the tour again.");

        showCard(done, home);
        checkStart = clock() + 250;
        burst();
    }

    private void showCard(CardBox card, TourButton focus) {

        mode = Mode.CARD;
        requestFocusInWindow();
        tip.setVisible(false);
        tipShown.jump(0);
        spotShown.go(300, 0);
        dimShown.go(350, 1);

        for (CardBox other : new CardBox[] { welcome, done }) {
            other.setVisible(other == card);
        }

        card.setSize(CARD_WIDTH, card.getPreferredSize().height);
        cardShown.jump(0);
        cardShown.go(300, 1);
        placeCards();

        focus.requestFocusInWindow();
    }

    private void placeCards() {

        for (CardBox card : new CardBox[] { welcome, done }) {

            if (card.isVisible()) {

                int h = Math.min(card.getPreferredSize().height, getHeight() - 32);

                card.setSize(Math.min(CARD_WIDTH, getWidth() - 32), h);
                card.setLocation((getWidth() - card.getWidth()) / 2,
                        (getHeight() - h) / 2 + (int) Math.round((1 - cardShown.get(0)) * 14));
            }
        }
    }

    /** From the Welcome box, Restart, or About -> Start the tour again. */
    private void startTour(int index) {

        open();

        welcome.setVisible(false);
        done.setVisible(false);
        confetti.clear();

        // the spotlight and pointer start in the middle
        int w = getWidth();
        int h = getHeight();

        spot.jump(w / 2.0 - 30, h / 2.0 - 30, 60, 60, 30);
        pointer.jump(w / 2.0, h / 2.0);
        progress.jump(0);

        goTo(index, 1);
    }

    /** "Go to Dashboard" on the done box. */
    private void goHome() {

        close();

        if (frame.getCurrentModule() != SystemModule.DASHBOARD) {
            frame.showModule(SystemModule.DASHBOARD);
        }

        frame.pageScrollOf(SystemModule.DASHBOARD).getViewport().setViewPosition(new Point(0, 0));
    }

    /** "Skip the tour?" (Skip tour, Skip for now, or the Esc key). */
    private void askSkip() {

        if (asking || mode == Mode.OFF) {
            return;
        }

        asking = true;

        Object[] choices = { "Cancel", "Skip tour" };

        int answer = JOptionPane.showOptionDialog(frame,
                "You can start it again any time from the About page.",
                "Skip the tour?", JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE,
                null, choices, choices[0]);

        asking = false;

        if (answer != 1 || mode == Mode.OFF) {
            focusTour();
            return;
        }

        markDone();
        close();
        showToast("Tour skipped. You can start it again from the About page.");
    }

    private void markDone() {

        try {
            JeepSyncSystem.finishTour(user);

        } catch (DataStorageException e) {
            // not saved: the tour may open again at the next sign-in
        }
    }

    /** Puts the keyboard back on the tour's buttons. */
    private void focusTour() {

        if (welcome.isVisible()) {
            welcomeStart.requestFocusInWindow();
        } else if (done.isVisible()) {
            home.requestFocusInWindow();
        } else if (tip.isVisible()) {
            tip.next.requestFocusInWindow();
        } else {
            requestFocusInWindow();
        }
    }

    private String firstName() {

        String name = user.getFullName() == null ? "" : user.getFullName().trim();

        return name.isEmpty() ? user.getUsername() : name.split("\\s+")[0];
    }

    // ======================================================
    //  GOING TO A STEP
    // ======================================================

    private void goTo(int index, int direction) {

        if (index < 0 || index >= steps.size()) {
            return;
        }

        int myRun = ++run;
        Step step = steps.get(index);

        current = index;
        mode = Mode.SPOT;

        // the keyboard stays on the tour while its box is away
        requestFocusInWindow();
        tip.setVisible(false);
        tipShown.jump(0);
        welcome.setVisible(false);
        done.setVisible(false);
        dimShown.go(350, 0);
        spotShown.go(300, 1);

        if (step.page != frame.getCurrentModule()) {
            hopTo(step.page, index, direction, myRun);
            return;
        }

        frame.getContentPane().validate();

        List<Part> parts = step.target.get();
        JViewport page = step.sidebar ? null : frame.pageScrollOf(step.page).getViewport();
        Rectangle targets = unionOf(parts, page);

        // this part isn't on the page (e.g. hidden for this account): go on in the same direction
        if (targets == null) {

            if (index + direction >= steps.size()) {
                finish();
            } else if (index + direction < 0) {
                goTo(index + 1, 1);
            } else {
                goTo(index + direction, direction);
            }

            return;
        }

        fillTip(step, index);

        int th = tip.heightFor(Math.min(TIP_WIDTH, getWidth() - 24));
        int delta = page == null ? 0 : scrollDelta(targets, th, page);
        double[] r = spotRect(targets, delta, boundsFor(page));
        Point p = pointFor(pointRect(step, parts, page), delta, r);

        spot.go(500, r[0], r[1], r[2], r[3], 18);
        pointer.go(700, p.x, p.y);

        if (delta != 0) {
            scrolling = page;
            scroll.jump(page.getViewPosition().y);
            scroll.go(500, page.getViewPosition().y + delta);
        }

        after(560, myRun, () -> {

            tap();
            layoutStep();

            tip.setVisible(true);
            tipShown.jump(0);
            tipShown.go(250, 1);
            moveTip();
            tip.next.requestFocusInWindow();
        });
    }

    /** Where the pointer taps: the step's "point" part, or the target. */
    private Rectangle pointRect(Step step, List<Part> parts, JViewport page) {

        if (step.point != null) {

            Rectangle at = unionOfFirst(step.point.get(), page);

            if (at != null) {
                return at;
            }
        }

        return unionOfFirst(parts, page);
    }

    private Rectangle unionOfFirst(List<Part> parts, JViewport page) {

        for (Part part : parts) {

            Rectangle rect = rectOf(part, page);

            if (rect.width > 0 && rect.height > 0) {
                return rect;
            }
        }

        return null;
    }

    /** To a step on another page: the pointer taps that page in the menu, then the page opens. */
    private void hopTo(SystemModule page, int index, int direction, int myRun) {

        JButton link = frame.menuButtonOf(page);

        if (link != null && link.isShowing()) {

            Rectangle at = rectOf(new Part(link, null), null);
            double[] r = spotRect(at, 0, boundsFor(null));
            Point p = pointFor(at, 0, r);

            spot.go(500, r[0], r[1], r[2], r[3], 22);
            pointer.go(700, p.x, p.y);

            after(620, myRun, () -> {
                tap();
                after(240, myRun, () -> openPage(page, index, direction, myRun));
            });

        } else {
            openPage(page, index, direction, myRun);
        }
    }

    private void openPage(SystemModule page, int index, int direction, int myRun) {

        // the Skip question is open: wait for the answer
        if (asking) {
            after(100, myRun, () -> openPage(page, index, direction, myRun));
            return;
        }

        frame.showModule(page);
        goTo(index, direction);
    }

    /** Puts the spotlight, pointer and step box on the current step where it is now. */
    private void layoutStep() {

        if (mode != Mode.SPOT || current < 0) {
            return;
        }

        Step step = steps.get(current);

        if (step.page != frame.getCurrentModule()) {
            return;
        }

        List<Part> parts = step.target.get();
        JViewport page = step.sidebar ? null : frame.pageScrollOf(step.page).getViewport();
        Rectangle targets = unionOf(parts, page);

        if (targets == null) {
            return;
        }

        double[] r = spotRect(targets, 0, boundsFor(page));
        Point p = pointFor(pointRect(step, parts, page), 0, r);

        // still moving there: let it arrive; otherwise jump
        if (!spot.headingTo(r[0], r[1], r[2], r[3], 18)) {
            spot.jump(r[0], r[1], r[2], r[3], 18);
        }

        if (!pointer.headingTo(p.x, p.y)) {
            pointer.jump(p.x, p.y);
        }

        placeTip(r, p, step.sidebar);
    }

    private void fillTip(Step step, int index) {

        int n = steps.size();

        tip.count.setText("Step " + (index + 1) + " of " + n);
        tip.roleChip.setText(Character.toUpperCase(role.charAt(0)) + role.substring(1) + " tour");
        tip.title(step.title);
        tip.body(step.text);
        tip.prev.setActive(index > 0);
        tip.next.setText(index == n - 1 ? "Finish" : "Next");

        progress.go(450, (index + 1) / (double) n);

        tip.getAccessibleContext().setAccessibleName("Step " + (index + 1) + " of " + n + ": " + step.title);
    }

    private void tap() {
        tapStart = clock();
    }

    /** Runs this later, unless the tour has moved on since. */
    private void after(int ms, int myRun, Runnable action) {

        Timer timer = new Timer(ms, e -> {
            if (myRun == run && mode != Mode.OFF) {
                action.run();
            }
        });

        timer.setRepeats(false);
        timer.start();
    }

    /** The mouse wheel still scrolls the page under the tour. */
    private void wheel(MouseWheelEvent e) {

        if (mode != Mode.SPOT || current < 0 || !tip.isVisible() || scrolling != null) {
            return;
        }

        Step step = steps.get(current);

        if (step.sidebar) {
            return;
        }

        JScrollBar bar = frame.pageScrollOf(step.page).getVerticalScrollBar();

        bar.setValue(bar.getValue() + e.getUnitsToScroll() * bar.getUnitIncrement());
        layoutStep();
    }

    private void afterResize() {

        if (mode == Mode.SPOT && current >= 0 && steps.get(current).page == frame.getCurrentModule()) {
            goTo(current, 1);
        } else if (mode == Mode.CARD) {
            placeCards();
        }
    }

    // ======================================================
    //  KEYBOARD: Esc, arrows, Enter; the page under the tour gets no keys
    // ======================================================

    private final KeyEventDispatcher keys = this::dispatchKey;

    private boolean dispatchKey(KeyEvent event) {

        if (mode == Mode.OFF || asking) {
            return false;
        }

        Component target = event.getComponent();

        // another window (e.g. the Skip question) handles its own keys
        if (target == null || (target != frame && SwingUtilities.getWindowAncestor(target) != frame)) {
            return false;
        }

        if (event.getID() == KeyEvent.KEY_PRESSED) {

            keyboardUsed = true;
            repaint();

            switch (event.getKeyCode()) {

                case KeyEvent.VK_ESCAPE:
                    if (done.isVisible()) {
                        close();
                    } else {
                        SwingUtilities.invokeLater(this::askSkip);
                    }
                    return true;

                case KeyEvent.VK_RIGHT:
                    if (tip.isVisible()) {
                        tip.next.doClick();
                    }
                    return true;

                case KeyEvent.VK_LEFT:
                    if (tip.isVisible() && tip.prev.active) {
                        tip.prev.doClick();
                    }
                    return true;

                case KeyEvent.VK_ENTER:
                    Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
                    if (owner instanceof TourButton && ((TourButton) owner).active) {
                        ((TourButton) owner).doClick();
                    }
                    return true;

                default:
                    break;
            }
        }

        // keys meant for the page under the tour don't reach it
        if (!SwingUtilities.isDescendingFrom(target, this)) {

            if (event.getID() == KeyEvent.KEY_PRESSED) {
                SwingUtilities.invokeLater(this::focusTour);
            }

            return true;
        }

        return false;
    }

    // ======================================================
    //  ANIMATION
    // ======================================================

    private static long clock() {
        return System.nanoTime() / 1_000_000L;
    }

    /** Some numbers moving smoothly from where they are to new values. */
    private static final class Tween {

        private final double[] from;
        private final double[] to;
        private final double[] now;
        private final boolean easeOut;
        private long start;
        private int ms;

        Tween(int size, boolean easeOut) {
            from = new double[size];
            to = new double[size];
            now = new double[size];
            this.easeOut = easeOut;
        }

        void jump(double... values) {
            System.arraycopy(values, 0, now, 0, now.length);
            System.arraycopy(values, 0, from, 0, now.length);
            System.arraycopy(values, 0, to, 0, now.length);
            ms = 0;
        }

        void go(int duration, double... values) {

            if (duration <= 0) {
                jump(values);
                return;
            }

            System.arraycopy(now, 0, from, 0, now.length);
            System.arraycopy(values, 0, to, 0, now.length);
            start = clock();
            ms = duration;
        }

        /** true while it moved this time */
        boolean update(long time) {

            if (ms <= 0) {
                return false;
            }

            double p = Math.min(1, (time - start) / (double) ms);
            double e = easeOut
                    ? 1 - Math.pow(1 - p, 3)
                    : p < 0.5 ? 4 * p * p * p : 1 - Math.pow(-2 * p + 2, 3) / 2;

            for (int i = 0; i < now.length; i++) {
                now[i] = from[i] + (to[i] - from[i]) * e;
            }

            if (p >= 1) {
                ms = 0;
            }

            return true;
        }

        boolean moving() {
            return ms > 0;
        }

        /** already moving to (about) these values */
        boolean headingTo(double... values) {

            if (ms <= 0) {
                return false;
            }

            for (int i = 0; i < now.length; i++) {
                if (Math.abs(to[i] - values[i]) > 1) {
                    return false;
                }
            }

            return true;
        }

        double get(int i) {
            return now[i];
        }
    }

    /** One piece of the confetti burst. */
    private static final class Bit {
        double x;
        double y;
        double vx;
        double vy;
        double turn;
        double spin;
        long born;
        int life;
        Color color;
    }

    private void tick() {

        long time = clock();
        double dt = Math.min(0.05, (time - lastTick) / 1000.0);
        lastTick = time;

        boolean moved = false;

        for (Tween tween : new Tween[] { spot, pointer, spotShown, dimShown, tipShown, cardShown, progress }) {
            moved |= tween.update(time);
        }

        if (scrolling != null) {

            scroll.update(time);

            int y = (int) Math.round(scroll.get(0));
            Point at = scrolling.getViewPosition();

            if (at.y != y) {
                scrolling.setViewPosition(new Point(at.x, y));
            }

            if (!scroll.moving()) {
                scrolling = null;
            }

            moved = true;
        }

        if (tip.isVisible()) {
            moveTip();
        }

        if (cardShown.moving()) {
            placeCards();
        }

        for (int i = confetti.size() - 1; i >= 0; i--) {

            Bit bit = confetti.get(i);

            if (time < bit.born) {
                continue;
            }

            bit.vy += 1100 * dt;
            bit.vx *= 0.985;
            bit.x += bit.vx * dt;
            bit.y += bit.vy * dt;
            bit.turn += bit.spin * dt;

            if (time - bit.born > bit.life) {
                confetti.remove(i);
            }
        }

        boolean tapping = tapStart >= 0 && time - tapStart < 720;
        boolean drawing = done.isVisible() && checkStart >= 0 && time - checkStart < 600;

        if (moved || tapping || !confetti.isEmpty()) {
            repaint();
        } else if (drawing) {
            repaint(done.getBounds());
        } else if (mode == Mode.SPOT) {
            // only the glow pulses
            Rectangle glow = new Rectangle((int) spot.get(0), (int) spot.get(1),
                    (int) spot.get(2), (int) spot.get(3));
            glow.grow(32, 32);
            repaint(glow);
        }
    }

    /** A small burst in the flag colours from the check mark. */
    private void burst() {

        confetti.clear();

        Point centre = SwingUtilities.convertPoint(check, check.getWidth() / 2, check.getHeight() / 2, this);

        // the card is still sliding up into place
        centre.y -= (int) Math.round((1 - cardShown.get(0)) * 14);

        long now = clock();

        for (int i = 0; i < 44; i++) {

            Bit bit = new Bit();

            bit.x = centre.x;
            bit.y = centre.y;
            bit.vx = (random.nextDouble() - 0.5) * 680;
            bit.vy = -(260 + random.nextDouble() * 520);
            bit.spin = random.nextDouble() * 720 - 360;
            bit.born = now + 250 + (long) (random.nextDouble() * 150);
            bit.life = 1300 + random.nextInt(700);
            bit.color = FLAG[i % 3];

            confetti.add(bit);
        }
    }

    // ======================================================
    //  DRAWING
    // ======================================================

    @Override
    protected void paintComponent(Graphics g) {

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        int w = getWidth();
        int h = getHeight();

        // the full dark layer behind the Welcome and Finished boxes
        double dim = dimShown.get(0);

        if (dim > 0.001) {
            g2.setColor(alpha(DIM, DIM_ALPHA * dim));
            g2.fillRect(0, 0, w, h);
        }

        // the spotlight: a clear hole with a glowing yellow edge in the dark layer
        double shown = spotShown.get(0);

        if (shown > 0.001) {

            double radius = spot.get(4);
            RoundRectangle2D hole = new RoundRectangle2D.Double(
                    spot.get(0), spot.get(1), spot.get(2), spot.get(3), radius * 2, radius * 2);

            Area outside = new Area(new Rectangle(0, 0, w, h));
            outside.subtract(new Area(hole));

            g2.setColor(alpha(DIM, DIM_ALPHA * shown));
            g2.fill(outside);

            Graphics2D glow = (Graphics2D) g2.create();
            glow.clip(outside);

            double pulse = 0.35 + 0.65 * (0.5 - 0.5 * Math.cos(2 * Math.PI * (clock() % 1800) / 1800.0));

            for (int k = 14; k >= 1; k--) {
                glow.setStroke(new BasicStroke(6 + k * 3.2f));
                glow.setColor(alpha(Theme.YELLOW, 0.063 * pulse * shown));
                glow.draw(hole);
            }

            glow.setStroke(new BasicStroke(6f));
            glow.setColor(alpha(Theme.YELLOW, shown));
            glow.draw(hole);
            glow.dispose();

            paintPointer(g2, shown);
        }

        // soft shadows and the little arrow of the step box (the boxes draw over them)
        if (tip.isVisible()) {

            double a = tipShown.get(0);
            Rectangle box = tip.getBounds();

            paintShadow(g2, box, 40, a);
            paintCaret(g2, box, a);
        }

        for (CardBox card : new CardBox[] { welcome, done }) {
            if (card.isVisible()) {
                paintShadow(g2, card.getBounds(), 48, cardShown.get(0));
            }
        }

        g2.dispose();
    }

    /** The confetti goes over everything. */
    @Override
    public void paint(Graphics g) {

        super.paint(g);

        if (confetti.isEmpty()) {
            return;
        }

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        long time = clock();

        for (Bit bit : confetti) {

            if (time < bit.born) {
                continue;
            }

            double age = (time - bit.born) / (double) bit.life;
            double a = age < 0.7 ? 1 : Math.max(0, 1 - (age - 0.7) / 0.3);

            AffineTransform at = new AffineTransform();
            at.translate(bit.x, bit.y);
            at.rotate(Math.toRadians(bit.turn));

            g2.setColor(alpha(bit.color, a));
            g2.fill(at.createTransformedShape(new Rectangle2D.Double(-4, -6.5, 8, 13)));
        }

        g2.dispose();
    }

    private void paintPointer(Graphics2D g2, double shown) {

        double px = pointer.get(0);
        double py = pointer.get(1);
        long since = tapStart < 0 ? Long.MAX_VALUE : clock() - tapStart;

        // the ring that spreads out when it taps
        if (since < 700) {

            double p = since / 700.0;
            double scale = 0.3 + 1.4 * (1 - Math.pow(1 - p, 2));
            double d = 36 * scale;

            g2.setStroke(new BasicStroke((float) (3 * scale)));
            g2.setColor(alpha(Theme.YELLOW, (1 - p) * shown));
            g2.draw(new Ellipse2D.Double(px - d / 2, py - d / 2, d, d));
        }

        // it presses down a little on a tap
        double press = 1;

        if (since < 450) {
            double p = since / 450.0;
            press = p < 0.4 ? 1 - 0.2 * (p / 0.4) : 0.8 + 0.2 * ((p - 0.4) / 0.6);
        }

        double scale = 34 / 32.0 * press;

        AffineTransform at = new AffineTransform();
        at.translate(px, py);
        at.scale(scale, scale);
        at.translate(-5, -3);

        Shape arrow = at.createTransformedShape(ARROW);

        for (int i = 3; i >= 1; i--) {
            g2.setColor(new Color(0, 0, 0, (int) (30 * shown)));
            g2.fill(AffineTransform.getTranslateInstance(0, 1 + i * 1.2).createTransformedShape(arrow));
        }

        g2.setColor(alpha(Color.WHITE, shown));
        g2.fill(arrow);
        g2.setStroke(new BasicStroke((float) (2 * scale), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(alpha(Theme.BLUE, shown));
        g2.draw(arrow);
    }

    /** A soft shadow under a box. */
    private static void paintShadow(Graphics2D g2, Rectangle box, int arc, double shown) {

        for (int i = 12; i >= 1; i--) {

            double grow = i * 2.5;

            g2.setColor(new Color(0, 0, 0, (int) Math.round(255 * 0.03 * shown)));
            g2.fill(new RoundRectangle2D.Double(box.x - grow, box.y - grow + 16,
                    box.width + 2 * grow, box.height + 2 * grow, arc + 2 * grow, arc + 2 * grow));
        }
    }

    /** The little arrow of the step box, pointing at the spotlight. */
    private void paintCaret(Graphics2D g2, Rectangle box, double shown) {

        double cx;
        double cy;

        switch (tipSideName) {

            case "bottom":
                cx = box.x + caretAt + 8;
                cy = box.y + 1;
                break;

            case "top":
                cx = box.x + caretAt + 8;
                cy = box.y + box.height - 1;
                break;

            case "right":
                cx = box.x + 1;
                cy = box.y + caretAt + 8;
                break;

            case "left":
                cx = box.x + box.width - 1;
                cy = box.y + caretAt + 8;
                break;

            default:
                return;
        }

        AffineTransform at = new AffineTransform();
        at.translate(cx, cy);
        at.rotate(Math.PI / 4);

        g2.setColor(alpha(Color.WHITE, shown));
        g2.fill(at.createTransformedShape(new RoundRectangle2D.Double(-8, -8, 16, 16, 6, 6)));
    }

    private static Color alpha(Color color, double a) {

        int value = (int) Math.round(255 * Math.max(0, Math.min(1, a)));

        return new Color(color.getRed(), color.getGreen(), color.getBlue(), value);
    }

    // ======================================================
    //  THE STEP BOX
    // ======================================================

    /** The box with Step X of Y, the progress bar, the words and the buttons. */
    private final class TipBox extends JPanel {

        private static final long serialVersionUID = 1L;

        final JLabel count = Theme.label(" ", Font.BOLD, 13, Theme.BLUE);
        final Pill roleChip = new Pill(" ", ROLE_BACK, ROLE_TEXT, 12);
        final JLabel titleLabel = Theme.label(" ", Font.BOLD, 19, Theme.BLUE);
        final JLabel textLabel = Theme.label(" ", Font.PLAIN, 15, TEXT_GRAY);
        final TourButton skip = new TourButton("Skip tour", Kind.SKIP, false);
        final TourButton prev = new TourButton("Previous", Kind.PREV, false);
        final TourButton next = new TourButton("Next", Kind.NEXT, false);

        private String titleText = "";
        private String bodyText = "";
        private int textWidth = -1;

        TipBox() {

            super(new BorderLayout());
            setOpaque(false);
            setBorder(new EmptyBorder(18, 20, 16, 20));

            JPanel chipHolder = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
            chipHolder.setOpaque(false);
            chipHolder.add(roleChip);

            JPanel top = new JPanel(new BorderLayout(12, 0));
            top.setOpaque(false);
            top.add(count, BorderLayout.WEST);
            top.add(chipHolder, BorderLayout.EAST);

            JPanel nav = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
            nav.setOpaque(false);
            nav.add(prev);
            nav.add(next);

            JPanel actions = new JPanel(new BorderLayout(10, 0));
            actions.setOpaque(false);
            actions.add(skip, BorderLayout.WEST);
            actions.add(nav, BorderLayout.EAST);

            StackPanel body = new StackPanel();
            body.addRow(top);
            body.addRow(new ProgressBar(), 8);
            body.addRow(titleLabel, 14);
            body.addRow(textLabel, 6);
            body.addRow(actions, 16);

            add(body, BorderLayout.NORTH);
        }

        void title(String text) {
            titleText = text;
            textWidth = -1;
        }

        void body(String text) {
            bodyText = text;
            textWidth = -1;
        }

        /** The box's height at this width (the words wrap to fit). */
        int heightFor(int width) {

            int inner = width - 40;

            if (inner != textWidth) {
                Theme.setHtmlNote(titleLabel, Theme.html(titleText), inner);
                Theme.setHtmlNote(textLabel, "<span style='line-height:1.5'>"
                        + Theme.html(bodyText) + "</span>", inner);
                textWidth = inner;
            }

            return getPreferredSize().height;
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Color.WHITE);
            g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 40, 40));
            g2.dispose();
        }

        /** Fades in with the tour's tipShown value. */
        @Override
        public void paint(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.SrcOver.derive((float) clamp(tipShown.get(0), 0, 1)));
            super.paint(g2);
            g2.dispose();
        }
    }

    /** The thin bar under Step X of Y. */
    private final class ProgressBar extends JComponent {

        private static final long serialVersionUID = 1L;

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(100, 6);
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            g2.setColor(Theme.LINE);
            g2.fill(new RoundRectangle2D.Double(0, 0, w, h, h, h));
            g2.setColor(Theme.BLUE);
            g2.fill(new RoundRectangle2D.Double(0, 0, w * clamp(progress.get(0), 0, 1), h, h, h));
            g2.dispose();
        }
    }

    /** A rounded label, like "Driver tour" or a page name. */
    private static final class Pill extends JLabel {

        private static final long serialVersionUID = 1L;

        private final Color back;

        Pill(String text, Color back, Color fore, int size) {

            super(text);
            this.back = back;

            setFont(Theme.font(Font.BOLD, size));
            setForeground(fore);
            setBorder(new EmptyBorder(3, 10, 3, 10));
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(back);
            g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), getHeight(), getHeight()));
            g2.dispose();

            super.paintComponent(g);
        }
    }

    /** The tour's rounded buttons: Next (blue), Previous (white) and Skip tour (gray words). */
    private final class TourButton extends JButton {

        private static final long serialVersionUID = 1L;

        private final Kind kind;
        private boolean hover;
        boolean active = true;

        TourButton(String text, Kind kind, boolean large) {

            super(text);
            this.kind = kind;

            setFont(Theme.font(Font.BOLD, large ? 15 : 14));
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setRolloverEnabled(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setBorder(kind == Kind.SKIP ? new EmptyBorder(8, 2, 8, 2)
                    : large ? new EmptyBorder(12, 22, 12, 22) : new EmptyBorder(10, 18, 10, 18));
            setForeground(kind == Kind.NEXT ? Color.WHITE : kind == Kind.PREV ? Theme.BLUE : Theme.GRAY);

            addMouseListener(new MouseAdapter() {

                @Override
                public void mouseEntered(MouseEvent e) {
                    hover = true;
                    if (kind == Kind.SKIP) {
                        setForeground(Theme.RED);
                    }
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hover = false;
                    if (kind == Kind.SKIP) {
                        setForeground(Theme.GRAY);
                    }
                    repaint();
                }

                @Override
                public void mousePressed(MouseEvent e) {
                    keyboardUsed = false;
                }
            });
        }

        /** Previous on the first step: shown faded, does nothing. */
        void setActive(boolean on) {

            active = on;
            setFocusable(on);
            setCursor(Cursor.getPredefinedCursor(on ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            repaint();
        }

        @Override
        protected void fireActionPerformed(java.awt.event.ActionEvent event) {
            if (active) {
                super.fireActionPerformed(event);
            }
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (!active) {
                g2.setComposite(AlphaComposite.SrcOver.derive(0.45f));
            }

            int w = getWidth();
            int h = getHeight();
            RoundRectangle2D shape = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, 24, 24);

            if (kind == Kind.NEXT) {
                g2.setColor(hover ? NEXT_HOVER : Theme.BLUE);
                g2.fill(shape);
            } else if (kind == Kind.PREV) {
                g2.setColor(hover && active ? Theme.BLUE_LIGHT : Color.WHITE);
                g2.fill(shape);
                g2.setColor(Theme.LINE_STRONG);
                g2.draw(shape);
            }

            // the yellow ring of the button the keyboard is on
            if (isFocusOwner() && keyboardUsed) {
                g2.setStroke(new BasicStroke(3f));
                g2.setColor(Theme.YELLOW);
                g2.draw(new RoundRectangle2D.Double(1.5, 1.5, w - 3, h - 3, 22, 22));
            }

            super.paintComponent(g2);
            g2.dispose();
        }
    }

    // ======================================================
    //  THE WELCOME AND FINISHED BOXES
    // ======================================================

    /** A white box in the middle of the window. */
    private final class CardBox extends JPanel {

        private static final long serialVersionUID = 1L;

        final StackPanel body = new StackPanel();

        CardBox() {

            super(new BorderLayout());
            setOpaque(false);
            setVisible(false);
            setBorder(new EmptyBorder(28, 26, 24, 26));
            add(body, BorderLayout.NORTH);
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(Color.WHITE);
            g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 48, 48));
            g2.dispose();
        }

        @Override
        public void paint(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setComposite(AlphaComposite.SrcOver.derive((float) clamp(cardShown.get(0), 0, 1)));
            super.paint(g2);
            g2.dispose();
        }
    }

    private void buildCards() {

        int inner = CARD_WIDTH - 52;

        // ---------- welcome ----------
        JLabel icon = new JLabel(appIcon());
        icon.setHorizontalAlignment(SwingConstants.CENTER);

        welcome.body.addRow(icon);
        welcome.body.addRow(eyebrow("GETTING STARTED"), 14);
        welcome.body.addRow(welcomeTitle, 6);
        welcome.body.addRow(welcomeText, 8);
        welcome.body.addRow(pageChips(inner), 16);
        welcome.body.addRow(welcomeMeta, 12);
        welcome.body.addRow(buttonRow(welcomeSkip, welcomeStart), 20);

        // ---------- finished ----------
        JPanel checkRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        checkRow.setOpaque(false);
        checkRow.add(check);

        done.body.addRow(checkRow);
        done.body.addRow(eyebrow("TOUR COMPLETE"), 14);
        done.body.addRow(doneTitle, 6);
        done.body.addRow(doneText, 8);
        done.body.addRow(buttonRow(restart, home), 20);
    }

    /** The red capital words above a box's title. */
    private static JLabel eyebrow(String text) {

        JLabel label = Theme.label(text, Font.BOLD, 12, Theme.RED);
        label.setFont(label.getFont().deriveFont(
                Collections.singletonMap(TextAttribute.TRACKING, 0.08f)));
        label.setHorizontalAlignment(SwingConstants.CENTER);

        return label;
    }

    private static JLabel centered(int style, int size, Color color) {

        JLabel label = Theme.label(" ", style, size, color);
        label.setHorizontalAlignment(SwingConstants.CENTER);

        return label;
    }

    /** Centred words that wrap inside the box. */
    private static void setCenteredText(JLabel label, String text) {

        // Swing's html draws a CSS "px" 1.3 times wider (see Theme.setHtmlNote)
        int cssWidth = Math.round((CARD_WIDTH - 52) / 1.3f);

        label.setText("<html><div style='text-align:center;width:" + cssWidth + "px'>"
                + Theme.html(text) + "</div></html>");
    }

    /** The account's pages as small rounded labels, in centred rows. */
    private JPanel pageChips(int width) {

        StackPanel rows = new StackPanel();
        JPanel row = null;
        int used = 0;
        boolean first = true;

        for (SystemModule module : user.getAllowedModules()) {

            Pill chip = new Pill(module.getLabel(), Theme.BLUE_LIGHT, Theme.BLUE, 13);
            int chipWidth = chip.getPreferredSize().width + 6;

            if (row == null || used + chipWidth > width) {

                row = new JPanel(new FlowLayout(FlowLayout.CENTER, 6, 0));
                row.setOpaque(false);
                rows.addRow(row, first ? 0 : 6);
                first = false;
                used = 0;
            }

            row.add(chip);
            used += chipWidth;
        }

        return rows;
    }

    private static JPanel buttonRow(JButton left, JButton right) {

        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        row.setOpaque(false);
        row.add(left);
        row.add(right);

        return row;
    }

    /** The logo in a light blue rounded square (72 px, like the website's). */
    private static Icon appIcon() {

        int size = 72;

        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Theme.BLUE_LIGHT);
        g.fillRoundRect(0, 0, size - 1, size - 1, 40, 40);
        g.setColor(Theme.LINE);
        g.drawRoundRect(0, 0, size - 1, size - 1, 40, 40);

        ImageIcon logo = Theme.logoIcon(60);

        if (logo != null) {
            g.drawImage(logo.getImage(), 6, 6, null);
        } else {
            g.setColor(Theme.BLUE);
            g.setFont(Theme.font(Font.BOLD, 30));
            FontMetrics metrics = g.getFontMetrics();
            g.drawString("J", (size - metrics.stringWidth("J")) / 2,
                    (size + metrics.getAscent() - metrics.getDescent()) / 2);
        }

        g.dispose();

        return new ImageIcon(image);
    }

    /** The yellow circle with a blue check mark that draws itself. */
    private final class CheckMark extends JComponent {

        private static final long serialVersionUID = 1L;

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(92, 92);
        }

        @Override
        protected void paintComponent(Graphics g) {

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            double x = (getWidth() - 72) / 2.0;
            double y = 4;

            // a soft yellow glow under it
            for (int i = 6; i >= 1; i--) {
                g2.setColor(alpha(Theme.YELLOW, 0.05));
                g2.fill(new Ellipse2D.Double(x - i * 1.6, y + 6 - i * 1.6, 72 + i * 3.2, 72 + i * 3.2));
            }

            g2.setColor(Theme.YELLOW);
            g2.fill(new Ellipse2D.Double(x, y, 72, 72));

            // the website's check (24 x 24) drawn at 38 x 38, a bit more of it each moment
            double p = checkStart < 0 ? 1 : clamp((clock() - checkStart) / 500.0, 0, 1);

            if (p > 0) {

                double s = 38 / 24.0;
                double ox = x + (72 - 38) / 2.0;
                double oy = y + (72 - 38) / 2.0;

                double[][] points = { { 5, 12.5 }, { 9.5, 17 }, { 19, 7.5 } };
                double first = Math.hypot(4.5, 4.5);
                double second = Math.hypot(9.5, 9.5);
                double length = (first + second) * p;

                Path2D path = new Path2D.Double();
                path.moveTo(ox + points[0][0] * s, oy + points[0][1] * s);

                if (length <= first) {
                    double t = length / first;
                    path.lineTo(ox + (5 + 4.5 * t) * s, oy + (12.5 + 4.5 * t) * s);
                } else {
                    double t = (length - first) / second;
                    path.lineTo(ox + points[1][0] * s, oy + points[1][1] * s);
                    path.lineTo(ox + (9.5 + 9.5 * t) * s, oy + (17 - 9.5 * t) * s);
                }

                g2.setColor(Theme.BLUE);
                g2.setStroke(new BasicStroke((float) (3 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(path);
            }

            g2.dispose();
        }
    }

    // ======================================================
    //  "TOUR SKIPPED" MESSAGE
    // ======================================================

    /** A short message at the bottom of the window that goes away by itself. */
    private void showToast(String text) {

        JLayeredPane layers = frame.getLayeredPane();

        JLabel toast = new JLabel(text) {

            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {

                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.NAVY);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 24, 24));
                g2.dispose();

                super.paintComponent(g);
            }
        };

        toast.setFont(Theme.font(Font.PLAIN, 14));
        toast.setForeground(Color.WHITE);
        toast.setBorder(new EmptyBorder(12, 18, 12, 18));
        toast.setSize(toast.getPreferredSize());
        toast.setLocation((layers.getWidth() - toast.getWidth()) / 2,
                layers.getHeight() - toast.getHeight() - 28);

        layers.add(toast, JLayeredPane.POPUP_LAYER);
        layers.repaint(toast.getBounds());

        Timer timer = new Timer(3500, e -> {
            Rectangle area = toast.getBounds();
            layers.remove(toast);
            layers.repaint(area);
        });

        timer.setRepeats(false);
        timer.start();
    }

    // ======================================================
    //  PROFILE: the "App Tour" box's icons
    // ======================================================

    /** The folded map in a light blue rounded square (the About page's App Tour box). */
    static Icon mapIcon() {

        int size = 64;

        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(Theme.BLUE_LIGHT);
        g.fillRoundRect(0, 0, size - 1, size - 1, 32, 32);
        g.setColor(Theme.LINE);
        g.drawRoundRect(0, 0, size - 1, size - 1, 32, 32);

        // the website's map (24 x 24) drawn at 30 x 30
        double s = 30 / 24.0;
        double o = (size - 30) / 2.0;

        Path2D map = new Path2D.Double();
        map.moveTo(9, 4);
        map.lineTo(3, 6);
        map.lineTo(3, 20);
        map.lineTo(9, 18);
        map.lineTo(15, 20);
        map.lineTo(21, 18);
        map.lineTo(21, 4);
        map.lineTo(15, 6);
        map.closePath();
        map.moveTo(9, 4);
        map.lineTo(9, 18);
        map.moveTo(15, 6);
        map.lineTo(15, 20);

        AffineTransform at = new AffineTransform();
        at.translate(o, o);
        at.scale(s, s);

        g.setColor(Theme.BLUE);
        g.setStroke(new BasicStroke((float) (2 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(at.createTransformedShape(map));
        g.dispose();

        return new ImageIcon(image);
    }

    /** The start-again arrow on the "Start the tour again" button, in the button's text colour. */
    static Icon restartArrow() {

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

                // the website's arrow (24 x 24): most of a circle with an arrow head at its start
                double s = 16 / 24.0;

                Path2D arrow = new Path2D.Double();
                arrow.append(new java.awt.geom.Arc2D.Double(4, 4, 16, 16, 135, 270 + 15,
                        java.awt.geom.Arc2D.OPEN), false);
                arrow.moveTo(4, 4.5);
                arrow.lineTo(4, 8.5);
                arrow.lineTo(8, 8.5);

                AffineTransform at = new AffineTransform();
                at.translate(x, y);
                at.scale(s, s);

                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.setColor(c.getForeground());
                g2.draw(at.createTransformedShape(arrow));
                g2.dispose();
            }
        };
    }
}
