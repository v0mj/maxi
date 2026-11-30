# Übergabe – Maxi (Stand 30.11.2026, Version 0.18.0)

Fabric-1.21.1-Magie-Mod `maxi` (Mojang-Mappings + Parchment), für einen Server mit Freunden.
Design: `DESIGN.md` · Projektregeln: `CLAUDE.md` (Visual-Regeln, Release-Ablauf) · Antworten an den User auf Deutsch.

## Arbeitsweise mit dem User (wichtig)
- **Nicht mehr filmen.** Der User hat Videos abbestellt („filme nicht mehr“). Prüfen im Spiel nur mit Standbildern oder kurzen Bildfolgen für dich selbst (siehe Werkzeuge), nichts davon schicken.
- **Waffengefühl:** Klingen schneiden schnell und sauber: kein Bodeneinschlag, kein Siegel, kein Bildschirmwackeln, kein Trefferstopp, kaum Rückstoß. Wucht nur für schwere Waffen.
- **Ego-Sicht:** Bei Posen und beim Aufladen keine Hände; bei Waffenhieben nur die Waffe.
- **Bewegung:** natürlich und mit Schwung (überlappende Bewegung, Nachfedern), nicht ruckartig, aber zwischen den Angriffen kaum Wartezeit.
- Alles Neue in Blockbench bauen und dort ansehen, dann im Spiel mit Standbildern prüfen.

## Stand
- **Pfade:** Erde, Blut (Vampir-Lord), Nekromantie, Wasser, Leben (interne ID `nature`), Zeit, Licht (Paladin der Lichtklinge).
- **Waffen nur beim Angreifen:** Lichtklinge, Druidenstab und Blutsichel sind keine Inventar-Items (`MagicServer.purgeWeapons` entfernt alte). Linksklick mit leerer Hand schickt `WeaponSwingC2S(path)` (Pfad des gewählten Skill-Slots, sonst der erste Waffenpfad). `client/WeaponShow` zeichnet die Waffe in die leere Haupthand, sobald ein Waffen-Pose-Paket kommt (`light_m1_*`, `light_leap*`, `light_consecrate`, `nature_m1`, `blood_m1_*`, Standbilder `sx_`/`bx_`), 8 Ticks Nachlauf; beim Erscheinen wächst sie in 3 Ticks aus dem Griff, vor dem Verschwinden zieht sie sich zurück (`WeaponShow.drawn`, von den Renderern als Skalierung benutzt). Beim Klingenwurf verschwindet die Klinge aus der Hand. Mixins `WeaponLayerMixin` (3. Person), `WeaponFirstPersonMixin`.
- **Waffenhiebe:** `client/anim/WeaponSwing` spielt Blockbench-Clips auf eigener PAL-Ebene (Priorität 2000): Sense `scythe_0..2` und Lichtklinge `blade_0..2`. Ego-Sicht `THIRD_PERSON_MODEL` ohne Arme. Nach dem Clip bleibt dessen Endhaltung stehen, bis die Waffe verschwindet (`HOLDING`), damit sie nie aufrecht im Körper steckt. Ein Skill-Pose-Paket bricht laufende Hiebe ab. Treffer-Spur: `client/render/ScytheTrail` (Catmull-Rom, rot für die Sense, gold für die Klinge). Trefferstopp (`ScytheHitS2C`) nur noch bei der Sense.
- **Licht / Paladin der Lichtklinge** (`paths/light/`, Werte in `Config.java`, Keys `light_*`):
  - Klinge: Item-ID bleibt `light_hammer` (Name „Lichtklinge“), Modell `blockbench/light_blade.bbmodel` → `geo/light_hammer.geo.json` (+ `animations/light_hammer.animation.json`). Halten 3. Person: `models/item/light_hammer.json` rotation [90,0,0]; Ego-Sicht wie ein Vanilla-Schwert, Griff in der Hand.
  - M1 (`Paladin.swing`): beidhändiges Katana, Clips 12/12/15 Ticks, Treffer bei 4/4/5. Grundhaltung Chudan; Kesa-Giri von der rechten Schulter, umgekehrt von der linken, Men-Giri von oben. Schaden light_m1 × 0,55/0,55/0,7 auf alles im Bogen, kleine Funken, kaum Rückstoß. Cooldowns `light_blade_cooldown_ticks` (6), `light_blade_spin_cooldown_ticks` (11).
  - Skills: `light_leap` **Lichtschritt** (Dash bis `light_step_distance`, schneidet/blendet alles auf der Linie, Breite `light_step_width`), `light_consecrate` **Lichtkreis** (Rundumschnitt, dann heilendes Runenfeld), `light_throw` **Klingenwurf** (HolyEntity `HAMMER` mit Klingenmodell), `light_judgement` Urteil, `light_bastion` Bastion, Meisterschaft `light_avatar` **Erwachen des Lichts**: 15 s Lichtkörper (`client/render/LightBodyLayer`), Lichtkranz/Lichtringe/kreisende Lichter (HolyEntity `AWAKEN`, `blockbench/holy_awaken.bbmodel`), Lichtregen wo man hinsieht (`Paladin.lightBolt`), jeder Hieb schießt einen Lichtstrahl (`Paladin.beam`), Lichtschritt lädt in 15 Ticks nach. Geheim: `light_angelfall` Engelssturz (Landung mit `light_leap_land`), `light_aegis` Heiliger Schild.
  - `HolyEntity` – ein Entity pro Effekt (`CRACKS`, `CONSECRATE`, `HAMMER`, `JUDGEMENT`, `BASTION`, `AVATAR` (Flügel, nur noch Engelssturz), `AEGIS`, `AWAKEN`), GeckoLib, Renderer `client/render/HolyRenderer` (additiv + Veil-Bloom, `HolyRenderTypes`), Licht/Partikel `client/fx/HolyFxClient`. `CRACKS` = Lichtsiegel (`blockbench/holy_cracks.bbmodel`), nur noch beim Engelssturz-Einschlag.
