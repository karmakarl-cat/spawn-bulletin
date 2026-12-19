# Spawn Bulletin

Send a short welcome bulletin to each joining player on Paper 1.21.11. The bulletin can appear in chat or the action bar. Administrators can preview and edit it through a native in-game dialog.

## Install

Build with Java 21 or later and Maven 3.9 or later:

~~~sh
mvn clean verify
~~~

Copy target/spawn-bulletin-1.0.0.jar into the Paper server's plugins directory and start the server. Paper writes the default config on first launch.

## Administration

Use /spawnbulletin to open the form. It offers a private preview and separate Save and Cancel actions. Use /spawnbulletin reload after editing config.yml. The editor checks permission again when a form is submitted, and stale drafts cannot silently overwrite newer settings. A successful save updates the next join immediately.

The spawnbulletin.admin permission defaults to operators. Console users can reload the configuration.

| Config key | In-game field | Accepted values |
| --- | --- | --- |
| enabled | Send on join | true or false |
| message | Message | Plain text, 1–160 characters. Use {player} for the joining player's in-game name. |
| color | RGB color | Six hexadecimal digits after # |
| channel | Delivery | actionbar or chat |

The plugin stores no player records. The name placeholder is expanded into a plain text component at delivery time. An invalid reload keeps the last valid settings active.

[Paper Dialog API](https://docs.papermc.io/paper/dev/dialogs/)
