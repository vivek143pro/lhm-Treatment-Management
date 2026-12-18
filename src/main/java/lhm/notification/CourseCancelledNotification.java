package lhm.notification;

import lhm.util.Require;

/** Bridge: RefinedAbstraction - the course was cancelled. */
public class CourseCancelledNotification extends Notification {
    private final String courseId;
    private final String reason;

    public CourseCancelledNotification(Notifiable recipient, String courseId, String reason) {
        super(recipient);
        this.courseId = Require.text(courseId, "courseId");
        this.reason = Require.text(reason, "reason");
    }

    @Override
    protected String composeMessage() {
        return "Treatment course " + courseId + " has been cancelled. Reason: " + reason;
    }
}
