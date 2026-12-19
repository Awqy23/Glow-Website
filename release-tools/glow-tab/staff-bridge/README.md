# Glow Staff Bridge

Install `GlowStaffBridge.jar` in the `plugins` directory of a Paper or Spigot 1.21.11 server you administer and restart it.

Grant `glowstaffbridge.view` to the groups allowed to receive the roster. By default, operators have this permission. Publish each participating staff member's role by granting one of `glowstaffbridge.publish.owner`, `.admin`, `.moderator`, `.helper` or `.staff` under that same permission prefix. Publishing is opt-in for every account, including operators.

`glowstaffbridge.hidden` excludes a player from the roster. The bridge also respects Bukkit player visibility and the standard `vanished` metadata flag. The roster and join or leave notifications are scoped to this server and to the viewer's permissions.

Premium users can enable **Staff List** in Glow. Right-click it to move the HUD or change notifications. A proxy network needs a bridge on each participating backend to publish that backend's roster.
