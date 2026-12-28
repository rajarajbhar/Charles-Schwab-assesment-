package registration;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.Before;
import org.junit.Test;

public class CourseOfferingTest {

    private static final String PREREQ = "JAVA101";
    private CourseOffering offering;

    @Before
    public void setUp() {
        offering = new CourseOffering(2, Set.of(PREREQ));
        for (String id : List.of("a", "b", "c", "d", "e")) {
            offering.saveLearner(id, Set.of(PREREQ));
        }
        offering.saveLearner("noPrereq", Set.of());
    }

    private void enrollAll(String... ids) {
        for (String id : ids) {
            offering.enroll(id);
        }
    }

    private void assertState(List<String> enrolled, List<String> waitlist) {
        assertEquals(new CourseOffering.Snapshot(enrolled, waitlist), offering.snapshot());
    }

    @Test
    public void enrollsWhileCapacityRemains() {
        assertEquals(EnrollResult.ENROLLED, offering.enroll("a").result());
        assertEquals(EnrollResult.ENROLLED, offering.enroll("b").result());
        assertState(List.of("a", "b"), List.of());
    }

    @Test
    public void waitlistsWhenFull() {
        enrollAll("a", "b");
        assertEquals(EnrollResult.WAITLISTED, offering.enroll("c").result());
        assertState(List.of("a", "b"), List.of("c"));
    }

    @Test
    public void duplicateRequestsDoNotDuplicateRecords() {
        enrollAll("a", "b", "c");
        assertEquals(EnrollResult.ALREADY_ENROLLED, offering.enroll("a").result());
        assertEquals(EnrollResult.ALREADY_WAITLISTED, offering.enroll("c").result());
        assertState(List.of("a", "b"), List.of("c"));
    }

    @Test
    public void ineligibleLearnerIsNotEnrolledWhenSeatsRemain() {
        assertEquals(EnrollResult.PREREQUISITE_NOT_MET, offering.enroll("noPrereq").result());
        assertState(List.of(), List.of());
    }

    @Test
    public void ineligibleLearnerDoesNotJoinWaitlistWhenFull() {
        enrollAll("a", "b");
        assertEquals(EnrollResult.PREREQUISITE_NOT_MET, offering.enroll("noPrereq").result());
        assertState(List.of("a", "b"), List.of());
    }

    @Test
    public void ineligibleMessageNamesTheMissingCourses() {
        CourseOffering strict = new CourseOffering(1, Set.of("SQL101", "JAVA101", "GIT101"));
        strict.saveLearner("x", Set.of("GIT101"));
        assertEquals("You are not eligible. Reason: missing prerequisite course(s): JAVA101, SQL101.", strict.enroll("x").message());
    }

    @Test
    public void promotesInFifoOrder() {
        enrollAll("a", "b", "c", "d", "e");
        assertEquals(List.of("c"), offering.drop("a").promoted());
        assertEquals(List.of("d"), offering.drop("b").promoted());
        assertState(List.of("c", "d"), List.of("e"));
    }

    @Test
    public void removesWaitingLearnerAsSoonAsTheyBecomeIneligible() {
        enrollAll("a", "b", "c", "d");
        assertTrue(offering.saveLearner("c", Set.of()));
        assertState(List.of("a", "b"), List.of("d"));
        assertEquals(List.of("d"), offering.drop("a").promoted());
        assertState(List.of("b", "d"), List.of());
    }

    @Test
    public void enrolledLearnerKeepsSeatAfterLosingEligibility() {
        enrollAll("a");
        assertFalse(offering.saveLearner("a", Set.of()));
        assertState(List.of("a"), List.of());
    }

    @Test
    public void leavesSeatFreeWhenNobodyIsWaiting() {
        enrollAll("a", "b", "c");
        offering.saveLearner("c", Set.of());
        assertEquals(List.of(), offering.drop("a").promoted());
        assertState(List.of("b"), List.of());
        assertEquals(EnrollResult.ENROLLED, offering.enroll("d").result());
    }

    @Test
    public void removedLearnerWhoRegainsEligibilityJoinsAtTheBack() {
        enrollAll("a", "b", "c");
        offering.saveLearner("c", Set.of());
        offering.drop("a");
        enrollAll("d", "e");
        offering.saveLearner("c", Set.of(PREREQ));
        assertEquals(EnrollResult.WAITLISTED, offering.enroll("c").result());
        assertState(List.of("b", "d"), List.of("e", "c"));
    }

    @Test
    public void repeatedDropChangesNothing() {
        enrollAll("a", "b", "c", "d");
        offering.drop("a");
        assertEquals(DropResult.Status.NOT_ENROLLED, offering.drop("a").status());
        assertState(List.of("b", "c"), List.of("d"));
    }

