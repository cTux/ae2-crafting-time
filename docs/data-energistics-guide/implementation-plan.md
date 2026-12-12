# Document the Data Energistics guide limitation

Scope and status: [reviewed specification](spec.md). Planning review is
complete; implementation and the checks below have not started.

1. Review this spec and design against #753 and the pinned artifacts. Keep the
   issue's existing documented-boundary alternative; no requirement update is
   needed. Deliver planning through the repository's documentation workflow.
2. Add the concise known limitation to the Data row in `docs/dependencies.md`
   and the detailed evidence/boundary note to
   `docs/ae2-addon-integration/data-energistics.md`. Preserve unrelated text.
3. Commit the documentation change using the repository hook/PR workflow before
   running local verification. Do not change runtime code, pins or external
   resources to make the diagnostic pass.
4. Verify the three input hashes from the design. With the pinned GuideME parser
   and PageCompiler options, read the nine original Data pages from the jar and
   compare them with in-memory `<br/>` replacements. Require nine original
   failures, nine corrected parses and exactly 27 replacements. Retain the
   command, per-page results and input identities as evidence without vendoring
   page contents. A mismatch returns to investigation.
5. Review documentation links, version boundaries and claims against that
   evidence. Record parser verification separately from GitHub CI and from the
   unperformed UI check. Complete the required PR review/check workflow before
   marking this documentation scope finished.

| Criteria | Verification |
| --- | --- |
| G1 | Review both published repository notes against #753 and the pinned log. |
| G2 | Exact-artifact parser A/B and replacement-count report. |
| G3 | Review wording against the separate crafting and restart evidence. |
| G4 | Review the full diff and unchanged input hashes. |

When an upstream corrected addon becomes available, separately qualify all nine
pages in the GuideME UI with content, line breaks and navigation checks. Do not
claim that future result or require a full crafting smoke matrix for this
documentation-only delivery.
