"""Hand-drawn 16x16 skill icons for the maxi mod.

Every icon is a 12x12 character grid (one string per row, one char per pixel) that is placed
at offset (2,2) of a transparent 16x16 canvas. A 1px dark outline is added around the art
(any transparent pixel 4-adjacent to an opaque one), so the finished sprite uses at most 14x14.
Chars listed in an icon's `noout` string (glows, sparks, speed lines) do not get an outline.
No resizing, no antialiasing: pixels are written one by one with PIL.

Only the Earth, Blood (passives), Necromancy and Time icons still come from here; Light, Life, Bone and
Alchemy icons are drawn in Blockbench (tools/*_icons_art.js) and must not be overwritten.

Run:  python tools/gen_icons.py            (writes PNGs + contact sheet in %TEMP%)
"""
import os
import sys
from PIL import Image, ImageDraw, ImageFont

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, '..', 'src', 'main', 'resources', 'assets', 'maxi', 'textures', 'gui', 'skill')
SHEET = os.path.join(os.environ.get('TEMP', HERE), 'maxi_icons_sheet.png')

# ----------------------------------------------------------------------------------------
# Palettes. '.' is always transparent. Digits/letters are shade ramps (light -> dark).
# ----------------------------------------------------------------------------------------
EARTH = {
    'k': '#1E1610',                                           # outline
    '4': '#CFC4B0', '3': '#9A8E7E', '2': '#6E6258', '1': '#463D36',   # stone ramp
    'f': '#8A6840', 'e': '#5E4128', 'd': '#3A2818',           # dirt ramp
    'p': '#8DB846', 'n': '#5A8A32', 'm': '#35581F',           # moss ramp
    'h': '#FFEBB5', 'c': '#E8B866', 'b': '#C48A2C', 'a': '#8A5A1A',   # amber ramp
    'W': '#FFE680', 'O': '#FF9A2A', 'Y': '#D8541A', 'R': '#8A2A0A',   # fire / lava
    'T': '#E4D4FF', 'S': '#A880F0', 'Q': '#6C44B4', 'P': '#3C2268',   # arcane purple
    'g': '#FFD64A', 'x': '#C9962A', 'y': '#F2C040', 'z': '#FFF0A0',   # gold
    'w': '#8A6840', 'v': '#B8A484',                           # wood / sand
}
BLOOD = {
    'k': '#2A0409',
    '6': '#FFD6DB', '5': '#FF93A2', '4': '#FF2236', '3': '#C40A1E', '2': '#8A0010', '1': '#4A0010',
    'j': '#E6E9F0', 'i': '#AEB3C0', 'h': '#6E7380', 'g': '#3A3C48',    # steel
    'B': '#E8E4D2', 'b': '#A8A692',                                     # bone
    'z': '#FFF0A0', 'y': '#F2C040', 'x': '#A8741A',                     # gold
    'e': '#5A3A28', 'f': '#7C5438',                                     # leather
}
NECRO = {
    'k': '#0A0D11',
    '3': '#555964', '2': '#383B45', '1': '#1F2129',                     # dark greys
    'e': '#FFFFF4', 'd': '#E1E6D7', 'c': '#B4B9A6', 'b': '#80846F',     # bone ramp
    'v': '#D2FFEC', 'u': '#5CFFB4', 't': '#1FA88A', 's': '#0C4A44',     # soul ramp
    'z': '#FFF0A0', 'y': '#F2C040', 'x': '#A8741A',                     # gold
    'j': '#E6E9F0', 'i': '#AEB3C0', 'h': '#6E7380',                     # steel
    'F': '#86643C', 'E': '#5E4128', 'D': '#3A2818',                     # dirt / wood
    'q': '#5A4A8E', 'p': '#322A56', 'r': '#7E6EB4',                     # lich-veil violet
}
TIME = {
    'k': '#1E1608',                                                     # outline
    '4': '#FFF4C0', '3': '#E8D27A', '2': '#A8862A', '1': '#5A4210',     # brass ramp
    'c': '#F4ECD8', 'C': '#D2C6A4',                                     # clock-face cream
    'M': '#8C84E0', 'm': '#5E54B8', 'n': '#3A3480', 'N': '#1E1A4A',     # night blue-violet
    'U': '#D8FAFF', 'u': '#7AE8FF', 't': '#38AACC', 's': '#1A6A90',     # cyan glow
    'a': '#F0D898', 'b': '#E0C080', 'd': '#B08C48', 'e': '#7A5A28',     # sand
    'z': '#FFF0A0', 'g': '#FFD64A', 'y': '#F2C040', 'x': '#C9962A',     # gold
    'j': '#E6E9F0', 'i': '#AEB3C0', 'h': '#6E7380',                     # steel
    'w': '#E4F4FF', 'v': '#A8D0F0',                                     # glass
    'P': '#B8F07A', 'p': '#8DB846', 'l': '#5A8A32', 'o': '#35581F',     # sprout
    'F': '#C08A50', 'f': '#8A6840', 'r': '#5E4128', 'q': '#3A2818',     # leather / soil
    'G': '#2A7FA8', 'H': '#5CC8E8',                                     # afterimage ghosts
    'Z': '#BFF4FF', 'Y': '#FFE066',                                     # frost sparkle / speed arcs
}
OUTLINE_OVERRIDE = {}


