"""Writes assets/maxi/sounds.json: every Maxi sound event is a weighted pool of vanilla sounds at tuned pitches.
No audio files: only vanilla sound ids. The names are checked against the vanilla asset index when it is on this machine.
Layering on top (several events at once, delayed tails) lives in com.maxi.fx.Sfx.
Edit the table below and rerun: python tools/gen_sounds.py"""
import json, os, sys

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'maxi', 'sounds.json')

# vanilla sound files, from the asset index Gradle already downloaded
INDEX = os.path.expanduser('~/.gradle/caches/fabric-loom/assets/indexes/1.21.1-17.json')
FILES = None
if os.path.exists(INDEX):
    with open(INDEX, encoding='utf-8') as f:
        FILES = {k[len('minecraft/sounds/'):-4] for k in json.load(f)['objects'] if k.startswith('minecraft/sounds/') and k.endswith('.ogg')}


def variants(base):
    """base1, base2, ... as far as they exist; the bare name when it has no numbered files."""
    if FILES is None:
        raise SystemExit('vanilla asset index not found: ' + INDEX)
    out, i = [], 1
    while base + str(i) in FILES:
        out.append(base + str(i))
        i += 1
    if not out and base in FILES:
        out.append(base)
    if not out:
        raise SystemExit('no such vanilla sound: ' + base)
    return out


EVENTS = {}


def add(event, base, pitch, vol=1.0, weight=1, only=None):
    """All variants of one vanilla sound, pitches cycling through the list. only: keep just these numbers (1-based)."""
    pitches = pitch if isinstance(pitch, (list, tuple)) else [pitch]
    names = variants(base)
    if only: names = [n for i, n in enumerate(names, 1) if i in only]
    for i, name in enumerate(names):
        p = max(0.5, min(2.0, pitches[i % len(pitches)]))
        e = {'name': 'minecraft:' + name, 'volume': round(vol, 3), 'pitch': round(p, 3)}
        if weight != 1: e['weight'] = weight
        EVENTS.setdefault(event, []).append(e)


# ---- Bone path ------------------------------------------------------------------------------------------------
# ground tearing open: heavy rock, low
add('bone.erupt', 'block/deepslate/break', [0.55, 0.6, 0.5], 1.0, 3)
add('bone.erupt', 'block/basalt/break', [0.6, 0.55], 1.0, 2)
add('bone.erupt', 'dig/stone', [0.5, 0.55, 0.5], 0.9, 2)
add('bone.erupt', 'block/tuff/break', 0.5, 0.9, 1)
add('bone.erupt', 'block/pointed_dripstone/land', 0.6, 0.8, 1)
# bone cracking apart: dry snaps
add('bone.crack', 'block/bone_block/break', [0.8, 0.75, 0.85, 0.7, 0.8], 1.0, 3)
add('bone.crack', 'block/bone_block/step', [1.0, 0.9], 0.8, 1)
add('bone.crack', 'dig/gravel', 1.3, 0.5, 1)
add('bone.crack', 'random/bowhit', 1.5, 0.45, 1)
# runes waking: low glassy hum with a click
add('bone.rune', 'block/amethyst/resonate', [0.6, 0.55, 0.6, 0.5], 0.7, 3)
add('bone.rune', 'block/amethyst/shimmer', 0.8, 0.35, 1)
add('bone.rune', 'block/sculk_sensor/sculk_clicking', 0.7, 0.35, 1)
# something called out of the bone: low call, a rattle behind it
add('bone.summon', 'block/trial_spawner/detect_player', [0.55, 0.5, 0.6], 1.0, 3)
add('bone.summon', 'block/trial_spawner/ominous_activate', 0.9, 0.45, 1)
add('bone.summon', 'mob/wither_skeleton/idle', 0.6, 0.5, 1)
add('bone.summon', 'mob/skeleton/say', 0.6, 0.5, 1)

