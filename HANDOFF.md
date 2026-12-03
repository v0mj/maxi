# Übergabe – Maxi (Stand 03.12.2026, Version 0.31.2, viel noch nicht committet)

Fabric-1.21.1-Magie-Mod `maxi` (Mojang-Mappings + Parchment), für einen Server mit Freunden.
Design und Skill-Listen: `DESIGN.md` · Projektregeln: `CLAUDE.md` (Visual-Regeln, Release-Ablauf) · Stilrichtlinien: `docs/bone-style.md` · Antworten an den User auf Deutsch.

## Arbeitsweise mit dem User (wichtig)
- **Filmen ist wieder an:** jede Änderung im Spiel mit `tools/film.ps1` filmen und den Clip schicken. Showcase-Clips schlicht: kein Letterbox, keine Titel, kein Grading. Dazu Standbilder mit `tools/check.ps1` / `tools/snap.ps1` für dich selbst.
- **Nie Fokus stehlen:** der User arbeitet auf dem zweiten Bildschirm. Das Spiel darf sichtbar sein, bekommt aber keinen Fokus (`tools/nofocus.ps1`; `restart-game.ps1` gibt ihn nach dem Start zurück).
- **Nie ohne Auftrag releasen** (Version hochzählen, `gh release`, `share.ps1`).
- **Waffengefühl:** Klingen schneiden schnell und sauber: kein Bodeneinschlag, kein Siegel, kein Bildschirmwackeln, kein Trefferstopp, kaum Rückstoß. Wucht nur für schwere Waffen.
- **Ego-Sicht:** bei Posen und beim Aufladen keine Hände; bei Waffenhieben nur die Waffe.
- **Bewegung:** natürlich, mit Schwung (überlappend, Nachfedern), zwischen den Angriffen kaum Wartezeit.
- Alles Neue in Blockbench bauen und dort ansehen, dann im Spiel prüfen (Standbild, nicht nur „baut“).
- Jedes neue Skill bekommt ein handgezeichnetes 16×16-Icon (Blockbench, `tools/*_icons_art.js`), passende Vanilla-Partikel und -Sounds.

