package registration;

import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;

/** Command-line prototype: one offering with 2 seats that requires JAVA101. */
public class Main {

    public static void main(String[] args) {
        CourseOffering offering = new CourseOffering(2, Set.of("JAVA101"));
        System.out.println("Commands: learner <id> [courses...] | enroll <id> | drop <id> | status | learners | exit");
        // Kept here for display only, in the order learners were first added.
        Map<String, Set<String>> learners = new LinkedHashMap<>();
        Scanner in = new Scanner(System.in);
        while (in.hasNextLine()) {
            String line = in.nextLine().trim();
            String[] parts = line.split("\\s+");
            String command = parts[0];
            String id = parts.length > 1 ? parts[1] : null;
            // enroll and drop take one ID, so use all the remaining text: "asha 5" is not "asha".
            String rest = line.substring(command.length()).trim();
            String target = rest.isEmpty() ? null : rest;
            if (command.equals("exit")) {
                return;
            } else if (command.equals("learner") && id != null) {
                Set<String> courses = new HashSet<>(Arrays.asList(parts).subList(2, parts.length));
                boolean removed = offering.saveLearner(id, courses);
                boolean existing = learners.put(id, courses) != null;
                System.out.println((existing ? "UPDATED " : "SAVED ") + id);
                if (removed) {
                    System.out.println(id + " was removed from the waiting list: no longer eligible.");
                }
            } else if (command.equals("enroll")) {
                System.out.println(offering.enroll(target).message());
            } else if (command.equals("drop")) {
                System.out.println(offering.drop(target));
            } else if (command.equals("learners")) {
                printLearners(learners, offering.snapshot());
            } else if (command.equals("status")) {
                System.out.println(offering.snapshot());
            } else {
                System.out.println("Unrecognised command");
            }
        }
    }

    private static void printLearners(Map<String, Set<String>> learners, CourseOffering.Snapshot state) {
        if (learners.isEmpty()) {
            System.out.println("No learners added yet.");
        }
        learners.forEach((id, courses) -> {
            String status = "Not enrolled";
            if (state.enrolled().contains(id)) {
                status = "Enrolled";
            } else if (state.waitlist().contains(id)) {
                status = "Waiting, position " + (state.waitlist().indexOf(id) + 1);
            }
            System.out.println(id + " | courses: " + (courses.isEmpty() ? "none" : String.join(", ", courses))
                    + " | " + status);
        });
    }
}
