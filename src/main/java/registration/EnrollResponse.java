package registration;

import java.util.List;

/**
 * Answer to an enrollment request.
 *
 * @param result  what happened
 * @param reasons why the learner is not eligible; empty unless the result is
 *                PREREQUISITE_NOT_MET
 */
public record EnrollResponse(EnrollResult result, List<String> reasons) {

    static EnrollResponse of(EnrollResult result) {
        return new EnrollResponse(result, List.of());
    }

    /** Message to show the learner. */
    public String message() {
        return switch (result) {
            case ENROLLED -> "You are enrolled.";
            case WAITLISTED -> "The course is full. You have been added to the waiting list.";
            case ALREADY_ENROLLED -> "You are already enrolled.";
            case ALREADY_WAITLISTED -> "You are already on the waiting list.";
            case PREREQUISITE_NOT_MET -> "You are not eligible. Reason: " + String.join("; ", reasons) + ".";
            case UNKNOWN_LEARNER -> "Learner not found.";
            case INVALID_REQUEST -> "Invalid request: a learner ID is required.";
        };
    }
}
