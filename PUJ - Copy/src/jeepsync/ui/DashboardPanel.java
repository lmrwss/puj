package jeepsync.ui;

import java.util.Arrays;

import javax.swing.JComboBox;
import javax.swing.JTable;

import jeepsync.model.Route;
import jeepsync.model.User;
import jeepsync.service.RouteData;
import jeepsync.util.Format;

/** Dashboard: a welcome and the official Tanauan - Lipa route fare matrix. */
public class DashboardPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final User user;

    private final JComboBox<String> direction = Theme.combo(null,
            Arrays.asList("Lipa \u2192 Tanauan", "Tanauan \u2192 Lipa"));

    private final ReadOnlyTableModel matrix =
            new ReadOnlyTableModel("KM", "Destination", "Regular", "Senior/Student/PWD");

    /** The dashboard page. */
    public DashboardPanel(User user) {

        super("Dashboard", "");

        this.user = user;

        JTable table = new JTable(matrix);
        Theme.styleTable(table);
        Theme.alignLeft(table, 1);
        table.getColumnModel().getColumn(0).setMaxWidth(90);

        StackPanel content = new StackPanel();
        // the marks name the parts the app tour points at (AppTour)
        AppTour.mark(direction, "routeDirection");
        AppTour.mark(table, "matrixTable");

        content.addRow(AppTour.mark(Theme.sectionTitle("Route Fare Matrix"), "matrixTitle"));
        content.addRow(AppTour.mark(Theme.field("Route Direction", direction), "matrixDirection"), 16);
        content.addRow(Theme.fullTable(table), 16);

        addSection(Theme.card(content));

        direction.addActionListener(e -> fillMatrix());
        fillMatrix();
    }

    /** Fills the fare matrix table. */
    private void fillMatrix() {

        matrix.setRowCount(0);

        boolean fromLipa = direction.getSelectedIndex() == 0;

        for (Route route : RouteData.getMatrix(fromLipa)) {

            matrix.addRow(new Object[] {
                    route.getKilometer(),
                    route.getDestination(),
                    route.hasFare() ? Format.amount(route.getRegularFare()) : "-",
                    route.hasFare() ? Format.amount(route.getDiscountedFare()) : "-"
            });
        }
    }

    /** Updates the numbers on the page. */
    @Override
    public void refresh() {
        setSubtitle("Welcome, " + user.getFullName()
                + "! Here are the official fares for the Tanauan\u2013Lipa route.");
    }
}
