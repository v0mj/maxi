# Maxi – Design (v3, Neustart 2026-11-29)

Fabric 1.21.1, eigenständig, multiplayer-sicher (Server entscheidet alles). Mod-ID `maxi`.

## Pfade & Fortschritt
- **Grimoires** (0.27.0, wie Teufelsfrüchte): jeder Pfad hat sein eigenes Grimoire (`grimoire_<pfad>`, eigenes handgezeichnetes Icon, `tools/grimoire_icons_art.js`). Rechtsklick halten (2 s, Lese-Pose, Glyphen) → genau dieser Pfad erwacht, das Buch wird verbraucht. Keine Pfadwahl mehr.
  - Seltenheit: Gewöhnlich (Erde, Wasser, Leben), Ungewöhnlich (Blut, Licht, Knochen), Selten (Nekromantie, Verfall, Illusion), Legendär (Zeit).
  - Fundorte: Truhen passender Strukturen (`LootInjector`), Bosse (Koloss → Erde, Gräfin → Blut, Knochenkönig → Knochen/Nekro, je 35 %, mit Ritual 70 %; Urgrund immer Zeit/Verfall/Nekro). Illusion: Waldanwesen, Antike Städte, unheilvolle Trial-Chamber-Belohnungen.
  - **Unbeschriebenes Grimoire** (`maxi:grimoire`, craftbar, auch in Dungeons): lesen (1,5 s) → wird zu einem zufälligen Grimoire eines Pfades, den man noch nicht hat (Gewicht nach Seltenheit: 22/9/3/1). Das neue Buch kann man behalten, tauschen oder lesen. Alte Universal-Grimoires werden so zu unbeschriebenen.
  - Fund: beim ersten Mal im Inventar Klang + Glyphen; ab Selten Titel auf dem Bildschirm und Nachricht an den ganzen Server.
- Zweites Grimoire = zweiter Pfad → **Hybrid**, keine Meisterschaft möglich (Tooltip warnt). Zwei Pfade oder schon gemeistert → das Buch lässt sich nicht lesen.
- **Spiegel des Vergessens** (sehr selten): setzt Pfade, Skillpunkte, Leiste zurück. Zweites Herz + gelernte Schriftrollen bleiben.
- Pfad-XP durch Zaubern und Kills mit Zaubern; jedes Level = 1 Skillpunkt für diesen Pfad.
- **Skilltree** per Taste `K`: 8 Skills + Passive + Meisterschaft (nur wer genau 1 Pfad hat).
- **Geheime Schriftrollen** (2 pro Pfad, pfadgebunden): Loot in Vanilla-Strukturen + Boss-Drops.

## Zaubern
- Eigene **5er-Skill-Leiste** rechts neben der Hotbar, im Skilltree belegbar.
- `R` schaltet Skill-Modus an/aus. Im Skill-Modus: `1–5` wählt Slot, Rechtsklick wirkt.
- Hybrid: Skills beider Pfade frei mischbar. HUD zeigt die Ressourcen der eigenen Pfade.
- PvP: Magie trifft Spieler immer.
- **Admin-Befehle mit Zielen** (OP): `/maxi path|xp|points|unlock|unlockall|fill|heart|reset … [spieler]` (Selektoren wie `@a` gehen), `/maxi cast <skill> <ziele> [wirker] [sekunden]` (der Wirker dreht sich zu jedem Ziel und zaubert kostenlos; gehaltene Skills so lange), `/maxi decay <ziele> <0..100>`. `/maxi` ohne Argument listet alles.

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
Stil: uralt und mächtig, guter Heiler. Holz, Moos, Blätter (Vanilla-Texturen auf Blockbench-Modellen) mit grün-goldenem Glühen (Veil-Bloom), Blütenblätter und Sporen als Quasar-Partikel, eigene Posen auf dem Spieler-Rig.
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

## Knochen – Herrscher der Gebeine (v0.20, Vanilla-Stil)
Ressource **Knochenessenz** (100, +50 +50): lädt langsam (1,5/s), vor allem aus dem Kampf: Speertreffer +4, Zaubertreffer +2, Kill +8, zerbrochener Knochen +5.
Stil: Vanilla. Alle Modelle klotzig aus Knochenblock-Textur (Seite, oben die Ringe), kein Glühen, keine Lichter, nur Vanilla-Partikel und -Sounds. Kein Zubehör am Spieler. Modelle `tools/gen_bone_models.js` (Bone-Präfixe `bone`/`end`), Icons `tools/bone_icons_art.js`.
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

