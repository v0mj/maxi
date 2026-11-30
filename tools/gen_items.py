"""Hand-placed 16x16 pixel-art item textures for the maxi mod.

Every item is a 16x16 character grid (one string per row) plus a palette dict.
'.' is transparent. PNGs are written with PIL, no resizing, no antialiasing.

Run:  python tools/gen_items.py
"""
import os
from PIL import Image

OUT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..",
                                    "src", "main", "resources", "assets", "maxi", "textures", "item"))

ITEMS = {}


def item(name, pal, rows):
    ITEMS[name] = (pal, rows)


# ---------------------------------------------------------------- grimoire
item("grimoire", {
    "O": "#1a0a2c",
    "d": "#3a1862", "m": "#5a2d8f", "l": "#7a4ab4", "h": "#9d70d6",   # leather
    "y": "#fbe98a", "g": "#f0c040", "G": "#b07818",                    # gold
    "D": "#8a3fd0", "a": "#c06bff", "A": "#e8b8ff", "w": "#ffffff",    # amethyst
    "p": "#f0e6c8", "q": "#c9b98e",                                    # pages
}, [
    "................",
    ".OOOOOOOOOOOOOO.",
    ".OyghhhhhhhgGOO.",
    ".OgdhlllllllGpO.",
    ".OmdhlllDlllmqO.",
    ".OmdhllDaDllmpO.",
    ".OgdhlDaAaDlmqO.",
    ".OmdhDaAwAaDmpO.",
    ".OmdhDaAwAaDmqO.",
    ".OgdhlDaAaDlmpO.",
    ".OmdhllDaDllmqO.",
    ".OmdhlllDlllmpO.",
    ".OgdmmmmmmmmGqO.",
    ".OGgdddddddgGOO.",
    ".OOOOOOOOOOOOOO.",
    "................",
])

# --------------------------------------------------------- oblivion_mirror
item("oblivion_mirror", {
    "k": "#4a2c08",
    "y": "#fff0a0", "g": "#f0c040", "G": "#b8841c",                    # gold
    "c": "#e4f8ff", "b": "#a8dcf4", "n": "#6ea8d8", "w": "#ffffff",    # glass
    "s": "#f0f2f8", "S": "#b4bbcc",                                    # silver
}, [
    "................",
    ".......kkkkkk...",
    "......kyyyyyyk..",
    ".....kyccwbbbGk.",
    ".....kycwbbbbGk.",
    ".....kcwbbbbnGk.",
    ".....kwbbbbnnGk.",
    ".....kbbbbnnnGk.",
    ".....kbbbnnnnGk.",
    "......kGGGGGGk..",
    ".......kkkkkk...",
    ".....kygk.......",
    "....ksSk........",
    "...ksSSk........",
    "..kygk..........",
    ".kGGk...........",
])

# ------------------------------------------------------------ second_heart
item("second_heart", {
    "k": "#32050f",
    "d": "#5e0c1c", "m": "#8e1426", "r": "#b81e32", "l": "#dc4458", "h": "#ff9aa6",
    "n": "#20244e", "b": "#454e96", "B": "#7684cc",
    "a": "#c42a3c", "A": "#e8606e",
}, [
    "................",
    ".....kkk..kkk...",
    "....knbBk.kaAk..",
    "....knbBkkkaAk..",
    "..kkknbBkmkaAkk.",
    ".kmmkkkkmrmkkmmk",
    ".kmrmrdmrlrmrrmk",
    "kdmrlhrmrrlrmrrk",
    "kdmrhhlmrrrrmrdk",
    "kdmrllrmrrrmmrdk",
    ".kdmrrrmrrmrmdk.",
    ".kdmmrrmrmmmdk..",
    "..kdmmrrmmmdk...",
    "...kdddmmddk....",
    ".....kkdddk.....",
    ".......kk.......",
])

