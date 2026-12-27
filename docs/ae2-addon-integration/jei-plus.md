# JEI++ in prepared clients

[JEI++](https://www.curseforge.com/minecraft/mc-mods/jei-plus-plus)
is an optional client tool. The development profiles select these 1.1.2
files and resolve JEI with them. Crafting Time neither requires the addon
nor installs it on a dedicated server.

| Target | CurseForge file | JEI |
| --- | --- | --- |
| Forge 1.20.1 | [10079656](https://www.curseforge.com/minecraft/mc-mods/jei-plus-plus/files/10079656) | 15.59.0.212 |
| Fabric 1.20.1 | [10079660](https://www.curseforge.com/minecraft/mc-mods/jei-plus-plus/files/10079660) | 15.59.0.212 |
| NeoForge 1.21.1 | [10079658](https://www.curseforge.com/minecraft/mc-mods/jei-plus-plus/files/10079658) | 19.56.0.441 |

The [26.1.2 artifact](https://www.curseforge.com/minecraft/mc-mods/jei-plus-plus/files/10079659)
needs NeoForge 26.1.2.111 and JEI 29.43.0.106 or newer. The compatible
profile uses 26.1.2.109 and 29.37.0.100, so it omits JEI++.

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
