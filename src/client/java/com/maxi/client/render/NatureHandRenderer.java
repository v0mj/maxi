package com.maxi.client.render;

import com.maxi.paths.nature.NatureHandEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The nature hand, built entirely from leaf blocks: a leafy arm growing out of the owner's back and
 * a hand of azalea leaves and moss whose fingers bend joint by joint as it grips.
 */
public class NatureHandRenderer extends EntityRenderer<NatureHandEntity> {
	private static final BlockState LEAF = Blocks.AZALEA_LEAVES.defaultBlockState(),
			BLOOM = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState(),
			OAK = Blocks.OAK_LEAVES.defaultBlockState(),
			MOSS = Blocks.MOSS_BLOCK.defaultBlockState();
	/** x position, segment lengths per finger (index .. pinky). */
	private static final float[] FX = {0.27f, 0.09f, -0.09f, -0.27f};
	private static final float[][] SEG = {{0.2f, 0.17f, 0.14f}, {0.22f, 0.19f, 0.15f}, {0.2f, 0.17f, 0.14f}, {0.16f, 0.14f, 0.12f}};
	private final BlockRenderDispatcher br;

	/** Client-only animation state: smoothed transform plus one damped spring per finger. */
	private static final class Anim {
		Vec3 pos, dir;
		float roll, grow;
		final float[] curl = new float[5], vel = new float[5];
		long last;
	}
	private final java.util.Map<NatureHandEntity, Anim> anims = new java.util.WeakHashMap<>();

	private static float rollTo(float from, float to, float k) {
		return from + Mth.wrapDegrees(to - from) * k;
	}

	public NatureHandRenderer(EntityRendererProvider.Context ctx) {
		super(ctx);
		br = ctx.getBlockRenderDispatcher();
	}

	@Override
	public boolean shouldRender(NatureHandEntity e, Frustum f, double x, double y, double z) { return true; }

	/** A leaf cube of the given size centred on the current origin. */
	private void cube(PoseStack ps, MultiBufferSource buf, BlockState s, float sx, float sy, float sz, int light) {
		ps.pushPose();
		ps.scale(sx, sy, sz);
		ps.translate(-0.5, -0.5, -0.5);
		br.renderSingleBlock(s, ps, buf, light, OverlayTexture.NO_OVERLAY);
		ps.popPose();
	}

	private void cubeAt(PoseStack ps, MultiBufferSource buf, BlockState s, double x, double y, double z, float size, float yaw, int light) {
		ps.pushPose();
		ps.translate(x, y, z);
		ps.mulPose(Axis.YP.rotationDegrees(yaw));
		cube(ps, buf, s, size, size, size, light);
		ps.popPose();
	}

	private static Vec3 bezier(Vec3 a, Vec3 c1, Vec3 c2, Vec3 b, double t) {
		double u = 1 - t;
		return a.scale(u * u * u).add(c1.scale(3 * u * u * t)).add(c2.scale(3 * u * t * t)).add(b.scale(t * t * t));
	}

	/** One finger: segments chained from the current origin along -Z, each joint bent toward the palm (-Y). */
	private void finger(PoseStack ps, MultiBufferSource buf, float[] seg, float width, float[] bend, int light) {
		ps.pushPose();
		for (int k = 0; k < seg.length; k++) {
			ps.mulPose(Axis.XN.rotation(bend[k]));
			float w = width * (1 - k * 0.14f);
			ps.pushPose();
			ps.translate(0, 0, -seg[k] / 2);
			cube(ps, buf, k == seg.length - 1 ? BLOOM : (k == 0 ? OAK : LEAF), w, w, seg[k] + 0.03f, light);
			ps.popPose();
			ps.translate(0, 0, -seg[k]);
		}
		ps.popPose();
	}

