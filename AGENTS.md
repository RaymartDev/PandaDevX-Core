# Working on PandaCore

PandaCore is a Java plugin framework for Minecraft servers. These instructions apply throughout the repository.

1. Read the user's request and the [development rules](docs/rules/rules.md). Open the [handoff](docs/brain/handoff.md) and [scratchpad](docs/brain/scratchpad.md). Check them against the current files and existing changes. Use the [agent memory index](docs/brain/README.md) to find relevant topic notes.
2. For sprint work, select one open item whose prerequisites are complete. Read its acceptance check and the relevant sections of the [MVP](docs/mvp/MVP.md) and [architecture](docs/architecture/architecture.md). A direct user request sets the scope for the session.
3. Implement the smallest change that satisfies the request. Run the relevant checks and inspect the resulting changes. Tell the user exactly which checks passed and which still need a server, dependency, or other prerequisite.
4. Update the scratchpad at useful checkpoints and leave a concrete next action for interrupted work. Check off a sprint item when its acceptance check passes. Record evidence in [verification](docs/brain/verification.md), refresh the handoff when the state changes, and log lasting technical choices in [decisions](docs/brain/decisions.md). Restore the blank scratchpad guide before opening or updating a pull request.

The MVP owns product requirements, the architecture owns design, and the sprint owns sequencing. If a decision changes a requirement or design, update the owning document as part of the same change. When a conflict would materially change the requested outcome, surface it to the user.
