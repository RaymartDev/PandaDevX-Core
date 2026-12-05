# Agent memory

Use this directory to resume PandaCore work across chats and interruptions. Start with the handoff and scratchpad, then read the topic pages that apply to your task.

| File | What to record |
| --- | --- |
| [Handoff](handoff.md) | The integrated baseline, active slice, verified state and next action. |
| [Scratchpad](scratchpad.md) | A working checkpoint with the branch, files or symbols, last useful check, blocker and exact next step. |
| [Decisions](decisions.md) | Lasting technical decisions, rationale and when to revisit them. |
| [Verification](verification.md) | Build and server evidence with commands, versions, commit or working-tree context, checksums and outcomes. |

Add a `docs/brain/<topic>.md` page when a recurring topic needs its own reference. Link it here and point readers to the relevant code or owning document. Keep requirements in the [MVP](../mvp/MVP.md), design in the [architecture](../architecture/architecture.md), and task order and completion in the [active sprint plan](../mvp/sprint3.md).

Update the scratchpad at useful checkpoints, especially before a long check or when a blocker changes. Before opening or updating a pull request, record verified results or lasting rationale in the relevant topic page, update the handoff and restore the blank guide. The [PR build](../../.github/workflows/build.yml) checks the full file against the blank template. Change both copies if the guide changes. Keep credentials, raw logs and machine-specific paths out of these notes.
