package com.maxi.client.fx;

import com.maxi.Maxi;
import com.maxi.paths.time.TimeFxEntity;
import foundry.veil.api.client.render.CameraMatrices;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.VeilRenderer;
import foundry.veil.api.client.render.post.PostPipeline;
import foundry.veil.api.client.render.post.PostProcessingManager;
import foundry.veil.fabric.event.FabricVeilPostProcessingEvent;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * The grey world of Time Stop: inside the sphere of a {@link TimeFxEntity#STOP} the picture loses its colour, and a thin
 * ultramarine rim marks the sphere's edge on the ground and walls. Outside the sphere nothing changes.
 * <p>
 * The effect is the Veil post pipeline {@code maxi:time_stop} (assets/maxi/pinwheel/post/time_stop.json, shader
 * {@code maxi:post/time_stop}); it reads the depth buffer to place every pixel in world space and tests it against the sphere.
 * It sits in Veil's active pipelines only while a Stop is on screen or still easing out, so it costs nothing the rest of the
 * time. Same pattern as {@link ShockwaveClient}: Veil's PRE post event hands the uniforms over right before each run.
 * <p>
 * The server only spawns the entity (centre = its position, radius = its size); everything else is here. Each Stop eases in
 * over {@value #IN_TICKS} ticks and out over {@value #OUT_TICKS}; a Stop that vanishes at once (entity removed) keeps easing
 * out from where it was. With several Stops the one whose centre is nearest to the camera is drawn. If Veil or the pipeline is
 * not there (shader failed, Veil not rendering) the effect is simply skipped, with one log line.
 */
public final class TimeStopClient {
	private TimeStopClient() {}

	public static final ResourceLocation PIPELINE = Maxi.id("time_stop");
	/** Lower than the default 1000 = later: the grey also covers Veil's light composite and the bone shockwave. */
	static final int PRIORITY = 100;
	static final float IN_TICKS = 4f, OUT_TICKS = 6f;

	private static final class Zone {
		final int id;
		/** The live entity, or null once it is gone (then x, y, z, radius are the last known). */
		TimeFxEntity entity;
		double x, y, z;
		float radius;
		/** Eased strength now and one tick ago (the frame lerps between them). */
		float s, sPrev, target;
		boolean seen;

		Zone(int id) { this.id = id; }

		Vec3 pos(float pt) {
			return entity != null && !entity.isRemoved() ? entity.getPosition(pt) : new Vec3(x, y, z);
		}
	}

	private static final Map<Integer, Zone> ZONES = new HashMap<>();
	private static boolean added, warned;

	public static void init() {
		FabricVeilPostProcessingEvent.PRE.register(TimeStopClient::beforePipeline);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> tick(mc));
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> clear());
	}

	private static PostProcessingManager manager() {
		VeilRenderer r = VeilRenderSystem.renderer();
		return r == null ? null : r.getPostProcessingManager();
	}

	private static void tick(Minecraft mc) {
		ClientLevel level = mc.level;
		if (level == null) {
			if (!ZONES.isEmpty() || added) clear();
			return;
		}
		for (Zone z : ZONES.values()) z.seen = false;
		for (Entity e : level.entitiesForRendering()) {
			if (!(e instanceof TimeFxEntity t) || t.kind() != TimeFxEntity.STOP || t.isRemoved()) continue;
			Zone z = ZONES.computeIfAbsent(t.getId(), Zone::new);
			z.seen = true;
			z.entity = t;
			z.x = t.getX(); z.y = t.getY(); z.z = t.getZ();
			z.radius = t.size();
			// the entity ends (life) or is told to fade (fadeOut sets life = now + 6): the last OUT_TICKS ease out
			z.target = Mth.clamp((t.life() - t.tickCount) / OUT_TICKS, 0f, 1f);
		}
		for (Iterator<Zone> it = ZONES.values().iterator(); it.hasNext(); ) {
			Zone z = it.next();
			if (!z.seen) { z.entity = null; z.target = 0f; }
			z.sPrev = z.s;
			z.s = z.s < z.target ? Math.min(z.target, z.s + 1f / IN_TICKS) : Math.max(z.target, z.s - 1f / OUT_TICKS);
			if (!z.seen && z.s <= 0f && z.sPrev <= 0f) it.remove();
		}
		syncPipeline();
	}

	/** Adds the pipeline to Veil while there is something to draw, removes it again when the last Stop is gone. */
	private static void syncPipeline() {
		PostProcessingManager m = manager();
		if (m == null) return;
		if (ZONES.isEmpty()) {
			if (added) { m.remove(PIPELINE); added = false; }
			return;
		}
		if (m.getPipeline(PIPELINE) == null) {
			if (!warned) { warned = true; Maxi.LOG.warn("Veil post pipeline {} not found: no grey world in Time Stop", PIPELINE); }
			return;
		}
		m.add(PRIORITY, PIPELINE);
		added = true;
	}

	private static void clear() {
		ZONES.clear();
		PostProcessingManager m = manager();
		if (m != null && added) m.remove(PIPELINE);
		added = false;
	}

	/** Veil is about to run a post pipeline: for ours, hand the nearest Stop (camera-relative) and the camera matrices to the shader. */
	private static void beforePipeline(ResourceLocation name, PostPipeline pipeline, PostPipeline.Context ctx) {
		if (!PIPELINE.equals(name)) return;
		VeilRenderer renderer = VeilRenderSystem.renderer();
		Minecraft mc = Minecraft.getInstance();
		if (renderer == null) return;
		float pt = mc.getTimer().getGameTimeDeltaPartialTick(false);
		Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();

		Zone best = null;
		Vec3 bestPos = null;
		double bestD = Double.MAX_VALUE;
		float bestS = 0f;
		for (Zone z : ZONES.values()) {
			float s = Mth.lerp(pt, z.sPrev, z.s);
			if (s <= 0.001f || z.radius <= 0f) continue;
			Vec3 p = z.pos(pt);
			double d = p.distanceToSqr(cam);
			if (d < bestD) { best = z; bestPos = p; bestD = d; bestS = s; }
		}
		if (best == null) {
			pipeline.getUniformSafe("Strength").setFloat(0f);
			pipeline.getUniformSafe("Sphere").setVector(0f, 0f, 0f, 0f);
			return;
		}
		CameraMatrices cm = renderer.getCameraMatrices();
		pipeline.getUniformSafe("InvProj").setMatrix(cm.getInverseProjectionMatrix());
		pipeline.getUniformSafe("InvView").setMatrix(cm.getInverseViewMatrix());
		// camera-relative so the shader stays precise far from the world origin
		pipeline.getUniformSafe("Sphere").setVector((float) (bestPos.x - cam.x), (float) (bestPos.y - cam.y), (float) (bestPos.z - cam.z), best.radius);
		pipeline.getUniformSafe("Strength").setFloat(bestS);
	}
}
