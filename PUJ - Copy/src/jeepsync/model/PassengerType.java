package jeepsync.model;

import java.util.ArrayList;
import java.util.List;

/**
 * The four kinds of passengers. Students, senior citizens and PWDs
 * pay the regulated discounted fare.
 */
public enum PassengerType {

    REGULAR("Regular", false),
    STUDENT("Student", true),
    SENIOR_CITIZEN("Senior Citizen", true),
    PWD("PWD", true);

    private final String label;
    private final boolean discounted;

    PassengerType(String label, boolean discounted) {
        this.label = label;
        this.discounted = discounted;
    }

    /** Name shown in the app. */
    public String getLabel() {
        return label;
    }

    /** True for types that pay the discounted fare. */
    public boolean isDiscounted() {
        return discounted;
    }

    /** "Senior Citizen" -> SENIOR_CITIZEN */
    public static PassengerType fromLabel(String label) {

        for (PassengerType type : values()) {

            if (type.label.equalsIgnoreCase(label)) {
                return type;
            }
        }

        throw new IllegalArgumentException("Unknown passenger type: " + label);
    }

    /** ["Regular", "Student", "Senior Citizen", "PWD"] */
    public static List<String> labels() {

        List<String> labels = new ArrayList<>();

        for (PassengerType type : values()) {
            labels.add(type.label);
        }

        return labels;
    }

    /** Shows the label in lists. */
    @Override
    public String toString() {
        return label;
    }
}
