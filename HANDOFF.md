# Übergabe – Maxi (Stand 30.11.2026, Version 0.13.0)

Fabric-1.21.1-Magie-Mod `maxi` (Mojang-Mappings + Parchment), für einen Server mit Freunden.
Design: `DESIGN.md` · Projektregeln: `CLAUDE.md` (Visual-Regeln, Release-Ablauf) · Antworten an den User auf Deutsch.

## Stand
- **Pfade:** Erde, **Blut** (seit 0.12.0 Vampir-Lord), Nekromantie, Wasser, **Leben** (früher Natur, interne ID `nature`), Zeit, **Licht** (seit 0.8.0 komplett neu: Heiliger Paladin mit Lichthammer, Design in `DESIGN.md`).
- **Licht / Paladin** (`src/main/java/com/maxi/paths/light/`):
  - `Paladin` – alle Skills: Hammer-Kombo (`swing`, Linksklick via `HammerSwingC2S`), `light_leap` Hammersprung, `light_consecrate` Weihe, `light_throw` Hammerwurf, `light_judgement` Urteil, `light_bastion` Bastion, `light_avatar` Avatar des Lichts (Meisterschaft); Passive `light_p_cap1/2`, `light_p_regen`, `light_p_combo_heal`, `light_p_double`, `light_p_holy`, `light_p_power`. Geheime Schriftrollen: `light_angelfall` Engelssturz (in den Himmel, als Komet einschlagen) und `light_aegis` Heiliger Schild (wirft Geschosse von vorn zurück); Loot: Wüstentempel, Festungsbibliothek, Dungeons. Werte: `Config.java` (Keys `light_*`).
  - `HolyEntity` – ein Entity pro sichtbarem Effekt (`CRACKS`, `CONSECRATE`, `HAMMER`, `JUDGEMENT`, `BASTION`, `AVATAR`), GeckoLib `GeoEntity`.
  - `LightHammerItem` – Lichthammer (GeckoLib `GeoItem`), wird bei Pfadwahl gegeben und kommt zurück, wenn er fehlt.
  - `LightFx` – oωo-ParticleSystems als Ereignisse (`impact`, `judge`, `heal`); Client baut daraus Quasar-Partikel + Veil-Licht.
  - `LightDemo` – Dev-Demos (siehe unten).
- **Natur / Druide** (seit 0.9.0 komplett neu, `src/main/java/com/maxi/paths/nature/`):
  - `Druid` – Stab-Linksklick `shoot` (Samen: Dornen am Gegner, heilt Verbündete im Flug), `nature_root_grip` Wurzelgriff, `nature_lifetree` Lebensbaum (heilt, Heilfrüchte), `nature_thornwall` Dornenwall, `nature_blossom` Blütensegen, `nature_giant` Erdriese, `nature_grove` Hain der Uralten (Meisterschaft); Schriftrollen `nature_rebirth` Wiedergeburt (Samen auf Mitspieler/dich; Tod in 20 s → Kokon mit Kamera-Cutscene `client/Cutscene` über `CutsceneS2C`, blüht nach `Druid.COCOON_BLOOM` Ticks mit halber Gesundheit auf) und `nature_spring` Ewiger Frühling. Die Grashand wurde in 0.11.0 entfernt. Passive `nature_p_cap1/2`, `_regen`, `_heal`, `_seeds`, `_roots`, `_power`. Werte: `Config.java` (Keys `nature_*`).
  - `GroveEntity` – ein Entity pro Effekt (`SEED`, `THORNS`, `ROOTS`, `TREE`, `FRUIT`, `WALL`, `BLOSSOM`, `GIANT`, `GROVE`, `COCOON`, `SPRING`), Modelle `blockbench/grove_*.bbmodel`, Stab `druid_staff.bbmodel`.
  - Materialien per Bone-Präfix: `wood*` = Vanilla-Rinde, `leaf*` = Azaleenlaub, `glow*` = additiv + Bloom (`client/render/MaterialPasses`, `GroveRenderer`, `DruidStaffRenderer`). Natur-Modelle haben eine Mindesthelligkeit (sonst nachts schwarz).
  - `NatureFx` (oωo-Ereignisse) → `client/fx/NatureFxClient` (Quasar `nature_leaves|petals|motes`, grünes Veil-Licht). Posen: `player_animations/nature.json` aus `tools/gen_druid_poses.py`.
  - Linksklick-Paket heißt jetzt `WeaponSwingC2S` (Hammer oder Stab, je nach Item in der Hand).