def rgba(hexstr):
    h = hexstr.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


ICONS = {}      # id -> dict(path, rows, noout, ol, group)
ORDER = []


def icon(iid, path, rows, noout='', ol=None, tag=''):
    ICONS[iid] = dict(path=path, rows=rows, noout=noout, ol=ol, tag=tag)
    ORDER.append(iid)


# ======================================================================================
# EARTH
# ======================================================================================
icon('earth_grasp', EARTH, [
    "....4333....",
    "....3322....",
    "....3221....",
    "....2211.433",
    "433...c..322",
    "322......211",
    "211.........",
    "......b...c.",
    "pnpnnpnpnnpn",
    "fefeeebeefef",
    "eeedeebdeeee",
    "deddedddddde",
], noout='bc')

icon('earth_shot', EARTH, [
    "............",
    "............",
    "......4433..",
    "..c.44333322",
    ".bc.43333222",
    "bbc.43332221",
    ".bc.33322211",
    "..c.33222111",
    ".....222111.",
    "......2111..",
    "............",
    "............",
], noout='bc')

icon('earth_spike', EARTH, [
    ".....4......",
    ".....42.....",
    ".....32.....",
    ".4..432.....",
    ".43.332..4..",
    ".42.4321.42.",
    "432.3321.32.",
    "432132214321",
    "332133213321",
    "pnpnnpnpnnpn",
    "fefeeefefeee",
    "dedeedddeded",
])

icon('earth_barrage', EARTH, [
    "........433.",
    "..43....322.",
    "..32...c211.",
    ".c....b.....",
    ".........433",
    "....433..322",
    "....322.c211",
    "...c211b....",
    "..b.........",
    "........433.",
    "........322.",
    ".......c211.",
], noout='bc')

icon('earth_skin', EARTH, [
    "444444444443",
    "433331433332",
    "433331433332",
    "43333hc33332",
    "3111ba111112",
    "322221322221",
    "322221322221",
    ".3222132221.",
    "..32213221..",
    "...322221...",
    "....3221....",
    ".....22.....",
])

icon('earth_wall', EARTH, [
    "..p..n.p..n.",
    "443332443332",
    "332221332221",
    "111111111111",
    "332443332443",
    "221332221332",
    "111111111111",
    "443332443332",
    "332221332221",
    "111111111111",
    "fefeeefeefef",
    "deddedddddde",
])

icon('earth_leap', EARTH, [
    ".....hc.....",
    "....hccb....",
    "...hcccbb...",
    "..hccccbbb..",
    ".....cb.....",
    ".....cb.....",
    "...444444...",
    "...433332...",
    "...432322...",
    "...433321...",
    "..43333211..",
    "fefeeefefeee",
])

icon('earth_tremor', EARTH, [
    "...bbbbbb...",
    ".bbb....bbb.",
    ".b..cccc..b.",
    "b..cc..cc..b",
    "b.c..43..c.b",
    "...c.32.c...",
    "pnpnnpnpnnpn",
    "fefeeckeeefe",
    "eeeekcceeeee",
    "eeedkbcdeeed",
    "dedekbcddede",
    "deddkddddded",
], noout='bc')

icon('earth_meteor', EARTH, [
    "RY..........",
    "RYO...g.....",
    ".RYOO.......",
    "..RYOOO..g..",
    "...RYOWWO...",
    "..YRYOWWWO..",
    "...RYWW4332.",
    "....OW433221",
    "....W4333221",
    ".....3332211",
    ".....2332211",
    "......22111.",
], noout='g')

