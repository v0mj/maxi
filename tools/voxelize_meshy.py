"""
Voxelize a Meshy model (one textured mesh) into a grid of coloured voxels for a GeckoLib cube model.

  blender -b <model.blend> --python tools/voxelize_meshy.py -- <out.json> <cells tall> [fold]   (the bomb spirit: 112 fold)

fold: Meshy builds characters in a T-pose; this brings the arms down. Around each shoulder the arm and the cape hanging from it
are folded like a fan: an angle from the horizontal (0) down to straight down (-90) is squeezed into the last 14 degrees before
straight down, radii kept, so the arm hangs at the side and its cape strips fall in with it as a cloak. Blended in over the first
few centimetres past the shoulder, so nothing tears.

For each cell of a grid H cells tall, the nearest point on the mesh: if it lies within the cell, the cell is a surface voxel and
takes the base-colour texture's colour there (barycentric UV of the hit; Image.pixels of a byte image are already sRGB). Writes {size:[w,h,d], vox:[[x,y,z,r,g,b,part],...]} (part: 0 body, 1 arm, 2 the arm's cape) in
Minecraft axes (y up, the model's front toward -z), x and z centred. tools/gen_bomb_spirit.js builds the cubes from it.
"""
import bpy, sys, json, numpy as np, mathutils
from mathutils.bvhtree import BVHTree
from mathutils.geometry import barycentric_transform

argv = sys.argv[sys.argv.index('--') + 1:]
out, H = argv[0], int(argv[1])
fold = len(argv) > 2 and argv[2] == 'fold'
o = next(x for x in bpy.data.objects if x.type == 'MESH')
me = o.data
mw = o.matrix_world
verts = [mw @ v.co for v in me.vertices]
part = [0] * len(verts)  # 0 body, 1 arm, 2 the cape that hung from the arm (set by fold)
if fold:
    import math
    xmax = max(abs(v.x) for v in verts)
    tips = [v.z for v in verts if abs(v.x) > 0.9 * xmax]
    ZS, XS, SPAN = sum(tips) / len(tips), 0.24, 14.0  # shoulder height (the arm line), shoulder x, the folded span
    for idx, v in enumerate(verts):
        s_, dx, dz = (1 if v.x >= 0 else -1), abs(v.x) - XS, v.z - ZS
        if dx <= 0: continue
        part[idx] = 1 if dx > 0.02 and dz > -0.07 else 2  # the arm itself lies along the arm line, the cape hangs below it
        r, ph = math.hypot(dx, dz), math.degrees(math.atan2(dz, dx))
        ph2 = ph if ph < -90 else -90 + (ph + 90) * SPAN / 100
        w = min(1.0, dx / 0.05); w = w * w * (3 - 2 * w)
        ndx, ndz = r * math.cos(math.radians(ph2)), r * math.sin(math.radians(ph2))
        v.x = s_ * (XS + dx + (ndx - dx) * w); v.z = ZS + dz + (ndz - dz) * w
    print('FOLD shoulder z', round(ZS, 3))
polys = [tuple(p.vertices) for p in me.polygons]
bvh = BVHTree.FromPolygons(verts, polys)
uvl = me.uv_layers.active.data
img = next(n.image for n in me.materials[0].node_tree.nodes if n.type == 'TEX_IMAGE' and any(l.to_socket.name == 'Base Color' for l in n.outputs[0].links))
W_, H_ = img.size
px = np.empty(W_ * H_ * 4, np.float32); img.pixels.foreach_get(px); px = px.reshape(H_, W_, 4)

mn = mathutils.Vector([min(v[i] for v in verts) for i in range(3)])
mx = mathutils.Vector([max(v[i] for v in verts) for i in range(3)])
vs = (mx.z - mn.z) / H
nx, ny = int((mx.x - mn.x) / vs) + 1, int((mx.y - mn.y) / vs) + 1
vox = []
for ix in range(nx):
    for iy in range(ny):
        for iz in range(H):
            c = mathutils.Vector((mn.x + (ix + 0.5) * vs, mn.y + (iy + 0.5) * vs, mn.z + (iz + 0.5) * vs))
            hit = bvh.find_nearest(c, vs * 0.62)
            if hit[0] is None: continue
            loc, nrm, fi, dist = hit
            d = loc - c
            if max(abs(d.x), abs(d.y), abs(d.z)) > vs * 0.5: continue
            p = me.polygons[fi]
            li = list(p.loop_indices)
            a, b, cc = (verts[p.vertices[k]] for k in range(3))
            ua, ub, uc = (mathutils.Vector((uvl[li[k]].uv.x, uvl[li[k]].uv.y, 0)) for k in range(3))
            uv = barycentric_transform(loc, a, b, cc, ua, ub, uc)
            u = min(W_ - 1, max(0, int(uv.x % 1.0 * W_))); v = min(H_ - 1, max(0, int(uv.y % 1.0 * H_)))
            r, g, bb = px[v, u, :3]
            pv = [part[k] for k in p.vertices]; pt = max(set(pv), key=pv.count)
            # Minecraft axes: x stays, y = Blender z, z = Blender y (front -y -> -z)
            vox.append([ix - nx // 2, iz, iy - ny // 2, int(r * 255 + .5), int(g * 255 + .5), int(bb * 255 + .5), pt])
json.dump({'size': [nx, H, ny], 'vox': vox}, open(out, 'w'))
print('VOXELS', len(vox), nx, H, ny)
