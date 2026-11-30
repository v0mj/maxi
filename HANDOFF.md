# Übergabe – Maxi (Stand 30.11.2026, Version 0.7.1)

Fabric-1.21.1-Magie-Mod `maxi` (Mojang-Mappings + Parchment), für einen Server mit Freunden.
Design: `DESIGN.md` · Projektregeln: `CLAUDE.md` (Visual-Regeln, Release-Ablauf) · Antworten an den User auf Deutsch.

## Stand
- **Pfade:** Erde, Blut, Nekromantie, Wasser, Natur, Zeit, **Licht** (der Fadenbinder wurde gelöscht und durch Licht ersetzt).
- **Licht** (Stil: Admiral aus Licht, gelb-weiß, `PathType.LIGHT` 0xFFE14A), Code in `src/main/java/com/maxi/paths/light/`:
  - `LightSkills` – alle Skills; die Skill-IDs sind alt, die Namen neu:
    - `light_ray` = Lichtfinger (Laser + Explosion)
    - `light_flash` = Blendlicht
    - `light_dash` = Lichttritt (Kick mit Lichtgeschwindigkeit)
    - `light_prism` = Lichtregen (Lichtkugel-Salve)
    - `light_mirror` = Spiegelsprung (Teleport)
    - `light_lance` = Lichtschwert (beschwört das Schwert bzw. macht den Bogenhieb)
    - `light_dawn` = Morgenröte (Heilung)
    - `light_beam` = Lichtlaser (halten)
    - `light_sun` = Lichtsturm (Meisterschaft)
    - `light_halo` / `light_veil` = geheime Schriftrollen
    - `light_flight` = Lichtflug (Extra-Knoten im Baum)
  - `LightEntity` – ein Entity pro Effekt, unterschieden über `kind`: BEAM, FLASH, BOLT, DASH, MIRROR, SWORD, DAWN, CHANNEL, SUN, HALO, BLAST, SLASH, FORM, SCORCH, DOMAIN. Implementiert GeckoLib `GeoEntity`.
  - `LightSwordItem` – echtes Item „Lichtschwert“ (GeckoLib `GeoItem`). Jeder Schwung schickt `LightSlashC2S`, das löst einen Lichtschnitt aus.
  - `LightDemo` – Dev-Demos (siehe unten).
- **Client-Optik** in `src/client/java/com/maxi/client/render/`:
  - `LightVisuals` enthält den Renderer für alle Kinds.
    - `Brush`: additive Glow-Geometrie (halo, line, beam, flare, ring, groundLine, wisp, shaft). Erst sammeln, dann in einem Pass zeichnen (nie zwei RenderTypes gleichzeitig füllen).
    - GeckoLib-Modelle (Schwert, Spiegel) werden in drei Pässen additiv gezeichnet (Hülle, goldener Rand, weißer Körper).
  - `LightSwordRenderer`: Schwert in der Hand. Wird über `LightSwordItem.RENDER_PROVIDER` angebunden, weil Main-Code keine Client-Klassen sehen darf.
- **Modelle:** `blockbench/light_sword.bbmodel`, `light_mirror.bbmodel` → `assets/maxi/geo/*.geo.json` und `assets/maxi/animations/*.animation.json`.
  - Textur vorerst Vanilla `textures/misc/white.png`, eingefärbt (Regel 1).