- **Blut / Vampir-Lord** (seit 0.12.0 komplett neu, `src/main/java/com/maxi/paths/blood/`):
  - `Vampire` – Sichel-Linksklick `swing` (2 weite Schwünge + Blutwelle), `blood_bats` Fledermausschwarm, `blood_drain` Blutsaugen (halten), `blood_moon` Blutmond, `blood_chains` Blutfesseln, `blood_cloak` Nachtumhang (unsichtbar, nächster Hieb kritisch), `blood_lord` Vampirfürst (Meisterschaft: Flügel, Fliegen, größere Sichel per CUSTOM_MODEL_DATA, doppelt trinken); Schriftrollen `blood_servants` Diener der Nacht und `blood_rain` Blutregen (Loot: Bastionen + allgemeine Schatz-Tabellen). Jeder Treffer läuft über `Vampire.bite` (Krit, Mond, Lebensraub, Blutung). Passive `blood_p_pool1/2`, `_leech`, `_bleed`, `_crit`, `_wave`, `_power`. Werte: `Config.java` (Keys `blood_*`).
  - `Blood` – gemeinsame Helfer (`bleed`, Farben), auch von Blutfürstin, Urgrund und Boss-Angriffen benutzt.
  - `NightEntity` – ein Entity pro Effekt (`WAVE`, `SLASH`, `BATS`, `MOON`, `CHAINS`, `CLOAK`, `WINGS`, `SERVANT`, `CLOUD`); Modelle aus `tools/gen_blood_models.py` (schreibt geo + Animationen, danach in Blockbench nachbearbeitbar). Materialien: `wood*` = polierter Schwarzstein, `leaf*` = Netherwarzenblock, `glow*` = rotes Glühen + Bloom (`NightRenderer`, `BloodScytheRenderer`).
  - `BloodFx` → `client/fx/BloodFxClient` (Quasar `blood_drops|sparks|motes|mist`, rotes Veil-Licht). Posen: `player_animations/blood.json` aus `tools/gen_blood_poses.py`.
  - Alte Blut-Skills (Egel usw.) sind weg; `MagicData.OLD_BLOOD` erstattet ihre Punkte. Die schwebenden Blutlanzen (Familiars) gibt es für Blut nicht mehr.
  - Wichtig: GeckoLib dreht Nicht-Lebewesen nicht nach ihrer Blickrichtung; `NightRenderer.preRender` macht das selbst. Ketten und Blutstrom werden als Kacheln zwischen zwei Punkten gezeichnet (`night_chainlink`, `night_stream`). Additive Glow-Pässe ignorieren Alpha: gedämpftes Glühen über die Farbe regeln. Ein unsichtbarer Vampir mit Sichel wird gar nicht gezeichnet (`PlayerRendererMixin`).