# ---- Life path ------------------------------------------------------------------------------------------------
# something big pushing out of the ground: soil, roots, wood
add('life.grow', 'block/rooted_dirt/break', [0.55, 0.6, 0.5, 0.6], 1.0, 3)
add('life.grow', 'dig/wood', [0.5, 0.55], 1.0, 2)
add('life.grow', 'block/hanging_roots/break', [0.6, 0.65, 0.55], 1.0, 2)
add('life.grow', 'block/roots/break', 0.55, 0.9, 1)
add('life.grow', 'block/mangrove_roots/break', 0.55, 0.9, 1)
add('life.grow', 'block/moss/break', 0.6, 0.8, 1)
add('life.grow', 'dig/grass', 0.5, 0.8, 1)
# blossoms unfurling: bright leaves, a hint of shimmer
add('life.bloom', 'block/cherry_leaves/break', [1.4, 1.5, 1.35, 1.45], 0.9, 3)
add('life.bloom', 'block/azalea_leaves/break', [1.5, 1.6, 1.45], 0.8, 2)
add('life.bloom', 'block/spore_blossom/break', 1.5, 0.7, 1)
add('life.bloom', 'block/cherry_leaves/step', 1.5, 0.6, 1)
add('life.bloom', 'block/vine/break', 1.6, 0.5, 1)
add('life.bloom', 'block/amethyst/resonate', 2.0, 0.18, 1)
# a heal landing: berries, soft leaves, a thin chime
add('life.heal', 'item/sweet_berries/pick_from_bush', [1.25, 1.15], 0.8, 2)
add('life.heal', 'block/azalea_leaves/step', [1.2, 1.3], 0.6, 2)
add('life.heal', 'block/cherry_leaves/step', 1.3, 0.6, 1)
add('life.heal', 'block/moss/step', 1.3, 0.45, 1)
add('life.heal', 'random/orb', 1.7, 0.2, 1)
add('life.heal', 'block/amethyst/resonate', 1.9, 0.22, 1)
# thorns and wood cracking
add('life.snap', 'dig/wood', [0.8, 0.75], 1.0, 2)
add('life.snap', 'block/bamboo/place', [0.8, 0.85, 0.75], 1.0, 2)
add('life.snap', 'block/sweet_berry_bush/break', [0.8, 0.85, 0.75], 1.0, 2)
add('life.snap', 'block/bamboo_wood/break', 0.9, 0.8, 1)
add('life.snap', 'mob/zombie/woodbreak', 1.4, 0.45, 1)

# ---- Wind path ------------------------------------------------------------------------------------------------
# short burst of air
add('wind.gust', 'mob/breeze/wind_burst', [1.15, 1.25, 1.05], 0.9, 3)
add('wind.gust', 'entity/wind_charge/wind_burst', [1.35, 1.3], 0.7, 2)
add('wind.gust', 'mob/breeze/slide', [1.3, 1.4], 0.8, 2)
add('wind.gust', 'mob/breeze/shoot', 1.2, 0.6, 1)
add('wind.gust', 'mob/breeze/jump', 1.4, 0.55, 1)
# fast swish
add('wind.whoosh', 'item/trident/riptide', [1.55, 1.6, 1.5], 0.7, 3)
add('wind.whoosh', 'entity/player/attack/sweep', [1.25, 1.3, 1.2], 0.7, 2)
add('wind.whoosh', 'mob/phantom/swoop', 1.7, 0.45, 1)
add('wind.whoosh', 'item/mace/smash_air', 1.7, 0.45, 1)
add('wind.whoosh', 'mob/breeze/slide', 1.8, 0.5, 1)
# the tornado's howl: low breeze, a drawn-in breath under it
add('wind.howl', 'mob/breeze/idle_air', [0.6, 0.65, 0.6, 0.55], 1.0, 3)
add('wind.howl', 'mob/breeze/whirl', [0.7, 0.6], 0.9, 2)
add('wind.howl', 'mob/breeze/inhale', 0.65, 0.8, 1)
add('wind.howl', 'mob/phantom/idle', 0.5, 0.4, 1)
# air pulled out of a throat
add('wind.choke', 'entity/player/hurt/drown', [0.9, 0.85, 0.9, 0.8], 0.8, 3)
add('wind.choke', 'block/bubble_column/bubble', [0.6, 0.55], 0.35, 1)
add('wind.choke', 'mob/breeze/inhale', 1.3, 0.4, 1)
# pressure blast: dull blast, wind burst, a crack on top
add('wind.boom', 'random/explode', [0.75, 0.7, 0.8], 0.55, 2)
add('wind.boom', 'mob/breeze/wind_burst', [0.6, 0.55, 0.65], 1.0, 2)
add('wind.boom', 'entity/wind_charge/wind_burst', 0.5, 1.0, 1)
add('wind.boom', 'item/mace/smash_ground', 0.8, 0.5, 1)
add('wind.boom', 'mob/warden/sonic_boom', 1.3, 0.35, 1)
# a secret awakens: bell, charge, glassy shimmer
add('wind.secret', 'block/bell/resonate', [1.0, 1.2], 0.8, 2)
add('wind.secret', 'mob/breeze/charge', [1.5, 1.6, 1.45], 0.8, 2)
add('wind.secret', 'block/amethyst/resonate', [1.6, 1.8], 0.5, 1)
add('wind.secret', 'block/enchantment_table/enchant', 1.5, 0.5, 1)
add('wind.secret', 'block/beacon/activate', 1.6, 0.4, 1)
# far thunder, three pitches per file
for p in (1.2, 1.0, 1.4):
    add('wind.thunder', 'ambient/weather/thunder', p, 0.6, 2 if p == 1.2 else 1)
