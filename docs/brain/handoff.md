# Current handoff

Check these notes against the working tree and remote branch before resuming [Sprint 2](../mvp/sprint2.md). Use the [scratchpad](scratchpad.md) for unfinished steps.

| Field | Current state |
| --- | --- |
| Integrated | S2.5 merged into `develop` at `2d5f16b`. |
| Current slice | `version/0.2.0` packages the M1 runtime. S2.5 candidate `c094737` passed the M1 exit checks on Paper and Spigot. [Verification record](verification.md#s25-m1-runtime-candidate) |
| Hosted CI | The [S2.5 candidate build](https://github.com/RaymartDev/PandaDevX-Core/actions/runs/47550123272) passed. |
| Next action | Promote `0.2.0` to `main` through [PR #9](https://github.com/RaymartDev/PandaDevX-Core/pull/9), then tag the verified merge commit. [Release workflow](../rules/rules.md#git-and-release-workflow) |