- **Client-Optik:** `client/render/HolyRenderer` (Effekt-Modelle), `LightHammerRenderer`, `HolyRenderTypes` (additiv + Veil-Bloom, jedes Modell wird zweimal gezeichnet), `client/fx/HolyFxClient` (Quasar-Emitter, Veil-Punktlichter). Notizen zur Veil-API: `docs/veil-notes.md`.
- **Modelle:** `blockbench/light_hammer.bbmodel`, `holy_cracks|consecrate|judgement|bastion|avatar.bbmodel` → `assets/maxi/geo/` + `animations/` (jeweils Animation `loop`). Textur: Vanilla `textures/misc/white.png`, Farbe kommt aus dem Tint.
- **Partikel:** `assets/maxi/quasar/emitters/holy_{sparks,dust,motes,flare}.json` (Sprite: Vanilla `particle/glow.png`).
- **Spieler-Posen:** `player_animations/light.json`, erzeugt von `tools/gen_paladin_poses.py` (Java-Vorzeichen: Arm x -1.57 = nach vorn). Der Generator überschreibt die Datei; Feinschliff entweder dort oder danach in Blockbench.
- **HUD:** `gui/SkillHud.java` als oωo-lib-Layout.
- **Bibliotheken:** GeckoLib 4.9.5, owo-lib 0.12.15.4+1.21, Player Animation Library (PAL) 1.1.6 und Veil 4.5.2, alle per `include` im Jar (Spieler brauchen nur das maxi-Jar). Kein imguimc (stürzt beim Quickplay-Start ab). Sodium auf dem Client muss ≥ 0.8.12 sein, Embeddium geht nicht.
- **Spieler-Posen allgemein** (seit 0.7.2): `client/anim/PlayerCasting` spielt PAL-Animationen. Der Server schickt `PoseS2C` mit Skill-ID; gibt es eine Animation mit dem Namen der Skill-ID, läuft sie, sonst die allgemeine Pose aus `casting.json`. Einmalposen sind 1 s lang und werden auf die Server-Dauer skaliert; `particle_effects`-Keyframes (`flare`, `sparks`, `motes`; Locator `right_arm`/`left_arm`/`hands`/`right_leg`/`torso`) lösen Effekte an Hand/Fuß aus. `ClientPoses` gilt nur noch für die Bosse.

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
    - `/maxi demo show <skill|m1|blood_m1|reset|cleanup>`: eine Szene auf einer dunklen Bühne bei y=200 (`reset` baut sie, `cleanup` entfernt sie).
  - `tools/showcase-blood.ps1 [-Only blood_moon,...]`: Blut-Showcase, eine Szene pro Fähigkeit, baut die Bühne vor jeder Aufnahme auf (kein Rest der vorigen Szene im Clip).
  - `tools/showcase-light.ps1 -Out releases/licht-showcase.mp4 [-EncodeOnly]`: komplettes Showcase, 15 Szenen mit eigenen Kamerawinkeln. Schlicht halten: keine Balken, kein Text.
- **Posen prüfen ohne Neustart:** `tools/posecheck.ps1 -Poses <anim>,... -Cams top,profile,close` kopiert die Ressourcen, lädt sie im Dev-Client neu (`reload` in `run/maxi_dev.txt`) und macht ein Kontaktblatt aus Standbildern (`/maxi demo show pose_<anim>` hält eine Animation 3 s). `tools/gen_blood_poses.py --stills` erzeugt Standbilder einzelner Schlagphasen. Erkenntnisse: Arme hängen im Minecraft-Modell nicht am Oberkörper und fast senkrecht, Arm-Gieren rollt nur die Hand; für Drehungen den PAL-Knochen `body` nehmen. **Achtung: Die Sense gilt als schlecht und unsauber (siehe „Offen / bekannt“).** Die Sensenhiebe sind seit 0.13.0 keine Clips mehr: `client/anim/ScytheSwing` rechnet sie pro Frame (Ticks + partialTick) aus Kanal-Tabellen (Ruhe/Ausholen/Schlagende/Überschwingen je Kanal) mit drei Phasen: easeInBack 0–22 %, easeOutExpo 22–50 %, gedämpfte Feder e^(−4,5t)·sin(3πt) zurück zur Ruhe. Körper/Hüfte laufen 1,5 Ticks vor dem Blatt, Kopf 2, Arme 0,5. Dritte Person über eine eigene PAL-Ebene (`IAnimation`, Priorität 2000, mischt vom Vanilla-Pose aus), die Sense dreht sich zusätzlich in `BloodScytheRenderer` (Pitch/Kippen/Gieren, Rückschwung-Halbdrehung); Ego-Ansicht über `FirstPersonScytheMixin` (Vanilla-Schwung aus). Blattrichtung von oben = Körper-Gieren + Arm-Gieren + 37° (beide rechts positiv, so im Code gemessen). Treffer: Server schickt `ScytheHitS2C` → 2 Ticks Hitstop mit Mikro-Zittern. Spur: `client/render/ScytheTrail` (Spitze und Blattansatz aufgezeichnet, 12 Stützpunkte über 5 Ticks, Catmull-Rom, additiv + Bloom; bewusst eigene Vertex-Geometrie entgegen CLAUDE.md Regel 3, auf ausdrücklichen Wunsch). Standbild-Prüfung: `/maxi demo show pose_sx_<hieb>_<prozent>`. Die Sensen-Haltung kommt aus der Item-Transformation in `models/item/blood_scythe.json` (`thirdperson_righthand` rotation [-40, 90, 0]).
- **Texte:** `tools/gen_lang.py` (Tabelle bearbeiten, dann ausführen).
  - PNG-Generator-Skripte (`gen_icons`/`gen_items`/`gen_textures`) nicht mehr für neue Texturen benutzen (CLAUDE.md, Regel 1).