    @Test
    public void invalidRequestsChangeNothing() {
        enrollAll("a", "b", "c");
        for (String bad : new String[] {null, "", "  "}) {
            assertEquals(EnrollResult.INVALID_REQUEST, offering.enroll(bad).result());
            assertEquals(DropResult.Status.INVALID_REQUEST, offering.drop(bad).status());
        }
        assertEquals(EnrollResult.UNKNOWN_LEARNER, offering.enroll("ghost").result());
        assertEquals(DropResult.Status.UNKNOWN_LEARNER, offering.drop("ghost").status());
        assertEquals(DropResult.Status.NOT_ENROLLED, offering.drop("d").status());
        assertState(List.of("a", "b"), List.of("c"));
    }

    @Test
    public void waitlistedLearnerCanLeaveTheQueue() {
        enrollAll("a", "b", "c", "d");
        assertEquals(DropResult.Status.REMOVED_FROM_WAITLIST, offering.drop("c").status());
        assertState(List.of("a", "b"), List.of("d"));
    }

    @Test
    public void rejectsInvalidSetup() {
        assertThrows(IllegalArgumentException.class, () -> new CourseOffering(0, Set.of()));
        assertThrows(IllegalArgumentException.class, () -> offering.saveLearner(" ", Set.of()));
    }

    @Test
    public void concurrentRequestsKeepCapacityAndUniqueness() throws Exception {
        for (int round = 0; round < 200; round++) {
            CourseOffering shared = new CourseOffering(10, Set.of());
            List<Callable<EnrollResult>> calls = new ArrayList<>();
            CountDownLatch start = new CountDownLatch(1);
            for (int i = 0; i < 50; i++) {
                String id = "s" + i;
                shared.saveLearner(id, Set.of());
                Callable<EnrollResult> call = () -> {
                    start.await();
                    return shared.enroll(id).result();
                };
                calls.add(call);
                calls.add(call); // every learner asks twice
            }
            ExecutorService pool = Executors.newFixedThreadPool(16);
            try {
                List<Future<EnrollResult>> futures = new ArrayList<>();
                for (Callable<EnrollResult> call : calls) {
                    futures.add(pool.submit(call));
                }
                start.countDown();
                List<EnrollResult> results = new ArrayList<>();
                for (Future<EnrollResult> future : futures) {
                    results.add(future.get());
                }
                assertEquals(10, Collections.frequency(results, EnrollResult.ENROLLED));
                assertEquals(40, Collections.frequency(results, EnrollResult.WAITLISTED));
            } finally {
                pool.shutdownNow();
            }
            CourseOffering.Snapshot state = shared.snapshot();
            assertEquals(10, state.enrolled().size());
            assertEquals(40, state.waitlist().size());
            Set<String> everyone = new HashSet<>(state.enrolled());
            everyone.addAll(state.waitlist());
            assertEquals(50, everyone.size());
        }
    }

    @Test
    public void concurrentDropsAndEnrollmentsKeepStateConsistent() throws Exception {
        for (int round = 0; round < 200; round++) {
            CourseOffering shared = new CourseOffering(10, Set.of());
            for (int i = 0; i < 60; i++) {
                shared.saveLearner("s" + i, Set.of());
            }
            // s0-s9 hold the seats and s10-s29 wait, in that order.
            for (int i = 0; i < 30; i++) {
                shared.enroll("s" + i);
            }

            CountDownLatch start = new CountDownLatch(1);
            ExecutorService pool = Executors.newFixedThreadPool(16);
            try {
                List<Future<Object>> futures = new ArrayList<>();
                for (int i = 30; i < 60; i++) {
                    String joining = "s" + i;
                    futures.add(pool.submit(() -> {
                        start.await();
                        return shared.enroll(joining).result();
                    }));
                    if (i < 40) {
                        String leaving = "s" + (i - 30);
                        futures.add(pool.submit(() -> {
                            start.await();
                            return shared.drop(leaving).status();
                        }));
                    }
                }
                start.countDown();
                List<Object> results = new ArrayList<>();
                for (Future<Object> future : futures) {
                    results.add(future.get());
                }
                assertEquals(30, Collections.frequency(results, EnrollResult.WAITLISTED));
                assertEquals(10, Collections.frequency(results, DropResult.Status.DROPPED));
            } finally {
                pool.shutdownNow();
            }

            CourseOffering.Snapshot state = shared.snapshot();
            // The ten longest-waiting learners get the ten seats, in order.
            List<String> expected = new ArrayList<>();
            for (int i = 10; i < 20; i++) {
                expected.add("s" + i);
            }
            assertEquals(expected, state.enrolled());
            assertEquals(40, state.waitlist().size());
            Set<String> everyone = new HashSet<>(state.enrolled());
            everyone.addAll(state.waitlist());
            assertEquals(50, everyone.size());
        }
    }
}