- **Zeit** (seit 0.18.0 komplett neu, `paths/time/`): `TimeFxEntity` ist ein GeoEntity mit 12 Arten auf 7 Modellen `blockbench/time_{clock,bubble,stasis,gears,hourglass,halo,rift}.bbmodel` (erzeugt von `tools/gen_time_models.js`), Bone-Präfixe `hot*`/`acc*`/`dim*` für die Farben; `client/render/TimeRenderer`, `client/fx/TimeFxClient`, Ereignisse `TimeFx`, Quasar `time_{sparks,motes,flare,wave,shards,sand}`. Eigene Posen `player_animations/time.json` (`tools/gen_time_poses.js`, Rig `blockbench/time_pose_rig.bbmodel`). Keine M1. Die Dilatation folgt dem Spieler.
- **Leben / Druide** (`paths/nature/`): Stab-Linksklick `shoot` (Cooldown `nature_m1_cooldown_ticks`), Wurzelgriff, Lebensbaum, Dornenwall, Blütensegen, Erdriese, Hain der Uralten (Meisterschaft), Schriftrollen Wiedergeburt (Kokon + Cutscene) und Ewiger Frühling. `GroveEntity` + `blockbench/grove_*.bbmodel`, Materialien per Bone-Präfix (`wood*`, `leaf*`, `glow*`, `client/render/MaterialPasses`).
- **Blut / Vampir-Lord** (`paths/blood/`): Sichel-Kombo (Cooldowns `blood_m1_cooldown_ticks`, `blood_m1_wave_cooldown_ticks`), Fledermäuse, Blutsaugen, Blutmond, Fesseln, Nachtumhang, Vampirfürst (Meisterschaft), Schriftrollen Diener der Nacht und Blutregen. `NightEntity` + `NightRenderer`, alle Treffer über `Vampire.bite`.
- **Spieler-Posen** (alle aus Blockbench): `client/anim/PlayerCasting` spielt die Skill-Pose mit dem Namen der Skill-ID, sonst die allgemeine aus `casting.json`; 1-s-Clips, auf die Server-Dauer gestreckt, 0..78 % gezeigt, dann ausgeblendet. Generatoren (im passenden Rig über das Blockbench-MCP `eval_code` ausführen, sie lesen die Datei per `Blockbench.read`):
  - `tools/gen_poses.js` → `light.json`, `nature.json`, `blood.json`, `casting.json` (Rig `blockbench/light_blade_swing.bbmodel`)
  - `tools/gen_blade_anim.js` → `blade.json` (Rig `light_blade_swing.bbmodel`; IK für beide Hände, `LAG` je Körperteil, Easing `spring`/`whip`)
  - `tools/gen_scythe_anim.js` → `scythe.json` (Rig `blockbench/blood_scythe_swing.bbmodel`)
  - `tools/gen_time_poses.js` → `time.json` (Rig `blockbench/time_pose_rig.bbmodel`)
  - Umrechnung Blockbench → PAL: Gliedmaßen (−x, −y, z); `right_item` über den Hand-Rahmen Rx(−90)·Ry(180) mit PALs Reihenfolge ZP(−rotY)·YP(−rotZ)·XP(−rotX). Animations-Keys immer mit Dezimalpunkt („1.0“, nicht „1“), sonst lehnt PAL die Datei ab.
