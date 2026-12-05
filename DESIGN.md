# Maxi – Design (v3, Neustart 2026-11-29)

Fabric 1.21.1, eigenständig, multiplayer-sicher (Server entscheidet alles). Mod-ID `maxi`.

## Pfade & Fortschritt
- **Grimoires** (0.27.0, wie Teufelsfrüchte): jeder Pfad hat sein eigenes Grimoire (`grimoire_<pfad>`, eigenes handgezeichnetes Icon, `tools/grimoire_icons_art.js`). Rechtsklick halten (2 s, Lese-Pose, Glyphen) → genau dieser Pfad erwacht, das Buch wird verbraucht. Keine Pfadwahl mehr.
  - **Keine Seltenheit:** jeder Pfad ist gleich wahrscheinlich, überall.
  - Fundorte: Truhen in Vanilla-Strukturen (`LootInjector`; jede Truhe würfelt gleichmäßig unter allen Pfaden), Bosse (Koloss, Blutfürstin, Knochenkönig je 35 %, mit Ritual 70 %; Urgrund immer), jeweils ein zufälliger Pfad.
  - **Unbeschriebenes Grimoire** (`maxi:grimoire`, craftbar, auch in Dungeons): lesen (1,5 s) → wird zum Grimoire eines zufälligen Pfades, den man noch nicht hat (alle gleich wahrscheinlich). Das neue Buch kann man behalten, tauschen oder lesen. Alte Universal-Grimoires werden so zu unbeschriebenen.
  - Fund: beim ersten Mal im Inventar Klang, Glyphen, Titel auf dem Bildschirm und Nachricht an den ganzen Server (für jeden Pfad gleich).
- Zweites Grimoire = zweiter Pfad → **Hybrid**, keine Meisterschaft möglich (Tooltip warnt). Zwei Pfade oder schon gemeistert → das Buch lässt sich nicht lesen.
- **Spiegel des Vergessens** (sehr selten): setzt Pfade, Skillpunkte, Leiste zurück. Zweites Herz + gelernte Schriftrollen bleiben.
- Pfad-XP durch Zaubern und Kills mit Zaubern; jedes Level = 1 Skillpunkt für diesen Pfad.
- **Skilltree** per Taste `K`: 8 Skills + Passive + Meisterschaft (nur wer genau 1 Pfad hat).
- **Geheime Schriftrollen** (2 pro Pfad, pfadgebunden): Loot in Vanilla-Strukturen + Boss-Drops.

## Zaubern
- Eigene **5er-Skill-Leiste** rechts neben der Hotbar, im Skilltree belegbar.
- `Alt` + Mausrad (oder `Alt` + `1–5`) wählt einen Skill, `R` wirkt ihn jederzeit (Halte-Skills: `R` halten). Rechtsklick bleibt normal (Blöcke setzen, essen); Mausrad ohne `Alt` blättert durch die Hotbar.
- Hybrid: Skills beider Pfade frei mischbar. HUD zeigt die Ressourcen der eigenen Pfade.
- PvP: Magie trifft Spieler immer.
- **Admin-Befehle mit Zielen** (OP): `/maxi path|xp|points|unlock|unlockall|fill|heart|reset … [spieler]` (Selektoren wie `@a` gehen), `/maxi cast <skill> <ziele> [wirker] [sekunden]` (der Wirker dreht sich zu jedem Ziel und zaubert kostenlos; gehaltene Skills so lange). `/maxi` ohne Argument listet alles.

## Erde – Ausdauer + echte Blöcke
Nur natürliche Blöcke (Erde, Stein, Sand, Kies, Deepslate, Netherrack, …). Löcher heilen nach Sekunden.
1. **Erdgriff** – reißt Blöcke um dich hoch, sie kreisen um dich (Vorrat)
2. **Felsgeschoss** – schleudert einen kreisenden Block
3. **Steinhagel** – schleudert alle kreisenden Blöcke
4. **Erdstachel** – Stachelreihe bricht aus dem Boden Richtung Ziel
5. **Steinwall** – Wand aus echtem Gestein steigt auf (verschwindet wieder)
6. **Steinhaut** – kreisende Blöcke panzern dich, jeder Treffer frisst einen
7. **Beben** – Stampfer, Schockwellen-Ring aus aufsteigenden Blöcken
8. **Felssprung** – Säule katapultiert dich hoch, Landung mit Einschlag
- Meisterschaft: **Meteor** · Schriftrollen: **Magmakern**, **Schwerkraftbrunnen**
- **Look (seit 0.35):** Erdstachel, Steinplatte und Meteor sind gemalte GeckoLib-Modelle (`tools/gen_boss_painted.js`, `geo/fx_*`) mit Gesteinsschichten und bernsteinfarben glühenden Rissen (Veil-Glühen + Bloom). Eigene Posen im breiten Reiterstand (`animations/earth.animation.json`, `tools/gen_path_poses.js`).

