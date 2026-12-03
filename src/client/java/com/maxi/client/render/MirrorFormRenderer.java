package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.MirrorFlowClient;
import com.maxi.paths.mirror.MirrorFormEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * Draws the standing chrome of the Mirror skills (MirrorFormEntity) in the chrome material: the wall (rises, ripples when struck, melts),
 * the lance (a spike scaled to the length it has, running back into the arm at the end), the cabinet's panels (slide in and close),
 * the flow puddle (the walker's own figure melts into it and rises out of it, drawn from the player's model), the cabinet's
 * reflections (the prisoner's own model, mirrored, stepping out of a panel and punching) and the splash crown.
 */
public class MirrorFormRenderer extends GeoEntityRenderer<MirrorFormEntity> {
	private static final float WALL_W = 4.94f, WALL_H = 3.22f, PANEL_W = 1.19f, LANCE_LEN = 12f;
	/** Ticks the cabinet's panels take to slide in (the server's CLOSE is the same). */
	private static final float CLOSE = 8f;
	private static final float MELT_TICKS = 6f, FORM_TICKS = 8f;
	/** Ticks the lance takes to run back into the arm (MirrorLance.RETRACT) and how thick it is at the hand (the model's own width times this). */
	private static final float LANCE_RETRACT = 6f, LANCE_THICK = 1.5f;
	private static final float BODY_HEIGHT = 1.95f;

	// what render() worked out for applyRotations (they run one inside the other, on one thread)
	private float sx = 1f, sy = 1f, sz = 1f, slide;

	public MirrorFormRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new GeoModel<MirrorFormEntity>() {
			@Override public ResourceLocation getModelResource(MirrorFormEntity e) { return Maxi.id("geo/mirror_" + name(e) + ".geo.json"); }
			@Override public ResourceLocation getTextureResource(MirrorFormEntity e) { return Maxi.id("textures/entity/mirror_" + name(e) + ".png"); }
			@Override public ResourceLocation getAnimationResource(MirrorFormEntity e) { return Maxi.id("animations/mirror_" + name(e) + ".animation.json"); }
		});
		this.shadowRadius = 0;
	}

	private static String name(MirrorFormEntity e) {
		return switch (e.kind()) {
			case MirrorFormEntity.WALL -> "wall";
			case MirrorFormEntity.LANCE -> "lance";
			case MirrorFormEntity.PANEL -> "panel";
			case MirrorFormEntity.CROWN -> "splash";
			default -> "puddle";
		};
	}

	private static float ease(float t) { t = Mth.clamp(t, 0f, 1f); return t * t * (3f - 2f * t); }

	/** How long ago (ticks, with the partial tick) the piece was struck; large if never. */
	private static float since(MirrorFormEntity e, float pt) { return (float) (e.level().getGameTime() - e.hitTime()) + pt; }

	@Override
	public void render(MirrorFormEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		sx = sy = sz = 1f;
		slide = 0f;
		switch (e.kind()) {
			case MirrorFormEntity.WALL -> {
				float k = Mth.clamp(1f - since(e, pt) / 12f, 0f, 1f);
				sx = Math.max(0.2f, e.size()) / WALL_W;
				sy = Math.max(0.5f, e.height()) / WALL_H;
				// a struck wall swells a little and runs: more ripple for a moment
				float swell = 1f + 0.035f * k * Mth.sin(since(e, pt) * 2.2f);
				sx *= swell; sy *= swell;
				// it rises as flowing metal and settles into a clean mirror: calm when it stands, rippling again when struck
				float rising = 1f - ease((e.tickCount + pt) / 12f);
				draw(e, yaw, pt, ps, light, new ChromeState().liquid(0.25f + 0.75f * rising + 0.9f * k));
			}
			case MirrorFormEntity.LANCE -> {
				float f = Mth.clamp((float) (e.life() - e.tickCount) - pt, 0f, LANCE_RETRACT) / LANCE_RETRACT;
				sz = Math.max(0.02f, e.size() / LANCE_LEN * ease(f));
				// a thick spike out of the arm: as wide as it is long-thin (the model tapers itself), thinner for the sonic boom and the beam
				sx = sy = LANCE_THICK * Math.max(0.1f, e.height());
				// while it reels, a ripple runs along it every 2 ticks: the metal swells and calms
				float liquid = 0.22f;
				if (e.mode() == MirrorFormEntity.RUN) {
					float ph = ((e.tickCount + pt) % 2f) / 2f;
					liquid = 0.22f + 0.68f * (1f - ph) * (1f - ph);
				}
				draw(e, yaw, pt, ps, light, new ChromeState().liquid(liquid));
			}
			case MirrorFormEntity.PANEL -> {
				float age = e.tickCount + pt;
				slide = (1f - ease(age / CLOSE)) * 1.4f;
				sx = (2f * e.size() + 0.15f) / PANEL_W;
				// the panel between you and the prisoner stays low (you look over it): the box would hide what is in it, the reflections
				sy = Math.max(1f, e.height()) * (1f - 0.62f * nearCamera(e));
				float k = Mth.clamp(1f - since(e, pt) / 12f, 0f, 1f);
				draw(e, yaw, pt, ps, light, new ChromeState().liquid(0.55f + 0.8f * k));
			}
			case MirrorFormEntity.CROWN -> {
				sx = sy = sz = Math.max(0.2f, e.size());
				draw(e, yaw, pt, ps, light, new ChromeState().liquid(1.2f));
			}
			case MirrorFormEntity.FLOW -> flow(e, yaw, pt, ps, light);
			case MirrorFormEntity.CLONE -> clone(e, pt, light);
			default -> {}
		}
	}

	private void draw(MirrorFormEntity e, float yaw, float pt, PoseStack ps, int light, ChromeState st) {
		try (ChromeBuffers cb = ChromeBuffers.open(st)) { super.render(e, yaw, pt, ps, cb, light); }
	}

	// ---------------------------------------------------------------- the flow puddle

	private void flow(MirrorFormEntity e, float yaw, float pt, PoseStack ps, int light) {
		float t = (float) (e.level().getGameTime() - e.since()) + pt;
		float body, pool;
		switch (e.mode()) {
			case MirrorFormEntity.MELT -> { body = 1f - ease(t / MELT_TICKS); pool = ease(t / MELT_TICKS); }
			case MirrorFormEntity.FORM -> { body = ease(t / FORM_TICKS); pool = 1f - ease(t / FORM_TICKS) * 0.9f; }
			// the puddle a wall or a panel rises out of: it spreads in 3 ticks, holds, and sinks away in the last 4
			case MirrorFormEntity.FOOT -> {
				body = 0f;
				float age = e.tickCount + pt, rem = (float) (e.life() - e.tickCount) - pt;
				pool = ease(age / 3f) * ease(rem / 4f);
			}
			default -> { body = 0f; pool = 1f; }
		}
		Vec3 pos = e.getPosition(pt);
		// the puddle: the whole walker's width, spread out
		if (pool > 0.03f) {
			sx = sz = pool * 1.15f * Math.max(0.2f, e.size());
			sy = 0.4f + 0.6f * pool;
			draw(e, yaw, pt, ps, light, new ChromeState().liquid(1.3f));
		}
		// the figure, from the walker's own model (the vanilla one is hidden by MirrorFlowClient)
		Entity oe = e.owner();
		if (body > 0.01f && oe instanceof AbstractClientPlayer o) {
			Vec3 op = o.getPosition(pt);
			// a mirror through the walker's own middle: left and right trade places, which chrome does not show
			float ry = Mth.rotLerp(pt, o.yRotO, o.getYRot()) * Mth.DEG_TO_RAD;
			Vec3 n = new Vec3(Mth.cos(ry), 0, Mth.sin(ry));
			ChromeState st = new ChromeState().liquid(0.9f);
			if (body < 0.999f) st.form(body, op.y, BODY_HEIGHT);
			boolean was = MirrorFlowClient.drawing;
			MirrorFlowClient.drawing = true;
			try (ChromeBuffers cb = ChromeBuffers.open(st)) {
				MirrorImage.draw(o, op, n, 0f, pt, cb, light);
			} finally {
				MirrorFlowClient.drawing = was;
			}
		}
	}

	// ---------------------------------------------------------------- the cabinet's reflection

	/** Where the clone's image stands: it comes out of its panel (the plane of the panel) and walks up to the prisoner, then punches. */
	private void clone(MirrorFormEntity e, float pt, int light) {
		Entity te = e.target();
		if (!(te instanceof LivingEntity t) || !t.isAlive()) return;
		float age = e.tickCount + pt;
		int k = Mth.clamp((int) e.aux(), 0, 3);
		float start = 6f + k * 2.5f;
		float step = ease((age - start) / 8f);
		float remaining = (float) (e.life() - e.tickCount) - pt;
		float sink = 1f - ease((6f - remaining) / 6f);
		float f = Math.min(step, sink);
		if (f < 0.01f) return;
		// from the panel's side towards the prisoner: the entity faces inwards, so the way out is behind it
		double ya = e.getYRot() * Mth.DEG_TO_RAD;
		Vec3 u = new Vec3(Mth.sin((float) ya), 0, -Mth.cos((float) ya)); // from the prisoner to the panel
		float half = e.size();
		float near = Math.min(t.getBbWidth() + 0.35f, half - 0.15f);
		float g = Mth.lerp(step, half + 0.1f, near);
		float since = since(e, pt);
		if (since >= 0f && since < 6f) g -= 0.3f * Mth.sin(since / 6f * Mth.PI); // the lunge of the fist
		Vec3 tp = t.getPosition(pt);
		Vec3 q = tp.add(u.scale(g * 0.5));
		ChromeState st = new ChromeState().liquid(0.55f);
		if (f < 0.999f) st.form(f, tp.y, Math.max(1.0f, t.getBbHeight() + 0.15f));
		try (ChromeBuffers cb = ChromeBuffers.open(st)) { MirrorMobImage.draw(t, q, u, 0f, pt, cb, light); }
	}

	/**
	 * How much a cabinet panel stands between the camera and the prisoner, 0..1 (0 side or behind, 1 right in front): such a panel is drawn
	 * low, so the prisoner and its reflections can be seen over it. Smooth in the angle, so it changes as the camera goes round.
	 */
	private static float nearCamera(MirrorFormEntity e) {
		double ya = e.getYRot() * Mth.DEG_TO_RAD;
		Vec3 u = new Vec3(Mth.sin((float) ya), 0, -Mth.cos((float) ya)); // from the prisoner to this panel
		Vec3 centre = e.position().subtract(u.scale(e.size()));
		Vec3 cam = net.minecraft.client.Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		double dx = cam.x - centre.x, dz = cam.z - centre.z, len = Math.sqrt(dx * dx + dz * dz);
		if (len < 1.0) return 0f;
		double d = (u.x * dx + u.z * dz) / len;
		float k = Mth.clamp((float) ((d - 0.3) / 0.45), 0f, 1f);
		return k * k * (3f - 2f * k);
	}

	// ---------------------------------------------------------------- the model's turn and size

	@Override
	protected void applyRotations(MirrorFormEntity e, PoseStack ps, float age, float yaw, float pt, float nativeScale) {
		float ry = Mth.rotLerp(pt, e.yRotO, e.getYRot());
		if (e.kind() == MirrorFormEntity.FLOW) {
			// the puddle is round: the same turn for ever (it ripples by itself)
			ps.mulPose(Axis.YP.rotationDegrees((e.getId() * 47) % 360));
		} else {
			ps.mulPose(Axis.YP.rotationDegrees(180f - ry));
			// the lance points along its pitch; a crown springs out of a wall as well as out of a floor (its axis tilted from the up axis)
			if (e.kind() == MirrorFormEntity.LANCE || e.kind() == MirrorFormEntity.CROWN) ps.mulPose(Axis.XP.rotationDegrees(-Mth.lerp(pt, e.xRotO, e.getXRot())));
		}
		if (slide != 0f) ps.translate(0, 0, slide);
		if (sx != 1f || sy != 1f || sz != 1f) ps.scale(sx, sy, sz);
	}
}