	@Override
	public void render(NatureHandEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		Entity owner = e.level().getEntity(e.owner());
		float t = e.tickCount + pt;

		// ---- smooth everything per frame (exponential follow + springs) so motion is fluid
		Anim a = anims.computeIfAbsent(e, k -> new Anim());
		long now = System.nanoTime();
		float dt = a.last == 0 ? 0 : Math.min(0.1f, (now - a.last) / 1e9f);
		a.last = now;
		Vec3 targetPos = e.getPosition(pt);
		Vec3 targetDir = Vec3.directionFromRotation(e.getViewXRot(pt), e.getViewYRot(pt));
		boolean holding = e.state() == NatureHandEntity.HOLD;
		boolean throwing = e.state() == NatureHandEntity.THROW;
		if (a.pos == null) { a.pos = targetPos; a.dir = targetDir; a.roll = e.roll(); }
		float kp = 1 - (float) Math.exp(-(throwing ? 45 : holding ? 22 : 13) * dt), kd = 1 - (float) Math.exp(-(throwing ? 30 : 11) * dt);
		a.pos = a.pos.lerp(targetPos, kp);
		Vec3 nd = a.dir.lerp(targetDir, kd);
		a.dir = nd.lengthSqr() < 1e-6 ? targetDir : nd.normalize();
		a.roll = rollTo(a.roll, e.roll(), 1 - (float) Math.exp(-(throwing ? 25 : 9) * dt));
		a.grow += (Mth.clamp(e.growth(), 0, 1) - a.grow) * (1 - (float) Math.exp(-8 * dt));
		float goal = Mth.clamp(e.curl(), 0, 1);
		for (int i = 0; i < 5; i++) {
			float k = 150 + i * 28, c = 2 * (float) Math.sqrt(k) * 0.55f;
			float acc = k * (goal - a.curl[i]) - c * a.vel[i];
			a.vel[i] += acc * dt;
			a.curl[i] += a.vel[i] * dt;
		}
		float grow = a.grow;
		if (grow <= 0.01f && e.growth() <= 0.01f) return;
		Vec3 shift = a.pos.subtract(targetPos);
		ps.pushPose();
		ps.translate(shift.x, shift.y, shift.z);
		Vec3 wrist = a.pos;
		Vec3 handDir = a.dir;
		// first person: never draw leaves right in front of the owner's own camera
		var mc = net.minecraft.client.Minecraft.getInstance();
		boolean ownView = owner != null && owner == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
		Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();

		// --- leafy arm from between the shoulder blades, arcing over the shoulder to the wrist
		if (owner != null) {
			float oy = Mth.rotLerp(pt, owner.yRotO, owner.getYRot());
			Vec3 fwd = new Vec3(-Mth.sin(oy * Mth.DEG_TO_RAD), 0, Mth.cos(oy * Mth.DEG_TO_RAD));
			Vec3 back = owner.getPosition(pt).add(0, owner.getBbHeight() * 0.78, 0).subtract(fwd.scale(0.3)).subtract(wrist);
			Vec3 c1 = back.subtract(fwd.scale(0.9)).add(0, 0.8, 0);
			Vec3 c2 = handDir.scale(-1.2).add(0, 0.4, 0);
			double len = back.length() + 1.5;
			int n = Math.max(6, (int) (len / 0.2));
			int shown = (int) Math.ceil(n * grow);
			for (int i = 0; i <= shown; i++) {
				double f = i / (double) n;
				double sway = Math.sin(t * 0.22 - i * 0.45) * 0.06 * Math.sin(f * Math.PI);
				Vec3 p = bezier(back, c1, c2, Vec3.ZERO, f).add(fwd.scale(sway)).add(0, Math.sin(t * 0.15 + i * 0.6) * 0.03, 0);
				float size = (float) (0.3 - 0.08 * f);
				if (ownView && wrist.add(p).distanceTo(cam) < 1.6) continue;
				cubeAt(ps, buf, i % 5 == 2 ? MOSS : (i % 2 == 0 ? LEAF : OAK), p.x, p.y, p.z, size, i * 37 + t * 0.5f, light);
				// a second twisting strand around the first
				double ang = i * 0.9 + t * 0.05;
				cubeAt(ps, buf, i % 7 == 3 ? BLOOM : LEAF, p.x + Math.cos(ang) * size * 0.45, p.y + Math.sin(ang) * size * 0.45, p.z, size * 0.55f, i * 53, light);
			}
		}

		// --- the hand
		if (ownView && wrist.distanceTo(cam) < 1.4) { ps.popPose(); return; }
		boolean idle = e.state() == NatureHandEntity.IDLE || e.state() == NatureHandEntity.RETURN;
		float sc = NatureHandEntity.SCALE * (0.25f + 0.75f * grow);
		ps.pushPose();
		SpellRenderers.face(ps, handDir);
		ps.mulPose(Axis.ZP.rotationDegrees(a.roll));
		ps.translate(0, Mth.sin(t * 0.09f) * 0.02, 0);
		ps.scale(sc, sc, sc);

		// wrist: a cuff of leaves and moss behind the palm
		for (int i = 0; i < 4; i++) {
			float ca = i * Mth.HALF_PI + 0.4f;
			cubeAt(ps, buf, i % 2 == 0 ? MOSS : LEAF, Mth.cos(ca) * 0.1, Mth.sin(ca) * 0.08, 0.12, 0.2f, i * 40, light);
		}
		// palm: a 3x3 slab of leaf blocks, mossy on the back, blossoms here and there
		for (int x = -1; x <= 1; x++) {
			for (int z = 0; z < 3; z++) {
				double px = x * 0.2, pz = -0.08 - z * 0.2;
				cubeAt(ps, buf, (x + z) % 2 == 0 ? LEAF : OAK, px, 0, pz, 0.23f, (x * 3 + z) * 11, light);
				if ((x == 0 && z == 1) || (x == 1 && z == 0)) cubeAt(ps, buf, MOSS, px, 0.1, pz, 0.14f, 20, light);
			}
		}
		cubeAt(ps, buf, BLOOM, -0.18, 0.1, -0.45, 0.1f, 30, light);

		// four fingers along the front edge of the palm
		for (int f = 0; f < 4; f++) {
			float wig = idle ? Mth.sin(t * 0.12f + f * 0.9f) * 0.1f : 0;
			float curl = a.curl[f];
			float stagger = 1 + f * 0.06f;
			float[] bend = {curl * 0.95f * stagger + wig, curl * 1.15f * stagger + wig * 1.3f, curl * 0.95f + wig};
			ps.pushPose();
			ps.translate(FX[f] * 1.0f, 0, -0.62);
			ps.mulPose(Axis.YP.rotation((1 - curl) * (f - 1.5f) * -0.09f));
			finger(ps, buf, SEG[f], 0.13f, bend, light);
			ps.popPose();
		}
		// thumb on the side, swinging across the palm as it closes
		ps.pushPose();
		ps.translate(0.33, 0, -0.18);
		float tc = a.curl[4];
		ps.mulPose(Axis.YP.rotation(Mth.lerp(Mth.clamp(tc, 0, 1), -0.6f, 0.35f)));
		finger(ps, buf, new float[]{0.17f, 0.14f}, 0.14f, new float[]{tc * 0.55f, tc * 0.9f}, light);
		ps.popPose();

		ps.popPose();
		ps.popPose();
	}

	@Override
	public ResourceLocation getTextureLocation(NatureHandEntity e) { return TextureAtlas.LOCATION_BLOCKS; }
}