- **Skill-Icons:** `client/gui/SkillIcons` zeichnet `textures/gui/skill/<id>.png`, fehlt die Datei, ein Vanilla-Item. Licht und Leben haben handgezeichnete Icons (seit 0.16.0).
- **Config:** `config/maxi.json` – Fähigkeitswerte unter `abilities` (inklusive aller `*_cooldown_ticks` der Waffen und `necro_lichveil_cooldown_ticks`), Skill-Kosten/Cooldowns unter `skills`.
- **Bibliotheken:** GeckoLib 4.9.5, owo-lib 0.12.15.4+1.21, Player Animation Library (PAL) 1.1.6, Veil 4.5.2, alle per `include` im Jar. Kein imguimc. Sodium ≥ 0.8.12, kein Embeddium.

## Werkzeuge
- **Release** (bei jedem Jar): `mod_version` hochzählen → `./gradlew.bat build -x test` → Jar nach `releases/maxi-<ver>.jar` → committen, pushen → `gh release create v<ver> …` (Notizen auf Deutsch) → `tools/share.ps1` (OneDrive) → `tools/backup.ps1` → `tools/restart-game.ps1`. `tools/skill_icons_art.js` bleibt uncommittet (siehe Offen).
- **Dev-Client steuern:** Befehle nach `run/maxi_dev.txt` (der Client liest die Datei einmal pro Sekunde, also zwischen zwei Schreibvorgängen ≥ 1,3 s warten): `/befehl` (als OP), `camera first|back|front`, `cine orbit|side|front|close|high|low|mid|top|profile|off`, `cine anchor|unanchor`, `hud off|on`, `reload`, `resume` (schließt das Pausenmenü).
- **Prüfen:** `tools/snap.ps1 -Out x.png -Commands … -Wait ms` (ein Standbild); `tools/posecheck.ps1`; Bildfolge: ffmpeg `gdigrab` mit `tile` auf das Spielfenster. Demos: `/maxi demo m1` (Licht-Kombo), `/maxi demo show <skill|m1|blood_m1|reset|cleanup>`, Standbilder `/maxi demo show pose_<anim>`, Hiebe `pose_sx_<hieb>_<prozent>` (Sense) und `pose_bx_<hieb>_<prozent>` (Klinge, halten 10 s).
- **Texte:** `tools/gen_lang.py` (Tabelle bearbeiten, ausführen; nie das JSON von Hand).
- PNGs nie per Skript erzeugen (CLAUDE.md, Regel 1).

## Offen / bekannt
- Icons: eine überarbeitete, ungetestete Fassung der Licht-/Leben-Icons liegt uncommittet in `tools/skill_icons_art.js`. Das Ausführen (Blockbench `eval_code`, schreibt PNGs) wurde vom Berechtigungsfilter blockiert; der User müsste es freigeben. Die alten Icons für Lichtschritt/Klingenwurf zeigen noch einen Hammer.
- Im Spiel noch nicht angesehen: Nachfedern der Katana-Hiebe, Wachsen/Zurückziehen der Waffen, Ego-Haltung der Klinge.
- Zeit (laut Subagent): Zeitstillstand-Kuppel und Uhr bei hellem Tag fast weiß; `/maxi demo show` räumt alte Zeit-Effekte nicht weg; letzte Feinheiten (Stase-Scheiben, `time_motes`) nicht im Spiel geprüft.
- Texturen der Schriftrollen fehlen (Vanilla-Papier): Licht (`scroll_light_angelfall|aegis`), Leben (`scroll_nature_rebirth|spring`); Blut-Icons/Schriftrollen sind umbenannte alte Bilder.
- Balancing von Licht, Blut, Leben und Zeit ungetestet.
- Mit Iris-Shaderpacks schaltet Veil das Bloom ab.
- Umbau-Plan aus dem Audit: Datagen statt handgeschriebener Item-JSONs, oωo für Skilltree und Pfadwahl, GeckoLib für die 4 Bosse.
- Harmlose Log-Warnungen: owo-Mixins für fehlende Mods, „No data fixer“ für die Bosse.
