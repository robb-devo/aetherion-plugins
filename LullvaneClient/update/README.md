# Updating the mod for players who already have the pack

The mod is not on Modrinth, so a friend who installed the `.mrpack` gets a new version as one zip:
`lullvane-client-<version>.jar`, `Update.bat` and `LIESMICH.txt`. `Update.bat` replaces `lullvane-client-*.jar` in
every Modrinth App or Prism profile (and `.minecraft`) that already holds the mod; nothing else of the profile is
touched, so settings, shaders and the server list stay. The game must be closed (Windows locks the old jar).

For a new version: set `NEWNAME` in `Update.bat` and the names in `LIESMICH.txt`, zip the three files.
Both files keep CRLF line ends (`.gitattributes`); `Update.bat` is plain ASCII on purpose.

Versions: 1.1.0 = connecting screens in our style + key report; 1.2.0 = hot spots (the Journal's bookmarks answer the
mouse over their whole length and glow under it, on servers that send `lullvane:hotspots`); 1.3.0 = the
look Robb chose 2026-12-13 (pixel title, Minecraft's pixel font, ink and brass, the L as icon); 1.3.1 = hot spots survive the window the
server sends again a few ticks after each Journal page (page motion).
