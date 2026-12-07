# Agent memory

Use this directory to resume PandaCore work across chats and interruptions without reading the entire repository. Start with `handoff.md`, `scratchpad.md`, and this index, then open **only** the topic memory file(s) and doc sections relevant to your current task.

## Core state files

| File | When to read / update |
| --- | --- |
| [Handoff](handoff.md) | Always read first. Refresh whenever the active branch, PR, release, or next action changes. |
| [Scratchpad](scratchpad.md) | Always read first. Update at checkpoints; clear completed entries once durable notes are recorded. |
| [Decisions](decisions.md) | Read on-demand for relevant ADRs. Append a dated entry whenever a lasting technical choice is made. |
| [Verification](verification.md) | Read on-demand for prior test baselines. Record build/test/server evidence after each completed task. |
| [Local runbooks](../../runbook/README.md) | Read only when running local Paper/Spigot/vanilla-client playtests. |

## Topic memories (`docs/brain/<topic>.md`)

Update the matching topic file (or create a new one and index it here) **after every completed task** so future sessions can load subsystem context on-demand.

| Topic file | Scope |
| --- | --- |
| [Build & CI](build-and-ci.md) | M0 (Sprint 1): pinned Java/Gradle/Paper/Spigot/PacketEvents matrix, 5-module layout, Shadow relocations, Checkstyle, `:core-api:verifyApiBoundary`, and GitHub Actions CI. |
| [Runtime](runtime.md) | M1 (Sprint 2, `CORE-01`–`CORE-02`): `PandaCore` service discovery, `PandaCoreRuntime` lifecycle/rollback, `config.yml` validation, `SchedulerService`/`TaskScope`, `TextService`, and `ItemIdentityStore`. |
| [Visual Transport](visual-transport.md) | M2 (Sprint 3, `CORE-03`–`CORE-05`): internal PacketEvents adapter, `runtime.minecraft.v1_21_11` codecs/geometry, `VirtualDisplayService`, 256/tick reconciliation, passenger attachments, interpolation, and `WearerVisibility`. |
| [Assets](assets.md) | M3 (Sprint 4, `CORE-06`–`CORE-08`): `AssetService`, startup registration window, path validation, deterministic PUA glyph allocation, and upcoming pack compiler / delivery / custom items. |

## Owning specifications (read on-demand by section)

- Requirements: [MVP](../mvp/MVP.md)
- System design: [Architecture](../architecture/architecture.md)
- Sequencing & acceptance: [Active sprint (Sprint 4)](../mvp/sprint4.md)
- Coding & workflow rules: [Development rules](../rules/rules.md)

Keep `docs/brain/evidence/` and `runbook/` local to the workspace, and keep credentials, raw logs, and machine-specific paths out of these notes.
