package lhm.service;

import java.time.LocalDate;
import lhm.domain.CostEstimate;
import lhm.domain.ExternalServiceRequest;
import lhm.domain.MedicalRecord;
import lhm.domain.TreatmentCourse;
import lhm.domain.TreatmentItem;

/**
 * Provided interface of the TreatmentManagement component: the 13 public operations of the system class.
 * The portals depend on this interface only, never on the implementation.
 */
public interface ITreatmentCourseService {
    TreatmentCourse openCourse(String clientId, String contactId);
    MedicalRecord reviewHistory(String clientId);
    void addItem(String courseId, TreatmentItem item);
    void allocateSpecialist(String courseId, String specialistId);
    CostEstimate estimateCost(String courseId);
    void agreeEstimate(String courseId);
    CostEstimate applyInsurance(String courseId, String policyId);
    ExternalServiceRequest requestPartnerService(String courseId, String hospitalId, String service);
    CostEstimate editPlan(String courseId, LocalDate newEndDate);
    void cancelCourse(String courseId);
    CostEstimate restartCourse(String courseId);
    void completeCourse(String courseId, double finalCost);
    void notifyParties(String courseId, String message);
}
