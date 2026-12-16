# BetonQuest extension

This Plan extension reads player and global points and tags from BetonQuest's public API. It uses the persistence backend configured in BetonQuest, including its MySQL backend, so it does not need a second database connection or credentials.

The extension targets the BetonQuest 3.3.0 API. Player data uses the profile returned for the Bukkit offline player associated with the UUID. Player values are gathered on join, leave, and Plan's player periodical update; global values are gathered at extension registration and on Plan's server periodical update.
