package jeepsync.model;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** A passenger. Commuters can check the fare matrix and compute fares. */
public class Commuter extends User {

    private static final List<SystemModule> MODULES =
            Collections.unmodifiableList(Arrays.asList(
                    SystemModule.DASHBOARD,
                    SystemModule.FARE_CALCULATOR,
                    SystemModule.PROFILE,
                    SystemModule.ABOUT));

    public Commuter(String username, PersonName name, String email,
                    String passwordHash, LocalDate createdAt) {

        super(username, name, email, passwordHash, createdAt);
    }

    /** Role name shown in the app. */
    @Override
    public String getRole() {
        return "Commuter";
    }

    /** The pages a commuter may open. */
    @Override
    public List<SystemModule> getAllowedModules() {
        return MODULES;
    }
}
