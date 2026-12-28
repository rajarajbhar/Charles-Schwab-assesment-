# Course waitlist

Enrollment, drop and FIFO waitlist promotion for one course offering. See `DESIGN.md` and `AI-USE.md`.

## Requirements
JDK 17 or later, and Maven (needs internet access on first run to download JUnit and plugins).

## Run the tests
    mvn test

## Run the command-line prototype
    mvn -q compile
    java -cp target/classes registration.Main

The demo offering has 2 seats and requires `JAVA101`:

    learner asha JAVA101
    enroll asha
    status
    drop asha
    exit

## Commands
| Command | What it does |
|---|---|
| `learner <id> [courses...]` | Adds a learner (`SAVED`) or updates an existing one (`UPDATED`) |
| `enroll <id>` | Enrolls or waitlists the learner, or says why not |
| `drop <id>` | Drops an enrolled learner or removes a waiting one |
| `status` | Shows the enrolled and waiting lists |
| `learners` | Shows every learner added, with courses and current status |
| `exit` | Quits |

- `learner` **replaces** the learner's completed courses, so list all of them each time. A waiting
  learner who becomes ineligible is removed from the waiting list.
- For `enroll` and `drop`, all text after the command is the ID, so `enroll asha 5` reports that
  the learner is not found.
- Learner IDs and course codes are case-sensitive.

## Limitations and follow-up risks
- In-memory only; state is lost on exit.
- Locking protects one JVM, not several service instances.
- A waiting learner who loses eligibility loses their place, even if the problem is temporary.
- Removal is reported only to the caller of `saveLearner`; there is no notification or audit history.
- No authentication: any caller can enroll or drop any learner ID.
- One offering, with fixed capacity and prerequisites.
- The concurrency test is probabilistic: passing does not prove there are no race conditions.
