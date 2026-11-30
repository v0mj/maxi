# Maxi – project rules

Fabric 1.21.1 magic mod (mod id `maxi`). Design: `DESIGN.md`. Mappings are **Mojang + Parchment**, not Yarn: the Yarn names below are given with their Mojang equivalents.

## Visual & Rendering Rules

1. **No raw binary PNG generation.** Never write Python/shell scripts that procedurally draw `.png` pixel art or create fake/corrupted image files. If a texture does not exist yet:
   - output a checklist of the required `16x16` `.png` paths for the user to make in Blockbench/Aseprite;
   - meanwhile point the model JSON at an existing vanilla texture (e.g. `minecraft:item/diamond`, `minecraft:block/stone`), so there is never a purple/black missing-texture checkerboard.
2. **Datagen for standard models.** Don't hand-write item/block model or blockstate JSONs that `FabricModelProvider` can generate:
   - Yarn `Models.GENERATED` / `Models.HANDHELD` / `Models.CUBE_ALL` = Mojang `ModelTemplates.FLAT_ITEM` / `FLAT_HANDHELD_ITEM` / `CUBE_ALL`, via `ItemModelGenerators` and `BlockModelGenerators`.
   - Keep the asset folders singular: `assets/maxi/textures/item/`, `textures/block/`.
3. **GeckoLib and oωo-lib instead of raw rendering math.** Don't write raw `VertexConsumer` geometry, `ModelPartBuilder` (Mojang `CubeListBuilder`) cuboid math, or manual GUI pixel offsets from scratch.
   - **GeckoLib** for custom mobs/entities, 3D armor, animated 3D items/weapons and animated block entities:
     - Blockbench `.geo.json` + `.animation.json`;
     - `GeoEntity` / `GeoItem` / `GeoBlockEntity` with animation controllers.
   - **Player rig (GeckoLib)** for animating the player (casting poses, charge stances, weapon blows): `blockbench/player_rig.bbmodel` from `tools/gen_player_rig.js`, a player model with elbows and knees in the player's own skin; the pose generators key it and export `animations/player_rig.animation.json`; `PlayerRig` plays it, `PlayerRigRenderer` draws it in place of the vanilla model while a clip runs. No Player Animation Library (it cannot bend knees), no playerAnimator, no ModelPart math in mixins.
   - **Veil** (bundled, 4.5.x) for bloom/post-processing, dynamic point lights and Quasar particles. Do NOT add imguimc: it is only "suggested" by Veil and crashes the dev client on quickplay world load (ImGui frame assertion).
   - **oωo-lib** for custom screens, machine/shop/quest UIs, HUD overlays and config menus:
     - XML/component layouts (containers, grids, scroll views, buttons);
     - instead of `HandledScreen` (Mojang `AbstractContainerScreen` / `Screen`) coordinate math.
4. **Vanilla polish (juice).** Every new block, item, ability or entity gets fitting vanilla `ParticleTypes` and `SoundEvents`, so it feels responsive and finished.
5. **Visual feedback loop.** When testing visuals:
   - remind the user to press `F3 + T` in game to hot-reload textures and models without a restart;
   - ask for a screenshot when alignment or UVs look off.

## Working rules
- Every jar handed over: bump `mod_version` in `gradle.properties` and copy the jar to `releases/maxi-<ver>.jar`. Then commit, push to `origin` (private repo `v0mj/maxi`) and publish a GitHub Release: `gh release create v<ver> releases/maxi-<ver>.jar --title "Maxi <ver>" --notes "<changelog, German>"`. `releases/` itself is gitignored. Finally run `tools/share.ps1`: it copies the jar and a source ZIP into `OneDrive\Maxi`, which the user shares by link with people who have no GitHub account (the repo stays private).
- After a change: `tools/backup.ps1`, then `tools/restart-game.ps1` (reopens the last world).
- New features are filmed with `tools/film.ps1` (drives the dev client through `run/maxi_dev.txt`, e.g. `/maxi demo light`), and the clip is sent to the user.
- Language files come from `tools/gen_lang.py`. Edit the table and rerun it; never edit the JSON by hand.