## Blut – Vampir-Lord mit Blutsichel (v0.12, Neubau 2026-11-30)
Ersetzt den alten Blut-Pfad komplett, kein alter Skill-Code wird übernommen. Ressource bleibt „Blut“ (Vorrat im HUD, fehlt Blut, zahlt man mit HP; Zweites Herz bleibt). Untote/Golems bluten nicht.
Stil: edel und unheimlich. Tiefrotes Blut mit hellrotem Glühen (Veil-Bloom), Fledermäuse und Blutnebel als Partikel, eigene Posen auf dem Spieler-Rig.
- **Blutsichel (Linksklick):** beschworenes Item, 3er-Kombo: zwei weite Schwünge, der dritte wirft eine Blutsichel-Welle. Jeder Treffer saugt etwas Leben.
- **Fledermausschwarm:** du zerfällst in Fledermäuse, sprintest nach vorn und beißt alles auf dem Weg.
- **Blutsaugen (halten):** ein Blutstrom fließt vom Ziel in deine Hand und heilt dich.
- **Blutmond:** ein roter Mond über dir, 10 s lang heilt jeder Treffer, Gegner bluten.
- **Blutfesseln:** Blutketten brechen aus dem Boden und ziehen Gegner zu dir.
- **Nachtumhang:** Umhang aus Fledermausflügeln, kurz unsichtbar, der nächste Treffer ist kritisch.
- **Meisterschaft – Vampirfürst:** Fledermausflügel, du fliegst, die Sichel wird größer und saugt doppelt.
- **Schriftrollen:** **Diener der Nacht** (zwei Schattenvampire mit Flügeln kämpfen 30 s und saugen Leben für dich) und **Blutregen** (rote Wolke regnet Blut auf ein Gebiet: Gegner bluten und werden langsam, du heilst darin).
Dev: `/maxi demo blood`.

## Nekromantie – Seelen + Leichen
Tote Mobs hinterlassen kurz eine Leiche. Kills in deiner Nähe geben Seelen.
Diener-Limit 2 → 4 → 6 (Skilltree). `V` wechselt Befehl: Folgen / Angreifen / Bleiben.
1. **Seelenernte** – Sensenhieb, extra Seelen
2. **Erwecken** – Leichen stehen als deine Diener auf
3. **Seelengeschoss** – zielsuchende Seele
4. **Verderbnis** – Fluch, springt beim Tod über
5. **Knochenkäfig** – Knochenstacheln sperren das Ziel ein
6. **Leichenexplosion** – Leichen detonieren
7. **Opfergabe** – opfert einen Diener, heilt dich
8. **Totenruf** – Diener zu dir, gestärkt
- Meisterschaft: **Boss erwecken** · Schriftrollen: **Seelensturm**, **Lich-Schleier**
- **Look (seit 0.35):** Knochenstachel und Seelenschädel sind gemalte GeckoLib-Modelle mit seelengrünem Glühen. Eigene Posen, gebeugt und lauernd (`animations/necro.animation.json`).

## Bosse (keine eigenen Strukturen)
Ritual (schwer, Boss stärker, besserer Loot) oder seltener Welt-Spawn.
- **Steinkoloss** (Erde) – Ritual: Erdherz auf Magnetit, Ring aus 8 bemoostem Bruchstein, unter Y 0
- **Blutfürstin** (Blut) – Ritual: Blutkelch auf weinendem Obsidian, Ring aus 8 Redstoneblöcken, nachts, kostet HP
- **Knochenkönig** (Nekro) – Ritual: Totenglocke auf Seelenerde, Ring aus 8 Knochenblöcken, im Nether
- **Der Urgrund** (Endboss) – Ritual: Urstein (aus 3 Boss-Trophäen) auf Netheritblock, Ring aus 8 weinendem Obsidian, im End. Nur Ritual.
- **Look (seit 0.35):** alle vier sind gemalte GeckoLib-Modelle (`tools/gen_boss_painted.js`, `geo/boss_*`) mit Glühmaske (Veil-Glühen + Bloom, Punktlicht in Bossfarbe): Koloss mit Bernsteinherz und Moos, Fürstin im Stufenkleid mit Fledermausumhang (schwebt), König mit Krone, Umhang und Seelenzepter, Urgrund aus Obsidian mit kreisenden Splittern (Farbe je Phase). Eigene Clips für Idle, Gehen, Tod und jeden Angriff.

## Handbuch & Erfolge (seit 0.35)
- **Handbuch** (`maxi:handbook`, craftbar aus Buch + Amethystsplitter): oωo-Screen mit Seiten zu Grimoires, Zaubern, jedem Pfad, Bossen und Ritualen.
- **Erfolge:** eigener Reiter mit 26 Erfolgen (erstes Grimoire, jeder Pfad, Meisterschaft, Hybrid, jeder Boss, Schriftrollen, Geheimnisse).
- **Skilltree** in oωo, eigene Klänge (`sounds.json` aus `tools/gen_sounds.py`, über `Sfx`).

## Look
Cineastisch leuchtend: additive Glow-Partikel, helle Kerne, Spuren; Ganzkörper-Zauberposen (3rd Person).

