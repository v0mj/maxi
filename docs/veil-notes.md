# Veil 4.5.2 (Fabric 1.21.1) – notes for this mod

Verified against the 4.5.2 sources (2026-11-30). Packages: `foundry.veil.api.client.render.VeilRenderSystem`,
`...render.light.data.PointLightData`, `...render.light.renderer.{LightRenderer, LightRenderHandle}`,
`foundry.veil.api.quasar.particle.{ParticleSystemManager, ParticleEmitter}`, `foundry.veil.api.screenshake.*`.

## Point lights (render thread)
```java
LightRenderHandle<PointLightData> h = VeilRenderSystem.renderer().getLightRenderer()
    .addLight(new PointLightData().setPosition(x, y, z).setRadius(12f).setColor(1f, .75f, .2f).setBrightness(1.5f));
h.getLightData().setPosition(...);  // per frame
h.free();                            // remove
```
`setBrightness`/`setColor(int)` return `LightData`: call them last in a chain.

## Bloom
Anything drawn with output state `VeilRenderSystem.BLOOM_SHARD` goes into `veil:bloom`; only pixels with alpha >= 0.9 bloom.
That buffer is not the main scene: draw glowing geometry twice (normal render type + bloom render type).
Skipped when an Iris shaderpack is loaded. Quasar particles cannot bloom.

## Quasar
`assets/maxi/quasar/emitters/<id>.json` (+ optional `quasar/modules/...`). Spawn on client:
```java
ParticleSystemManager pm = VeilRenderSystem.renderer().getParticleManager();
ParticleEmitter e = pm.createEmitter(id); if (e != null) { e.setPosition(x, y, z); pm.addParticleSystem(e); }
```
Emitter needs `max_lifetime, rate, count, emitter_settings{shape, particle_settings}, particle_data{modules,...}`.
The `light` module adds one point light per particle: keep counts small. F6 opens the editor (needs imguimc, which we do not ship).

## Screenshake
`VeilRenderSystem.renderer().getScreenShakeManager().addScreenShake(new GlobalScreenShake("0.3*(1-q.agePercent)", 20))`.

## Don'ts
- No imguimc: only "suggested" by Veil, crashes the dev client on quickplay world load.
- Sodium must be >= 0.8.12 (Veil breaks older), Embeddium/Celeritas incompatible.
