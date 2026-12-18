package lhm.notification;

import java.time.LocalDate;
import lhm.util.Require;

/** Bridge: RefinedAbstraction - the plan (end date / cost) changed or the course was restarted. */
public class PlanChangedNotification extends Notification {
    private final String courseId;
    private final LocalDate newEndDate;
    private final double newTotal;

    public PlanChangedNotification(Notifiable recipient, String courseId, LocalDate newEndDate, double newTotal) {
        super(recipient);
        this.courseId = Require.text(courseId, "courseId");
        this.newEndDate = Require.notNull(newEndDate, "newEndDate");
        this.newTotal = Require.nonNegative(newTotal, "newTotal");
    }

    @Override
    protected String composeMessage() {
        return String.format("Treatment course %s has changed. New end date: %s. New estimated total: AED %.2f.",
                courseId, newEndDate, newTotal);
    }
}