## Alchemie – Der Alchemist (seit 0.30.0, ersetzt Wasser)
Farben: Glas, Kork, Messing, schwarzes Eisen und die vier Elemente – Säure (Grün 0x8CE03A), Flamme (Orange 0xFF7A2A), Frost (Eisblau 0x8FE8FF), Flüchtig (Violett 0xB060FF); Pfadfarbe Trank-Pink 0xE060B0. Alte Wasser-Spielstände: Pfad, Level und Punkte gehen auf Alchemie über, die Punkte der Wasser-Skills kommen zurück; die Wasser-Schriftrollen gibt es nicht mehr.
Ressource **Reagenzien** (`reagents`, 100, +50 +50): füllen sich langsam, schneller durch Reaktionen und die Sammelhaltung. `MagicData.element` ist das Element der nächsten Phiole (HUD zeigt es).
- **Elemente und Reaktionen** (`paths/alchemy/Alchemy`): Jede Kreatur trägt höchstens ein Element-Mal. Ein zweites, anderes Element löst eine Reaktion aus: Säure + Flamme = brennender Schleim (Lache), Säure + Frost = spröde (mehr Schaden), Flamme + Frost = Dampfstoß (Schaden, Blindheit), Flüchtig + alles = Detonation (ohne Blockschaden).
- Modelle `tools/gen_alchemy_models.js` (`alchemy_vial/cauldron/circle/stone/statue/puddle/homunculus/cloud`, Bone-Präfixe glass/liquid/metal/iron/stone/cork/dark/hot), Posen `tools/gen_alchemy_poses.js` (`alchemy.animation.json`), Icons `tools/alchemy_icons_art.js`, Renderer `VialRenderer`, `AlchemyRenderer`.
- **Phiolenwurf** (`alchemy_vial`): Phiole im Bogen, jeder Wurf das nächste Element (Säure → Flamme → Frost → mit Passiv Flüchtig).
- **Transmutation** (`alchemy_transmute`): Kreis unter dem Ziel; Mobs werden kurz zum Schaf (getötet: der Mob kehrt schwer verletzt zurück), Spieler und Bosse erstarren zu Stein.
- **Hexenkessel** (`alchemy_cauldron`): brodelnder Kessel, wirft jede Sekunde eine zufällige Phiole.
- **Elixier** (`alchemy_elixir`): trinkt das aktuelle Element – Säure ätzt mit jedem Schlag, Flamme umhüllt dich mit Feuer, Frost panzert dich.
- **Katalysator** (`alchemy_catalyst`): großer Kolben, alle Male im Umkreis reagieren auf einmal.
- **Meisterschaft – Stein der Weisen** (`alchemy_stone`, 15 s): schwebender roter Stein, Kreis unter dir, Phiolen-Fächer, Reaktionen doppelt, Transmutation in der Fläche, Gold von gefallenen Gegnern.
- **Schriftrollen:** **Homunkulus** (kleines Glaswesen wirft 30 s Phiolen) und **Säureregen** (Wolke über dem Ziel).
- Passive: Tiefe Taschen I/II, Destillation, Starke Mischungen, Weite Spritzer, Flüchtige Formel, Meister der Elemente.
Dev: `/maxi demo show alchemy_<skill>`.

## Zeit – Herr der Zeit (seit 0.18.0, komplett neu)
Farbe Gold 0xE8C860. Ressource **Chronos** (`chronos`, 100, +50 +50): kommt langsam von selbst zurück, schneller mit Fließende Zeit. Keine Waffe, kein Linksklick: jeder Skill ist ein Zauber. Stil: leuchtendes Uhrwerk (Messing, Gold, Zyan), Zahnräder, Sanduhren, Kuppeln aus stehender Zeit; eigene Posen auf dem Spieler-Rig.
Technik: `paths/time/` (`TimeSkills`, `TimeControl` für Verlangsamung, Rückspulen und Stillstand, `TimeFxEntity` mit 12 Arten auf 7 Modellen `tools/gen_time_shatter.js`), Posen `tools/gen_time_poses.js`, Client `TimeRenderer`, `TimeFxClient`, Quasar `time_*`.
1. **Zeitblase** (`time_slow`) – Blase dort, wo du hinsiehst: alles darin bewegt sich wie in Sirup
2. **Zurückspulen** (`time_rewind`) – zurück an den Ort von vor 4 s, mit dem Leben von damals (7 s mit Weiter zurück)
3. **Eile** (`time_haste`) – du läufst, springst und gräbst eine Weile schneller
4. **Zeitsprung** (`time_blink`) – Sprung in Blickrichtung, Nachbilder bleiben
5. **Echo** (`time_echo`) – markiert das Ziel: Schaden kurz danach trifft es ein zweites Mal
6. **Vorahnung** (`time_foresight`) – dem nächsten Treffer bist du schon ausgewichen
7. **Altern** (`time_age`) – Ziel altert im Zeitraffer: geschwächt, langsam, zerfällt zu Asche
8. **Stase** (`time_stasis`) – Kristall aus stehender Zeit; Schaden darauf wird gesammelt und bricht am Ende auf einmal los
- Meisterschaft: **Zeitstillstand** (`time_stop`, Radius 18, 5 s: Gegner und Geschosse erstarren) · Schriftrollen: **Beschleunigen** (Pflanzen wachsen, Öfen schmelzen schneller) und **Dilatation** (Feld langsamer Zeit, nur du bist darin schnell)
- Passive: Tiefe Zeit, Unendliche Zeit (mehr Chronos), Lange Eile, Fließende Zeit, Weiter zurück, Herr der Zeit (alles stärker)
Dev: `/maxi demo show <Skill-ID>`, z. B. `time_slow`.