icon('earth_magma', EARTH, [
    "..g.....g...",
    "...O....W...",
    ".4333333332.",
    ".3221W22112.",
    ".322OWYO112.",
    ".32OW221212.",
    ".3YO2211O22.",
    ".3O22112WO2.",
    ".3221122O22.",
    ".3221122112.",
    ".3221122112.",
    ".2111111111.",
], noout='gOW')

icon('earth_gravity', EARTH, [
    ".TTSSSSSSQP.",
    "..SQQQQQQP..",
    "43.TSSSSQ.43",
    "32..SQQQP.32",
    "....TSSQ....",
    "....SQQP....",
    ".....TSQ....",
    ".....SQP....",
    "......SQ....",
    "......QP....",
    ".....SQP....",
    "......PP....",
])

icon('earth_p_stamina1', EARTH, [
    "......hhcc..",
    ".....hccbb..",
    "....hccbb...",
    "...hccbb....",
    "..hcccccbb..",
    "..hbbbccbb..",
    "......ccb...",
    ".....ccb....",
    "....ccb.....",
    "...ccb......",
    "..cbb.......",
    ".bb.........",
])

icon('earth_p_stamina2', EARTH, [
    "z....hhcc..z",
    "....hhccbb..",
    "...hhccbb...",
    "..hhccbb....",
    ".hhccccccbb.",
    ".hhbbbbccbb.",
    "......hccb..",
    ".....hccb...",
    "....hccb....",
    "...hccb.....",
    "..hcbb......",
    "z.bb.......z",
], noout='z')

icon('earth_p_regen', EARTH, [
    ".....hc.....",
    ".....hc.....",
    ".....cb.....",
    "..hcccccbb..",
    "..cbbbbbba..",
    ".....cb.....",
    ".....cb.....",
    ".....ba.....",
    ".4444444443.",
    ".4333333322.",
    ".pnpnnpnpnn.",
    ".fefeeefeef.",
])

icon('earth_p_orbit1', EARTH, [
    "............",
    ".....hc.....",
    "....acba....",
    "..a444433a..",
    ".a.433322.hc",
    "a..332222.cb",
    "a..332221..a",
    ".a.322211.a.",
    ".hc222111a..",
    ".cb.aaaa....",
    "............",
    "............",
], noout='a')

icon('earth_p_orbit2', EARTH, [
    "............",
    ".....hc.....",
    "....acba....",
    "..a444433a..",
    "hc.433322.hc",
    "cb.33hc22.cb",
    "a..332221..a",
    ".a.322211.a.",
    ".hc222111hc.",
    ".cb.aaaa.cb.",
    "............",
    "............",
], noout='a')

icon('earth_p_power', EARTH, [
    "............",
    ".4444444443.",
    ".4333333332.",
    ".43hc33cb22.",
    ".4333333222.",
    ".3222222221.",
    ".....fe.....",
    ".....fe.....",
    ".....ab.....",
    ".....fd.....",
    ".....ba.....",
    ".....ed.....",
])


# ======================================================================================
# BLOOD
# ======================================================================================

icon('blood_p_pool1', BLOOD, [
    "............",
    ".....yy.....",
    ".....yx.....",
    "...jiiiih...",
    "....j11h....",
    "....j11h....",
    "...j1111h...",
    "..j544444h..",
    "..j544433h..",
    "..j443332h..",
    "..j433221h..",
    "...hhhhhh...",
])

icon('blood_p_pool2', BLOOD, [
    "....yyyy....",
    "....yxxy....",
    "...yzyyxy...",
    "....j11h....",
    "...j1111h...",
    "..j111111h..",
    ".j54444444h.",
    ".j64444433h.",
    ".j54444333h.",
    ".j44433322h.",
    ".j43332221h.",
    "..hhhhhhhh..",
])

icon('blood_p_bleed', BLOOD, [
    "....55......",
    "....54....B.",
    "...5544..BBB",
    "...5443...B.",
    "..554433....",
    "..544433....",
    ".55444433...",
    ".54444333...",
    ".54444332...",
    ".44433322...",
    "..433222....",
    "...3222.....",
])

icon('blood_p_leech', BLOOD, [
    ".6555.4443..",
    "6555544443..",
    "6555544433..",
    "5555444332..",
    ".554444332..",
    "..5544332...",
    "..544322.5..",
    "...4432.544.",
    "....32.55443",
    ".......54433",
    ".......44332",
    "........332.",
])