# ----------------------------------------------------------------- scrolls
# Horizontal rolled parchment tied with a ribbon, wax seal hanging below.
#  R/r/E = ribbon light/mid/dark, S/s/T = seal light/mid/dark, X = symbol.
SCROLL_BASE = [
    "................",
    "..kkkkkkkkkkk...",
    ".kncpppRrEpppk..",
    "wkncPPPRrEPPmkw.",
    "wkncPPPRrEPmmkw.",
    "wkncmmmRrEmmdkw.",
    ".kncmdmRrEddmk..",
    ".kncddkkkddddk..",
    "..kkkkSSskkkk...",
    "....kSSSssk.....",
    "....kSSSsTk.....",
    "....kSssTTk.....",
    ".....kssTk......",
    ".....rkkkr......",
    ".....E...E......",
    "................",
]

# 3x3 symbols, drawn at x6..8, y9..11.  X = symbol colour, '.' = seal body
SYMBOLS = {
    "magma":     [".X.", "X.X", "XXX"],   # volcano
    "gravity":   ["XXX", ".X.", ".X."],   # weight / anchor
    "geyser":    [".X.", ".X.", "XXX"],   # spout
    "heartsight": ["X.X", "XXX", ".X."],  # heart
    "soulstorm": [".XX", ".X.", "XX."],   # bolt
    "lichveil":  ["X.X", ".X.", "XXX"],   # skull
    "snowflake": [".X.", "XXX", ".X."],   # ice crystal
    "steam":     ["X.X", ".X.", "X.X"],   # rising wisps
    "honeycomb": [".X.", "X.X", ".X."],   # hex cell
    "clock":     ["XXX", "XYX", "XXX"],   # clock face + centre hand (Y)
    "hourglass": ["XXX", ".X.", "XXX"],   # hourglass
    "bloom":     [".X.", "XYX", ".X."],   # four petals + centre (Y)
}


def _scroll(name, pal, sym):
    rows = [list(r) for r in SCROLL_BASE]
    for dy, line in enumerate(SYMBOLS[sym]):
        for dx, ch in enumerate(line):
            if ch != ".":
                rows[9 + dy][6 + dx] = ch
    p = {"w": "#9a6a34", "k": "#5a4626", "p": "#fffdf0", "P": "#f4ecd0", "m": "#e0d2a4",
         "d": "#c0ac76", "c": "#a8945c", "n": "#7a6a42"}
    p.update(pal)
    item(name, p, ["".join(r) for r in rows])


_EARTH = {"R": "#f4d896", "r": "#e0b060", "E": "#a8742c"}
_BLOOD = {"R": "#ff7a8a", "r": "#d02a40", "E": "#7a0e1e"}
_NECRO = {"R": "#b8ffe0", "r": "#5cffb4", "E": "#1c9a68"}

_scroll("scroll_earth_magma", dict(_EARTH, S="#ffa040", s="#e8641c", T="#9a3408", X="#fff2a0"), "magma")
_scroll("scroll_earth_gravity", dict(_EARTH, S="#c8a0f4", s="#9058d8", T="#4a2488", X="#ffffff"), "gravity")
_scroll("scroll_blood_geyser", dict(_BLOOD, S="#ff5a6a", s="#d41c34", T="#7a0818", X="#ffd0d6"), "geyser")
_scroll("scroll_blood_heartsight", dict(_BLOOD, S="#b82244", s="#800e2a", T="#400414", X="#ff8aa0"), "heartsight")
_scroll("scroll_necro_soulstorm", dict(_NECRO, S="#b8ffe0", s="#5cffb4", T="#1c9a68", X="#0c4a34"), "soulstorm")
_scroll("scroll_necro_lichveil", dict(_NECRO, S="#3cb890", s="#1f7a62", T="#0e4236", X="#c8ffe8"), "lichveil")

_WATER = {"R": "#a8dcff", "r": "#3f76e4", "E": "#1d3e8a"}
_scroll("scroll_water_ice", dict(_WATER, S="#d8faff", s="#8ee8f8", T="#3aa8d0", X="#1a5a8a"), "snowflake")
_scroll("scroll_water_steam", dict(_WATER, S="#ffffff", s="#e0ecfa", T="#a8bcd8", X="#6a82b0"), "steam")

_NATURE = {"R": "#b8f07a", "r": "#6bd43a", "E": "#2a6a1a"}
_scroll("scroll_nature_bees", dict(_NATURE, S="#fff08a", s="#f5c020", T="#a87810", X="#3a2a08"), "honeycomb")
_scroll("scroll_nature_pollen", dict(_NATURE, S="#f2fbc0", s="#cfe880", T="#7a9a30", X="#e8609a", Y="#f5c020"), "bloom")

