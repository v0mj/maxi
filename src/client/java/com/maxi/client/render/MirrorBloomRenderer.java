package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.MirrorBloomClient;
import com.maxi.client.fx.MirrorBloomClient.Bloom;
import com.maxi.client.perf.ClientPerf;
import com.maxi.paths.mirror.MirrorBloomSpikes;
import com.maxi.paths.mirror.MirrorBloomSpikes.Spike;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtil;

import java.util.List;

/**
 * Quecksilberblüte, the metal (plan 2026-12-03-mirror-bloom): the forest of chrome spikes, the pools at their feet and the floor disc that
 * floods out from the walker. Everything is chrome geometry from the two GeckoLib models of the Mirror path (geo/mirror_lance: the spike,
 * scaled to its own length and thickness; geo/mirror_puddle: the disc and the pools), drawn in the chrome material in a few scopes per frame
 * (ChromeBuffers; the spikes are sorted into seven steps of liquid, so the scope opens at most eight times, not once per spike).
 * <p>
 * Where it is drawn: WorldRenderEvents.AFTER_ENTITIES with the pose stack at the camera (what ChargeAura does). A spike is culled by distance
 * and by the view; far spikes are drawn with one cube per segment of the model. What the spikes do, by tick of the bloom (MirrorBloomSpikes):
 * <ul>
 *   <li>born when the front reaches them: a hot, liquid rise with an overshoot (elastic), calming to a clean mirror in about 12 ticks;</li>
 *   <li>held: a ripple of liquid runs outward over them every 10 ticks;</li>
 *   <li>melting from the rim inward: the spike swells, tips over outward and sinks into its pool in SAG ticks; a quarter of the pools then run
 *       back to the walker along the floor, the others sink away.</li>
 * </ul>
 */
public final class MirrorBloomRenderer {
	private MirrorBloomRenderer() {}

	/** The nominal length of the lance model in blocks, and the mean radius of the puddle model. */
	private static final float LANCE_LEN = 12f, PUDDLE_R = 0.66f;
	private static final int BUCKETS = 7;
	private static final float STEP = 0.25f;
	private static final ChromeState[] STATES = new ChromeState[BUCKETS];
	private static final ChromeState FLOOR_FLOOD = new ChromeState().liquid(1.3f), FLOOR_CALM = new ChromeState().liquid(0.75f), POOLS = new ChromeState().liquid(1.1f);

	/** Spikes are not drawn further than this from the camera (blocks); further than NEAR they are drawn coarse. */
	private static final double FAR_CULL = 64.0, NEAR = 0.0; // always the plain body: the lance's joint knots read as white zebra rings on a spike

	/** What the renderers read while they draw one piece (they are called one inside the other, on one thread). */
	private static boolean coarse, footOnly;

