# Repository Workflow

- Work on a branch. Complete each fix or feature as one conventional commit.
- After every merge, update the primary checkout (the first entry from
  `git worktree list --porcelain`). Confirm it is on `master`, run
  `git -C "<primary>" pull --ff-only origin master` and verify its HEAD
  equals `origin/master` and contains the merge commit. Preserve local work.
  If blocked, report the cause without resetting, stashing or switching branches.
- Rebase only when the user explicitly requests it. A rebase does not require
  a full smoke run; choose verification from the actual changes and task scope.
- Run `scripts/setup-git.ps1` once per clone. Its post-commit hook pushes each
  commit and creates or updates the branch PR.
- Do not run local tests before the hook creates the PR. Afterward, run only the
  checks required by the applicable skill and report GitHub CI separately.
- Optional client presentation mixins must preserve vanilla behavior if their
  injection point changes: use `require = 0`, and verify both the remapped
  production target and a client startup when adding or changing one. Do not
  use this fallback for required gameplay or data hooks.
- When work reveals another issue, handle it based on its impact:
  - Fix it as part of the current task when it is related.
  - Fix it when it is unrelated but blocks the current task.
  - When it is unrelated and non-blocking, leave it out of the current change
    and create a detailed GitHub issue for it.
- Let the discovered repository skills own development, writing, release, issue,
  and Prism workflows. Do not duplicate their detailed rules here.

## Minecraft ports

- Keep only build configuration in `versions/<target>`. Put code, metadata,
  translations, tests and drivers in the owning mod. Share compatible code
  across targets. Keep reusable client seeds in `test-fixtures/clients`.
- A request to support a Minecraft version includes release readiness unless
  explicitly scoped to development. Follow [porting](docs/porting.md) and the
  development and release skills. Publishing needs separate authorization.

## Live checks

Run every Minecraft client, dedicated test server, Prism check and screenshot
on the private Ubuntu desktop under WSL. Follow [Ubuntu live checks](docs/dev-client.md#ubuntu-live-checks).
Keep the viewer closed and use Linux-local disposable runtimes and software
rendering. Build on the host. Leave VMware installed and idle. If Ubuntu
cannot run a check, fix it there or report it blocked. Never fall back to
Windows, VMware, host input or a visible WSLg window.

## Window defaults

Use Core's UiPrimitives for every window we own. Draw WINDOW_OVERLAY over the
current scene. Draw text tabs after the panel with the shared tab colors. Keep
the bottom edge under inactive tabs and join the active tab to the panel.
Keep tabs and actions fixed. Use Scroll with wheel and draggable thumb for
overflowing lists. Omit page controls. Preserve host styling on external screens.

## Issue Labels

- Close the local issue automatically once you've verified all its acceptance
  criteria and merged any required changes here. Record the evidence and
  confirm GitHub shows it as closed. A finished investigation can qualify
  even if the other mod hasn't shipped a fix.
- Never open issues in third-party mod repositories. If another mod prevents
  completion, keep the local issue open, add `blocked` and explain what would
  unblock it. Remove `blocked` once no blockers remain.
- Give each new issue exactly one `priority/<low|medium|high>` label and one
  `effort/<low|medium|high>` label. Reuse existing labels.
- Use `backlog` for deferred work. It is an implementation hold, even when its
  documentation is ready. Remove the hold only when the user authorizes starting it.
- Keep `in/progress` for active work, `recurrent` for recurring audits, and
  `display` for an addon UI that needs a TTC hook, when applicable.
- Do not create or apply area, issue-type, or LLM-model labels. Do not prefix
  issue titles with a type such as `[Bug]` or `[Feature]`.
- Preserve unrelated labels when updating an issue. Apply the same naming rules
  to open and closed issues.

## Local skills

Prefer the project-adapted skills in `.codex/skills/` over same-purpose global
workflows. When using a global skill, apply the [AE2 rules for shared workflows](docs/codex-skills.md#shared-workflows).