_TIME = {"R": "#d8faff", "r": "#7ae8ff", "E": "#2a8cb0"}
_scroll("scroll_time_accelerate", dict(_TIME, S="#fff0a0", s="#f2c040", T="#a8741a", X="#5a3a08", Y="#fff6c8"), "clock")
_scroll("scroll_time_dilation", dict(_TIME, S="#6a5cc8", s="#3a3480", T="#1e1a4a", X="#f0d898"), "hourglass")

_LIGHT = {"R": "#fffdf0", "r": "#ffe48a", "E": "#c9962a"}
_scroll("scroll_light_halo", dict(_LIGHT, S="#fff6c8", s="#ffd64a", T="#c9962a", X="#7a5a10"), "snowflake")
_scroll("scroll_light_veil", dict(_LIGHT, S="#e8faff", s="#b8e8ff", T="#6aa8d0", X="#2a5a80"), "honeycomb")

# ------------------------------------------------------------- earth_heart
item("earth_heart", {
    "k": "#18240e",
    "d": "#2e4018", "m": "#4e6e26", "l": "#7a9c38", "h": "#b8d860",
    "M": "#355a20", "b": "#8a6234",
    "z": "#303030", "S": "#b4b4b4", "s": "#8c8c8c", "t": "#6c6c6c", "u": "#4a4a4a",
}, [
    "................",
    "................",
    "...kkkk..kkkk...",
    "..khlllkklmmmk..",
    ".khhlllbllmmmdk.",
    ".khllbllllmmMdk.",
    ".kllMbllllmmmdk.",
    "..klllbllMmmdk..",
    ".zkdllblmmmddkz.",
    "zSsskdlbmmdksstz",
    "zSsstkdbmdkssstz",
    "zSssstkddkstsssz",
    "zStsssstttssstuz",
    ".zttsttutttuutz.",
    "..zzzzzzzzzzzz..",
    "................",
])

# ------------------------------------------------------------ blood_chalice
item("blood_chalice", {
    "k": "#42280a",
    "y": "#fff3a8", "g": "#f0c040", "G": "#b8841c",
    "R": "#d4182e", "r": "#8c0c1e", "f": "#ff7080",
}, [
    "................",
    "..kkkkkkkkkkkk..",
    ".kyyRRRfRRRRgGk.",
    ".kgrrRRRRRRrrGk.",
    ".kyyggggggggGGk.",
    "..kyggRfgggGGk..",
    "...kygggggGGk...",
    "....kyggggGk....",
    "......kyGk......",
    ".....kygGGk.....",
    "......kyGk......",
    "......kyGk......",
    "....kyggggGk....",
    "..kyggggggggGk..",
    "..kkkkkkkkkkkk..",
    "................",
])

# --------------------------------------------------------------- death_bell
item("death_bell", {
    "k": "#463c24",
    "B": "#f6f0d6", "b": "#dcd2ae", "o": "#b4a87e", "p": "#857a56",
    "d": "#135c42", "g": "#2fc88a", "G": "#5cffb4", "W": "#e0fff2",
}, [
    "................",
    "......kkkk......",
    ".....kBBbok.....",
    ".....kb..ok.....",
    ".....kBbbok.....",
    "....kBBbbbok....",
    "...kBBbbbbopk...",
    "..kBBbbbbbbopk..",
    "..kBbbbpbbbbopk.".replace("..kBbbbpbbbbopk.","..kBbbbbbbbopk.."),
    ".kBBbbbbbbbbopk.",
    ".kBbbbbbbbpoopk.",
    "kBBBBBBBBBBBbopk",
    "..kdgGGGGGGgdk..",
    "....g..dGWd..g..",
    ".......gGg......",
    "................",
])

