package com.maxi.client.fx;

import com.maxi.client.perf.ClientPerf;
import com.maxi.paths.light.HolyEntity;
import com.maxi.paths.light.LightFx;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.light.data.PointLightData;
import foundry.veil.api.client.render.light.renderer.LightRenderHandle;
import foundry.veil.api.quasar.particle.ParticleEmitter;
import foundry.veil.api.quasar.particle.ParticleSystemManager;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Client side of the Light paladin's effects: Quasar particle emitters (assets/maxi/quasar/emitters)
 * and Veil point lights, for LightFx events from the server and for the casting poses' keyframes.
 * Also owns the lasting lights of the HolyEntity models.
 */
public final class HolyFxClient {
	private HolyFxClient() {}

	/** Warm gold of holy light. */
	public static final float R = 1f, G = 0.82f, B = 0.42f;

	public static void init() {
		LightFx.IMPACT.setHandler((w, pos, d) -> impact(w, pos, d.size()));
		LightFx.JUDGE.setHandler((w, pos, d) -> judge(w, pos, d.size()));
		LightFx.HEAL.setHandler((w, pos, d) -> heal(pos, d.size()));
	}

	// ---------------------------------------------------------------- particles

	/** Quasar emitters started per client tick; more in one tick only adds overdraw nobody can see. */
	private static final int EMITS_PER_TICK = 10;
	private static int emits;
	/** Short light flashes alive at once: every Veil point light costs a full lighting pass over its radius. */
	private static final int MAX_FLASHES = 10;

	/**
	 * Quasar particles alive at once past which no new emitter is started (every live particle costs a block-collision query,
	 * an entity query and a light lookup each tick; Veil itself only stops at 10000). Below it nothing changes.
	 */
	private static final int MAX_QUASAR_LIVE = 2500;
	/** The emitter ids as resource locations, so emit() does not build one per call. */
	private static final Map<String, ResourceLocation> EMITTER_IDS = new HashMap<>();

	public static void emit(String id, Vec3 at) {
		var mc = Minecraft.getInstance();
		if (mc.level == null) return;
		int cap = switch (mc.options.particles().get()) { case ALL -> EMITS_PER_TICK; case DECREASED -> EMITS_PER_TICK / 2; case MINIMAL -> 2; };
		if (emits >= cap) return;
		ParticleSystemManager pm = VeilRenderSystem.renderer().getParticleManager();
		if (pm.getParticleCount() > MAX_QUASAR_LIVE) return;
		emits++;
		ParticleEmitter e = pm.createEmitter(EMITTER_IDS.computeIfAbsent(id, k -> ResourceLocation.fromNamespaceAndPath("maxi", k)));
		if (e == null) return;
		e.setPosition(at.x, at.y, at.z);
		pm.addParticleSystem(e);
	}

	static void impact(Level w, Vec3 at, float size) {
		RandomSource r = w.random;
		emit("holy_flare", at);
		emit("holy_sparks", at);
		if (size > 1.5f) emit("holy_sparks", at.add(0, 0.3, 0));
		int n = (int) (3 + size * 2);
		for (int i = 0; i < n; i++) {
			double a = i * Math.PI * 2 / n + r.nextDouble() * 0.4, rr = size * (0.4 + r.nextDouble() * 0.4);
			emit("holy_dust", at.add(Math.cos(a) * rr, 0.1, Math.sin(a) * rr));
		}
		flash(at.add(0, 0.6, 0), 4 + size * 3, 2.2f, 8);
	}

	static void judge(Level w, Vec3 at, float size) {
		emit("holy_flare", at.add(0, 0.5, 0));
		for (int i = 0; i < 3; i++) emit("holy_sparks", at.add(0, 0.4 + i * 0.8, 0));
		for (int i = 0; i < 8; i++) {
			double a = i * Math.PI / 4;
			emit("holy_dust", at.add(Math.cos(a) * size * 0.8, 0.1, Math.sin(a) * size * 0.8));
		}
		emit("holy_motes", at);
		flash(at.add(0, 2, 0), 10 + size * 2, 3.5f, 16);
	}

	static void heal(Vec3 at, float size) {
		emit("holy_motes", at);
		flash(at, 3 + size * 2, 1f, 10);
	}

