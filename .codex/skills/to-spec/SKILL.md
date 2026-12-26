---
name: to-spec
description: Plan an AE2 feature from the conversation into a reviewed issue, spec, technical design, and implementation plan. Not for documented bugs or internal refactors.
metadata:
  upstream-repository: https://github.com/mattpocock/skills
  upstream-revision: 49dd158d1076134a641b33efb035946536778336
  upstream-path: skills/engineering/to-spec
license: MIT
---

# To Spec

Synthesize the conversation and repository evidence into a decision-complete issue and matching planning documents before code is
changed. Reuse settled decisions; interview only when a material decision is missing.
For a requested design interview, use `grill-with-docs` if installed or ask about unresolved decisions and document the answers. Do not invent product behavior or leave design choices for the
implementation agent.

## Establish The Feature

1. Treat the GitHub issue list as the source of truth. Find the matching open
   issue before planning. If none exists, create a tracking issue from the
   user's stated goal without adding unresolved or inferred behavior. Remove
   secrets, personal data, private paths, and private server details first. Use
   `gh issue create` with a body file, then read the created issue back. If the
   result is uncertain, stop instead of retrying blindly.
   Follow the [issue-label policy](../../../AGENTS.md#issue-labels).
   Link every known blocking issue and describe its impact in the new issue body
   so the dependency is visible.
2. Read `AGENTS.md`, `docs/architecture.md`, the closest feature documents, and
   the code seams needed to verify current behavior and supported targets.
3. Identify the highest existing test interfaces that exercise the behavior. Record
   what they catch and miss in the technical design; reuse approved testing choices.
   Resolve the goal, player-visible behavior, boundaries, compatibility, and
   acceptance criteria from the request and repository evidence. Ask the user
   only about decisions that materially change the feature.
4. Reuse an existing feature directory when the requirement extends it.
   Otherwise create `docs/<feature-slug>/` with:
   - `spec.md`: goal, player behavior and rules, compatibility, non-goals, and
     testable acceptance criteria;
   - `technical-design.md`: evidence, affected components and interfaces, state
     and data flow, validation, failures, compatibility or migration, and only
     decision-protecting alternatives;
   - `implementation-plan.md`: ordered implementation slices, exact ownership
     seams, tests and boundary checks, cross-version work, verification, and a
     measurable completion gate.

Keep the specification solution-neutral. Make the technical design and
implementation plan precise enough that implementation requires no product,
architecture, compatibility, or scope decisions.

Follow [the documentation lifecycle](../../../docs/documentation-status.md).
Start each new scope at `draft`; after planning decisions, approvals and consistency
review are complete, mark it `ready-to-implement` and link the issue and reviewed
plan. A planning merge never marks implementation `finished`. Preserve any hold.

## Self-Review

Review the three documents together before finalizing the issue:

- Every requested behavior and non-goal appears in the spec.
- New TTC statuses and features have an on/off option and a GuideME and GitHub
  wiki documentation step; changes to existing ones update both guides.
- Every acceptance criterion maps to a design path and implementation/test step.
- Server/client ownership, source-set reuse, all affected release-matrix rows,
  packets, persistence, security limits, translations, and optional integrations
  are covered when relevant.
- The documents agree on names, state, ordering, compatibility, and completion.
- Claims are backed by repository or upstream evidence, and no unresolved
  decision is disguised as an implementation detail.

Fix every review finding, then reread the result from the implementer's point of
view. Stop and ask the user if a decision still remains.

## Finalize The GitHub Issue

Draft one issue title and body covering the problem, resulting behavior,
non-goals, acceptance criteria, relevant risks, and the three document paths.
Remove secrets, personal data, private paths, and private server details. Show
the exact title and body and get explicit approval before replacing the tracking
issue's text. Any later issue-text change requires fresh approval.

Update the approved issue with `gh issue edit` using a body file, then read it
back. Add its URL to the spec and rerun consistency review across the issue and
all three documents. If issue creation or update fails or the result is
uncertain, stop instead of retrying blindly.

## Finish

Follow `AGENTS.md` for the single planning commit and wait for the hook-created
PR. Then run relevant documentation and link checks plus `git diff --check HEAD^ HEAD` for the planning commit. Report the issue
and PR URLs, document paths, review corrections, assumptions, and actual checks.
