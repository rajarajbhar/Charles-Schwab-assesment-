# AI prompt and use record

**Tool:** Claude (Claude Sonnet 5.6), 24 December 2026.
**AI contribution:** the AI proposed the design and wrote the code, tests and documents.
**My contribution:** language choice, design-before-code approach, and the eligibility rule below.

## Prompts and outcomes
| # | My prompt or choice                                                                                              | AI response (summary) | Outcome | Informed |
|---|------------------------------------------------------------------------------------------------------------------|---|---|---|
| 1 | Shared the task: "I have this assesment"; chose Java and "Plan and design first"                                 | Proposed service API, results, invariants, one lock, JUnit tests. Ineligible learners rejected at enrollment; waitlisted learners who become ineligible skipped but keep their place | Edited (see 3) | Design |
| 2 | "Did the company give you a starter project... check they shared?"                                               | The task text refers to a starter but contains no link to one; suggested the in-memory fallback | Accepted | README, DESIGN |
| 3 | "ineligible learner should not join in even waitlist"                                                            | Confirmed rejection at enrollment; changed the promotion rule to remove an ineligible learner instead of keeping their place | Edited proposal, then approved with "go" | `CourseOffering.drop`, DESIGN |
| 4 | "go"                                                                                                             | Code, tests, command-line wrapper and documents | See verification and review | All files |
| 5 | "check if learner is eligible then add in the waiting list", and if not-eligible return error message with the reason | Moved the eligibility check ahead of the waitlist checks; added `EnrollResponse` with missing courses and a message; added 2 tests | Implemented as requested | `CourseOffering`, `EnrollResponse`, `Main`, tests, DESIGN |
| 6 | "in waiting list we will add only eligible member"                                                               | Waiting learners who lose eligibility are now removed immediately; the promotion-time recheck was removed. This replaces the outcome of 3 | Implemented as requested | `saveLearner`, `drop`, `DropResult`, tests, DESIGN |
| 7 | Asked to check the tests against the task, then approved adding a test ("yes add") | Added a test for simultaneous drops and enrollments | Accepted | `CourseOfferingTest` |
| 8 | Asked to see the list of learners | Added a `learners` command to the command-line demo | Accepted | `Main`, README |
| 9 | Reported that `enroll asha 5` was treated as `asha` | Fixed `enroll` and `drop` to read the full learner ID | Accepted | `Main` |
| 10 | Asked for existing learners to show as updated, and for the README to be updated | Added the `UPDATED` message and a Commands section | Accepted | `Main`, README |

## Verification run by the AI
Environment: OpenJDK 21 compiling for Java 17, JUnit 4.13.2, run with `javac` and `JUnitCore`.
`mvn test` was **not** run there, because Maven could not download its plugins offline.

- 16 of 16 tests passed, in five consecutive runs.
- Command-line demo run with rejection, waitlisting, promotion and a repeated drop.
- Deliberate faults, each restored afterwards:

| Fault introduced | Tests failed |
|---|---|
| Ineligible waiting learner not removed | 3 |
| No eligibility check at enrollment | 3 |
| No duplicate-waitlist check | 2 |
| Capacity off by one | 9 |
| Newest-first promotion | 2 |
| `synchronized` removed (three runs) | 1 in each run |

A 17th test (simultaneous drops and enrollments) was added later: 17 of 17 passed in 10 runs, and with `synchronized` removed, 2 tests failed in each of three runs. The fault table above is from the 16-test version.

## My own review
- [x] Ran `mvn test` on my machine. Result: 17 of 17 tests passed.
- [x] Read `CourseOffering.java` and can explain.
- [x] Read the tests against acceptance criteria 1 to 6.
- [x] Suggestions I changed during this work: the AI first proposed keeping ineligible
  learners on the waitlist. I required that only eligible learners can be on it,
  so they are now removed.
