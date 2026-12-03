package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.paths.mirror.MirrorDouble;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Draws a MirrorDouble: the owner's own model, mirrored, in liquid chrome (MirrorImage + ChromeBuffers), and the puddle it rises out
 * of / sinks into / flows as (geo/mirror_puddle.geo.json, also chrome).
 * <ul>
 *   <li>FORM: the puddle spreads (3 ticks), the metal climbs out of it with a bright cyan edge (the form front, 8 ticks), the puddle
 *       sinks away under the standing figure.</li>
 *   <li>STAND: the image, exactly: the owner reflected across the plane half way to the slot. A hit that splashed on it shows as a hole
 *       that closes again (the Task 5 hole API, ChromeState.holeWorld).</li>
 *   <li>SINK: the figure runs down into the floor where it stood (the image is moved to the double's own place), the puddle grows.</li>
 *   <li>FLOW: only the puddle, moving fast along the ground, ripples hard.</li>
 * </ul>
 * The image is drawn from the owner's state of this frame, so it never lags behind a move; only what the double does apart from the
 * owner (the stream, the sinking) uses the entity's own position.
 */
public class MirrorDoubleRenderer extends GeoEntityRenderer<MirrorDouble> {
	/** Client-side length of the forming (the config's mirror_doubles_form_ticks is the server's; 8 is its default). */
	private static final float FORM_TICKS = 8f;
	private static final float BODY_HEIGHT = 1.95f;
	private static final float HIT_TICKS = 20f;

	public MirrorDoubleRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<MirrorDouble>() {
			@Override public ResourceLocation getModelResource(MirrorDouble e) { return Maxi.id("geo/mirror_puddle.geo.json"); }
			@Override public ResourceLocation getTextureResource(MirrorDouble e) { return Maxi.id("textures/entity/mirror_puddle.png"); }
			@Override public ResourceLocation getAnimationResource(MirrorDouble e) { return Maxi.id("animations/mirror_puddle.animation.json"); }
		});
		this.shadowRadius = 0;
	}

	private static float ease(float t) { t = Mth.clamp(t, 0f, 1f); return t * t * (3f - 2f * t); }

	@Override
	public void render(MirrorDouble e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		Entity oe = e.owner();
		if (!(oe instanceof AbstractClientPlayer o)) return;
		float t = (float) (e.level().getGameTime() - e.since()) + pt;
		int mode = e.mode();

		// what shows in each phase: the form of the metal (0 gone .. 1 whole) and the size of the puddle
		float body, pool;
		switch (mode) {
			// a double that has just been made spreads from nothing; one that flowed here arrives as the puddle it was
			case MirrorDouble.FORM -> { body = ease((t - 2f) / (FORM_TICKS - 2f)); pool = e.tickCount < 12 ? ease(t / 3f) : 0.7f + 0.3f * ease(t / 3f); }
			case MirrorDouble.STAND -> { body = 1f; pool = 1f - ease(t / 8f); }
			case MirrorDouble.SINK -> { float k = Mth.clamp(t / MirrorDouble.SINK_TICKS, 0f, 1f); body = 1f - ease(k); pool = 0.25f + 0.75f * ease(k * 1.4f); }
			default -> { body = 0f; pool = 0.85f; }
		}

		Vec3 ent = e.getPosition(pt);
		Vec3 op = o.getPosition(pt);
		boolean exact = mode == MirrorDouble.FORM || mode == MirrorDouble.STAND;
		// where the figure stands: the exact image while it copies the owner, the double's own place while it sinks
		Vec3 img, n;
		float dy;
		if (exact) {
			img = e.imagePos(o, pt);
			n = e.imageNormal(pt);
			dy = Mth.lerp(pt, e.dyO, e.dyC);
		} else {
			Vec3 d = new Vec3(ent.x - op.x, 0, ent.z - op.z);
			img = ent;
			n = d.lengthSqr() < 0.09 ? e.imageNormal(pt) : d.normalize();
			dy = (float) (ent.y - op.y);
		}

		// the puddle
		if (pool > 0.02f) {
			ps.pushPose();
			if (exact) ps.translate(img.x - ent.x, img.y - ent.y, img.z - ent.z);
			float s = pool * (mode == MirrorDouble.FLOW ? 0.8f : 1f);
			ps.scale(s, 0.5f + 0.5f * s, s);
			try (ChromeBuffers cb = ChromeBuffers.open(new ChromeState().liquid(1.3f))) {
				super.render(e, yaw, pt, ps, cb, light);
			}
			ps.popPose();
		}

		// the figure
		if (body > 0.01f) {
			float reach;
			Vec3 q;
			if (exact) {
				reach = Mth.lerp(pt, e.reachO, e.reachC);
				q = new Vec3(op.x + n.x * reach * 0.5, 0, op.z + n.z * reach * 0.5);
			} else {
				double len = Math.sqrt((ent.x - op.x) * (ent.x - op.x) + (ent.z - op.z) * (ent.z - op.z));
				q = new Vec3(op.x + n.x * len * 0.5, 0, op.z + n.z * len * 0.5);
			}
			ChromeState st = new ChromeState().liquid(mode == MirrorDouble.STAND ? 0.35f : 0.9f);
			if (body < 0.999f) st.form(body, img.y, BODY_HEIGHT);
			// a hit that splashed: a hole that opens at once and closes again
			float hit = (float) (e.level().getGameTime() - e.hitTime()) + pt;
			if (hit >= 0 && hit < HIT_TICKS) {
				Vector3f at = e.hitAt();
				st.holeWorld(img.add(at.x, at.y, at.z), 0.3f * ease(hit / 3f), hit / HIT_TICKS);
			}
			try (ChromeBuffers cb = ChromeBuffers.open(st)) {
				MirrorImage.draw(o, q, n, dy, pt, cb, light);
			}
		}
	}

	/** Non-living: GeckoLib does not turn it, and the puddle's turn is the same for ever (it is round). */
	@Override
	protected void applyRotations(MirrorDouble e, PoseStack ps, float age, float yaw, float pt, float nativeScale) {
		ps.mulPose(Axis.YP.rotationDegrees((e.getId() * 47) % 360));
	}
}
