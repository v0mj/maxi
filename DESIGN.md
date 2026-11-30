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

## Blut – Blutvorrat (HUD) oder eigene HP
Getroffene Gegner bluten; ihr Blut wird abgesaugt. Fehlt Blut, zahlt man mit HP. Untote/Golems bluten nicht.
**Zweites Herz** (sehr selten, nur im Skilltree sichtbar): 3× Blutvorrat.
1. **Aderlass** – Blutsichel, lässt bluten
2. **Blutsaugen** – zieht Blut aller blutenden Gegner in der Nähe zu dir
3. **Blutlanze** – schnelles durchschlagendes Geschoss
4. **Blutfessel** – fesselt das Ziel
5. **Hämorrhagie** – lässt alle Blutungen auf einmal platzen
6. **Blutschild** – Absorption aus Blut
7. **Blutrausch** – Tempo, Stärke, Lebensraub
8. **Blutnebel** – Sprint als Nebel durch Gegner
- Meisterschaft: **Fernbluten** · Schriftrollen: **Blutgeysir**, **Herzsicht**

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

## Natur – Saft aus Pflanzen (v3.2, ersetzt Magma)
Glut ziehen holt Lava, Magmablöcke, Netherrack (Nether) oder einen Lavaeimer. Vorrat schwebt als Glutkugeln hinter dir.
Skills: Glut ziehen, Magmageschoss, Lavastrahl (halten), Eruption, Magmarüstung, Lavabecken (echte Lava, temporär), Glutregen (halten), Vulkan.
Meisterschaft: Lavaflut · Schriftrollen: Obsidianhaut, Glutstern (Ruinierte Portale, Bastionen)
Noch keine eigenen Bosse für Wasser/Magma.

## Licht – Licht (lädt im Hellen schneller) (v0.6, Stil: Admiral aus Licht)
Gelbes Licht mit weißem Kern; Laser explodieren beim Einschlag. Sichtbar als weiche additive Strahlen, Flares, Ringe; Lichtschwert und Spiegel sind GeckoLib-Modelle.
Skills: Lichtfinger (Laser + Explosion), Blendlicht, Lichttritt (Lichtgeschwindigkeits-Tritt), Lichtregen (Lichtkugel-Salve), Spiegelsprung (Teleport als Licht), Lichtschwert (Bogenhieb), Morgenröte (Heilung), Lichtlaser (halten).
Meisterschaft: Lichtsturm · Schriftrollen: Heiligenschein, Lichtbrechung. Untote brennen.
Dev: `/maxi demo light`, Filmkamera `cine orbit|side|front|off` über `run/maxi_dev.txt`.