icon('blood_p_power', BLOOD, [
    ".....65.....",
    ".....54.....",
    "....6544....",
    "....6544....",
    "....6543....",
    "....6543....",
    "....6532....",
    "..zyyyyyyx..",
    ".....ee.....",
    ".....fe.....",
    ".....ee.....",
    "....yyyy....",
])


# ======================================================================================
# NECROMANCY
# ======================================================================================
icon('necro_reap', NECRO, [
    "......333333",
    ".....3uuuu23",
    "....3uu...FE",
    "...3u....FE.",
    "...3....FE..",
    ".......FE...",
    "......FE....",
    ".....FE.....",
    "....FE......",
    "...FE.......",
    "..FE........",
    ".cFE........",
])

icon('necro_raise', NECRO, [
    "....u....u..",
    "............",
    ".....d......",
    "...d.d.d....",
    "...d.d.d.d..",
    "...c.c.c.c..",
    ".dccccccccc.",
    "..dccccccb..",
    "...cbbbbb...",
    "..FFEDEFEFE.",
    ".FEFEEEDEEFE",
    "EDEEDDEDDEDE",
], noout='u')

icon('necro_bolt', NECRO, [
    "s...........",
    "ts....u.....",
    ".tts........",
    "..tttuuu....",
    "...tuuvvuu..",
    "....uvvvvuu.",
    "....uvvvvut.",
    "....uuvvutt.",
    "....tuuuutt.",
    ".....ttttss.",
    "......ssss..",
    "............",
], ol='#06302C')

icon('necro_sacrifice', NECRO, [
    ".....yy.....",
    ".....EE.....",
    "..yyyyyyyy..",
    ".....ij.....",
    ".....ij.....",
    ".....ij.....",
    "...ddihdd...",
    "..eddihddc..",
    "..ekuddukc..",
    "..ekkddkkc..",
    "..eddkkddc..",
    "...dcdcdc...",
])

icon('necro_call', NECRO, [
    "....dddd....",
    "....d..d....",
    "...eddddc...",
    "u.eddddddc.u",
    "u.eddddddc.u",
    "..eddddddc..",
    "..eddddddc..",
    ".eddddddddc.",
    ".bbbbbbbbbb.",
    ".....dd.....",
    ".....cb.....",
    "............",
], noout='u')

icon('necro_curse', NECRO, [
    "..u..uu..u..",
    "............",
    "....ssss....",
    "..ssvvvvss..",
    ".svvtuutvvs.",
    "svvvtkktvvvs",
    ".svvtuutvvs.",
    "..ssvvvvss..",
    "....ssss....",
    "............",
    "..u..uu..u..",
    "............",
], noout='u')

icon('necro_cage', NECRO, [
    "....dddd....",
    ".dddddddddd.",
    ".d..d..d..d.",
    ".d..d..d..d.",
    ".d..duud..d.",
    ".d..dutd..d.",
    ".d..dttd..d.",
    ".d..d..d..d.",
    ".d..d..d..d.",
    ".dddddddddd.",
    ".cc......cc.",
    "............",
], noout='ut')

icon('necro_corpse_burst', NECRO, [
    "u....tt....u",
    ".u...uu...u.",
    "....dddd....",
    "...dddddd...",
    "t..dkddkd..t",
    "uu.dkddkd.uu",
    "...ddkkdd...",
    "....dddd....",
    "....dcdc....",
    ".u...uu...u.",
    "u....tt....u",
    "............",
], noout='ut')

icon('necro_bossraise', NECRO, [
    "..z..zz..z..",
    "..yyyyyyyy..",
    "..yxyzyxyx..",
    ".eddddddddc.",
    ".eddddddddc.",
    ".edkkddkkdc.",
    ".edkuddukdc.",
    "..eddkkddc..",
    "...eddddc...",
    "...dcdcdc...",
    "....bbbb....",
    "............",
])

icon('necro_soulstorm', NECRO, [
    ".tuvvvvvvut.",
    "..stuuuuts..",
    "..tvvuutts..",
    "vu.tuvvut...",
    ".t.stuuts...",
    "....tuvt.vu.",
    "....stts..t.",
    ".....tu.....",
    "..vu.ts.....",
    "...t.ss.....",
    "............",
    "............",
])