## Leben (früher Natur) – Druide (v0.9, Neubau 2026-11-30; seit 0.11.1 heißt der Pfad „Leben“, interne ID bleibt `nature`)
Ersetzt den alten Natur-Pfad komplett, kein alter Code wird übernommen. Ressource bleibt „Saft“.
Stil (Rework 2026-12-03, `docs/life-style.md`, Bericht `docs/life-overhaul.md`): uralt und mächtig, guter Heiler. Altes Holz mit Frühlingsgrün: bemalte Modelle (`tools/gen_life_painted.js`, eigene Texturen `textures/entity/life/`, glatt, ohne Dither), Saft-Adern leuchten frühlingsgrün bis weißgrün über den Veil-Shader `maxi:life/sap`. **Kein Gold** (Gold gehört Erde, Schicksal, Licht). Eigene Partikel (Blatt, Blüte, Pollen, Splitter), Klänge `life.*`, Clips grow/idle/wither, eigene Posen auf dem Spieler-Rig.
- **Druidenstab (Linksklick):** beschworenes Item; schießt leuchtende Samen, die am Ziel als kleine Dornenranke aufplatzen.
- **Wurzelgriff:** Wurzeln brechen unter Gegnern hervor und halten sie fest.
- **Lebensbaum:** ein Baum wächst in Sekunden, heilt Verbündete in der Nähe und lässt Heilfrüchte fallen.
- **Dornenwall:** eine Wand aus Dornenranken vor dir blockt Wege und verletzt, wer durchgeht.
- **Blütensegen:** ein Blütenwirbel heilt dich und Mitspieler stark und reinigt Gifte.
- **Erdriese:** ein Riesenarm aus Wurzeln schlägt auf eine Stelle.
- **Meisterschaft – Hain der Uralten:** ein Urwald wächst um dich, heilt Verbündete dauerhaft, Bäume schlagen nach Gegnern.
- **Schriftrollen:** **Wiedergeburt** (Samen des Lebens auf einen Mitspieler oder dich; stirbt er binnen 20 s, umschließt ihn ein Kokon mit kurzer Kamera-Cutscene, er blüht mit halber Gesundheit wieder auf) und **Ewiger Frühling** (Kreis, in dem alles wächst: Pflanzen reifen, Verbündete regenerieren, Untote werden langsam und schwach).
- **Skilltree:** die 5 Zauber, Meisterschaft, Passive (u. a. stärkere Heilung, Samen springen über, Wurzeln halten länger), 2 Schriftrollen.

## Licht – Heiliger Paladin mit Lichthammer (v0.8, Neubau 2026-11-30)
Ersetzt den alten Licht-Pfad (Admiral) komplett, kein alter Code wird übernommen. Ressource bleibt „Licht“ (lädt im Hellen schneller).
Stil: schwer und feierlich. Goldenes Licht mit weißem Kern und weißen Runen; jeder Treffer hat Gewicht (Hitstop-Gefühl, Screen-Shake, Bodenrisse).
Technik: Hammer und Effekt-Modelle in Blockbench (GeckoLib), Spieler-Posen auf dem Spieler-Rig (`animations/player_rig.animation.json`, eine Animation pro Skill-ID), Bloom, Punktlichter und Quasar-Partikel über Veil, Sounds aus Vanilla.
- **Lichthammer (Linksklick):** beschworenes Item, 3er-Kombo: über Kopf, seitlich, Bodenschlag (der dritte mit kleiner Schockwelle).
- **Hammersprung:** hoch springen, mit Schockwelle und goldenen Bodenrissen landen.
- **Weihe:** Hammer in den Boden, Runenkreis; heilt Verbündete, brennt Gegner (Untote doppelt).
- **Hammerwurf:** rotierender Hammer fliegt hin und kommt zurück, trifft auf beiden Wegen.
- **Urteil:** kurze Warnung am Boden, dann schlägt eine Lichtsäule vom Himmel ein.
- **Bastion:** Lichtkuppel schützt Verbündete (Schaden abfangen), stößt am Ende alles weg.
- **Meisterschaft – Avatar des Lichts:** Lichtflügel, riesiger Hammer, jeder Treffer ruft ein kleines Urteil.
- **Skilltree:** die 5 Zauber, Meisterschaft, einige Passive (z. B. Kombo heilt, Urteil trifft zweimal) und 2 geheime Schriftrollen: **Engelssturz** (auf Lichtflügeln hoch, als Komet auf das Ziel) und **Heiliger Schild** (Turmschild aus Licht, wirft 6 s lang Geschosse von vorn zurück).
Dev: `/maxi demo light`, Filmkamera `cine orbit|side|front|off` über `run/maxi_dev.txt`.

