# Design: enrollment and FIFO waitlist for one course offering

## Service boundary
`CourseOffering` is a plain Java class covering one offering: enroll, drop and waitlist promotion.
`Main` is a thin command-line wrapper. No starter project was received, so this uses the
in-memory fallback described in the task.

## Data
| Field | Type | Purpose |
|---|---|---|
| capacity | int (at least 1, fixed) | Seat limit |
| prerequisites | set of course IDs | All are required |
| learners | learner ID to course IDs | Known learners |
| enrolled | insertion-ordered set | Seat holders |
| waitlist | insertion-ordered set | FIFO queue, no duplicates, direct removal |

## API
| Operation | Results |
|---|---|
| `saveLearner(id, completed)` | Adds or updates a learner; returns true if they were removed from the waitlist; throws on a blank ID |
| `enroll(id)` | A result, reasons and a message. Results: ENROLLED, WAITLISTED, ALREADY_ENROLLED, ALREADY_WAITLISTED, PREREQUISITE_NOT_MET, UNKNOWN_LEARNER, INVALID_REQUEST |
| `drop(id)` | DROPPED, REMOVED_FROM_WAITLIST, NOT_ENROLLED, UNKNOWN_LEARNER, INVALID_REQUEST, plus a `promoted` list |
| `snapshot()` | Consistent copy of enrolled and waitlist |

## Invariants (after every operation)
1. Enrolled count never exceeds capacity.
2. A learner is never both enrolled and waitlisted, and never listed twice.
3. If a seat is free, the waitlist is empty.
4. A refused or repeated request changes nothing.
5. Everyone on the waitlist is eligible.

## Eligibility and promotion
- A learner is eligible when they have completed every prerequisite course.
- Eligibility is checked before seats or the waitlist. An ineligible learner who asks to enroll
  is rejected, never joins the waitlist, and is told which courses are missing.
- A waiting learner who loses eligibility is **removed at once**, inside `saveLearner`.
  So an ineligible learner can never reach the front of the queue, and a seat that opens goes to
  the first learner waiting.
- A removed learner must enroll again, and joins at the back if the course is full.
- This relies on every eligibility change going through `saveLearner`. If completed courses came
  from another system, eligibility would also need checking at promotion.

## Concurrency and persistence
All public methods are `synchronized`, so each operation is atomic in one JVM. State is lost on
exit. With a database, each operation would need one transaction that locks the offering row,
with a unique constraint on (offering, learner).

## Assumptions and tradeoffs
- `drop` also lets a waitlisted learner leave the queue.
- Losing eligibility does not unenroll someone who already holds a seat.
- Removing ineligible learners keeps the queue simple, but a learner loses their place even if
  the problem was temporary.
- One lock is simple and enough for one offering.