icon('necro_lichveil', NECRO, [
    "....pppp....",
    "...pqqqqp...",
    "..pqqzyqqp..",
    ".pqq1111qqp.",
    ".pq111111qp.",
    ".pq1uv1vuqp.",
    ".pq111111qp.",
    ".pqq1cdc1qp.",
    "..pqqq11qqp.",
    "..pqrqqrqqp.",
    "...pqqqqqp..",
    "....pppp....",
])

icon('necro_p_minion1', NECRO, [
    "..........u.",
    ".........uuu",
    "..........u.",
    ".eddddddc...",
    ".eddddddc...",
    ".ekkddkkc...",
    ".ekkddkkc...",
    ".eddkkddc...",
    "..eddddc....",
    "..dcdcdc....",
    "..bbbbbb....",
    "............",
])

icon('necro_p_minion2', NECRO, [
    "......cccccb",
    "......ckcckb",
    "......ccccbb",
    ".......cbcb.",
    ".eddddddc...",
    ".ekkddkkc...",
    ".ekkddkkc...",
    ".eddkkddc...",
    "..eddddc....",
    "..dcdcdc....",
    "..bbbbbb....",
    "............",
])

icon('necro_p_souls', NECRO, [
    "....FEEF....",
    "....FEEF....",
    "...eddddc...",
    "...dsttsc...",
    "..dsstuutc..",
    ".dsstuvvutc.",
    ".dstuvvvutc.",
    ".dsstuvutsc.",
    ".dsssttsssc.",
    "..dssssssc..",
    "...bcccccb..",
    "............",
])

icon('necro_p_harvest', NECRO, [
    "..u.........",
    ".uvu.333333.",
    "..u.3uuuuu22",
    "....3u....FE",
    "....3.....FE",
    ".....3....FE",
    "..........FE",
    "..........FE",
    "..........FE",
    "..........FE",
    "..........FE",
    ".........cFE",
], noout='u')

icon('necro_p_minionhp', NECRO, [
    "eddddddddddc",
    "d3333333332c",
    "d33eddddc32c",
    "d33ekddkc32c",
    "d33ekddkc32c",
    "d332dkkd232c",
    "d332dcdc232c",
    ".d33222222c.",
    "..d322221c..",
    "...d2221c...",
    "....d11c....",
    ".....dc.....",
])

icon('necro_p_power', NECRO, [
    "..12333333..",
    "..1232222d..",
    "..12322222..",
    "..123tuut2..",
    "..123uvvu2..",
    "..123uvvu2..",
    "..123tuut2..",
    "..12322222..",
    "..1232222d..",
    "..12222222..",
    "..1ddddddc..",
    "............",
])



# ======================================================================================
# TIME
# ======================================================================================
icon('time_slow', TIME, [
    "....MMMm....",
    "..MMwnnnmm..",
    ".Mwnnnnnnnm.",
    ".Mnn4332nnm.",
    "Mnn3cc1c2nnm",
    "Mnn3cc112nnm",
    "Mnn3cccc2nnm",
    "Mnn3ccCC2nnm",
    ".Mnn2222nnm.",
    ".mnnnnnnnNN.",
    "..mmnnnnNN..",
    "....mmNN....",
], ol='#0E0C2A')

icon('time_rewind', TIME, [
    "....UUuu....",
    "...UUU..uu..",
    "....UU....u.",
    ".U........u.",
    "U...4332...u",
    "U..3cc1c2..u",
    "U..3cc1c2..u",
    "U..3cc112..u",
    ".u.3cccC2.t.",
    ".u..2222..t.",
    "..uu....tt..",
    "....uutt....",
], ol='#0C2A3A')

icon('time_haste', TIME, [
    "............",
    "............",
    "......4332..",
    ".yy..3c1cc2.",
    "....3cc1ccc2",
    "yyy.3cc111c2",
    "....3ccccCC2",
    ".yy.3cccCCC2",
    ".....3cCCC2.",
    "......2222..",
    "............",
    "............",
], noout='y')

icon('time_blink', TIME, [
    "........g...",
    ".gggggggggz.",
    "........g...",
    "............",
    ".s..t...wM..",
    ".s..t...MM..",
    "sss.ttt.MMm.",
    "sss.ttt.mMm.",
    ".s..t...mm..",
    "s.s.t.t.m.m.",
    "s.s.t.t.m.m.",
    "............",
], ol='#0E0C2A')

