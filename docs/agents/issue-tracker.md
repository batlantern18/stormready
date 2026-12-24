# Issue tracker: GitHub

Issues and specs live as GitHub issues; use the `gh` CLI. Infer the repo from `git remote -v`; file only into the user's own repo (check `gh repo view --json nameWithOwner` before creating an issue in a fork).

## Conventions

- **Create:** `gh issue create --title "..." --body "..."` (heredoc for multi-line bodies).
- **Read / list:** `gh issue view <number> --json number,title,body,labels,comments`; `gh issue list --state open --json number,title,body,labels,comments`.
- **Comment / label / close:** `gh issue comment <number> --body "..."`, `gh issue edit <number> --add-label "..."`, `gh issue close <number>` (after commenting the explanation).
- **Sub-issues:** `gh issue create --parent <parent> ...` or `gh issue edit <parent> --add-sub-issue <child>` (`gh` 2.94+); otherwise put `Part of #<parent>` at the top of the child body.
- **Blocking:** `gh issue create --blocked-by <n>,<n> ...` or `gh issue edit <child> --add-blocked-by <blocker>` (`gh` 2.94+); older `gh` uses `gh api` issue dependencies with the numeric database id from `gh api repos/<owner>/<repo>/issues/<n> --jq .id`. Fall back to `Blocked by: #<n>` at the top of the child body. An issue is unblocked when every blocker is closed; count open blockers with `gh api repos/<owner>/<repo>/issues/<n> --jq .issue_dependencies_summary.blocked_by`.

PRs are **not** a request surface. When a skill says "publish to the issue tracker" or "fetch the relevant ticket", create or read a GitHub issue as above.

## Wayfinding maps

A map is one issue labelled `wayfinder:map` holding Notes / Decisions-so-far / Fog; child tickets are GitHub sub-issues labelled `wayfinder:<research|prototype|grilling|task>` and assigned once claimed. The frontier is the first open, unblocked, unassigned child in map order; resolving a ticket means comment → close → append a pointer to the map's Decisions-so-far.
