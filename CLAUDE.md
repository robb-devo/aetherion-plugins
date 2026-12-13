# Aetherion plugins — start here

- Current state (modules, live builds, content, where code lives): `docs/PROJECT_STATE.md`
- Code health, the 2026-12 cleanup and the decisions still open: `docs/CODE_AUDIT_2026-12-12.md` (the 2026-11-10 audit
  is history)
- Older beta work list: `docs/BETA_AUDIT_2026-10-19.md`
- Build and test: `README.md`, section "Build".
- This repo is **public**. Ops, hosting and access details are private: `aetherion-ops/docs/` on Robb's PC. Never
  commit hosts, IPs, keys, tokens, passwords, ports, server ids or personal paths here.

Rules that keep breaking things when ignored:
- `main` equals live. Merge the PR first, then build and deploy from the clean clone of `main`
  (`IdeaProjects/_deploy/aetherion-plugins`); never from a work branch or the stale root checkout.
- Never overwrite live plugin YAMLs; patch them.
- After deploying a jar, restart every server that loads it, and keep exactly one jar file per plugin per server.
- Resource-pack swap: build it with `AetherionItems/tools/build_served_pack.py` from the live zip and replace the
  served zip. Nothing else: the proxy (AetherionProxy) re-reads the hash every minute and sends it; backends
  advertise no pack, keep their `resource-pack=` empty.
- Read `docs/PROJECT_STATE.md` before rescanning the repo or the servers; update it when state changes.
- Agent prompts are history, not specs. The old ones in `docs/prompts/` were removed in the 2026-12 cleanup (git
  history keeps them); only `docs/prompts/texturepack_briefing/` stays, the October live-pack snapshot handoffs use.