## Knochen – Herrscher der Gebeine (v0.20, Look seit 0.31 überarbeitet)
Ressource **Knochenessenz** (100, +50 +50): lädt langsam (1,5/s), vor allem aus dem Kampf: Speertreffer +4, Zaubertreffer +2, Kill +8, zerbrochener Knochen +5.
Stil seit 0.31.0: Minecraft-Proportionen, aber bemalte Modelle (Elfenbein, Stein, Holzkohle, Gold) mit Runen-Glühmaske durch den Veil-Geister-Shader `maxi:bone/spectral`, eigene Partikel (Splitter, Geisterfunken) und Klänge; Richtlinie `docs/bone-style.md`. Kein Zubehör am Spieler. Modelle `tools/gen_bone_painted.js` (und `gen_rip_skeleton.js`, `gen_overgrowth.js`), Icons `tools/bone_icons_art.js`. (Bis 0.30: Vanilla-Stil, Knochenblock-Textur ohne Glühen.)
- **Linksklick – Knochenspeer werfen:** kleiner Speer fliegt mit der Spitze voran. Tippen = ein Speer (jeder dritte ein Fächer aus drei). Gedrückt halten lädt auf (1,5 s): bis zu 5 Speere, ×2,5 Schaden, schneller und weiter, voll geladen durchschlagend.
- **Knochenpfahl:** Boden bröckelt, dann bricht ein Pfahl unter dem Ziel hervor (Kerker-Ziele ×1,5).
- **Skelettraub** (ID `bone_storm`, seit 0.24.0): Hinrichtung als Cutscene, die Wirker und Opfer gleich sehen (jeder mit eigener Kamera), Umstehende sehen sie in der Welt. Packen (Klauengriff, Opfer wird herangezogen), Herausziehen (Opfer biegt sich nach hinten, das Skelett wird aus der Brust gerissen, Kern voran, Glieder hängen nach, drei harte Rucke), Reißen (Wucht, Knochensplitter, Opfer sackt zusammen und liegt), dann ist das Skelett eine echte Ragdoll (Physik auf dem Server: Schwerkraft, Gelenkgrenzen, Aufprall, Nachfedern, kommt zur Ruhe), Schlusspose des Wirkers. Skelett: eigenes Modell, Elfenbein mit dunklen Rissen, geschwärzte Finger und Zehen, wenig Rot, blasses Leuchten beim Herausreißen. Liegt 10 s, zerfällt dann zu 3 Knochen. Opfer 5 s wehrlos (keine Bewegung, kein Kampf, keine Zauber); Spieler sehen rote Bildschirmecken und „Skelett entfernt“. Mobs: dasselbe ohne Körper-Posen.
- **Gebeinkerker:** Brustkorb (Wirbelsäule, Rippen, Brustbein) schließt sich um das Ziel, passt sich der Größe des Mobs an.
- **Skelettwucherung** (ID `bone_armor`, seit 0.25.0, ersetzt den Knochenwall): Das Skelett des Gegners, auf den du schaust, wächst aus seinem Körper. 4 s Verwandlung, die alle gleich sehen: Zucken und falsche Haltung, dann schwillt die Wirbelsäule und Knochen brechen aus Schultern und Rücken, dann Stacheln an Rücken, Schultern, Ellbogen und Beinen, Platten über Brust und Gliedern, der Kopf halb eingeschlossen, zuletzt ein Brüllen. Danach ein schiefes Knochenmonster (rechts riesige Schulter und Klaue, links Keulenfaust und Horn), schwer und langsam (−30 % Tempo, kaum wegzustoßen, langsame harte Schläge), nimmt 55 % weniger Schaden von allem (`bone_overgrowth_reduction`), 15 s lang (`bone_overgrowth_ticks`), dann bricht der Knochen ab und zerfällt. Das Opfer sieht sich während der Verwandlung von vorn. Mobs: Werte und Partikel, kein Knochenmodell.
- **Pfahlreihe:** wachsende Pfähle in einer Linie.
- **Passive:** Tiefes Mark I/II, Lebendes Mark, Markhunger, Morsche Knochen, Splitterbruch, Knochenmacht.
- **Meisterschaft – Knochenherrscher:** Ring aus Pfählen, 15 s Fächerwürfe die durchschlagen, stärkere Zauber, Essenz ×3, Pfähle unter dem nächsten Gegner.
- **Schriftrollen:** **Knochensprung** (ID `bone_wings`: Pfahl schleudert dich hoch, Schleichen = Sturzflug) und **Knochenwächter** (Säule mit Skelettschädel, wirft Speere).
Dev: `/maxi demo show bone_<skill>`, `bone_m1`, `ripped` (Opfer-Bildschirm), `bone_storm_pvp` / `bone_armor_pvp` (Skelettraub / Skelettwucherung auf einen zweiten Spieler, Test mit zwei Clients), `bone_armor_dmg` (misst den Schaden vor, während und nach der Wucherung).

