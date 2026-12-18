package lhm.notification;

import java.time.LocalDate;
import lhm.util.Require;

/** Bridge: RefinedAbstraction - the course has been activated. */
public class CourseActivatedNotification extends Notification {
    private final String courseId;
    private final LocalDate startDate;

    public CourseActivatedNotification(Notifiable recipient, String courseId, LocalDate startDate) {
        super(recipient);
        this.courseId = Require.text(courseId, "courseId");
        this.startDate = Require.notNull(startDate, "startDate");
    }

    @Override
    protected String composeMessage() {
        return "Treatment course " + courseId + " is now active. Start date: " + startDate + ".";
    }
}