## Offen / bekannt
- Skill-Icons für den neuen Licht-Pfad fehlen (das HUD zeigt solange Glowstone-Staub). 16×16 unter `assets/maxi/textures/gui/skill/` macht der User:
  - `light_leap.png`, `light_consecrate.png`, `light_throw.png`, `light_judgement.png`, `light_bastion.png`, `light_avatar.png`
  - `light_p_cap1.png`, `light_p_cap2.png`, `light_p_regen.png`, `light_p_combo_heal.png`, `light_p_double.png`, `light_p_holy.png`, `light_p_power.png`
- Texturen der Licht-Schriftrollen fehlen (Platzhalter Vanilla-Papier): `assets/maxi/textures/item/scroll_light_angelfall.png`, `scroll_light_aegis.png`; Icons `light_angelfall.png`, `light_aegis.png` unter `textures/gui/skill/`.
- **Blutsichel: schlecht und unsauber (User-Urteil, Stand 0.13.0).** Haltung, Schwung und Ego-Ansicht überzeugen nicht und müssen neu gemacht werden; nicht als fertig behandeln. Bekannte Mängel:
  - Die Bewegung wirkt trotz 3-Phasen-System nicht wie ein echter Sensenhieb.
  - Die Winkeltabellen in `ScytheSwing` sind nach Augenmaß aus Standbildern eingemessen.
  - In der Ego-Ansicht zieht der Sensenkopf sehr nah an der Kamera vorbei und verdeckt das Bild.
  - Das Spurband ist groß und wirkt teils wie eine Fläche.
  - Der Hitstop wurde nie sichtbar geprüft.
- Blut: Schriftrollen- und Skill-Icons sind umbenannte alte Bilder und passen nur grob (`textures/gui/skill/blood_*.png`, `textures/item/scroll_blood_servants|rain.png`). Balancing ungetestet.
- Natur: Skill-Icons fehlen (`textures/gui/skill/nature_*.png` für alle neuen IDs) und Schriftrollen-Texturen `scroll_nature_rebirth.png`, `scroll_nature_spring.png` (Platzhalter Papier).
- Balancing der Paladin-Werte ist ungetestet (`Config.java`, Keys `light_*`; auf dem Server `config/maxi.json`).
- Mit Iris-Shaderpacks schaltet Veil das Bloom ab; die Lichter sind dann ungetestet.
- Umbau-Plan aus dem Audit, noch nicht gemacht:
  - Datagen (`FabricModelProvider`) statt handgeschriebener Item-JSONs.
  - oωo für Skilltree und Pfadwahl.
  - GeckoLib für die 4 Bosse.
- Fabric-Logs zeigen harmlose Warnungen: owo-Mixins für fehlende Mods, „No data fixer“ für die Bosse, „invalid item maxi:light_sword“ in alten Welten.
