package registration;

import java.util.List;

/**
 * Outcome of a drop request.
 *
 * @param status   what happened to the learner who asked to drop
 * @param promoted learners moved from the waitlist into a seat
 */
public record DropResult(Status status, List<String> promoted) {

    public enum Status {
        DROPPED,
        REMOVED_FROM_WAITLIST,
        NOT_ENROLLED,
        UNKNOWN_LEARNER,
        INVALID_REQUEST
    }

    static DropResult of(Status status) {
        return new DropResult(status, List.of());
    }
}