	private static final class Anim implements GeoAnimatable {
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
		@Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}
		@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
		@Override public double getTick(Object o) { return RenderUtil.getCurrentTick(); }
	}

	private static final Anim LANCE_ANIM = new Anim(), PUDDLE_ANIM = new Anim();

	/** The spike: the lance model. Coarse: one cube per segment (the plain tapering body) and no hub. */
	private static final GeoObjectRenderer<Anim> LANCE = new GeoObjectRenderer<>(new GeoModel<Anim>() {
		@Override public ResourceLocation getModelResource(Anim a) { return Maxi.id("geo/mirror_lance.geo.json"); }
		@Override public ResourceLocation getTextureResource(Anim a) { return Maxi.id("textures/entity/mirror_lance.png"); }
		@Override public ResourceLocation getAnimationResource(Anim a) { return Maxi.id("animations/mirror_lance.animation.json"); }
	}) {
		@Override
		public void preRender(PoseStack ps, Anim a, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
		                      boolean isReRender, float pt, int light, int overlay, int colour) {
			super.preRender(ps, a, model, buf, vc, isReRender, pt, light, overlay, colour);
			ps.translate(-0.5f, -0.51f, -0.5f); // the object renderer centres on a block; the spike's foot is the origin
		}

		@Override
		public void renderCubesOfBone(PoseStack ps, GeoBone bone, VertexConsumer vc, int light, int overlay, int colour) {
			if (bone.isHidden()) return;
			List<GeoCube> cubes = bone.getCubes();
			int n = cubes.size();
			if (coarse) {
				String name = bone.getName();
				if (name.equals("lance")) return;
				if (!name.equals("seg_7")) n = Math.min(n, 1);
			}
			for (int i = 0; i < n; i++) {
				ps.pushPose();
				renderCube(ps, cubes.get(i), vc, light, overlay, colour);
				ps.popPose();
			}
		}

		@Override
		public RenderType getRenderType(Anim a, ResourceLocation t, @Nullable MultiBufferSource buf, float pt) { return MirrorMaterials.chrome(t); }
	};

	/** The floor: the puddle model. A pool at a spike's foot is its three biggest pieces; the ripple bone is never drawn (it would be a ring of dashes). */
	private static final GeoObjectRenderer<Anim> PUDDLE = new GeoObjectRenderer<>(new GeoModel<Anim>() {
		@Override public ResourceLocation getModelResource(Anim a) { return Maxi.id("geo/mirror_puddle.geo.json"); }
		@Override public ResourceLocation getTextureResource(Anim a) { return Maxi.id("textures/entity/mirror_puddle.png"); }
		@Override public ResourceLocation getAnimationResource(Anim a) { return Maxi.id("animations/mirror_puddle.animation.json"); }
	}) {
		@Override
		public void preRender(PoseStack ps, Anim a, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
		                      boolean isReRender, float pt, int light, int overlay, int colour) {
			super.preRender(ps, a, model, buf, vc, isReRender, pt, light, overlay, colour);
			ps.translate(-0.5f, -0.51f, -0.5f);
		}

		@Override
		public void renderCubesOfBone(PoseStack ps, GeoBone bone, VertexConsumer vc, int light, int overlay, int colour) {
			if (bone.isHidden() || bone.getName().equals("ripple")) return;
			List<GeoCube> cubes = bone.getCubes();
			int n = footOnly ? Math.min(3, cubes.size()) : cubes.size();
			for (int i = 0; i < n; i++) {
				ps.pushPose();
				renderCube(ps, cubes.get(i), vc, light, overlay, colour);
				ps.popPose();
			}
		}

		@Override
		public RenderType getRenderType(Anim a, ResourceLocation t, @Nullable MultiBufferSource buf, float pt) { return MirrorMaterials.chrome(t); }
	};

	private static ChromeState state(int bucket) {
		ChromeState s = STATES[bucket];
		if (s == null) s = STATES[bucket] = new ChromeState().liquid(bucket * STEP);
		return s;
	}

	// ---------------------------------------------------------------- the frame

	public static void render(WorldRenderContext ctx) {
		List<Bloom> list = MirrorBloomClient.BLOOMS;
		if (list.isEmpty()) return;
		PoseStack ps = ctx.matrixStack();
		if (ps == null || Minecraft.getInstance().level == null) return;
		long t0 = ClientPerf.begin();
		float pt = ctx.tickCounter().getGameTimeDeltaPartialTick(false);
		Vec3 cam = ctx.camera().getPosition();
		Frustum fr = ctx.frustum();
		for (int k = 0; k < list.size(); k++) draw(list.get(k), ps, cam, fr, pt);
		ClientPerf.end("MirrorBloomRenderer", t0);
	}

	private static void draw(Bloom b, PoseStack ps, Vec3 cam, @Nullable Frustum fr, float pt) {
		float t = MirrorBloomClient.time(b, pt);
		if (t < 0f) return;
		Spike[] sp = b.spikes;
		int n = sp.length;
		int[] counts = new int[BUCKETS];
		boolean[] coarseOf = new boolean[n];

		// pass 1: what every spike is doing now, and which liquid step it is drawn in (or that it is not drawn)
		for (int i = 0; i < n; i++) {
			Spike s = sp[i];
			b.bucket[i] = -1;
			if (!s.looked || s.skip || t < s.born) continue;
			double bx = b.baseX(s), bz = b.baseZ(s);
			double dx = bx - cam.x, dy = s.groundY - cam.y, dz = bz - cam.z;
			double d2 = dx * dx + dy * dy + dz * dz;
			if (d2 > FAR_CULL * FAR_CULL) continue;
			if (!evaluate(i, b, s, t)) continue;
			int c = i * 5;
			float h = b.cache[c], tk = b.cache[c + 1], tilt = Math.min(86f, s.tilt + b.cache[c + 2]);
			// the box round the spike for the view: base, tip and the thickness
			if (fr != null) {
				float len = s.len * h;
				float rad = 0.35f + s.thick * 0.25f * tk;
				float a = tilt * Mth.DEG_TO_RAD;
				double tx = bx + Mth.sin(a) * s.cos * len, ty = s.groundY + Mth.cos(a) * len, tz = bz + Mth.sin(a) * s.sin * len;
				AABB box = new AABB(Math.min(bx, tx) - rad, Math.min(s.groundY, ty) - 0.5, Math.min(bz, tz) - rad, Math.max(bx, tx) + rad, Math.max(s.groundY, ty) + rad, Math.max(bz, tz) + rad);
				if (!fr.isVisible(box)) continue;
			}
			int bk = Mth.clamp(Math.round(b.cache[c + 4] / STEP), 0, BUCKETS - 1);
			b.bucket[i] = (byte) bk;
			counts[bk]++;
			coarseOf[i] = d2 > NEAR * NEAR;
		}

		// the floor first: the disc and the pools, one scope each
		floor(b, ps, cam, fr, pt, t);

		// the spikes, one scope per liquid step
		for (int bk = 0; bk < BUCKETS; bk++) {
			if (counts[bk] == 0) continue;
			try (ChromeBuffers cb = ChromeBuffers.open(state(bk))) {
				for (int i = 0; i < n; i++) {
					if (b.bucket[i] != bk) continue;
					spike(b, i, ps, cb, cam, pt, coarseOf[i]);
				}
			}
		}
	}

	/** Works out height, thickness, extra tilt, sink and liquid of a spike at tick t of the bloom into the bloom's cache; false if it is gone. */
	private static boolean evaluate(int i, Bloom b, Spike s, float t) {
		float a = t - s.born;
		float melt = (t - s.meltAt) / MirrorBloomSpikes.SAG;
		if (melt >= 1f) return false;
		// the rise (plan): 3 ticks up to 1.18 of its length, back to 0.95 by tick 4.5, settled at 1.0 by tick 6
		float h;
		if (a < 3f) h = 1.18f * MirrorBloomSpikes.easeOutCubic(a / 3f);
		else if (a < 4.5f) h = Mth.lerp(MirrorBloomSpikes.ease((a - 3f) / 1.5f), 1.18f, 0.95f);
		else h = Mth.lerp(MirrorBloomSpikes.ease((a - 4.5f) / 1.5f), 0.95f, 1f);
		float tk = 0.55f + 0.45f * MirrorBloomSpikes.ease(a / 5f);
		float rp = MirrorBloomSpikes.ripple(t, s.r, b.radius);
		h *= 1f + 0.05f * rp;
		// running metal while it rises (1.3), a clean mirror after about 14 ticks (0.25); the ripple of the held forest makes it run again for a moment
		float liquid = Mth.lerp(MirrorBloomSpikes.ease((a - 3f) / 11f), 1.3f, 0.25f) + 0.7f * rp;
		float tilt = 0f, sink = 0f;
		if (melt > 0f) {
			float m = MirrorBloomSpikes.ease(melt);
			h *= 1f - 0.8f * m;
			tk *= 1f + 0.9f * m;
			tilt = 48f * m;
			sink = 0.3f * s.len * m;
			liquid = Math.max(liquid, 0.8f + 0.7f * m);
		}
		if (h < 0.03f) return false;
		int c = i * 5;
		b.cache[c] = h;
		b.cache[c + 1] = tk;
		b.cache[c + 2] = tilt;
		b.cache[c + 3] = sink;
		b.cache[c + 4] = liquid;
		return true;
	}

	private static void spike(Bloom b, int i, PoseStack ps, MultiBufferSource buf, Vec3 cam, float pt, boolean far) {
		Spike s = b.spikes[i];
		int c = i * 5;
		float h = b.cache[c], tk = b.cache[c + 1], tilt = Math.min(86f, s.tilt + b.cache[c + 2]), sink = b.cache[c + 3];
		float th = s.thick * tk;
		ps.pushPose();
		ps.translate(b.baseX(s) - cam.x, s.groundY - sink - 0.03 - cam.y, b.baseZ(s) - cam.z);
		// the model lies along -z: turn it to the outward direction of its ring (-(ang + 90) round the vertical), up out of the floor (90 - tilt
		// about the horizontal), and twist it about its own axis
		ps.mulPose(Axis.YP.rotationDegrees(-(s.ang * Mth.RAD_TO_DEG + 90f)));
		ps.mulPose(Axis.XP.rotationDegrees(90f - tilt));
		ps.mulPose(Axis.ZP.rotationDegrees(s.twist));
		ps.scale(th, th, s.len * h / LANCE_LEN);
		coarse = far;
		try {
			LANCE.render(ps, LANCE_ANIM, buf, null, null, b.light[i], pt);
		} finally {
			coarse = false;
		}
		ps.popPose();
	}

	// ---------------------------------------------------------------- the floor

	private static void floor(Bloom b, PoseStack ps, Vec3 cam, @Nullable Frustum fr, float pt, float t) {
		Vec3 o = b.origin;
		float dr = MirrorBloomSpikes.disc(t, b.radius);
		int originLight = LevelRenderer.getLightColor(b.level, BlockPos.containing(o.x, o.y + 0.5, o.z));
		boolean flooding = t < MirrorBloomSpikes.HOLD_START + 4;
		if (dr > 0.05f) {
			// the disc: one puddle spread wide (the model's pieces overlap into a blob), turned a bit for every bloom
			boolean visible = fr == null || fr.isVisible(new AABB(o.x - dr, o.y - 0.5, o.z - dr, o.x + dr, o.y + 0.6, o.z + dr));
			if (visible) {
				try (ChromeBuffers cb = ChromeBuffers.open(flooding ? FLOOR_FLOOD : FLOOR_CALM)) {
					puddle(ps, cb, o.x - cam.x, o.y + 0.02 - cam.y, o.z - cam.z, dr, 1f, (b.caster * 53) % 360, originLight, pt, false);
				}
			}
		}
		// the pools at the feet of the spikes (and the ones that run back)
		boolean any = false;
		for (int i = 0; i < b.spikes.length && !any; i++) any = b.spikes[i].looked && !b.spikes[i].skip && t >= b.spikes[i].born;
		if (!any) return;
		try (ChromeBuffers cb = ChromeBuffers.open(POOLS)) {
			for (int i = 0; i < b.spikes.length; i++) {
				Spike s = b.spikes[i];
				if (!s.looked || s.skip || t < s.born) continue;
				float size = (0.5f + 0.15f * s.thick) * MirrorBloomSpikes.ease((t - s.born) / 3f);
				double x = b.baseX(s), y = s.groundY, z = b.baseZ(s);
				float melt = (t - s.meltAt) / MirrorBloomSpikes.SAG;
				if (melt > 0f) size *= 1f + 0.35f * MirrorBloomSpikes.ease(melt);
				float sag = MirrorBloomSpikes.sagEnd(s);
				if (t > sag) {
					if (s.slider) {
						Vec3 at = MirrorBloomClient.puddleAt(b, s, t);
						x = at.x; y = at.y; z = at.z;
						float u = Mth.clamp((t - sag) / Math.max(1f, MirrorBloomSpikes.slideEnd(s) - sag), 0f, 1f);
						// it shrinks as it is drawn in, smallest at the walker's feet
						size *= 1f - 0.85f * MirrorBloomSpikes.ease((u - 0.55f) / 0.45f);
						if (t > MirrorBloomSpikes.slideEnd(s)) continue;
					} else {
						size *= 1f - MirrorBloomSpikes.ease((t - sag) / MirrorBloomSpikes.SINK);
					}
				}
				if (size < 0.06f) continue;
				double dx = x - cam.x, dz = z - cam.z;
				if (dx * dx + dz * dz > FAR_CULL * FAR_CULL) continue;
				if (fr != null && !fr.isVisible(new AABB(x - size, y - 0.3, z - size, x + size, y + 0.5, z + size))) continue;
				puddle(ps, cb, dx, y + 0.035 - cam.y, dz, size, 1.4f, s.puddleTurn, b.light[i], pt, true);
			}
		}
	}

	private static void puddle(PoseStack ps, MultiBufferSource buf, double x, double y, double z, float radius, float yScale, float turn, int light, float pt, boolean foot) {
		ps.pushPose();
		ps.translate(x, y, z);
		ps.mulPose(Axis.YP.rotationDegrees(turn));
		float s = radius / PUDDLE_R;
		ps.scale(s, yScale, s);
		footOnly = foot;
		try {
			PUDDLE.render(ps, PUDDLE_ANIM, buf, null, null, light, pt);
		} finally {
			footOnly = false;
		}
		ps.popPose();
	}
}
