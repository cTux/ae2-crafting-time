# JEI++ in prepared clients

[JEI++](https://www.curseforge.com/minecraft/mc-mods/jei-plus-plus)
is an optional client tool. The development profiles select these 1.1.2
files and resolve JEI with them. Crafting Time neither requires the addon
nor installs it on a dedicated server.

| Target | CurseForge file | JEI |
| --- | --- | --- |
| Forge 1.20.1 | [10079656](https://www.curseforge.com/minecraft/mc-mods/jei-plus-plus/files/10079656) | 15.75.0.244 |
| Fabric 1.20.1 | [10079660](https://www.curseforge.com/minecraft/mc-mods/jei-plus-plus/files/10079660) | 15.75.0.244 |
| NeoForge 1.21.1 | [10079658](https://www.curseforge.com/minecraft/mc-mods/jei-plus-plus/files/10079658) | 19.76.1.484 |
| NeoForge 26.1.2 | [10079659](https://www.curseforge.com/minecraft/mc-mods/jei-plus-plus/files/10079659) | 29.54.0.123 |

The 26.1.2 file needs NeoForge 26.1.2.111 or later. It lists JEI
29.43.0.106 or later as optional. The focused check on NeoForge
26.1.2.130 with AE2 26.1.15-beta and JEI passed Crafting Plan sorting,
tooltips, details and reset. A separate run with AE2 26.1.16-beta passed
job submission, status, completion and timing checks. Neither run exercised
the recipe tree or assistant.

## What to check

Use `-ProjectId 1645653` for a focused client. Open a JEI recipe and its
tree. Check the ingredient list and the assistant, then return to AE2 and
start a craft. Check Plan, the running estimate and the completed Status
screen. Repeat with JEI alone to check that the addon remains optional.

The tree shows recipe dependencies and the assistant tracks crafting steps.
Optional server functionality can encode AE2 patterns. None of these views
selects a running crafting CPU or reports a timed job, so they need no
dedicated time display. See [#439](https://github.com/cTux/ae2-crafting-time/issues/439)
for the scope of the client checks.
