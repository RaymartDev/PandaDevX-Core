# Working scratchpad

Fill these fields while working. Move useful findings into the [agent memory](README.md) and clear the entry when the task is complete.

## Current task

- **Task and branch** S4.4 (`0.3.4` — Custom item registry, model binding and serialization) implemented on `feature/s4.4-custom-items`, opening PR into `develop`.
- **Files or symbols** `ItemService`, `PandaCore#items`, `VirtualDisplayService.Appearance#ofItem`, `ItemModelBinder`, `v1_21_11.ItemModelBinding`, `ItemSerializer`, `DefaultItemService`, `DisplayUpdate`, `v1_21_11.ItemDisplayMetadata`, `BukkitVirtualDisplayService`, `MinecraftVersionAdapters`, `PandaCoreRuntime`, `PandaCorePlugin`, `PandaCoreTestConsumer`.
- **Last check and result** `.\gradlew.bat clean build` passed (130 JUnit tests, Checkstyle 0 warnings, `:core-api:verifyApiBoundary`).
- **Blocker or pending check** Waiting for S4.4 PR CI and merge into `develop`, plus real Paper 132 and Spigot 4598 + vanilla 1.21.11 client smoke checks for S4.3/S4.4 before S4.5 (`0.4.0`).
- **Next action** Merge S4.4 PR into `develop`, run real server + vanilla client M3 exit checks, and cut `version/0.4.0` (S4.5).
