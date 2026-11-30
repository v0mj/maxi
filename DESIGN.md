# Maxi – Design (v3, Neustart 2026-11-29)

Fabric 1.21.1, eigenständig, multiplayer-sicher (Server entscheidet alles). Mod-ID `maxi`.

## Pfade & Fortschritt
- **Grimoire** (craftbar): Rechtsklick → Pfad wählen (Erde / Blut / Nekromantie). Wird verbraucht.
- Zweites Grimoire = zweiter Pfad → **Hybrid**, keine Meisterschaft möglich (Warnung). Schon gemeistert → gesperrt.
- **Spiegel des Vergessens** (sehr selten): setzt Pfade, Skillpunkte, Leiste zurück. Zweites Herz + gelernte Schriftrollen bleiben.
- Pfad-XP durch Zaubern und Kills mit Zaubern; jedes Level = 1 Skillpunkt für diesen Pfad.
- **Skilltree** per Taste `K`: 8 Skills + Passive + Meisterschaft (nur wer genau 1 Pfad hat).
- **Geheime Schriftrollen** (2 pro Pfad, pfadgebunden): Loot in Vanilla-Strukturen + Boss-Drops.

## Zaubern
- Eigene **5er-Skill-Leiste** rechts neben der Hotbar, im Skilltree belegbar.
- `R` schaltet Skill-Modus an/aus. Im Skill-Modus: `1–5` wählt Slot, Rechtsklick wirkt.
- Hybrid: Skills beider Pfade frei mischbar. HUD zeigt die Ressourcen der eigenen Pfade.
- PvP: Magie trifft Spieler immer.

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

## Blut – Vampir-Lord mit Blutsichel (v0.12, Neubau 2026-11-30)
Ersetzt den alten Blut-Pfad komplett, kein alter Skill-Code wird übernommen. Ressource bleibt „Blut“ (Vorrat im HUD, fehlt Blut, zahlt man mit HP; Zweites Herz bleibt). Untote/Golems bluten nicht.
Stil: edel und unheimlich. Tiefrotes Blut mit hellrotem Glühen (Veil-Bloom), Fledermäuse und Blutnebel als Partikel, eigene PAL-Posen.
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

## Bosse (keine eigenen Strukturen)
Ritual (schwer, Boss stärker, besserer Loot) oder seltener Welt-Spawn.
- **Steinkoloss** (Erde) – Ritual: Erdherz auf Magnetit, Ring aus 8 bemoostem Bruchstein, unter Y 0
- **Blutfürstin** (Blut) – Ritual: Blutkelch auf weinendem Obsidian, Ring aus 8 Redstoneblöcken, nachts, kostet HP
- **Knochenkönig** (Nekro) – Ritual: Totenglocke auf Seelenerde, Ring aus 8 Knochenblöcken, im Nether
- **Der Urgrund** (Endboss) – Ritual: Urstein (aus 3 Boss-Trophäen) auf Netheritblock, Ring aus 8 weinendem Obsidian, im End. Nur Ritual.

## Look
Cineastisch leuchtend: additive Glow-Partikel, helle Kerne, Spuren; Ganzkörper-Zauberposen (3rd Person).

## Wasser – Wasser aus der Umgebung (v3.1)
Wasserziehen holt echte Wasserquellen (heilen zurück), Regen oder einen Wassereimer. Vorrat schwebt als Wasserkugeln hinter dir.
Skills: Wasserziehen, Wassergeschoss, Wasserpeitsche (halten), Welle, Wasserblase, Heilquelle, Strudel (halten), Springflut.
Meisterschaft: Tsunami · Schriftrollen: Frostgriff, Dampfstoß (Schiffswracks, Ozeanruinen)