## Verfall – der Verfall selbst (seit 0.26.0, ersetzt Schatten)
Farbe kränkliches Grün (0x8DB83A). Ressource **Entropie** (`entropy`): kommt langsam von selbst, aus jedem Verfall, den du auf Gegner legst, und aus verrottenden Toten. Alte Schatten-Spielstände: Pfad, Level und Punkte gehen auf Verfall über, die Punkte der Schatten-Skills kommen zurück.
- **Verfall** (Kern, `paths/decay/Decay`): jede Kreatur trägt 0..100 Verfall. Stufen: Befall (10), Verwesung (35), Zersetzung (60), Endverfall (85). Verlangsamt mit der Stärke (höchstens `decay_max_slow`, nie ganz fest), schadet jede Sekunde mehr je Stufe, im Endverfall nimmt das Ziel 20 % mehr Schaden; schwindet, wenn nichts nachkommt; im Endverfall höchstens 6 s, dann fällt es zurück. Spieler (PvP) nehmen ihn halb, nehmen nur halben Verfall-Schaden (`decay_player_damage_multiplier`), werden höchstens um 30 % verlangsamt und schütteln ihn doppelt so schnell ab (`decay_player_fade_multiplier`). Balance 0.26.1 (gemessen, voller Baum): 4 s Fleischverfall tötet einen Zombie; ein ungerüsteter Spieler behält ~4 Leben, wer in der Aura stehen bleibt, stirbt.
- **Sichtbar am lebenden Körper:** Spieler, Zombies und Husks werden echt ausgehöhlt (Hautstücke fehlen, darunter Muskel, Rippen, Knochen, Schädel, Gehirn als Geometrie), wie weit, richtet sich nach dem Leben, das ihnen fehlt (je ¼ Leben eine Stufe, beim Tod ganz). Wird es eine Stufe schlimmer, lösen sich die Brocken, zittern, fallen und zerbröseln. Andere Mobs tragen Fäulnis-Texturen in vier Stufen, ebenfalls nach Leben.
- **Der verfallende Körper** (passiv, eigener Look): mit dem Pfadlevel verwest der eigene Körper (Stufe 1 ab Level 1, 2 ab 6, 3 ab 12, 4 ab 20: offene Brust mit Rippen, Kiefer bis auf die Zähne, Knochenhand, offener Schädel mit Gehirn). Nie ein Nachteil. Zurückgesetzt mit dem Pfad.
- Skills: `decay_flesh` **Fleischverfall** (HALTEN: Strom aus Fäulnis von der Hand zum Ziel, Verfall steigt immer schneller, Ziel zappelt (Spieler), lässt man nach 2,5 s los, ein letzter Ausbruch; bricht ab bei Tod, Reichweite, Sicht), `decay_ground` **Faulender Boden**, `decay_decompose` **Zersetzung** (verbraucht den Verfall des Ziels als Schaden), `decay_roots` **Verdorbene Wurzeln** (halten fest), `decay_plague` **Seuchenwolke** (zieht vorwärts), `decay_wave` **Entropiewelle**, `decay_grasp` **Welker Griff** (zwei riesige Knochenhände zerquetschen), `decay_collapse` **Zusammenbruch** (alle weit Verrotteten platzen, Fäulnis springt über), `decay_transform` **Verwesungsgestalt** (12 s: schneller, billiger, grüne Augen).
- Meisterschaft `decay_final` **Der Letzte Verfall**: 2 s Zerfall des Körpers, dann 15 s Seuchenring um dich, alles in der Nähe verrottet von selbst, alle Fähigkeiten stärker (doppelter Verfall, mehr Schaden, größere Wurzeln, Ausbreitung beim Tod).
- Passive: Tiefe Entropie, **Aura des Verfalls** und **Große Aura** (eng am Körper: grüne und schwarze Schwaden, Gegner nahebei verrotten, Pflanzen welken nur sichtbar), Verdorbene Erneuerung, Ansteckung, Beschleunigte Zersetzung, Langer Verfall, Verfallsresistenz, Tödliche Fäulnis, Vollendete Gestalt. Zwei Äste (Ausbreiten links, Ernten rechts), nicht alles nötig.
Dev: `/maxi demo show decay_<skill>`, `decay_stages` (fünf Gegner unter gleichem Verfall bei 100/80/55/30/8 % Leben), `decay_tier_<0..4>` (eigener Körper), `decay_flesh_pvp` (zwei Clients).

