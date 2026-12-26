---
name: setup-matt-pocock-skills
description: Inspect or repair this project's skill configuration. Normal use already has a configured GitHub tracker and documentation layout.
metadata:
  upstream-repository: https://github.com/mattpocock/skills
  upstream-revision: 49dd158d1076134a641b33efb035946536778336
  upstream-path: skills/engineering/setup-matt-pocock-skills
license: MIT
---

# Setup Matt Pocock's Skills

Inspect and reconcile the existing project configuration. Installation is already
configured: normal use does not require a setup interview.

1. Read `AGENTS.md`, `docs/agents/issue-tracker.md`,
   `docs/agents/triage-labels.md`, and `docs/agents/domain.md`.
2. Compare them with the actual Git remote, existing GitHub labels, feature
   document layout, and installed project skills. Keep optional global skills outside the repository.
3. Repair only a demonstrated gap or an explicitly requested configuration change.
   Ask only about a material unresolved choice, not facts already in the repo.
4. Keep these docs as pointers to authoritative rules. Preserve surrounding text;
   do not add duplicate catalogs or create a competing tracker or label taxonomy.
5. Follow the project writing workflow, then report actual changes and checks.

The GitHub tracker is the source of truth. Skill setup does not authorize creating
new labels, changing the hook/test ordering, or editing global skill settings.