# --------------------------------------------------------- primordial_stone
item("primordial_stone", {
    "k": "#0c0c12",
    "u": "#5e5e70", "t": "#464654", "s": "#34343f", "z": "#22222b",
    "A": "#ffb830", "F": "#fff0a0",
    "C": "#ff2848", "P": "#ffb0bc",
    "G": "#5cffb4", "g": "#168a5c", "W": "#e0fff4",
}, [
    "................",
    ".....kkkkkk.....",
    "...kuuutttssk...",
    "..kAuutttsssCk..",
    ".kuuAttttsssCzk.",
    ".kuttAtttssCzzk.",
    ".kutttAttsCszzk.",
    ".ktttttAsCszzzk.",
    ".kttttsFWPszzzk.",
    ".kttsssgGgzzzzk.",
    ".ktssssgGzzzzzk.",
    "..kssssGgzzzzk..",
    "...ksssGzzzzk...",
    "....kkkkkkkk....",
    "................",
    "................",
])

# --------------------------------------------------------------- stone_core
item("stone_core", {
    "k": "#2a2a2a",
    "h": "#b8b8b8", "l": "#9c9c9c", "m": "#828282", "d": "#646464", "e": "#464646",
    "a": "#b8601a", "O": "#ff8820", "A": "#ffb830", "F": "#fff0a0",
}, [
    "................",
    "....kkkkk.......",
    "..kkhhhhlllkk...",
    ".khhhhlllllmmkk.",
    ".khhhllllllmmmmk",
    "khhlllaOOalmmmdk",
    "khlleaOAAOammddk",
    "kllmeOAFFAOemddk",
    "klmmeOAFFAOmdddk",
    "kmmemaOAAOaedddk",
    "kmmmddaOOadddeek",
    ".kmmdddddeddeedk",
    "..kmddedddddddk.",
    "....keeeeeeeek..",
    ".....kkkkkkkk...",
    "................",
])

# --------------------------------------------------------------- blood_rose
item("blood_rose", {
    "k": "#26040a",
    "d": "#580a1a", "m": "#86102a", "r": "#b01a38", "l": "#d83c54", "h": "#f58090",
    "S": "#2a5a26", "T": "#58a048", "q": "#6a4a3a",
}, [
    "................",
    ".....kkkkkk.....",
    "..kkmrrlrrrmkk..",
    ".kmrrlhlrrrrmmk.",
    ".krrlhlddrrrrmk.",
    ".krlhlddrrmrrmk.",
    ".kmrrdrrmrrrmdk.",
    "..kmrrrmmrrmdk..",
    "....kdmmmmmdk...",
    ".....kSkTTkSk...",
    ".....qkSTk......",
    "......kSTk......",
    "......kSTkq.....",
    "......kSTk......",
    ".....qkSTk......",
    "......kkkk......",
])

# --------------------------------------------------------------- bone_crown
item("bone_crown", {
    "k": "#463c24",
    "B": "#f6f0d6", "b": "#dcd2ae", "o": "#b4a87e", "p": "#857a56",
    "d": "#0f5a3c", "g": "#2fc88a", "G": "#5cffb4", "W": "#e0fff2",
}, [
    ".......kk.......",
    "......kBbk......",
    "...kk.kBbk.kk...",
    "..kBbkkBbkkBbk..",
    ".kBBbkBBbokBbok.",
    ".kBBbkBBbokBbok.",
    ".kBbbkBbbokbbpk.",
    ".kBbbkBbbpkbbpk.",
    ".kkkkkkkkkkkkkk.",
    ".kBBBBBBBBBBbok.",
    ".kbWgbbWgbbWgok.",
    ".kbgdbbgdbbgdpk.",
    ".kbbooooooooppk.",
    ".kkkkkkkkkkkkkk.",
    "................",
    "................",
])


def build():
    os.makedirs(OUT, exist_ok=True)
    for name, (pal, rows) in ITEMS.items():
        assert len(rows) == 16, (name, "rows", len(rows))
        im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
        for y, row in enumerate(rows):
            assert len(row) == 16, (name, "row", y, len(row), row)
            for x, ch in enumerate(row):
                if ch == ".":
                    continue
                assert ch in pal, (name, "char", ch, "at", x, y)
                h = pal[ch].lstrip("#")
                im.putpixel((x, y), (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255))
        im.save(os.path.join(OUT, name + ".png"))
        print("wrote", name)


if __name__ == "__main__":
    build()
