# Updating the mod for players who already have the pack

The mod is not on Modrinth, so a friend who installed the `.mrpack` gets a new version as one zip:
`lullvane-client-<version>.jar`, `Update.bat` and `LIESMICH.txt`. `Update.bat` replaces `lullvane-client-*.jar` in
every Modrinth App or Prism profile (and `.minecraft`) that already holds the mod; nothing else of the profile is
touched, so settings, shaders and the server list stay. The game must be closed (Windows locks the old jar).

For a new version: set `NEWNAME` in `Update.bat` and the names in `LIESMICH.txt`, zip the three files.
Both files keep CRLF line ends (`.gitattributes`); `Update.bat` is plain ASCII on purpose.