	/** Pose keyframe effects at a hand or foot (particle keyframes in animations/player_rig.animation.json). */
	public static void keyframe(Level w, String effect, Vec3 at) {
		if (effect.startsWith("bone_")) { BoneFxClient.keyframe(w, effect, at); return; }
		switch (effect) {
			case "flare" -> { emit("holy_flare", at); flash(at, 4, 1.4f, 6); }
			case "sparks" -> emit("holy_sparks", at);
			case "motes" -> { emit("holy_motes", at); flash(at, 3, 0.8f, 10); }
			default -> NatureFxClient.keyframe(w, effect, at);
		}
	}

	// ---------------------------------------------------------------- lights

	private record Flash(LightRenderHandle<PointLightData> h, float bright, int life, int[] age) {}
	private static final List<Flash> FLASHES = new ArrayList<>();
	private static final Map<Integer, LightRenderHandle<PointLightData>> LASTING = new HashMap<>();
	/** Client tick each lasting light was last refreshed by its renderer; a light not refreshed goes out. */
	private static final Map<Integer, Integer> SEEN = new HashMap<>();
	private static int clientTicks;

	/** A short burst of light that fades out over life ticks. */
	public static void flash(Vec3 at, float radius, float bright, int life) { flash(at, radius, bright, life, R, G, B); }

	public static void flash(Vec3 at, float radius, float bright, int life, float r, float g, float b) {
		if (FLASHES.size() >= MAX_FLASHES) {
			Flash old = FLASHES.remove(0);
			if (old.h().isValid()) {
				// the oldest light takes over as the new flash: same picture, no free and re-add of a Veil light per flash
				PointLightData od = old.h().getLightData();
				od.setPosition(at.x, at.y, at.z);
				od.setRadius(radius);
				od.setColor(r, g, b);
				od.setBrightness(bright);
				FLASHES.add(new Flash(old.h(), bright, life, new int[]{0}));
				return;
			}
		}
		PointLightData d = new PointLightData().setPosition(at.x, at.y, at.z).setRadius(radius).setColor(r, g, b);
		d.setBrightness(bright);
		FLASHES.add(new Flash(VeilRenderSystem.renderer().getLightRenderer().addLight(d), bright, life, new int[]{0}));
	}

	/** The light of a lasting effect, kept alive (and moved) by its renderer every frame. */
	public static void lasting(int id, Vec3 at, float radius, float bright) { lasting(id, at, radius, bright, R, G, B); }

	public static void lasting(int id, Vec3 at, float radius, float bright, float r, float g, float b) {
		LightRenderHandle<PointLightData> h = LASTING.get(id);
		if (h == null || !h.isValid()) {
			h = VeilRenderSystem.renderer().getLightRenderer().addLight(new PointLightData().setPosition(at.x, at.y, at.z).setRadius(radius).setColor(r, g, b));
			LASTING.put(id, h);
		}
		SEEN.put(id, clientTicks);
		h.getLightData().setPosition(at.x, at.y, at.z).setRadius(radius);
		h.getLightData().setBrightness(bright);
	}

	/** Entity ids of the players with an awakening of light running, rebuilt once per client tick (renderers ask per frame). */
	private static final IntOpenHashSet AWAKENED = new IntOpenHashSet();

	/** Whether this player has an awakening of light running (its HolyEntity follows them). */
	public static boolean awakened(int playerId) { return !AWAKENED.isEmpty() && AWAKENED.contains(playerId); }

	/** Every client tick: fade the flashes, drop lights whose entity is gone. */
	public static void tick() {
		long perfT0 = ClientPerf.begin();
		tick0();
		ClientPerf.endTick("HolyFxClient.tick", perfT0);
	}

	private static void tick0() {
		var level = Minecraft.getInstance().level;
		emits = 0;
		AWAKENED.clear();
		if (level != null)
			for (var e : level.entitiesForRendering())
				if (e instanceof HolyEntity h && h.kind() == HolyEntity.AWAKEN) AWAKENED.add(h.ownerId());
		for (Iterator<Flash> it = FLASHES.iterator(); it.hasNext(); ) {
			Flash f = it.next();
			int a = ++f.age()[0];
			if (level == null || a >= f.life() || !f.h().isValid()) { if (f.h().isValid()) f.h().free(); it.remove(); continue; }
			float k = 1f - a / (float) f.life();
			f.h().getLightData().setBrightness(f.bright() * k * k);
		}
		clientTicks++;
		LASTING.entrySet().removeIf(e -> {
			var en = level == null ? null : level.getEntity(e.getKey());
			if (en != null && en.isAlive() && clientTicks - SEEN.getOrDefault(e.getKey(), 0) <= 3) return false;
			SEEN.remove(e.getKey());
			if (e.getValue().isValid()) e.getValue().free();
			return true;
		});
	}
}