icon('time_echo', TIME, [
    "....tttt....",
    "..tt....tt..",
    ".t..uuuu..t.",
    ".t.u....u.t.",
    "t.u..UU..u.t",
    "t.u.UzgU.u.t",
    "t.u.UggU.u.t",
    "t.u..UU..u.t",
    ".t.u....u.t.",
    ".t..uuuu..t.",
    "..tt....tt..",
    "....tttt....",
], ol='#0C2A3A')

icon('time_foresight', TIME, [
    "............",
    "............",
    "...111111...",
    ".11c4332c11.",
    "1ww3nnzn2ww1",
    "1ww3nnzn2ww1",
    "1ww3nnzz2ww1",
    "1wv3nnnn2vv1",
    ".1vv2222vv1.",
    "...111111...",
    "............",
    "............",
])

icon('time_age', TIME, [
    ".4333k33322.",
    "..wbbbbbbv..",
    "...wbkbbv.a.",
    "....wkbv....",
    ".....bb..a..",
    ".....bd...a.",
    ".....bd.....",
    "....w.dv....",
    "...wbbbdv...",
    "..wbbbbddv..",
    "..wbbbdddv..",
    ".3222k22221.",
], noout='a')

icon('time_stasis', TIME, [
    "...MMMMMM...",
    "..MwmmmmmN..",
    ".MnnnnnnnnN.",
    "MnnnnUunzznN",
    "MnnnnuUnnznN",
    "MnnnuuUuunnN",
    "MnnnnuUunnnN",
    "MnnnnuUunnnN",
    "MnnnuuNuunnN",
    ".mnnnnnnnnN.",
    "..mmnnnnNN..",
    "....NNNN....",
], ol='#0E0C2A')

icon('time_p_cap1', TIME, [
    ".4333333332.",
    "..wbbbbbbv..",
    "...wbbbbv...",
    "....wbbv....",
    ".....bb.....",
    ".....bd.....",
    ".....bd.....",
    "....w.dv....",
    "...w.bddv...",
    "..wbbbbddv..",
    "..wbbbdddv..",
    ".3222222221.",
])

icon('time_p_cap2', TIME, [
    "zgggggggggxx",
    ".gwbbbbbbvx.",
    ".g.wbbbbv.x.",
    ".g..wbbv..x.",
    ".g...bb...x.",
    "Zg...bb...x.",
    ".g...bd...x.",
    ".g..w.dv..x.",
    ".g.w.bddv.x.",
    ".gwbbbbddvx.",
    ".gwbbbdddvxZ",
    "yggggggggxxx",
], noout='Z')

icon('time_p_regen', TIME, [
    ".........g..",
    "........gzg.",
    "4333332..g..",
    ".wbbbv......",
    "..wbv.......",
    "...b........",
    "...d........",
    "..wdv.......",
    ".wbddv......",
    ".wbddv......",
    ".wbbdv......",
    "3222221.....",
])

icon('time_p_rewind', TIME, [
    ".........g..",
    "........gzg.",
    ".........g..",
    "............",
    "...U...U....",
    "..Uu..Uu....",
    ".Uuu.Uuu....",
    "UuuuUuuu....",
    ".utt.utt....",
    "..tt..tt....",
    "...t...t....",
    "............",
], ol='#0C2A3A')

icon('time_p_haste', TIME, [
    "..433332....",
    "..Fffffr....",
    "..F4332r....",
    "yyF3c12r....",
    "..F31c2r....",
    "yyF2222r....",
    "..Fffffr....",
    "yyFffffrr...",
    "..Ffffffrrrr",
    "..qqqqqqqqqq",
    "............",
    "............",
], noout='y')

icon('time_p_power', TIME, [
    ".....yy.....",
    ".....xx.....",
    "...zggggx...",
    "..zgcjigx...",
    ".zgccihccgx.",
    ".zgccihccgx.",
    ".zgccihccgx.",
    ".zgyyyyyygx.",
    ".zgccfrccgx.",
    ".zgccfrccgx.",
    "..zgccccgx..",
    "...xxxxxx...",
])

icon('time_stop', TIME, [
    "Z...zggx...Z",
    "..zgnnnngx..",
    ".zgnnzznngx.",
    "zgnzgnnzgngx",
    "zgnzgnnzgngx",
    "ggnzgnnzgngx",
    "ggnzgnnzgngx",
    "ggnzgnnzgnxx",
    "gxnxxnnxxnxx",
    ".gxnnzznnxx.",
    "..xxnnnnxx..",
    "Z...xxxx...Z",
], noout='Z', ol='#2A1E08')

