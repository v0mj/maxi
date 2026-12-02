package com.maxi.client.fx;

import com.maxi.Maxi;
import com.maxi.net.Net;
import foundry.veil.api.client.render.CameraMatrices;
import foundry.veil.api.client.render.VeilRenderSystem;
import foundry.veil.api.client.render.VeilRenderer;
import foundry.veil.api.client.render.post.PostPipeline;
import foundry.veil.api.client.render.post.PostProcessingManager;
import foundry.veil.fabric.event.FabricVeilPostProcessingEvent;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

/**
 * Screen shockwave of the Bone path's heavy impacts (pillar eruption, the sovereign's formation, the vault dive's landing):
 * a ring of pressure runs outward from the impact and bends the picture a few pixels. The server only says where and how hard
 * (Net.ShockwaveS2C); everything else is here.
 * <p>
 * The effect is the Veil post pipeline {@code maxi:bone_shockwave} (assets/maxi/pinwheel/post/bone_shockwave.json, shader
 * {@code maxi:post/bone_shockwave}), which runs after the world and before the GUI. It is added to Veil's active pipelines only
 * while a wave lives and removed again when the last one is gone, so it costs nothing the rest of the time. Before each run
 * (Veil's PRE post event) the live waves are projected from world space onto the screen with Veil's camera matrices and handed
 * to the shader: up to {@value #MAX_WAVES} at once, about {@value #LIFE_S} s each, never more than ~0.012 of the screen.
 * If Veil or the pipeline is not there (shader failed, resource reload, Veil not rendering) the waves are simply dropped,
 * with one log line.
 */
public final class ShockwaveClient {
	private ShockwaveClient() {}

	public static final ResourceLocation PIPELINE = Maxi.id("bone_shockwave");
	static final int MAX_WAVES = 4;
	/** Seconds a wave lives (wall clock, so it is smooth whatever the tick rate). */
	static final float LIFE_S = 0.55f;
	/** Largest displacement of the picture, in uv units (screen fractions). The shader caps the sum at the same value. */
	static final float MAX_UV = 0.0105f;

	private static final class Wave {
		final double x, y, z;
		final float strength, radius, reach;
		final long born = System.nanoTime();

		Wave(Net.ShockwaveS2C m) {
			x = m.x(); y = m.y(); z = m.z();
			strength = Math.max(0f, Math.min(1f, m.strength()));
			radius = Math.max(1f, m.radius());
			reach = 3f + 4f * strength; // blocks the ring travels
		}

		float progress() { return (System.nanoTime() - born) / 1_000_000_000f / LIFE_S; }
	}

	private static final List<Wave> WAVES = new ArrayList<>();
	private static boolean warned;
	private static final Vector4f TMP = new Vector4f();

	public static void init() {
		FabricVeilPostProcessingEvent.PRE.register(ShockwaveClient::beforePipeline);
		ClientTickEvents.END_CLIENT_TICK.register(mc -> tick());
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> clear());
	}

	/** A heavy impact somewhere: starts a wave if the camera is within range and the pipeline can run. */
	public static void onWave(Net.ShockwaveS2C msg) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		PostProcessingManager manager = manager();
		if (manager == null) return;
		if (manager.getPipeline(PIPELINE) == null) {
			if (!warned) { warned = true; Maxi.LOG.warn("Veil post pipeline {} not found: no screen shockwave", PIPELINE); }
			return;
		}
		Wave w = new Wave(msg);
		Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
		if (cam.distanceTo(new Vec3(w.x, w.y, w.z)) >= w.radius) return;
		if (WAVES.size() >= MAX_WAVES) WAVES.remove(0); // the oldest has faded most
		WAVES.add(w);
		manager.add(PIPELINE);
	}

	private static PostProcessingManager manager() {
		VeilRenderer r = VeilRenderSystem.renderer();
		return r == null ? null : r.getPostProcessingManager();
	}

	private static void tick() {
		if (WAVES.isEmpty()) return;
		WAVES.removeIf(w -> w.progress() >= 1f);
		if (WAVES.isEmpty()) {
			PostProcessingManager m = manager();
			if (m != null) m.remove(PIPELINE);
		}
	}

	private static void clear() {
		WAVES.clear();
		PostProcessingManager m = manager();
		if (m != null) m.remove(PIPELINE);
	}

	/** Veil is about to run a post pipeline: for ours, hand the live waves (projected to the screen) to the shader. */
	private static void beforePipeline(ResourceLocation name, PostPipeline pipeline, PostPipeline.Context ctx) {
		if (!PIPELINE.equals(name)) return;
		VeilRenderer renderer = VeilRenderSystem.renderer();
		Minecraft mc = Minecraft.getInstance();
		if (renderer == null) return;
		CameraMatrices cm = renderer.getCameraMatrices();
		Matrix4f proj = cm.getProjectionMatrix(), view = cm.getViewMatrix();
		Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
		int slot = 0;
		for (int i = WAVES.size() - 1; i >= 0 && slot < MAX_WAVES; i--) { // newest first
			Wave w = WAVES.get(i);
			float p = w.progress();
			if (p >= 1f) continue;
			// world point -> screen uv (clip = proj * view * (point - camera)); behind the camera there is nothing to bend
			TMP.set((float) (w.x - cam.x), (float) (w.y - cam.y), (float) (w.z - cam.z), 1f);
			view.transform(TMP);
			proj.transform(TMP);
			if (TMP.w < 0.05f) continue;
			float u = TMP.x / TMP.w * 0.5f + 0.5f, v = TMP.y / TMP.w * 0.5f + 0.5f;
			double dist = cam.distanceTo(new Vec3(w.x, w.y, w.z));
			float near = (float) Math.max(0, 1 - dist / w.radius); // fades with distance
			float ease = 1 - (1 - p) * (1 - p) * (1 - p);          // the ring runs out fast, then slows
			float ring = Math.min(1.6f, ease * w.reach * proj.m11() / TMP.w * 0.5f); // uv height units
			float fadeIn = Math.min(1f, p / 0.06f);                 // no pop on the first frame
			float amp = MAX_UV * w.strength * near * fadeIn * (float) Math.pow(1 - p, 1.4);
			pipeline.getUniformSafe("Wave" + slot).setVector(u, v, ring, amp);
			slot++;
		}
		for (; slot < MAX_WAVES; slot++) pipeline.getUniformSafe("Wave" + slot).setVector(0f, 0f, 0f, 0f);
	}
}
