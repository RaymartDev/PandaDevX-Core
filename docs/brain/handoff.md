# Current handoff

Check these notes against the working tree and remote branch before starting [Sprint 4](../mvp/sprint4.md). Use the [scratchpad](scratchpad.md) for unfinished steps.

`AGENTS.md`, `docs/` and `runbook/` are local to this workspace. Use the runbooks to start, capture, hand over or restart the local playtests. [Local playtest runbooks](../../runbook/README.md)

| Field | Current state |
| --- | --- |
| Integrated | S4.1 (`0.3.1`) merged into `develop` at `d9f8ad7` via [PR #18](https://github.com/RaymartDev/PandaDevX-Core/pull/18). |
| Release | M2 reached `main` at `8215e5a` via [PR #17](https://github.com/RaymartDev/PandaDevX-Core/pull/17) and is tagged [`v0.3.0`](https://github.com/RaymartDev/PandaDevX-Core/tree/v0.3.0). [Main release CI](https://github.com/RaymartDev/PandaDevX-Core/actions/runs/47581077505) |
| Current slice | Sprint 4 ([sprint4.md](../mvp/sprint4.md)) for M3 (Assets & Custom Items: `CORE-06`, `CORE-07`, `CORE-08`) on the `0.3.x` development line. **S4.2 (`0.3.2`)** is implemented on `feature/s4.2-pack-compiler` (PR pending into `develop`). |
| Next action | Merge the S4.2 PR into `develop` after CI passes, then branch `feature/s4.3-pack-delivery` from `develop` and implement **S4.3 — External pack delivery and per-player status tracking** (`0.3.3`). |
| Release sequence | Complete S4.1–S4.5 on feature branches into `develop`, then cut `version/0.4.0`, verify on Paper and Spigot with a vanilla client, merge to `develop`, promote to `main`, and tag `v0.4.0`. |
