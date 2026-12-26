# Missing server config after an in-game edit

Status: finished

Scope: Saving a Server edit on NeoForge 1.21.1 with Core and Time installed.

Issue: [#536](https://github.com/cTux/ae2-crafting-time/issues/536)

I couldn't reproduce a missing file after an acknowledged edit on
[519cbe8e](https://github.com/cTux/ae2-crafting-time/commit/519cbe8e712c0c07e7f34b87d907f38ad080630c).
The original report doesn't identify the setting, permission or directory
checked, so the cause of that player's missing file is still unknown.

## Where to look

Open **Mods → AE2 Crafting Core → Config → Server** while playing.
Only the world owner or a level 4 operator can save server changes.
Choose **Done** and wait for Config to close. **Cancel** discards the draft.

In singleplayer, open `saves/<world>/serverconfig/` in your instance.
On a dedicated server, check `<level-name>/serverconfig/` on the server.
Use the world named in `server.properties`. The global `config/` folder
won't show these world settings.

- **Notifications → Private craft warning chat** and **TTC detail and reset chat**
  go in `ae2craftingtime-server.toml`.
- **General → Profiling and TTC**, for example, goes in
  `ae2craftingcore-server.toml`.

If you see **Rejected; client saved** or **Timed out; client saved**, your
local settings were saved. Choose **Refresh** to check the server's value
before trying again. Ask the operator to check permissions and the server log
for `CORE_SETTINGS`. For an access error, check that the server can write
to the world's `serverconfig` folder.

## What I checked

I used Core 1.0.3, Time 2.0.2, AE2 19.2.18 and NeoForge 21.1.251 in
disposable Ubuntu worlds. I changed **Private craft warning chat** from
On to Off and compared the screen, server log and files.

- In `saves/Check536/serverconfig/`, Cancel left both files unchanged.
  Done closed Config. The Time file already held `notifyOnDelayed = false`
  before leaving the world. Its modification time and the server's acceptance
  of request 1 at revision 1 both fell at 21:08:53.720 UTC. Reopening Config
  and reloading the world both showed Off.
- On the dedicated server a normal player saw **Owner or level 4 operator only**.
  Clicking the switch left it On. Done sent no update and both files stayed
  unchanged.
- With a level 4 operator and a read-only `World536/serverconfig/`, Done
  showed **Rejected; client saved** and **Refresh**. The server logged
  `AccessDeniedException`. Both files kept their original hashes. After I
  restored write access, Refresh showed On again.
- I moved the disposable Time file aside and repeated the operator edit.
  Done recreated it at 21:11:38.027 UTC. The server logged acceptance of
  request 2 at revision 1 at 21:11:38.028 UTC. Config closed. After a clean
  stop, server restart and reconnect, the log showed `warning_enabled=false`
  and Config showed Off. In both worlds `showChatMessages` stayed true and
  the Core file stayed byte-for-byte identical.

The split build uses `CoreConfigureScreen` and `ServerOptionsRuntime.coreMessage`.
The legacy `accept` method returns immediately in this mode. The server checks
the sender, decoded settings, permission and revision, then calls
`SplitSettingsStore.saveAll` before advancing the revision and replying.
For a changed server draft, Config closes on a matching request ID, newer
revision and matching values. No extra wait before leaving was needed.

[Startup generation](server-config-startup/spec.md) and the
[broader permission and sync checks](server-options-verification.md)
have separate scopes.