## Spiegel – Quecksilber, Abwehr und Abbild (seit 0.33.0, interne ID `mirror`)
Plan: `docs/superpowers/plans/2026-12-03-mirror-path.md`. Pfadfarbe (nur UI) Silber (0xC9CED6). Ressource **Quecksilber** (`mercury`, Einheit Hg): Maximum 100 (+25/+25 durch Passive), kommt mit 2/s von selbst (3,5/s mit Fließender Glanz), dazu +12 je gelungener Spiegelung und +4 je erlittenem Treffer in der Meisterschaft.
- **Look: flüssiges Chrom, nie Glas.** Alles, was der Pfad erzeugt, ist Quecksilber-Metall: es fließt, tropft, spritzt zu Kronen und härtet kurz zu Klingen. Es wächst immer *aus* etwas (Pfütze, Hand) und läuft *in* etwas zurück; nichts erscheint einfach. Veil-Material `maxi:mirror/chrome` (prozedurale Umgebungsspiegelung, Horizontlinie, weiße Glanzstreifen, kalter Cyan-Rand, Wellen, Auflösen, Löcher). Partikel `mercury_drop` und `mercury_splash`; vanille nur als winzige Glanzpunkte.
- **Spiegeln** (`mirror_parry`): 0,35 s Fenster, eine Chrom-Scheibe am Unterarm. Geschosse im 70°-Kegel kehren um (Besitzer du, 1,5× Schaden); Nahkampf wird aufgehoben und trifft den Angreifer zurück; Strahlen und Flächenschaden werden geblockt und nur gespeichert. Die ersten 0,12 s sind perfekt: kurze Zeitlupe (nur Client), doppelte Wirkung. Jede Abwehr speichert ein **Abbild**.
- **Abbild** (`mirror_copy`): 1 Platz (2 mit Doppeltes Abbild), verfällt nach 60 s. Mob-Fähigkeiten (Skelett-Salve, Creeper-Blitz, Blaze, Ghast, Evoker, Warden, Wächter, Shulker, Breeze, Hexe, Wither, Spinne, sonst „gespiegelter Hieb“) und der letzte Maxi-Zauber, der dich getroffen hat (PvP, mit 60 % Kraft, ohne Kosten und Pfadvoraussetzung; Meisterschaften werden zum Hieb).
- **Spiegelbilder** (`mirror_doubles`): 20 s lang 2 (3, 4 mit Passiven) Chrom-Doppelgänger im Ring um dich, seitenverkehrt, mit deinem eigenen Modell und deiner Haltung. Sie haben keine eigene KI und schlagen mit 40 % Schaden mit, wenn du triffst, und wirken Spiegel-Zauber mit 35 % nach. Sie nehmen keinen Schaden.
- Skills: `mirror_shards` **Quecksilberklingen** (Fächer aus 5, ein Abprall), `mirror_wall` **Spiegelwand** (8 s, wirft Geschosse zurück), `mirror_lance` **Quecksilberlanze** (12 Blöcke, HALTEN zieht), `mirror_prison` **Spiegelkabinett** (vier Platten, Spiegelbilder des Ziels schlagen es), `mirror_flow` **Spiegelsprung** (als Pfütze über den Boden, unverwundbar, Platztausch mit einem Spiegelbild).
- **Der Chrom-Körper** (passiv, eigener Look): mit dem Pfadlevel wird die eigene Haut zu Chrom (Stufe 1 ab Level 1 Fingerspitzen, 2 ab 6 Hände und Unterarme, 3 ab 12 Arme und Schultern, 4 ab 20 halbes Gesicht). Nie ein Nachteil.
- Meisterschaft `mirror_liquid` **Flüssiges Metall**: 20 s ist der ganze Körper Chrom. Treffer richten keinen Schaden an, sie schlagen sichtbare Löcher, die sich in 1,2 s schließen; Geschosse fliegen hindurch. Arme laufen zu Klingen (+1,5 Blöcke Reichweite, 1,5× Schaden), Spiegelsprung gratis, tödlicher Schaden und Fallschaden werden ignoriert, feindliche Effekte wirken nicht.
- Passive: Tiefes Quecksilber I/II, Fließender Glanz, Perfekte Parade (Fenster 0,5 s, perfekt 0,18 s), Dritter und Vierter Spiegel, Spiegelhaut (15 % Nahkampfschaden zurück), Doppeltes Abbild. Zwei Äste (Reflektieren links, Kopieren rechts), Meisterschaft am Ende. Keine Geheimnisse.
- PvP: zurückgeworfener Schaden gegen Spieler halb (`mirror_pvp_reflect_multiplier`), kopierte Spielerzauber 60 % (`mirror_pvp_copy_multiplier`). Nichts zerstört Blöcke.
- Stand 0.33.0 (Task 1): Pfad, Ressource, Baum, Config, Texte, Beute und Demo-Vorbereitung stehen; die Skills sind noch Platzhalter mit Klang und Partikeln. Grimoire-Icon und 16 Skill-Icons liegen als PNG vor (`SkillIcons` nimmt bei fehlendem PNG ein vanilla Item).
Dev: `/maxi demo show mirror_<skill>` (bereitet den Pfad vor, Gegner stehen nah).

