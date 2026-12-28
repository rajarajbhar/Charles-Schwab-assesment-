package registration;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Enrollment, drop and FIFO waitlist promotion for one course offering.
 *
 * <p>State is in memory. Every public method is synchronized, so each operation
 * is atomic within one JVM.
 */
public class CourseOffering {

    /** A consistent view of the offering, both lists in the order learners joined. */
    public record Snapshot(List<String> enrolled, List<String> waitlist) {
    }

    private final int capacity;
    private final Set<String> prerequisites;
    private final Map<String, Set<String>> completedCourses = new HashMap<>();
    private final Set<String> enrolled = new LinkedHashSet<>();
    private final Set<String> waitlist = new LinkedHashSet<>();

    public CourseOffering(int capacity, Set<String> prerequisites) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be at least 1");
        }
        this.capacity = capacity;
        this.prerequisites = Set.copyOf(prerequisites);
    }

    /**
     * Adds a learner, or replaces the details of a known one. A waiting
     * learner who is no longer eligible is removed from the waitlist at once, so
     * the waitlist only ever holds eligible learners. A seat already held is kept.
     *
     * @return true if this change removed the learner from the waitlist
     */
    public synchronized boolean saveLearner(String learnerId, Set<String> completed) {
        if (isBlank(learnerId)) {
            throw new IllegalArgumentException("learnerId is required");
        }
        completedCourses.put(learnerId, Set.copyOf(completed));
        return !ineligibilityReasons(learnerId).isEmpty() && waitlist.remove(learnerId);
    }

    public synchronized EnrollResponse enroll(String learnerId) {
        if (isBlank(learnerId)) {
            return EnrollResponse.of(EnrollResult.INVALID_REQUEST);
        }
        if (!completedCourses.containsKey(learnerId)) {
            return EnrollResponse.of(EnrollResult.UNKNOWN_LEARNER);
        }
        if (enrolled.contains(learnerId)) {
            return EnrollResponse.of(EnrollResult.ALREADY_ENROLLED);
        }
        // Eligibility comes before anything to do with seats or the waitlist.
        List<String> reasons = ineligibilityReasons(learnerId);
        if (!reasons.isEmpty()) {
            return new EnrollResponse(EnrollResult.PREREQUISITE_NOT_MET, reasons);
        }
        if (waitlist.contains(learnerId)) {
            return EnrollResponse.of(EnrollResult.ALREADY_WAITLISTED);
        }
        // drop() always refills from the waitlist, so a free seat means nobody is waiting.
        if (enrolled.size() < capacity) {
            enrolled.add(learnerId);
            return EnrollResponse.of(EnrollResult.ENROLLED);
        }
        waitlist.add(learnerId);
        return EnrollResponse.of(EnrollResult.WAITLISTED);
    }

    public synchronized DropResult drop(String learnerId) {
        if (isBlank(learnerId)) {
            return DropResult.of(DropResult.Status.INVALID_REQUEST);
        }
        if (!completedCourses.containsKey(learnerId)) {
            return DropResult.of(DropResult.Status.UNKNOWN_LEARNER);
        }
        if (waitlist.remove(learnerId)) {
            return DropResult.of(DropResult.Status.REMOVED_FROM_WAITLIST);
        }
        if (!enrolled.remove(learnerId)) {
            return DropResult.of(DropResult.Status.NOT_ENROLLED);
        }

        // Everyone waiting is eligible, so the freed seat goes to the front of the queue.
        List<String> promoted = new ArrayList<>();
        Iterator<String> queue = waitlist.iterator();
        while (enrolled.size() < capacity && queue.hasNext()) {
            String next = queue.next();
            queue.remove();
            enrolled.add(next);
            promoted.add(next);
        }
        return new DropResult(DropResult.Status.DROPPED, List.copyOf(promoted));
    }

    public synchronized Snapshot snapshot() {
        return new Snapshot(List.copyOf(enrolled), List.copyOf(waitlist));
    }

    /** Why the learner is not eligible; an empty list means eligible. */
    private List<String> ineligibilityReasons(String learnerId) {
        List<String> missing = prerequisites.stream()
                .filter(course -> !completedCourses.get(learnerId).contains(course))
                .sorted()
                .toList();
        return missing.isEmpty()
                ? List.of()
                : List.of("missing prerequisite course(s): " + String.join(", ", missing));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
