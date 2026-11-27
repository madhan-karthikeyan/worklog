# Local organisation quality audit

## 0.10 automatic organisation option

Explicit user request permits batch automatic saving without per-note approval. Settings offers Organise all notes in background and an optional Save organisation automatically switch for individual processing. Application source validation/manual overrides still apply; unknown fields remain empty and show None detected. Automatically saved entries are labelled accordingly. One actual Qwen3-4B background/capture/auto-save workflow passes72.434s; this is not broad accuracy, latency or battery evidence. The model/prompt were not replaced. Historical review-only requirements below describe earlier releases.


The initial 1.5B organiser was not reliable enough. Passing JSON/schema tests did not establish useful organisation. Tests use synthetic notes, never the user's private notes.

## Actual OnePlus baseline

Qwen2.5-1.5B-Instruct Q4_K_M, existing CPU runtime, 4threads. Original large-schema pipeline failed all3 usefulness cases: learning62.146s, blocker50.962s, duration82.279s. It invented a duration mention by quoting the activity, omitted the blocker, lost a literal next step because it lacked duplicate grounding, and classified a simple approximate duration as uncertain. See `artifacts/ai-quality-baseline-synthetic.txt`.

Shortening the old prompt/source repair reduced times to41.048/45.787/37.405s, but passed only2 of3 original checks. Learning was also labelled Development and lost classification in validation. That attempt is not the final solution and did not meet useful classification requirements. See `artifacts/ai-quality-prompt-only-synthetic.txt` and `artifacts/device-session-ai-capture-current.txt` (10/12 tests passed; quality and one old UI runner failed).

## Qwen3-4B OnePlus sample (2026-11-27)

The user-selected `Qwen3-4B-Q6_K.gguf` was imported from Downloads into Worklog's private model storage and selected in app settings. On one synthetic blocker/next-step note, the validated candidate retained source-grounded blocker and next-step facts and passed the test's no-invented-duration/no-false-completion checks. The model file is 3,306,260,704 bytes; one cold end-to-end inference took 53,821ms and returned 239 characters (about 4 characters/second). The sampled process PSS peak was 5,939,230kB.

This is one CPU-only sample, not a latency percentile, broad accuracy claim, thermal/battery test or comparison against the earlier model. The observed response time and memory use are substantial; assess sustained use and broader held-out cases before calling the model performant or broadly reliable. The synthetic test did not save its note to the user's journal. The Downloads original was not removed.

## Current inference contract

`CompactOrganisation.kt` asks only for title, managed work type, literal tags, candidate project and a bounded list of quoted facts. No model-generated source IDs, timestamps, numeric totals or duplicate grounding objects. Application code validates every quote against the raw revision, keeps unsupported claims empty with a review warning, distinguishes planned work, normalises explicit time qualifiers, and builds the existing schema1 proposal with source provenance. No database migration or automatic approval. Custom/Debug work types can be suggested; explicit user context still wins.

The quality gate now includes correct Learn/Research/Debug classification, blocker/next-step extraction, absent duration remaining absent, approximate-time provenance, and planned work not becoming actual time. First actual-phone compact repeat: Learn23.515s, blocker27.884s, Debug24.869s and planned work23.582s passed; duration23.338s failed because the quote dropped adjacent "around". The application now restores the adjacent literal source modifier before deriving the qualifier. Targeted actual-phone repeats pass duration16.274s and planned13.374s (`artifacts/device-ai-duration-background-fixed.txt`); the real foreground-service/background-capture check in that run also passed (2tests,48.511s combined). A subsequent fresh five-case run on the current installed build passes all five together: Learn 22.342s, blocker/next step 18.044s, approximate duration 15.669s, Debug 13.104s and planned work 11.677s (80.954s total test). Evidence: `artifacts/device-ai-compact-full-current.txt` and `artifacts/ai-quality-compact-full-current-synthetic.txt`. These are individual samples, not controlled latency percentiles. Original failed compact run/output are retained in `artifacts/device-ai-compact-quality.txt` and `artifacts/ai-quality-compact-synthetic.txt`. Do not describe the model as broadly reliable from these few examples. All suggestions still need review.

Empty results use NO_SUGGESTIONS, not READY. Fixed safe failure messages distinguish invalid structure, source/accuracy validation, missing/incompatible model, memory/context/output bounds and timeout. Exception text and private generated output are not logged.

Still required beyond this regression gate: a broader held-out corpus, multi-activity/ambiguous-project cases, thermal/battery measurements, cold/warm and p50/p95 latency, large-note limits, alternative-model/runtime comparison. The source-backed compact path deliberately favours literal extracts over polished summaries or inferred achievements.

## OnePlus usage recommendation

The current Qwen3-4B-Q6_K model remains the more conservative choice when extraction quality matters, but the only OnePlus sample took 53.8s and reached about 5.94GB sampled process PSS. Automatic organisation is therefore off by default; a manual request still consumes CPU and battery, while opting into automatic processing can run it after every save.

If responsiveness and memory use matter more, Qwen3-1.7B Q4_K_M is a smaller candidate worth comparing on the same held-out notes. The official [Qwen3-1.7B model card](https://huggingface.co/Qwen/Qwen3-1.7B) describes the 1.7B model; a community [GGUF quantization listing](https://huggingface.co/Antigma/Qwen3-1.7B-GGUF) lists Q4_K_M at about 1.28GB. This alternative has not been imported or tested in Worklog, so its speed, battery use and extraction accuracy are unknown. Do not treat it as a proven replacement or download it without the user's approval.