icon('time_accelerate', TIME, [
    ".......zggx.",
    "......gcc1cx",
    "......gcc11x",
    "..Y...gccccx",
    ".Y....gccCCx",
    ".Y.....xxxx.",
    ".Pp..pP.....",
    "..ppllpp....",
    "....lo......",
    "....lo......",
    "frffrrfrfffr",
    "qrqqrqqqrqqq",
], noout='Y')

icon('time_dilation', TIME, [
    "M..........M",
    "...zggggx...",
    "..zgccccgx..",
    ".zgccc1ccgx.",
    "zgcccc1cccgx",
    "zgcccc1111gx",
    "ggccccccCCgx",
    ".gxccccCCCx.",
    "..xxccCCxx..",
    "....xxxgx...",
    "........g...",
    ".......xyx..",
], noout='M', ol='#2A1E08')


# ======================================================================================
# RENDER
# ======================================================================================

def render(spec):
    pal = spec['path']
    rows = spec['rows']
    assert len(rows) == 12, 'rows != 12'
    for i, r in enumerate(rows):
        assert len(r) == 12, 'row %d has %d chars: %r' % (i, len(r), r)
    ol = rgba(spec['ol'] or pal['k'])
    canvas = [[None] * 16 for _ in range(16)]
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch == '.':
                continue
            if ch not in pal:
                raise KeyError("char %r not in palette" % ch)
            canvas[y + 2][x + 2] = rgba(pal[ch])
    noout = set(spec['noout'])
    solid = [[False] * 16 for _ in range(16)]
    for y, r in enumerate(rows):
        for x, ch in enumerate(r):
            if ch != '.' and ch not in noout:
                solid[y + 2][x + 2] = True
    for y in range(16):
        for x in range(16):
            if canvas[y][x] is None:
                for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
                    nx, ny = x + dx, y + dy
                    if 0 <= nx < 16 and 0 <= ny < 16 and solid[ny][nx]:
                        canvas[y][x] = ol
                        break
    img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            if canvas[y][x] is not None:
                img.putpixel((x, y), canvas[y][x])
    return img


def sheet(images, ids, scale=8, cols=9):
    cw, ch = 16 * scale + 16, 16 * scale + 30
    rows_n = (len(ids) + cols - 1) // cols
    sh = Image.new('RGB', (cols * cw, rows_n * ch), (0x14, 0x11, 0x18))
    d = ImageDraw.Draw(sh)
    try:
        font = ImageFont.load_default(size=11)
    except TypeError:
        font = ImageFont.load_default()
    for n, iid in enumerate(ids):
        cx, cy = (n % cols) * cw, (n // cols) * ch
        d.rectangle([cx + 7, cy + 7, cx + 8 + 16 * scale, cy + 8 + 16 * scale], outline=(0x2c, 0x26, 0x34))
        big = images[iid].resize((16 * scale, 16 * scale), Image.NEAREST)
        sh.paste(big, (cx + 8, cy + 8), big)
        d.text((cx + 8, cy + 16 * scale + 14), iid.replace('_p_', '.p_'), fill=(0xcc, 0xc4, 0xd8), font=font)
    return sh


def main():
    os.makedirs(OUT, exist_ok=True)
    images = {}
    bad = 0
    for iid in ORDER:
        try:
            images[iid] = render(ICONS[iid])
        except Exception as e:
            print('ERROR in', iid, ':', e)
            bad += 1
    if bad:
        sys.exit(1)
    for iid, img in images.items():
        img.save(os.path.join(OUT, iid + '.png'))
    sheet(images, ORDER).save(SHEET)
    # tiny extra sheets for closer inspection (5 paths)
    for name, pre in (('earth', 'earth_'), ('blood', 'blood_'), ('necro', 'necro_'), ('time', 'time_')):
        ids = [i for i in ORDER if i.startswith(pre)]
        if ids:
            sheet(images, ids, scale=10, cols=6).save(SHEET.replace('.png', '_' + name + '.png'))
    print('wrote %d icons to %s' % (len(images), os.path.normpath(OUT)))
    print('sheet:', SHEET)


if __name__ == '__main__':
    main()
