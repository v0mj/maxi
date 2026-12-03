package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.paths.mirror.MirrorShowEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Draws the test pieces of the chrome demos (MirrorShowEntity): one Mirror model in chrome, or the owner's own image in a mirror
 * (shape PLAYER). Every piece cycles through forming, standing whole and melting (so a still shows the cyan form front somewhere in
 * the row), each at its own point of the cycle and with its own liquidity (the row steps from a hard blade to flowing metal).
 * With HOLES on, the image of the owner gets spheres cut out that close again (the mastery body, ChromeState.holeWorld).
 */
public class MirrorShowRenderer extends GeoEntityRenderer<MirrorShowEntity> {
	/** One cycle in ticks: forms (first 20 %), stands whole, melts (75-90 %), gone for a moment. */
	private static final float CYCLE = 200f;
	/** Per shape: model scale, lift (blocks above the feet), the model's height in blocks as drawn, tilt about x in degrees (0: as modelled). */
	private static final float[][] LOOK = {
			// puddle, disc, blade, panel, wall, lance, arm_blade, splash
			{1.3f, 0.00f, 0.25f, 0f},
			{1.0f, 1.25f, 1.50f, 0f},
			{1.6f, 1.00f, 1.70f, 90f},
			{1.0f, 0.00f, 2.70f, 0f},
			{0.45f, 0.00f, 1.45f, 0f},
			{0.30f, 0.50f, 2.10f, -35f},
			{1.0f, 1.55f, 1.80f, 0f},
			{1.2f, 0.00f, 0.70f, 0f},
	};

	public MirrorShowRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<MirrorShowEntity>() {
			@Override public ResourceLocation getModelResource(MirrorShowEntity e) { return Maxi.id("geo/mirror_" + name(e) + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(MirrorShowEntity e) { return Maxi.id("textures/entity/mirror_" + name(e) + ".png"); }
			@Override public ResourceLocation getAnimationResource(MirrorShowEntity e) { return Maxi.id("animations/mirror_" + name(e) + ".animation.json"); }
		});
		this.shadowRadius = 0;
	}

	private static String name(MirrorShowEntity e) {
		return MirrorShowEntity.SHAPES[Mth.clamp(e.shape(), 0, MirrorShowEntity.SHAPES.length - 1)];
	}

	private static float ease(float t) { t = Mth.clamp(t, 0f, 1f); return t * t * (3f - 2f * t); }

	/** How formed the piece is now (0..1). */
	private static float form(MirrorShowEntity e, float pt) {
		float u = (((float) e.level().getGameTime() + pt) / CYCLE + e.phase()) % 1f;
		if (u < 0.2f) return ease(u / 0.2f);
		if (u < 0.75f) return 1f;
		if (u < 0.9f) return 1f - ease((u - 0.75f) / 0.15f);
		return 0f;
	}

	@Override
	public void render(MirrorShowEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		int shape = Mth.clamp(e.shape(), 0, MirrorShowEntity.SHAPES.length - 1);
		Vec3 pos = e.getPosition(pt);
		if (e.holes()) { renderHoles(e, pt, light); return; }
		float f = form(e, pt);
		if (shape == MirrorShowEntity.PLAYER) {
			Entity oe = e.level().getEntity(e.ownerId());
			if (!(oe instanceof AbstractClientPlayer o) || f < 0.01f) return;
			// a mirror MIRROR_DISTANCE from the owner towards this piece, which faces the owner: its image stands here
			Vec3 n = forward(e);
			Vec3 q = pos.add(n.scale(MirrorShowEntity.MIRROR_DISTANCE * 0.5));
			ChromeState st = new ChromeState().liquid(e.liquid());
			if (f < 0.999f) st.form(f, pos.y, 1.95f);
			try (ChromeBuffers cb = ChromeBuffers.open(st)) { MirrorImage.draw(o, q, n, (float) (pos.y - o.getPosition(pt).y), pt, cb, light); }
			return;
		}
		if (f < 0.01f) return;
		float[] look = LOOK[Math.min(shape, LOOK.length - 1)];
		ChromeState st = new ChromeState().liquid(e.liquid());
		if (f < 0.999f) st.form(f, pos.y + (look[3] == 0f ? look[1] + lowest(shape) * look[0] : look[1]), look[2]);
		ps.pushPose();
		ps.translate(0, look[1], 0);
		if (look[3] != 0f) ps.mulPose(Axis.XP.rotationDegrees(look[3]));
		ps.scale(look[0], look[0], look[0]);
		try (ChromeBuffers cb = ChromeBuffers.open(st)) { super.render(e, yaw, pt, ps, cb, light); }
		ps.popPose();
	}

	/** The lowest point of a model in blocks (before scaling): where its form front starts. */
	private static float lowest(int shape) {
		return switch (shape) {
			case 1 -> -13.1f / 16f;
			case 6 -> -24.3f / 16f;
			default -> 0f;
		};
	}

	/** Unit vector the piece faces (towards the owner when it was made). */
	private static Vec3 forward(MirrorShowEntity e) {
		double y = Math.toRadians(e.getYRot());
		return new Vec3(-Math.sin(y), 0, Math.cos(y));
	}

	// ---------------------------------------------------------------- the hole test

	/** Where holes may open on the image, as (right, up, forward) offsets from its feet in blocks; the same set the mastery will use. */
	private static final float[][] SPOTS = {
			{0.00f, 1.35f, 0.0f}, {0.18f, 1.10f, 0.0f}, {-0.20f, 1.05f, 0.0f}, {0.38f, 1.20f, 0.0f}, {-0.40f, 1.30f, 0.0f}, {0.00f, 0.85f, 0.0f},
			{0.12f, 0.55f, 0.0f}, {-0.12f, 0.35f, 0.0f}, {0.10f, 1.65f, 0.0f}, {-0.35f, 0.95f, 0.0f}, {0.35f, 0.90f, 0.0f}, {0.00f, 0.15f, 0.0f},
	};

	/** The image of the owner stands whole in the mirror; spheres open in it one after another and close again after 24 ticks. */
	private void renderHoles(MirrorShowEntity e, float pt, int light) {
		Entity oe = e.level().getEntity(e.ownerId());
		if (!(oe instanceof AbstractClientPlayer o)) return;
		Vec3 pos = e.getPosition(pt);
		Vec3 n = forward(e);
		Vec3 q = pos.add(n.scale(MirrorShowEntity.MIRROR_DISTANCE * 0.5));
		Vec3 right = new Vec3(-n.z, 0, n.x);
		ChromeState st = new ChromeState().liquid(0.55f);
		float now = (float) e.level().getGameTime() + pt;
		int count = SPOTS.length;
		float gap = 6f, life = 24f;
		for (int i = 0; i < count; i++) {
			float a = (now - i * gap) % (count * gap);
			if (a < 0 || a >= life) continue;
			float[] s = SPOTS[i];
			Vec3 at = pos.add(right.scale(s[0])).add(0, s[1], 0).add(n.scale(s[2]));
			st.holeWorld(at, 0.3f * ease(a / 3f), a / life);
		}
		try (ChromeBuffers cb = ChromeBuffers.open(st)) { MirrorImage.draw(o, q, n, (float) (pos.y - o.getPosition(pt).y), pt, cb, light); }
	}

	@Override
	protected void applyRotations(MirrorShowEntity e, PoseStack ps, float age, float yaw, float pt, float nativeScale) {
		ps.mulPose(Axis.YP.rotationDegrees(180f - e.getYRot()));
	}
}