## Illusion – Unendliche Spiegelungen (seit 0.29.0, ersetzt Schall)
Kernidee: Die Gegner wissen nie, welche Version von dir die echte ist. Farben: Tief-Violett, Silber, Blass-Lavendel, dunkles Indigo, wenig Cyan (Pfadfarbe 0x9B7BF0). Bildsprache: Spiegel aus Glas mit feinen Silberrahmen, Splitter, Nachbilder, geometrische Ringe; Glas zerspringt. Kein Rauch, keine Partikelwolken, keine Teleport-Partikel. Alte Schall-Spielstände: Pfad, Level und Punkte gehen auf Illusion über, die Punkte der Schall-Skills kommen zurück.
Ressource **Trugbild** (`mirage`, 100): aus Täuschung – Gegner, die einen Klon angreifen oder sich auf ihn umlenken lassen, echte Treffer kurz nach einem Ortswechsel, abgelenkte Schläge, Treffer mit Illusionen. Jeder Gegner zahlt nur alle 5 s, pro Zauber höchstens 12. Dazu langsames Rinnsal und die Sammelhaltung.
- **Klone** (`paths/illusion/CloneEntity`): echte Entities auf dem Server (keine Fake-Spieler), mit Skin, Rüstung, Waffen und Namen des Besitzers; andere Spieler sehen sie wie den echten, der Besitzer halb durchsichtig mit Lavendel-Schimmer. Ein Treffer, und sie zerspringen. Mobs lassen sich auf sie umlenken. Sie richten nie selbst Schaden an: Der Server entscheidet jeden echten Treffer.
- Modelle `tools/gen_illusion_models.js` (`illusion_shards/fold/prison/crown/sigil`, Bone-Präfixe glass/frame/dark/hot/glint, Clips form/loop/end), Posen `tools/gen_illusion_poses.js` (`illusion.animation.json`), Icons `tools/illusion_icons_art.js`, Renderer `CloneRenderer` und `IllusionRenderer` (Glas durchscheinend, Glanz leuchtend).
- **Spiegeldoppel** (`illusion_doubles`): drei Doppelgänger aus Spiegelsplittern, ahmen deine Bewegungen verzögert nach, schlagen mit, lenken Gegner ab.
- **Phantomschritt** (`illusion_step`): Satz in Bewegungsrichtung, das Trugbild läuft an der alten Stelle weiter, ein Faltspiegel schließt sich dort und öffnet sich am Ziel.
- **Falscher Ansturm** (`illusion_assault`): Trugbilder stürmen aus allen Richtungen, nur ein Schlag ist echt (der Server wählt ihn).
- **Spiegelkerker** (`illusion_prison`): Ring aus schwebenden Spiegeln, falsche Gestalten wandern darin und täuschen Angriffe vor; drinnen langsam, kein Entkommen; am Ende Splitterhagel.
- **Verkehrte Wirklichkeit** (`illusion_misdirect`): markierter Gegner, falsches Ich neben dir; sein Schlag in 3 s trifft das Spiegelbild, du stehst woanders (einmal pro Zauber).
- **Meisterschaft – Unendliche Spiegelungen** (`illusion_infinite`, 15 s): schwebende Spiegelkrone, kreisende Splitter, leuchtende Augen, Nachbilder, zwei kreisende Doppelgänger; mehr und längere Klone, Phantomschritte in Folge, riesiger Ansturm, größerer Kerker, Täuschung gegen alle nahen Gegner.
- Passive: Vollkommene Nachbildung, Trügerische Gegenwart, Phantomschwung, Zersplitterte Wahrnehmung, Endlose Spiegelungen. Keine Schriftrollen.
Dev: `/maxi demo show illusion_<skill>`.
