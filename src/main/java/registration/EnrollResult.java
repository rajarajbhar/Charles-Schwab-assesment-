package registration;

/** Outcome of an enrollment request. */
public enum EnrollResult {
    ENROLLED,
    WAITLISTED,
    ALREADY_ENROLLED,
    ALREADY_WAITLISTED,
    PREREQUISITE_NOT_MET,
    UNKNOWN_LEARNER,
    INVALID_REQUEST
}