## Stand
- **Pfade (10):** Erde, Blut (Vampir-Lord), Nekromantie, Alchemie (ID `alchemy`, ersetzte Wasser), Leben (ID `nature`), Zeit, Licht (Paladin der Lichtklinge), Knochen, Schicksal (ID `fate`), Spiegel (ID `mirror`). Schall, Illusion und Verfall (ID `decay`, ersetzte Schatten) wurden wieder entfernt. Ordinalzahlen von `PathType` sind eine Bitmaske für das Netz (nicht gespeichert; mit dem Entfernen von Verfall rückten Schicksal und Spiegel nach).
- **Spielstände:** `PathType.byId("water")` gibt ALCHEMY; `MagicData` (`OLD_WATER`, `REMOVED_PATHS`) erstattet die Skillpunkte alter Pfade und gibt für entfernte Pfade (Schall, Illusion, Schatten, Verfall) ein unbeschriebenes Grimoire; Fortschritt und Skills des entfernten Pfades fallen weg. Nicht anfassen.
- **Grimoires** (0.27.0): ein Grimoire pro Pfad plus unbeschriebenes (`item/Grimoires`, `PathGrimoireItem`, Fundorte `registry/LootInjector`). Icons `tools/grimoire_icons_art.js`.
- **Waffen nur beim Angreifen:** Lichtklinge, Druidenstab, Blutsichel sind keine Inventar-Items. Linksklick mit leerer Hand schickt `WeaponSwingC2S(path)`; `client/WeaponShow` zeichnet die Waffe, `client/anim/WeaponSwing` spielt die Hieb-Clips auf dem Spieler-Rig (Sense `scythe_0..2`, Klinge `blade_0..2`), Spur `client/render/ScytheTrail`.
- **Spieler-Rig** (seit 0.21.0, ohne Player Animation Library): `blockbench/player_rig.bbmodel` aus `tools/gen_player_rig.js` (Blockbench-MCP `eval_code`); die Pose-Skripte (`gen_poses`, `gen_time_poses`, `gen_blade_anim`, `gen_scythe_anim`, …) keyen darin und exportieren `animations/player_rig.animation.json`. Eigene Clip-Dateien für Alchemie, Skelettraub, Skelettwucherung (`PlayerRig.*_ANIMATIONS`). Abspielen `client/anim/PlayerRig`, Entscheidung `PlayerCasting`/`WeaponSwing`, Zeichnen `client/render/PlayerRigRenderer`. Während einer Animation fehlen Rüstung, Namensschild und Umhang. GeckoLib braucht in jedem Clip mindestens einen Keyframe.
- **Erde, Blut, Nekro, Leben, Licht, Zeit:** siehe `DESIGN.md`. Code je Pfad unter `paths/<pfad>/`, Effekt-Entities `GroveEntity`, `NightEntity`, `HolyEntity`, `TimeFxEntity` (GeckoLib, Bone-Präfixe für Materialien), Renderer in `client/render/`.
- **Nicht committet (Stand 03.12.):** der ganze Spiegel-Pfad (`paths/mirror/`, u. a. Spiegelblüte `mirror_bloom`), das Entfernen von Verfall/Fluch und die echten Zeitzonen. Erst committen, wenn der User „committen“ sagt.
- **Verfall/Fluch komplett entfernt** (Code, Modelle, Texturen, Klänge, Werkzeuge, `docs/decay-style.md`). `Config` löscht alte `decay_*`-Schlüssel aus `maxi.json`. Geblieben ist nur der Nekro-Skill `necro_curse` mit `ModEffects.CURSE` („Verderbnis“); offen, ob der auch weg soll (User fragen).
- **Zeit = echte Zeit** (Plan `docs/superpowers/plans/2026-12-03-real-time-zones.md`): `paths/time/TimeZones` hält Zonen mit Rate (0 = Stillstand, 0–1 = langsam). Entities in der Zone werden gar nicht bzw. nur jeden n-ten Tick getickt (Server `mixin/ServerLevelTimeMixin`, Client `ClientLevelTimeMixin`), Blockentities über `LevelTimeMixin`, Partikel über `ParticleTimeMixin`. Gestoppte Entities zeichnet `LevelRendererTimeMixin` mit Teilzeit 1 (kein Zittern). Treffer im Stillstand werden gespeichert und beim Ende auf einmal ausgeteilt. Spieler im Stillstand: Server teleportiert zurück, Client nullt die Eingabe (`TimeInputMixin`); Kreativ/Zuschauer ausgenommen. Sync `Net.TimeZonesS2C`, Client-Kopie `client/fx/TimeZonesClient`. `TimeControl` (freeze/stopField/slowField) baut nur noch Zonen, kein NoAI/NoGravity mehr. Demos: `time_stop_arrows`, `time_slow_arrows` (`TimeDemo`).
- **Alchemie** (0.30.0): Elemente und Reaktionen in `paths/alchemy/Alchemy`, Modelle `tools/gen_alchemy_models.js`, Posen `tools/gen_alchemy_poses.js`.
- **Knochen** (0.31.x): bemalte Modelle (`tools/gen_bone_painted.js`) mit Runen-Glühmaske durch den Veil-Shader `maxi:bone/spectral` (`BoneMaterials`), Schockwelle als Veil-Post-Pass (`pinwheel/post/bone_shockwave`), eigene Partikel und Klänge. `BoneEntity`-Arten PILLAR, PRISON, JAVELIN, SENTINEL, CIRCLE (WALL und RIP sind seit 0.24/0.25 ungenutzt, Konstanten bleiben nur für die Ordinalzahlen). Skelettraub = `SkeletonRipEntity` (Hinrichtung auf eigener Uhr, Zeitplan im Javadoc, `Ragdoll` auf dem Server, Client `fx/RipClient`, `render/SkeletonRipRenderer`, Opfer-HUD `gui/RipOverlay`); Skelettwucherung = `BoneOvergrowthEntity` (Uhr im Javadoc, Schaden in `mixin/LivingEntityMixin` gekürzt, Client `fx/OvergrowthClient`, `render/OvergrowthRenderer`). GeckoLib dreht Nicht-Mobs nicht nach ihrer Yaw: `BoneRenderer.applyRotations` macht das selbst.
- **Skill-Icons:** `client/gui/SkillIcons` zeichnet `textures/gui/skill/<id>.png`, fehlt die Datei, ein Vanilla-Item. Quellen: `tools/gen_icons.py` (nur Erde, Blut-Passive, Nekro, Zeit; Rest von Hand gemalt), `tools/*_icons_art.js` (Blockbench). `tools/gen_items.py` baut noch 15 alte Item-Texturen (Schriftrollen Erde/Nekro/Zeit, Spiegel, Zweites Herz, …); nie PNGs neu per Skript erzeugen, nur diese beiden Altwerkzeuge laufen lassen, wenn du genau diese Bilder ändern willst.
- **Config:** `config/maxi.json` – Fähigkeitswerte unter `abilities`, Skill-Kosten/Cooldowns unter `skills`. Defaults in `Config.java`.
- **Bibliotheken:** GeckoLib 4.9.5, owo-lib 0.12.15.4+1.21, Veil 4.5.2 (alle per `include` im Jar), Fabric API. Kein imguimc (stürzt den Dev-Client ab), kein Player Animation Library. Sodium ≥ 0.8.12, kein Embeddium.

