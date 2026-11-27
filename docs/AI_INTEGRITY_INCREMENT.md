# AI source-integrity increment

Scope: conservative application validation of the compact organiser's literal suggestions. No model, prompt, native runtime, schema, repository approval, or UI changes. Source edits are limited to `CompactOrganisation.kt`; regression cases are in `OrganisationIntegrityTest.kt`.

## Demonstrated risks and resulting behavior

A literal substring can contradict its source by omitting a qualifier. For example, `complete the dashboard` occurs inside `I could not complete the dashboard`, and `reduce errors` occurs inside `I suspect the change may reduce errors`. Compact validation now retains the surrounding qualifying clause for work, results, outputs, decisions, blockers, next steps, and titles. A title exceeding its existing size limit is left empty rather than truncated into a claim. Planned work detected outside the model's excerpt remains planned; a future benefit remains a hypothesis, not a reported result. Positive reported results still remain available as suggestions.

Time validation now examines each matching occurrence against its own source clause. It rejects denied, planned, hypothetical, budgeted, or remaining time instead of accepting a copied number. The source `I did not spend two hours debugging; it took 20 minutes` can retain the supported 20-minute fact if the model supplies it, but cannot retain the denied two hours. An earlier future/denied occurrence no longer hides a later actual occurrence of the same quantity. A duration gets an additional literal source-context grounding entry so review can show which occurrence supports it.

Adjacent approximate/bounded qualifiers are retained, including `approx.` and `at most`. An omitted bound/range cannot turn `between one and two hours` or `1–2 hours` into an exact numeric total. Multiple supported time facts are left for manual selection rather than arbitrarily taking the first or summing them. Ordinary exact compound durations and approximate actual durations remain supported. Uncertainty about a research topic does not by itself negate time explicitly spent researching it.

Matching is bounded: more than 32 occurrences of a supplied excerpt leave that fact unsupported; more than two distinct contextual readings of a semantic fact also leave it empty. This avoids unbounded repeated source scanning and overlong review proposals. These are conservative limits, not a claim that frequently repeated text is false.

## Project and approval boundary

The validator receives allowed project IDs, not names or a semantic mapping. It can reject an unknown ID, but cannot prove that a model chose the right project when names/topics overlap. Returned project choices now carry an explicit uncertainty asking for confirmation. They remain candidate IDs, never persisted relationships or automatic approval.

The existing repository separately suppresses project candidates when the user has selected a project/work item, and uses explicit/user context on approval. This increment does not change that behavior. Ambiguous project quality remains a model/review problem; ID validation is not semantic proof.

## Verification and limits

The original sixteen deterministic synthetic regression tests passed in the integrated 0.8 build (`OrganisationIntegrityTest` XML: 16 tests, zero failures/errors/skips). They cover denied completion/time (including whole-clause time quotes), valid whole-clause actual time, a valid time alongside a denied time, repeated future/denied versus actual quantities, omitted planning, omitted uncertainty/negation, future versus actual results, exact/approximate/range time, multiple actual durations, explicit time with an uncertain research subject, project-review uncertainty, and bounded repeated text.

The actual-phone 0.8 ten-case synthetic boundary audit passed nine cases. The failure retained the literal work quote `Spent roughly 45 minutes debugging missing CSV headers` but omitted a separate time fact entirely. Genuine recorded output remains in `artifacts/ai-boundaries-0.8-synthetic.txt`. The audit is a small sequential regression sample, not a controlled latency study or general quality guarantee.

The 0.9 increment adds a narrow deterministic recovery when no time fact was supplied: a validated actual-work quote may provide an explicit duration immediately attached to a past elapsed-time predicate (`spent`, `took`, `lasted`, `logged`, or `worked for`). The same negation, planning, qualifier, and source-occurrence checks still apply. It does not extract time from arbitrary note text, document/video lengths, configured timeouts, or generic future budgets, and does not repair a contradictory/invalid explicit time fact by guessing what the model intended. Multiple quantities in a source time clause remain unknown rather than selecting a partial total. Independent planned clauses do not erase a separate actual quoted duration.

Six additional deterministic tests (22 methods total) include the exact recorded failed model JSON, valid explicit elapsed-time predicates and a bounded duration, denied/planned/hypothetical/reference durations, actual work alongside a future budget, multiple actual durations, and an invalid explicit time fact. These new cases await the owning session's integrated rerun and actual-phone repeat. No prompt/model/runtime was changed for this recovery.

The owning session records final build/device results in `UPGRADE_HANDOFF.md`; this worker did not run Gradle, ADB, or inference. Deterministic recovery of a literal user-provided quantity is not a model time estimate, and remains reviewable suggestion data. Original capture data is untouched.

Clause boundaries and qualifier recognition are English heuristics. They do not establish logical entailment, handle every negation/quotation/conditional, resolve sarcasm or arbitrary multilingual text, or reliably split multi-activity notes. Conservative empty fields can occur in compound/long/ambiguous clauses. A whole model work quote mixing actual and future work can still be conservatively classified as planned, so its time remains empty. The work-only recovery deliberately does not parse compound multi-quantity elapsed-time clauses or all possible natural-language expressions of elapsed time. The general older `validateExtraction` contract is unchanged; this hardening applies to the production compact adapter path. Every generated proposal still requires user review, and original notes remain untouched.
