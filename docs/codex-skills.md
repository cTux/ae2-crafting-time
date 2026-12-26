# Codex skills

Keep a skill in `.codex/skills/` when its steps depend on AE2, Minecraft,
or this repository's tracker, documentation or Git workflow. Install reusable
skills in `$CODEX_HOME/skills/`. Use `ask-matt` to choose a workflow.
Prefer project skills when names overlap.

## Project workflows

Use the AE2 development, writing, release, test-driver, client smoke, Prism
and guide-image skills for mod work. `prototype` uses Minecraft screen constraints.
`pr` updates the PR created by the Git hook. `setup-matt-pocock-skills` checks
the existing configuration without installing global tools.

`to-spec` preserves the reviewed issue text, feature spec, technical design and
implementation plan. Use `wayfinder` for open decisions, `to-tickets` to split
the work and `triage` for incoming issues. The main agent owns implementation
and review in both `implement` and `implement-spec`.

Read the [tracker configuration](agents/issue-tracker.md),
[triage mapping](agents/triage-labels.md) and [domain layout](agents/domain.md)
as needed. Follow [AGENTS.md](../AGENTS.md) for Git, test ordering and labels.

## Shared workflows

Apply these rules with or without global skills.

- For design, architecture reviews and terminology, read [the architecture](architecture.md),
  the development skill and the relevant feature designs. Preserve client and
  server ownership, pure Java logic, thin loader adapters, source-set reuse,
  optional integrations, wire and NBT compatibility and all supported targets.
  Keep decisions in the existing feature documents. Use the domain layout above
  for agreed terms. A discussion alone doesn't authorize a refactor.
- Keep reviews read-only unless fixes were requested. Report actionable findings
  with paths and evidence. Keep required boundary tests.
- Write regression tests before fixes. Wait for the hook-created PR before running
  local checks. If needed, demonstrate failure safely afterward. Follow the
  development skill's testing reference for Gradle, JUnit and boundary checks.
  Validate documentation and static resources directly.
- Diagnose with the prepared client or named Prism workflow on Ubuntu. Prefer
  the PowerShell driver. Missing test interfaces don't waive coverage. Report
  unavailable reproductions as unverified.
- Check compatibility against primary sources and current upstream code.
  Research alone doesn't authorize running downloads, publishing, changing
  accounts or accessing credentials. Keep requested reports beside feature docs.
- Follow `ae2-crafting-time-writing` for repository text, including agent
  instructions, translations and release copy. Keep drafts unpublished until
  approved. Preserve invocation policies, validate changed skills and check
  discovery separately.
- Preserve the post-commit workflow during retrospectives. Use `to-spec` for
  workflow plans under `docs/<workflow-slug>/`. Planning doesn't lift `backlog`,
  schedule work or start implementation. Ground lessons in supported Java
  targets and keep personal notes outside tracked docs.

## Upstream and local rules

The imported skills come from [mattpocock/skills](https://github.com/mattpocock/skills)
at commit `49dd158d1076134a641b33efb035946536778336`. Each imported `SKILL.md`
records its upstream path and revision. The MIT notice is retained in
`.codex/skills/LICENSE.mattpocock`; the PR visuals also retain the HumanLayer
notice in `.codex/skills/LICENSE.humanlayer` and their upstream credits.
Review local adaptations before updating; do not overwrite them with a bulk refresh.