## Werkzeuge (`tools/`)
- **Release** (nur auf Auftrag): `mod_version` hochzählen → `./gradlew.bat build -x test` → Jar nach `releases/maxi-<ver>.jar` → committen, pushen → `gh release create v<ver> …` (Notizen Deutsch) → `tools/share.ps1` → `tools/backup.ps1` → `tools/restart-game.ps1`.
- **Nach jeder Änderung:** `tools/backup.ps1`, dann `tools/restart-game.ps1` (schließt das Spiel, öffnet die letzte Welt).
- **Dev-Client steuern:** Befehle nach `run/maxi_dev.txt` (eine Zeile pro Befehl, Datei wird einmal pro Sekunde gelesen): `/befehl` (als OP), `camera first|back|front`, `cine orbit|side|front|close|high|low|mid|top|profile|off`, `hud off|on`, `reload`, `resume`, `title <Name>`, `respawn`, `walk <ticks>`, `swing`.
- **Filmen/Prüfen:** `film.ps1` (Clip), `snap.ps1` (Standbild), `check.ps1` (große Standbilder je Skill und Kamera, echte Eingaben), `posecheck.ps1`, `showcase-*.ps1`, `baseline-diff.ps1` (SSIM gegen `docs/baselines/`), `logscan.ps1` (Log auf Fehler prüfen). Demos: `/maxi demo show <skill-id|m1|pose_<anim>|reset|cleanup>`.
- **Mehrere Clients:** `duel-start.ps1 [-Watcher]` startet Dev-Server (`run-server`) und Clients „Caster“ (`run`), „Victim“ (`run2`), „Watcher“ (`run3`); `duel.ps1` lässt den Caster einen `*_pvp`-Demo-Befehl ausführen und filmt alle Fenster.
- **Profiler:** `/maxi perf start|stop|status` (siehe `docs/perf.md`).
- **GameTests:** `./gradlew.bat runGameTest` (`src/gametest`, Dedicated Server in `run-gametest`, EULA dort einmal von Hand auf `true`).
- **Texte:** `tools/gen_lang.py` (Tabelle bearbeiten, ausführen; nie das JSON von Hand).
- PNGs nie per Skript erzeugen (CLAUDE.md, Regel 1).

## Offen / bekannt
- Balancing ungetestet: Knochen, Licht, Blut, Leben, Zeit, Alchemie, Spiegel.
- Im Spiel nicht angesehen: Nachfedern der Katana-Hiebe, Wachsen/Zurückziehen der Waffen, Ego-Haltung der Klinge; Zeit (Stillstand-Kuppel und Uhr bei hellem Tag fast weiß, `/maxi demo show` räumt alte Zeit-Effekte nicht weg).
- **Zeitzonen geprüft (03.12., Film `releases/time-real.mp4`):** Pfeile hängen im Stillstand in der Luft, Husks/Skelette erstarren, TNT-Zünder steht, Husks fliegen beim Ende mit den gespeicherten Treffern weg. **Ungeprüft:** Pfeile kriechen sichtbar durch die Zeitblase (im Film nicht erkennbar, Kamera näher ran), Partikel stehen still, Blockentities. Bekannte Lücken: gespeicherter Schaden geht beim Entladen des Chunks verloren; alte NoAI-Tags aus früheren Versionen werden nicht mehr aufgeräumt.
- **Ton:** im Windows-Lautstärkemixer war Java stummgeschaltet (darum kein Ton im Dev-Client); `run/options.txt` hat Master/Musik auf 100 %.
- Viele Quelldateien haben LF statt CRLF (Git warnt nur, harmlos).
- Mit Iris-Shaderpacks schaltet Veil das Bloom ab.
- **Dedizierter Server:** Veil verlangt auch dort Client-Module der Fabric API, darum startet ein dedizierter Server mit Maxi nicht. Der Dev-Server umgeht das mit `run-server/config/fabric_loader_dependencies.json`; für echte Server offen.
- Harmlose Log-Warnungen: owo-Mixins für fehlende Mods, „No data fixer“ für die Bosse.
- Altlast: der Klip `charge_water` steckt noch in `player_rig.bbmodel`, `light_*_swing.bbmodel` und `animations/player_rig.animation.json` (kein Pfad ruft ihn auf; beim nächsten Neuaufbau des Rigs in `tools/gen_poses.js` streichen).
