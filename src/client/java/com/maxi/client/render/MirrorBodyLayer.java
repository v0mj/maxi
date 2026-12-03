package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.MirrorBodyClient;
import com.maxi.client.perf.ClientPerf;
import com.maxi.client.anim.PlayerRig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtil;

import java.util.HashMap;
import java.util.Map;

/**
 * The Mirror walker's body of chrome, drawn over the player (docs/superpowers/plans/2026-12-03-mirror-path.md, "The chrome body" and the
 * mastery):
 * <ul>
 *   <li>passive: the player's own model again, in chrome where the tier's mask is opaque (MirrorBodyTextures; tiers by path level);</li>
 *   <li>mastery (Flüssiges Metall): the whole body in chrome, the form front climbing from the feet while it forms and sinking while it melts,
 *       the holes of the hits cut out of it (each bound to a bone, so it follows the body), the arm blades on the hands. Once the body
 *       is whole the skin, the second skin layer and the armour are not drawn (MirrorBodyMixin, MirrorArmorMixin): it is smooth metal.</li>
 * </ul>
 * One class for both bodies of a player: the vanilla model (this layer, with the bone matrices from vanillaJoints) and the player rig
 * (PlayerRigRenderer calls {@link #rigPass}). A first-person arm is drawn from MirrorHandMixin. Nothing is drawn inside a chrome scope that is
 * already open (the doubles and the mirror image draw the whole player through it): the chrome material is there anyway.
 */