## Leben (früher Natur) – Druide (v0.9, Neubau 2026-11-30; seit 0.11.1 heißt der Pfad „Leben“, interne ID bleibt `nature`)
Ersetzt den alten Natur-Pfad komplett, kein alter Code wird übernommen. Ressource bleibt „Saft“.
Stil: uralt und mächtig, guter Heiler. Holz, Moos, Blätter (Vanilla-Texturen auf Blockbench-Modellen) mit grün-goldenem Glühen (Veil-Bloom), Blütenblätter und Sporen als Quasar-Partikel, eigene PAL-Posen.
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
Technik: Hammer und Effekt-Modelle in Blockbench (GeckoLib), Spieler-Posen über PAL (`player_animations/`, eine Animation pro Skill-ID), Bloom, Punktlichter und Quasar-Partikel über Veil, Sounds aus Vanilla.
- **Lichthammer (Linksklick):** beschworenes Item, 3er-Kombo: über Kopf, seitlich, Bodenschlag (der dritte mit kleiner Schockwelle).
- **Hammersprung:** hoch springen, mit Schockwelle und goldenen Bodenrissen landen.
- **Weihe:** Hammer in den Boden, Runenkreis; heilt Verbündete, brennt Gegner (Untote doppelt).
- **Hammerwurf:** rotierender Hammer fliegt hin und kommt zurück, trifft auf beiden Wegen.
- **Urteil:** kurze Warnung am Boden, dann schlägt eine Lichtsäule vom Himmel ein.
- **Bastion:** Lichtkuppel schützt Verbündete (Schaden abfangen), stößt am Ende alles weg.
- **Meisterschaft – Avatar des Lichts:** Lichtflügel, riesiger Hammer, jeder Treffer ruft ein kleines Urteil.
- **Skilltree:** die 5 Zauber, Meisterschaft, einige Passive (z. B. Kombo heilt, Urteil trifft zweimal) und 2 geheime Schriftrollen: **Engelssturz** (auf Lichtflügeln hoch, als Komet auf das Ziel) und **Heiliger Schild** (Turmschild aus Licht, wirft 6 s lang Geschosse von vorn zurück).
Dev: `/maxi demo light`, Filmkamera `cine orbit|side|front|off` über `run/maxi_dev.txt`.

## Knochen – Herrscher der Gebeine (v0.19, Neubau 2026-11-30)
Ressource **Knochenessenz** (100, +50 +50): lädt langsam (1,5/s), vor allem aber aus dem Kampf: Speer-Treffer +4 (max. 3 Ziele), Zauber-Treffer +2, Kill +8, zerbrochener Knochen (Kerker, Panzerplatte, Wächter) +5.
Stil: elfenbeinweißer Knochen mit schwarzen Rissen, blasses Leuchten, Karmesin in den Rissen (Veil-Bloom). Alles wächst aus dem Boden (Bodenbrocken als Partikel), zerspringt in Splitter. Modelle: `tools/gen_bone_models.js` → `blockbench/bone_*.bbmodel`, Materialien per Bone-Präfix (`bone*`, `dark*`, `glow*`, `red*`).
- **Rückgratspeer (Linksklick):** beschworen, 3er-Kombo: Stoß (weit, schmal), Rückhandschwung (breit), Ausfallstoß (ein Pfahl spießt das erste Opfer auf). Kein Trefferstopp, kein Wackeln. Clips `glaive_0..2` (`tools/gen_glaive_anim.js`).
- **Knochenpfahl:** Riss glüht unter dem Ziel, dann bricht ein gewaltiger Pfahl hervor (Kerker-Ziele: ×1,5, Kerker zerbricht).
- **Splittersturm:** 8 Splitter kreisen, dann feuern sie nacheinander zielsuchend.
- **Gebeinkerker:** Rippen schließen sich über dem Ziel, es ist festgehalten; beim Zerbrechen Splitterschaden.
- **Knochenpanzer:** Resistenz II, 4 Platten; jeder Treffer bricht eine ab, die zurückschlägt und Essenz gibt.
- **Pfahlreihe:** wachsende Pfähle in einer Linie, stoppt an Wänden.
- **Passive:** Tiefes Mark I/II, Lebendes Mark (Regen ×2), Markhunger (Speer-Essenz ×2), Morsche Knochen (Speertreffer → +30 % Zauberschaden 4 s), Splitterbruch (Pfähle zerspringen in 3 Suchsplitter), Knochenmacht (+25 %).
- **Meisterschaft – Aufstieg des Knochenherrschers:** 15 s Knochenkörper, schwebende Krone, Dornenmantel, Schwingen, zwei Knochenringe; Speer wächst und hebt bei jedem Treffer Pfähle, alle Zauber verstärkt, Essenz ×3, alle 1,5 s Knochenkronen unter dem nächsten Gegner.
- **Schriftrollen:** **Knochenschwingen** (Gleiten, Schleichen = Sturzflug mit Pfahlkranz), **Knochenwächter** (Wirbelsäule mit Schädel, schießt 20 s Splitter).
Dev: `/maxi demo show bone_<skill>`, `/maxi demo show bone_m1`.