- **HUD:** `gui/SkillHud.java` als oωo-lib-Layout.
- **Bibliotheken:** GeckoLib 4.9.5, owo-lib 0.12.15.4+1.21 und Player Animation Library (PAL) 1.1.6, alle per `include` im Jar (Spieler brauchen nur das maxi-Jar).
- **Spieler-Posen** (seit 0.7.2): `assets/maxi/player_animations/casting.json` (Blockbench/GeckoLib-Format, in Blockbench bearbeitbar), abgespielt von `client/anim/PlayerCasting` über PAL. Der Server schickt weiter `PoseS2C`/`ChargeFxS2C`. Einmalposen sind 1 s lang und werden auf die Server-Dauer skaliert, Sammel-Haltungen (`charge_<pfad>`) laufen in Schleife. `ClientPoses` gilt nur noch für die Bosse.
- **Licht-Posen** (seit 0.7.3): `player_animations/light.json`, eine Animation pro Skill-ID (`light_ray`, `light_dash`, …). `PoseS2C` trägt die Skill-ID mit; gibt es eine Animation mit dem Namen, spielt der Client sie statt der allgemeinen Pose. `particle_effects`-Keyframes (`flare`, `sparks`, `motes`; Locator `right_arm`/`left_arm`/`hands`/`right_leg`/`torso`) lösen Glow-Partikel an der Hand/am Fuß aus (`PlayerCasting.keyframeFx` → `LightFxClient.keyframe`).
- **Licht-Partikel** (seit 0.7.3): oωo-ParticleSystems in `paths/light/LightFx` (`burst`, `hit`, `rise`), Client-Seite in `client/fx/LightFxClient`. Ersetzen die alten End-Rod-Wolken.

## Werkzeuge
- **Build und Release:**
  1. `mod_version` in `gradle.properties` hochzählen.
  2. `./gradlew.bat build -x test`
  3. Jar nach `releases/maxi-<ver>.jar` kopieren, committen, pushen und `gh release create v<ver> releases/maxi-<ver>.jar` (Repo: privat, `v0mj/maxi`), dann `tools/share.ps1` (Jar + Quellcode-ZIP nach `OneDrive\Maxi`, per Link geteilt für Leute ohne GitHub-Konto).
  4. `tools/backup.ps1`
  5. `tools/restart-game.ps1` (öffnet die letzte Welt).
- **Filmen** (der User arbeitet remote, also neue Features filmen und per SendUserFile schicken):
  - `tools/film.ps1 -Out x.mp4 -Seconds N -Commands "...","..."` nimmt das Spielfenster auf (ffmpeg gdigrab) und schreibt Befehle für den Dev-Client nach `run/maxi_dev.txt`.
  - Befehle in `run/maxi_dev.txt`:
    - `/befehl` (läuft als OP)
    - `camera first|back|front`
    - `cine orbit|side|front|close|high|low|off` (Filmkamera)
    - `cine anchor|unanchor` (fester Punkt, um den die Kamera arbeitet)
    - `hud off|on`
  - Demos:
    - `/maxi demo light`: alle Skills hintereinander.
    - `/maxi demo m1`: Schwertschläge aus der Nähe.
    - `/maxi demo show <skill|m1|reset|cleanup>`: eine Szene auf einer dunklen Bühne bei y=200 (`reset` baut sie, `cleanup` entfernt sie).
  - `tools/showcase-light.ps1 -Out releases/licht-showcase.mp4 [-EncodeOnly]`: komplettes Showcase, 15 Szenen mit eigenen Kamerawinkeln. Schlicht halten: keine Balken, kein Text.
- **Texte:** `tools/gen_lang.py` (Tabelle bearbeiten, dann ausführen).
  - PNG-Generator-Skripte (`gen_icons`/`gen_items`/`gen_textures`) nicht mehr für neue Texturen benutzen (CLAUDE.md, Regel 1).

## Offen / bekannt
- Skill-Icons passen nicht mehr zu den neuen Licht-Skills:
  - `light_prism.png` zeigt ein Prisma (Skill ist jetzt Lichtregen).
  - `light_lance.png` zeigt eine Lanze (Skill ist jetzt Lichtschwert).
  - `light_flight` leiht sich das Icon vom Dash.
  - Neue 16×16-Icons unter `assets/maxi/textures/gui/skill/` macht der User selbst.
- Echte Texturen für `light_sword` und `light_mirror` fehlen (Platzhalter `white.png`).
- Balancing der Licht-Skills ist ungetestet. Die Werte stehen in `Config.java` (Keys `light_*`), auf dem Server in `config/maxi.json`.
- Umbau-Plan aus dem Audit, noch nicht gemacht:
  - Datagen (`FabricModelProvider`) statt handgeschriebener Item-JSONs.
  - oωo für Skilltree und Pfadwahl.
  - GeckoLib für die 4 Bosse.
- Fabric-Logs zeigen harmlose Warnungen: owo-Mixins für fehlende Mods, „No data fixer“ für die Bosse.