add('wind.thunder', 'item/trident/thunder', 1.15, 0.45, 1)

# ---- Zuendung (bomb path, the Fate id) -----------------------------------------------------------------------
# a primed mark: a high bell tick and a click
add('bomb.mark', 'note/bell', [1.8, 1.9], 0.6, 2)
add('bomb.mark', 'random/click', [1.6, 1.7], 0.5, 1)
# the Grossbombe charge is ready: a short fuse hiss
add('bomb.fuse', 'random/fuse', [1.1, 1.2], 0.8, 3)
add('bomb.fuse', 'fire/fire', 1.4, 0.6, 1)
# a small bomb pops: a high explosion and a firework crack
add('bomb.small', 'random/explode', [1.4, 1.45, 1.35, 1.5], 0.9, 3)
add('bomb.small', 'fireworks/blast', [1.0, 1.1], 0.8, 1)
add('bomb.small', 'fireworks/blast_far', 1.2, 0.7, 1)
# the Grossbombe: a low explosion, far thunder, a far large firework
add('bomb.big', 'random/explode', [0.7, 0.65, 0.75, 0.7], 1.0, 3)
add('bomb.big', 'ambient/weather/thunder', [0.9, 1.0, 0.95], 0.6, 1)
add('bomb.big', 'fireworks/largeblast_far', 0.7, 0.8, 1)
# the seeking bomb's skitter
add('bomb.seeker', 'mob/silverfish/step', [1.3, 1.4, 1.2, 1.5], 0.5, 3)
add('bomb.seeker', 'note/hat', [1.6, 1.8], 0.35, 1)
# a bubble bomb
add('bomb.bubble', 'block/bubble_column/bubble', [1.3, 1.4, 1.2], 0.7, 3)
add('bomb.bubble', 'random/splash', 1.7, 0.4, 1)
# the brass coin
add('bomb.coin', 'block/chain/step', [1.7, 1.8, 1.6, 1.9, 1.7, 1.8], 0.7, 3)
add('bomb.coin', 'random/pop', [1.4, 1.5], 0.5, 1)
# the time loop: a beacon going out, low, and an anchor charging
add('bomb.loop', 'block/beacon/deactivate', [0.6, 0.65], 0.9, 2)
add('bomb.loop', 'block/respawn_anchor/charge', [0.8, 0.9, 0.85], 0.7, 1)
# a hidden secret awakens
add('bomb.secret', 'block/bell/resonate', [1.0, 0.9], 0.8, 2)
add('bomb.secret', 'random/fuse', 0.6, 0.6, 1)

out = {ev: {'subtitle': 'subtitles.maxi.' + ev, 'sounds': sounds} for ev, sounds in EVENTS.items()}
with open(OUT, 'w', encoding='utf-8') as f:
    json.dump(out, f, indent=2)
    f.write('\n')
print(len(out), 'events,', sum(len(v['sounds']) for v in out.values()), 'sounds')