public class MirrorBodyLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public MirrorBodyLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

	/** How liquid the passive chrome and the mastery body look (ripple strength, ChromeState.liquid). */
	private static final float PASSIVE_LIQUID = 0.55f, BODY_LIQUID = 0.9f;
	/** Height of the form front's climb (the player and a little above, blocks). */
	private static final float FRONT_HEIGHT = 1.95f;

	@Override
	public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer p, float limbSwing, float limbAmount,
	                   float pt, float age, float headYaw, float headPitch) {
		if (p.isInvisible() || p.isSpectator() || buf instanceof ChromeBuffers) return;
		MirrorBodyClient.Body b = MirrorBodyClient.body(p.getId());
		boolean arms = MirrorBodyClient.armsActive(p);
		if (b == null && !arms) return;
		long perfT0 = ClientPerf.begin();
		try {
			PlayerModel<AbstractClientPlayer> m = getParentModel();
			int overlay = LivingEntityRenderer.getOverlayCoords(p, 0);
			float form = b == null ? 0f : MirrorBodyClient.form(b, pt);
			boolean whole = b != null && b.liquid && form >= 0.999f;
			// the passive tier: the skin turned to chrome where the mask is
			if (b != null && b.tier > 0 && !whole) {
				try (ChromeBuffers cb = ChromeBuffers.open(new ChromeState().liquid(PASSIVE_LIQUID))) {
					m.renderToBuffer(ps, cb.getBuffer(MirrorMaterials.chrome(MirrorBodyTextures.mask(b.tier))), light, overlay, -1);
				}
			}
			Map<String, PlayerRigRenderer.Joint> js = null;
			if (b != null && form >= 0.001f) {
				// the liquid body
				js = vanillaJoints(ps, m);
				ChromeState st = state(p, b, form, js, pt);
				ModelPart[] over = {m.hat, m.jacket, m.leftSleeve, m.rightSleeve, m.leftPants, m.rightPants};
				boolean[] was = new boolean[over.length];
				try (ChromeBuffers cb = ChromeBuffers.open(st)) {
					if (whole) for (int i = 0; i < over.length; i++) { was[i] = over[i].visible; over[i].visible = false; }
					try {
						m.renderToBuffer(ps, cb.getBuffer(MirrorMaterials.chromeSolid()), light, overlay, -1);
					} finally {
						if (whole) for (int i = 0; i < over.length; i++) over[i].visible = was[i];
					}
					blades(p, js, cb, light, pt);
				}
			}
			// a skill's arm: turned to liquid chrome from the hand up to the shoulder
			if (arms && !whole) {
				if (js == null) js = vanillaJoints(ps, m);
				for (int side = 0; side < 2; side++) {
					boolean left = side == 1;
					float a = MirrorBodyClient.armChrome(p, left, pt);
					if (a < 0.01f) continue;
					ModelPart arm = left ? m.leftArm : m.rightArm, sleeve = left ? m.leftSleeve : m.rightSleeve;
					try (ChromeBuffers cb = ChromeBuffers.open(armState(p, js, left, a))) {
						drawArm(ps, cb.getBuffer(MirrorMaterials.chromeSolid()), light, overlay, arm, sleeve, a);
					}
				}
			}
		} finally {
			ClientPerf.end("MirrorBodyLayer.render", perfT0);
		}
	}

	/**
	 * The rig's bone matrices for a player drawn by the vanilla model, from its parts as posed this frame (ps: the model's
	 * root). The vanilla model's space is the rig's turned upside down and mirrored (scale -1, -1, 1) with its origin 1.501
	 * above the feet; the forearms and shins ride their whole limb (the vanilla model has no elbows or knees).
	 */
	static Map<String, PlayerRigRenderer.Joint> vanillaJoints(PoseStack ps, net.minecraft.client.model.HumanoidModel<?> m) {
		Map<String, PlayerRigRenderer.Joint> out = new HashMap<>();
		Object[][] map = {{"torso", m.body}, {"head", m.head}, {"right_arm", m.rightArm}, {"right_forearm", m.rightArm}, {"left_arm", m.leftArm},
				{"left_forearm", m.leftArm}, {"right_leg", m.rightLeg}, {"right_shin", m.rightLeg}, {"left_leg", m.leftLeg}, {"left_shin", m.leftLeg}};
		ps.pushPose();
		ps.scale(-1, -1, 1);
		ps.translate(0, -1.501, 0);
		out.put("body", new PlayerRigRenderer.Joint(new Matrix4f(ps.last().pose()), new org.joml.Matrix3f(ps.last().normal()), new Vector3f()));
		ps.popPose();
		for (Object[] e : map) {
			ModelPart part = (ModelPart) e[1];
			ps.pushPose();
			part.translateAndRotate(ps);
			ps.translate(-part.x / 16f, -part.y / 16f, -part.z / 16f);
			ps.scale(-1, -1, 1);
			ps.translate(0, -1.501, 0);
			out.put((String) e[0], new PlayerRigRenderer.Joint(new Matrix4f(ps.last().pose()), new org.joml.Matrix3f(ps.last().normal()), new Vector3f()));
			ps.popPose();
		}
		return out;
	}

	// ---------------------------------------------------------------- the rig

	/**
	 * The same body on the player rig (a Maxi animation runs: PlayerRigRenderer calls this right after the skin pass, with the pose stack
	 * still at the rig's transform and the joints of this frame in PlayerRigRenderer.JOINTS).
	 */
	static void rigPass(AbstractClientPlayer p, PlayerRig rig, PoseStack ps, MultiBufferSource buf, int light, float pt) {
		if (p.isInvisible() || buf instanceof ChromeBuffers) return;
		MirrorBodyClient.Body b = MirrorBodyClient.body(p.getId());
		boolean arms = MirrorBodyClient.armsActive(p);
		if (b == null && !arms) return;
		float form = b == null ? 0f : MirrorBodyClient.form(b, pt);
		boolean whole = b != null && b.liquid && form >= 0.999f;
		if (b != null && b.tier > 0 && !whole) {
			try (ChromeBuffers cb = ChromeBuffers.open(new ChromeState().liquid(PASSIVE_LIQUID))) {
				PlayerRigRenderer.chromePass(ps, rig, cb, MirrorMaterials.chrome(MirrorBodyTextures.mask(b.tier)), light, pt, false);
			}
		}
		Map<String, PlayerRigRenderer.Joint> js = PlayerRigRenderer.JOINTS.getOrDefault(p.getId(), Map.of());
		if (b != null && form >= 0.001f) {
			ChromeState st = state(p, b, form, js, pt);
			try (ChromeBuffers cb = ChromeBuffers.open(st)) {
				PlayerRigRenderer.chromePass(ps, rig, cb, MirrorMaterials.chromeSolid(), light, pt, whole);
				blades(p, js, cb, light, pt);
			}
		}
		// a skill's arm: the rig's upper arm and forearm drawn as liquid chrome, the metal running up from the hand
		if (arms && !whole) {
			for (int side = 0; side < 2; side++) {
				boolean left = side == 1;
				float a = MirrorBodyClient.armChrome(p, left, pt);
				if (a < 0.01f) continue;
				try (ChromeBuffers cb = ChromeBuffers.open(armState(p, js, left, a))) {
					PlayerRigRenderer.armPass(ps, rig, cb, MirrorMaterials.chromeSolid(), left, swellAcross(a), swellAlong(a), light, pt);
				}
			}
		}
	}

	// ---------------------------------------------------------------- first person

	/** The first-person arm of a body that is liquid metal: drawn as chrome in place of the skin (true: handled). */
	public static boolean hand(PlayerRenderer pr, PoseStack ps, int light, AbstractClientPlayer p, ModelPart arm) {
		MirrorBodyClient.Body b = MirrorBodyClient.body(p.getId());
		if (b == null || !b.liquid || MirrorBodyClient.form(b, 0f) < 0.5f) return false;
		setUpHand(pr, p, arm);
		try (ChromeBuffers cb = ChromeBuffers.open(new ChromeState().liquid(BODY_LIQUID))) {
			arm.render(ps, cb.getBuffer(MirrorMaterials.chromeSolid()), light, OverlayTexture.NO_OVERLAY);
		}
		return true;
	}

	/** The first-person arm with the passive tier: the chrome of the mask over the skin the game just drew. */
	public static void handMask(PlayerRenderer pr, PoseStack ps, int light, AbstractClientPlayer p, ModelPart arm, ModelPart sleeve) {
		MirrorBodyClient.Body b = MirrorBodyClient.body(p.getId());
		if (b == null || b.tier <= 0 || (b.liquid && MirrorBodyClient.form(b, 0f) >= 0.5f)) return;
		arm.xRot = 0;
		sleeve.xRot = 0;
		try (ChromeBuffers cb = ChromeBuffers.open(new ChromeState().liquid(PASSIVE_LIQUID))) {
			VertexConsumer vc = cb.getBuffer(MirrorMaterials.chrome(MirrorBodyTextures.mask(b.tier)));
			arm.render(ps, vc, light, OverlayTexture.NO_OVERLAY);
			sleeve.render(ps, vc, light, OverlayTexture.NO_OVERLAY);
		}
	}

	/**
	 * First person, a skill's arm: the chrome arm drawn over the skin arm the game has just drawn, swollen a little, the metal running up
	 * the arm (the front here runs up the screen: the view's own vertical, since the hand is drawn in view space).
	 */
	public static void handPulse(PlayerRenderer pr, PoseStack ps, int light, AbstractClientPlayer p, ModelPart arm, ModelPart sleeve) {
		if (!MirrorBodyClient.armsActive(p)) return;
		PlayerModel<AbstractClientPlayer> model = pr.getModel();
		boolean left = arm == model.leftArm;
		Minecraft mc = Minecraft.getInstance();
		float a = MirrorBodyClient.armChrome(p, left, mc.getTimer().getGameTimeDeltaPartialTick(false));
		if (a < 0.01f) return;
		MirrorBodyClient.Body b = MirrorBodyClient.body(p.getId());
		if (b != null && b.liquid && MirrorBodyClient.form(b, 0f) >= 0.5f) return; // the whole body is metal: hand() drew it
		arm.xRot = 0;
		sleeve.xRot = 0;
		ChromeState st = new ChromeState().liquid(ARM_LIQUID);
		if (a < 0.999f) {
			// the arm's box seen from the camera: how high it reaches on the screen
			ps.pushPose();
			arm.translateAndRotate(ps);
			float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
			for (int i = 0; i < 8; i++) {
				Vector3f c = ps.last().pose().transformPosition(new Vector3f(((i & 1) == 0 ? -3.5f : 1.5f) / 16f, ((i & 2) == 0 ? -2.5f : 10.5f) / 16f, ((i & 4) == 0 ? -2.5f : 2.5f) / 16f));
				lo = Math.min(lo, c.y);
				hi = Math.max(hi, c.y);
			}
			ps.popPose();
			if (hi - lo < 0.3f) hi = lo + 0.3f;
			st.form(a, lo + mc.gameRenderer.getMainCamera().getPosition().y, hi - lo);
		}
		try (ChromeBuffers cb = ChromeBuffers.open(st)) {
			drawArm(ps, cb.getBuffer(MirrorMaterials.chromeSolid()), light, OverlayTexture.NO_OVERLAY, arm, sleeve, a);
		}
	}

	// ---------------------------------------------------------------- the arm morph

	/** How liquid the arm looks (the ripple). */
	private static final float ARM_LIQUID = 0.7f;

	/** The chrome arm is a little swollen: across (the hand grows about a quarter) and along. */
	private static float swellAcross(float a) { return 1f + 0.08f * a; }
	private static float swellAlong(float a) { return 1f + 0.03f * a; }

	/** Draws the arm and its sleeve (the second skin layer, which lies over the arm) as chrome, swollen about the shoulder. */
	private static void drawArm(PoseStack ps, VertexConsumer vc, int light, int overlay, ModelPart arm, ModelPart sleeve, float a) {
		float ax = arm.xScale, ay = arm.yScale, az = arm.zScale, sx = sleeve.xScale, sy = sleeve.yScale, sz = sleeve.zScale;
		float across = swellAcross(a), along = swellAlong(a);
		arm.xScale = ax * across; arm.yScale = ay * along; arm.zScale = az * across;
		sleeve.xScale = sx * across; sleeve.yScale = sy * along; sleeve.zScale = sz * across;
		try {
			arm.render(ps, vc, light, overlay);
			sleeve.render(ps, vc, light, overlay); // (ModelPart skips it when the sleeve is switched off)
		} finally {
			arm.xScale = ax; arm.yScale = ay; arm.zScale = az;
			sleeve.xScale = sx; sleeve.yScale = sy; sleeve.zScale = sz;
		}
	}

	/**
	 * The chrome state of a skill's arm: while the metal is still running (a below 1) a form front that climbs the arm from the hand end
	 * to the shoulder end. The front is a height in the world (camera relative), as it is for the body: from the lower of the two ends to
	 * the higher, a little more than the arm's own thickness when it lies level.
	 */
	private static ChromeState armState(AbstractClientPlayer p, Map<String, PlayerRigRenderer.Joint> js, boolean left, float a) {
		ChromeState st = new ChromeState().liquid(ARM_LIQUID);
		if (a >= 0.999f) return st;
		PlayerRigRenderer.Joint ja = js.get(left ? "left_arm" : "right_arm"), jf = js.get(left ? "left_forearm" : "right_forearm");
		if (ja == null || jf == null) return st;
		boolean slim = p.getSkin().model() == PlayerSkin.Model.SLIM;
		float cx = (slim ? 5.5f : 6f) / 16f;
		float x = left ? -cx : cx;
		float yShoulder = ja.pose().transformPosition(new Vector3f(x, 24f / 16f, 0f)).y;
		float yHand = jf.pose().transformPosition(new Vector3f(x, 12f / 16f, 0f)).y;
		float lo = Math.min(yHand, yShoulder) - 0.15f, hi = Math.max(yHand, yShoulder) + 0.15f;
		if (hi - lo < 0.5f) { float mid = (hi + lo) / 2f; lo = mid - 0.25f; hi = mid + 0.25f; }
		st.form(a, lo + Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().y, hi - lo);
		return st;
	}

	private static void setUpHand(PlayerRenderer pr, AbstractClientPlayer p, ModelPart arm) {
		PlayerModel<AbstractClientPlayer> model = pr.getModel();
		model.attackTime = 0.0F;
		model.crouching = false;
		model.swimAmount = 0.0F;
		model.setupAnim(p, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
		arm.xRot = 0.0F;
	}

	// ---------------------------------------------------------------- state, holes

	/** The chrome state of the liquid body: the front while it forms or melts, the holes of the hits that have not closed yet. */
	private static ChromeState state(AbstractClientPlayer p, MirrorBodyClient.Body b, float form, Map<String, PlayerRigRenderer.Joint> js, float pt) {
		ChromeState st = new ChromeState().liquid(BODY_LIQUID);
		if (form < 0.999f) st.form(form, Mth.lerp(pt, p.yo, p.getY()), FRONT_HEIGHT);
		holes(st, b, js, pt);
		return st;
	}

	/** Rest-space boxes of the bones (blocks, the rig's own coordinates: right is +x, the front -z): minX, maxX, minY, maxY, minZ, maxZ. */
	private static final Map<String, float[]> BOXES = new HashMap<>();
	static {
		box("head", -4, 4, 24, 32, -4, 4);
		box("torso", -4, 4, 12, 24, -2, 2);
		box("right_arm", 4, 8, 18, 24, -2, 2);
		box("right_forearm", 4, 8, 12, 18, -2, 2);
		box("left_arm", -8, -4, 18, 24, -2, 2);
		box("left_forearm", -8, -4, 12, 18, -2, 2);
		box("right_leg", 0, 4, 6, 12, -2, 2);
		box("right_shin", 0, 4, 0, 6, -2, 2);
		box("left_leg", -4, 0, 6, 12, -2, 2);
		box("left_shin", -4, 0, 0, 6, -2, 2);
	}

	private static void box(String bone, float x0, float x1, float y0, float y1, float z0, float z1) {
		BOXES.put(bone, new float[]{x0 / 16f, x1 / 16f, y0 / 16f, y1 / 16f, z0 / 16f, z1 / 16f});
	}

	/** Adds the holes that are open: radius from the sent size and how far the hole has flowed shut (opens at once, then shuts, slowing down). */
	private static void holes(ChromeState st, MirrorBodyClient.Body b, Map<String, PlayerRigRenderer.Joint> js, float pt) {
		if (b.holes.isEmpty() || js.isEmpty()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		float life = MirrorBodyClient.holeTicks();
		for (MirrorBodyClient.Hole h : b.holes) {
			float age = (float) (mc.level.getGameTime() - h.t0) + pt;
			if (age < 0 || age > life) continue;
			if (h.bone == null && !bind(h, js)) continue;
			PlayerRigRenderer.Joint j = js.get(h.bone);
			if (j == null) continue;
			float open = Mth.clamp(age / MirrorBodyClient.OPEN_TICKS, 0f, 1f);
			open = open * (2f - open); // fast
			float x = Mth.clamp((age - MirrorBodyClient.OPEN_TICKS) / (life - MirrorBodyClient.OPEN_TICKS), 0f, 1f);
			float shut = (float) Math.pow(1f - x, 1.6);
			float r = h.radius * open * shut;
			if (r < 0.015f) continue;
			PoseStack at = new PoseStack();
			at.last().pose().set(j.pose());
			at.last().normal().set(j.normal());
			// the pose carries the player scale (0.9375): the radius is meant in blocks
			st.hole(at, h.ax, h.ay, h.az, r / 0.9375f, Mth.clamp(age / life, 0f, 1f));
		}
	}

	/**
	 * Binds a hole to the bone it landed on: the bone whose rest box (seen through that bone's pose of this frame) is nearest to the
	 * spot, and the spot in that box's space. From then on it follows the bone.
	 */
	private static boolean bind(MirrorBodyClient.Hole h, Map<String, PlayerRigRenderer.Joint> js) {
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		Vector3f c = new Vector3f((float) (h.world.x - cam.x), (float) (h.world.y - cam.y), (float) (h.world.z - cam.z));
		String best = null;
		float bd = Float.MAX_VALUE;
		Vector3f bl = null;
		for (Map.Entry<String, float[]> e : BOXES.entrySet()) {
			PlayerRigRenderer.Joint j = js.get(e.getKey());
			if (j == null) continue;
			Vector3f l = new Matrix4f(j.pose()).invert().transformPosition(c, new Vector3f());
			float[] b = e.getValue();
			float dx = Math.max(Math.max(b[0] - l.x, l.x - b[1]), 0f), dy = Math.max(Math.max(b[2] - l.y, l.y - b[3]), 0f), dz = Math.max(Math.max(b[4] - l.z, l.z - b[5]), 0f);
			float d = dx * dx + dy * dy + dz * dz;
			if (d < bd) { bd = d; best = e.getKey(); bl = l; }
		}
		if (best == null) return false;
		float[] b = BOXES.get(best);
		h.ax = Mth.clamp(bl.x, b[0] - 0.04f, b[1] + 0.04f);
		h.ay = Mth.clamp(bl.y, b[2] - 0.04f, b[3] + 0.04f);
		h.az = Mth.clamp(bl.z, b[4] - 0.04f, b[5] + 0.04f);
		h.bone = best;
		return true;
	}

	// ---------------------------------------------------------------- the arm blades

	/** Length of the blade model (px, past the hand) in blocks. */
	private static final float BLADE_LENGTH = 24.35f / 16f;

	private static final class BladeAnim implements GeoAnimatable {
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
		@Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}
		@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
		@Override public double getTick(Object o) { return RenderUtil.getCurrentTick(); }
	}

	private static final BladeAnim BLADE_ANIM = new BladeAnim();
	/** How far out the blade being drawn is (scale along its length). */
	private static float bladeScale = 1f;

	private static final GeoObjectRenderer<BladeAnim> BLADE = new GeoObjectRenderer<>(new GeoModel<BladeAnim>() {
		@Override public ResourceLocation getModelResource(BladeAnim a) { return Maxi.id("geo/mirror_arm_blade.geo.json"); }
		@Override public ResourceLocation getTextureResource(BladeAnim a) { return Maxi.id("textures/entity/mirror_arm_blade.png"); }
		@Override public ResourceLocation getAnimationResource(BladeAnim a) { return Maxi.id("animations/mirror_arm_blade.animation.json"); }
	}) {
		@Override
		public void preRender(PoseStack ps, BladeAnim a, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
		                      boolean isReRender, float pt, int light, int overlay, int colour) {
			super.preRender(ps, a, model, buf, vc, isReRender, pt, light, overlay, colour);
			ps.translate(-0.5f, -0.51f, -0.5f); // the object renderer centres on a block; the blade's root is the hand
		}

		@Override
		public void renderRecursively(PoseStack ps, BladeAnim a, GeoBone bone, RenderType rt, MultiBufferSource buf, VertexConsumer vc,
		                              boolean isReRender, float pt, int light, int overlay, int colour) {
			if (bone.getName().equals("steel")) {
				// the blade runs out of the cuff along the arm and back
				ps.pushPose();
				ps.scale(1f, Math.max(0.02f, bladeScale), 1f);
				super.renderRecursively(ps, a, bone, rt, buf, vc, isReRender, pt, light, overlay, colour);
				ps.popPose();
				return;
			}
			super.renderRecursively(ps, a, bone, rt, buf, vc, isReRender, pt, light, overlay, colour);
		}

		@Override
		public RenderType getRenderType(BladeAnim a, ResourceLocation t, @Nullable MultiBufferSource buf, float pt) { return MirrorMaterials.chrome(t); }
	};

	/** Draws the blades that are out (each swing, and the flourish when the body has just formed) on the forearm bones, in the open chrome scope. */
	private static void blades(AbstractClientPlayer p, Map<String, PlayerRigRenderer.Joint> js, MultiBufferSource buf, int light, float pt) {
		if (js.isEmpty()) return;
		boolean slim = p.getSkin().model() == PlayerSkin.Model.SLIM;
		float cx = (slim ? 5.5f : 6f) / 16f;
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		float feetY = (float) (Mth.lerp(pt, p.yo, p.getY()) - cam.y);
		for (int side = 0; side < 2; side++) {
			boolean left = side == 1;
			float a = MirrorBodyClient.blade(p, left, pt);
			if (a < 0.02f) continue;
			PlayerRigRenderer.Joint j = js.get(left ? "left_forearm" : "right_forearm");
			if (j == null) continue;
			PoseStack bp = new PoseStack();
			bp.last().pose().set(j.pose());
			bp.last().normal().set(j.normal());
			bp.translate(left ? -cx : cx, 12f / 16f, 0f); // the hand: the end of the forearm
			// the blade must not go through the floor: it is only as long as the room below the hand allows
			Matrix4f pose = bp.last().pose();
			Vector3f hand = pose.transformPosition(new Vector3f());
			Vector3f dir = pose.transformDirection(new Vector3f(0, -1, 0));
			float len = dir.length();
			if (len > 1e-4f) dir.div(len);
			float room = dir.y < -0.05f ? (hand.y - feetY - 0.03f) / -dir.y : Float.MAX_VALUE;
			bladeScale = Mth.clamp(room / (BLADE_LENGTH * 0.9375f), 0.12f, 1f) * (a * a * (3f - 2f * a));
			BLADE.render(bp, BLADE_ANIM, buf, null, null, light, pt);
		}
	}
}