## Wind – Luftbändiger mit bloßen Händen (seit 0.34.0, interne ID `wind`)
Plan: `docs/superpowers/plans/2026-12-03-wind-path.md`. Pfadfarbe (UI) Jade-Weiß 0xA8F0D8. Mittlerer Schaden, dafür die beste Beweglichkeit und Kontrolle (Wegstoßen, Hochheben, Ersticken).
- **Look: Jade-Wind.** Halbdurchsichtige weiße Luftschlieren mit jadegrünem Kern, weiche Spiral- und Sichelformen, glatte Verläufe (kein Rauschen). Veil-Material `maxi:wind/air`: strömende Schlieren entlang der UV, Fresnel (frontal fast unsichtbar, an den Kanten dicht = wirkt wie ein Luftvolumen), Jade-Glühkern, Auflösen über die Vertex-Alpha. Eigene Partikel (`wind_wisp` Luftfaden, `wind_leaf` Jadeblatt, `wind_puff` Luftballen, `wind_ring`) und Klänge `wind.*`. Eigene Posen auf dem Spieler-Rig (Bändiger-Gesten).
- **Ressourcen:** **Atem** (`breath`, 100, +50 Tiefer Atem) bezahlt die Skills: lädt schnell von selbst, schneller in Bewegung, in der Luft und über Y 100, unter Wasser gar nicht. **Schwung** (`momentum`, 0–100) steigt durch Tempo (Sprinten, Fallen, Windsprung, Treffer) und sinkt im Stillstand. Bei 100 wird der **nächste Skill zur Sturm-Version** (größer, eigener Effekt), danach Schwung 0. HUD: Atem-Balken + Schwung-Ring.
- **Luftsprung** (immer da, Sprungtaste in der Luft): kostet 10 Atem. Schwung treibt ihn: 1 Sprung, +1 je 40 Schwung (max. 3), mehr Schwung = höher und weiter nach vorn. Landen gibt die Sprünge zurück. Ring unter den Füßen, Böen-Klang; bei vollem Schwung breiterer Ring + Heulen.
- **Linksklick (leere Hand) – Luftstoß-Kombo** (`wind_palm`): Handfläche (Luftballen), Tritt-Sichel (flache Sichel), Doppelhand-Stoß (Rückstoß, stößt weg). Sturm: Kegel-Orkanstoß.
- **Windsprung** (`wind_dash`): Dash in Blickrichtung, in der Luft ein zweiter Sprung. Sturm: drei Sprünge, Gegner auf dem Weg fliegen hoch.
- **Wirbelwand** (`wind_ward`): Luftwirbel um dich (4 s), schleudert Geschosse seitlich weg und stößt Nahkämpfer zurück. Sturm: Geschosse fliegen zum Schützen zurück.
- **Atemraub** (`wind_breath`, halten bis 4 s): zieht die Luft aus der Lunge des Ziels. Es hebt leicht ab, zappelt, sieht Luftblasen schwinden, kann nicht sprinten oder zaubern, Erstickungsschaden steigt. Untote/Golems werden nur festgehalten, Bosse halbe Dauer, Spieler halber Schaden. Sturm: auf alle Gegner im Kegel.
- **Windsichel** (`wind_sickle`): große Jade-Sichel, durchschlägt Gegner. Sturm: drei Sicheln im Fächer.
- **Wirbelsturm** (`wind_tornado`): Tornado wandert in Blickrichtung, saugt Gegner an und hebt sie hoch (8 s). Sturm: doppelt so groß, wirft am Ende alle in die Luft.
- **Druckwelle** (`wind_burst`): Stampfer, Luftring stößt alles im Umkreis weg. Sturm: zwei Ringe, der zweite schleudert nach oben.
- **Meisterschaft – Sturmgestalt** (`wind_form`, 20 s): dein Körper wird zu Jade-Wind (Shader auf dem Spieler). Du fliegst frei, Geschosse fliegen durch dich, Kombo-Treffer werden zu kleinen Tornados, Atem ist unendlich.
- **Schriftrollen:** **Windgeist** (`wind_spirit`, Jade-Luftwesen kämpft 30 s an deiner Seite, wirft Windsicheln) und **Vakuum** (`wind_vacuum`, gehalten, auf ein Wesen gezielt wie Zaheer in Korra: erst wird ihm die Luft aus dem Mund in deine Hand gesaugt, dann schließt sich eine Blase ohne Luft um seinen Kopf (wie ein Goldfischglas) und reist mit ihm; alles darin erstickt, Feuer erlischt, Geschosse fallen; Loslassen lässt sie platzen. Strom und Blase zeichnet `VacuumFx` im Code als weiche Bänder, Mathe in `tools/vacuum_ribbons.js`).
- **Verborgene Geheimnisse** (im Baum „???“, erwachen durch eine Tat, Titel + Klang): **Schallbruch** (`wind_sonic`; Tat: Schwung 10 s lang voll halten) – Klatschen bei vollem Schwung = Schallmauer-Knall, Kegel-Druckwelle mit Jade-Ring. **Sturmkrone** (`wind_crown`; Tat: bei Gewitter über Y 200 Atemraub wirken) – Gewitterwolke über dir, 20 s lang folgen Jade-Blitze deinen Kombo-Treffern.
- **Passive (5, je spürbar):** Tiefer Atem (+50 Atem), Federfall (kein Fallschaden), Rückenwind (Schwung baut doppelt so schnell), Lange Stille (Atemraub 6 s, Erstickung schneller), Herr der Winde (alles +25 %).
- PvP: Atemraub halber Schaden, Wegstoßen gegen Spieler 70 %. Nichts zerstört Blöcke.
Dev: `/maxi demo show wind_<skill>`.

