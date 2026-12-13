package jeepsync.ui;

import java.awt.Font;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;

import jeepsync.exception.InvalidInputException;
import jeepsync.model.PassengerType;
import jeepsync.service.RouteData;
import jeepsync.util.Format;

/** Fare Calculator: the fare between any two stops for any passenger type. */
public class FareCalculatorPanel extends BasePanel {

    private static final long serialVersionUID = 1L;

    private final JComboBox<String> origin =
            Theme.combo("Select Current Location", RouteData.getStops());
    private final JComboBox<String> destination =
            Theme.combo("Select Destination", RouteData.getStops());
    private final JComboBox<String> passengerType =
            Theme.combo("Select Passenger Type", PassengerType.labels());

    private final JLabel message = Theme.messageLabel();
    private final JLabel fareResult = Theme.label(Format.peso(0), Font.BOLD, 40, Theme.NAVY);
    private final JLabel fareDetail = Theme.muted("Choose your trip, then press Calculate Fare.");

    /** The Fare Calculator page. */
    public FareCalculatorPanel() {

        super("Fare Calculator",
              "Compute the fare between any two stops on the Tanauan\u2013Lipa route.");

        JButton calculate = AppTour.mark(Theme.dangerButton("Calculate Fare"), "calculate");
        calculate.addActionListener(e -> calculate());

        StackPanel form = new StackPanel();
        form.addRow(Theme.sectionTitle("Trip Details"));
        form.addRow(Theme.field("From", origin), 16);
        form.addRow(Theme.field("To", destination), 14);
        form.addRow(Theme.field("Passenger Type", passengerType), 14);
        form.addRow(message, 10);
        form.addRow(calculate, 6);

        StackPanel result = new StackPanel();
        result.addRow(Theme.sectionTitle("Computed Fare"));
        result.addRow(fareResult, 8);
        result.addRow(fareDetail, 4);

        // the app tour points at the form (AppTour)
        addSection(AppTour.mark(Theme.card(form), "fareForm"));
        addSection(AppTour.mark(Theme.card(result), "fareResult"));

        // a trip cannot end where it starts
        origin.addActionListener(e -> Theme.setOptions(destination, "Select Destination",
                RouteData.getStops(), Theme.valueOf(origin)));
    }

    /** Shows the fare for the chosen stops and passenger type. */
    private void calculate() {

        Theme.clear(message);

        try {
            String from = requireChoice(origin, "Please complete all fields.");
            String to = requireChoice(destination, "Please complete all fields.");
            PassengerType type = PassengerType.fromLabel(
                    requireChoice(passengerType, "Please complete all fields."));

            int km = RouteData.getDistance(from, to);
            double fare = RouteData.calculateFare(from, to, type);

            fareResult.setText(Format.peso(fare));
            fareDetail.setText(from + " \u2192 " + to + " \u00B7 " + km + " km \u00B7 "
                    + (type.isDiscounted() ? "Discounted fare" : "Regular fare"));

        } catch (InvalidInputException e) {

            fareResult.setText(Format.peso(0));
            fareDetail.setText(" ");
            Theme.error(message, e.getMessage());
        }
    }

    /** Nothing changes on this page when it is shown again. */
    @Override
    public void refresh() {
        // nothing to reload: the fare matrix never changes
    }
}
