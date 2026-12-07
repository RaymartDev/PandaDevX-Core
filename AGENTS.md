# Working on PandaCore

PandaCore is a Java plugin framework for Minecraft servers. These instructions apply throughout this repository. Keep `docs/brain/evidence/` and `runbook/` local to the workspace.

1. **Read on-demand.** Start with the user's request, [handoff](docs/brain/handoff.md), [scratchpad](docs/brain/scratchpad.md), and the [agent memory index](docs/brain/README.md). Check them against current files and `git status`. Then read **only** the docs necessary for the current task: the relevant `docs/brain/<topic>.md` memory file(s), the active sprint item, and the specific sections of [development rules](docs/rules/rules.md), [MVP](docs/mvp/MVP.md), or [architecture](docs/architecture/architecture.md) that apply. Do not read unrelated docs upfront.
2. **Scope the work.** For sprint work, select one open item whose prerequisites are complete and read its acceptance check. A direct user request sets the scope for the session.
3. **Implement and verify.** Make the smallest change that satisfies the request. Run the relevant checks and inspect the resulting changes. Tell the user exactly which checks passed and which still need a server, dependency, or other prerequisite.
4. **Update memories and docs after every completed task.**
   - Update or create the relevant `docs/brain/<topic>.md` project memory file and register it in [docs/brain/README.md](docs/brain/README.md).
   - Update other affected docs as part of the same task: check off the sprint item when its acceptance check passes, record evidence in [verification](docs/brain/verification.md), refresh [handoff](docs/brain/handoff.md), log lasting technical choices in [decisions](docs/brain/decisions.md), and update [architecture](docs/architecture/architecture.md), [MVP](docs/mvp/MVP.md), `CHANGELOG.md`, or `README.md` when contracts, design, or requirements change.
   - Update [scratchpad](docs/brain/scratchpad.md) at useful checkpoints and clear completed entries once durable notes are recorded.

The MVP owns product requirements, the architecture owns design, the sprint owns sequencing, and `docs/brain/<topic>.md` owns compact subsystem memories for on-demand lookup. When a conflict would materially change the requested outcome, surface it to the user.