## Zündung – Bomben-Pfad (ersetzt Schicksal, Entwurf 2026-12-04, interne ID bleibt `fate`)
Vorbild ist das Moveset eines bekannten Bomben-Begleiters (berühren = markieren, Suchbombe, Luftblasen, Zeitschleife). Namen, Aussehen und Figur sind eigene Entwürfe, kein Nachbau. Die interne ID bleibt `fate`, damit gespeicherte Spieler auf dem Server ihren Pfad behalten (wie Leben/`nature`). Das alte Unglück (Unheile, Stufen, Unglücks-Anzeige) fällt weg.
- **Look:** kein Geist: du machst alles mit eigenen Händen (vorhandene Posen, Armschwung); Berühren = Glutfunken-Linie von der Hand plus kleiner Funkenring. Explosionen bombig (Blitz, Feuerball, Rauch, Funken), **Blöcke bleiben heil**. Modelle `tools/gen_bomb_models_sdf.js`, Icons `tools/bomb_icons_art.js`, Plan `docs/superpowers/plans/2026-12-04-bomb-path.md`.
- **Ressourcen:** **Pulver** bezahlt die Skills und lädt nach. **Hitze** (0–100) steigt mit jeder Explosion; bei 100 wird die **nächste Bombe zur Großbombe** (eigener Effekt), dann Hitze 0.
- **Knall (Start-Skill, frei):** R = Explosion genau dort, wo du hinschaust (Wesen, Block oder 24 Blöcke weit in der Luft). Bei voller Hitze die Großbombe.
- **Linksklick = normaler Schlag** (Vanilla, keine Kombo, keine Extra-Effekte). **Berühren = markieren:** wer getroffen wird, bekommt eine Bombe (nur das Pixel-Bomben-Symbol). **Höchstens 3 Bomben**; eine vierte lässt die älteste erlöschen.
- **Erste Bombe:** zeigen/berühren (bis 6 Blöcke: Funkenlinie von der Hand) markiert Block, Item, Wesen, Spieler; nochmal drücken zündet alles Markierte. Schleichen beim Markieren = Kontakt-Zünder (wer es berührt, geht hoch). Höchstens 3 Hauptbomben (fest, seit 2026-12-04).
- **Item-Bomben:** Schleichen + Q: das fallengelassene Item wird Hauptbombe. Wer es aufhebt (Spieler oder Mob, nicht du), trägt die Bombe: das Symbol wandert auf ihn, bis du zündest. Lässt er es fallen (Q, Inventar, Tod), wandert sie zurück aufs Item; so geht sie von Hand zu Hand. Hebst du es selbst auf, ist es wieder harmlos. Beim Zünden ist das Item weg. Das Symbol steht still (kein Wippen, keine Funken).
- **Suchbombe:** kleiner Bomben-Käfer rollt aus deiner Hand, jagt das heißeste Ziel, explodiert, kommt zurück.
- **Luftblasen:** du bläst Blasen-Bomben aus der Hand; sie treiben zum Ziel und zünden bei Berührung.
- **Sprengsprung:** Explosion unter dir schleudert dich hoch, kein Schaden für dich.
- **Kettenzündung:** Hand hoch (Aufblitzen), alles Markierte in der Nähe geht mit hoch.
- **Splittermünze:** aus der Hand geschnippte Münze, die zur Splitterwolke wird.
- **Meisterschaft – Zeitschleife:** Hand hoch, Funkenlinie markiert ein Wesen als Anker; stirbst du oder drückst nochmal, springt alles 10 s zurück und alle Markierten explodieren.
- **Schriftrollen (Loot):** Bombenregen (Hand hoch), Zwillingslunte (30 s brennen deine Hände nur als Partikel: +1 Hauptbombe, jede Zündung hallt als Funkenbogen zum nächsten Gegner nach).
- **Geheimnisse (6, je anders freigeschaltet):** Stille Zündung (Tat: 3 Gegner mit einer Zündung töten → lautlos, nur ein Blitz, mehr Schaden), Creeper-Flüsterer (Tat: markierten Creeper zünden → Creeper ignorieren dich, angefasste Creeper laufen zu deinen Feinden), Pulverherz (Fund: Item in Schatztruhen, essen → deine Großbombe heilt dich), Totenuhr (Boss mit einer Bombe töten → Zeitschleife 20 s, zwei Anker), Glutnacht (Ort: im Nether 10 s volle Hitze halten → Hitze fällt nie unter 30, Explosionen zünden Gegner an), Lebende Lunte (Tat: 60 s eine Kontaktbombe an dir selbst tragen → wer dich schlägt, explodiert).
- **Passive (8):** Schwarzpulver (+50 Pulver), Kurze Lunte, Explosionsfest, Glut (Hitze ×2), Zweite Ladung (2 Erste Bomben), Unsichtbare Blasen, Splittermantel, Sprengmeister (+25 %).
- PvP wie die anderen Pfade: Spieler halber Schaden.
