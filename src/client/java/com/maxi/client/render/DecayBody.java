package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.fx.DecayClient;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;
import software.bernie.geckolib.util.RenderUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * A rotting player's body with chunks of it really gone (tools/gen_decay_carve.js, blockbench/decay_carve.bbmodel): in
 * place of the player's own model two carved models are drawn on its bones, whether the vanilla model holds them or the rig:
 * - geo/decay_shell_<tier>[_slim]: the skin that is left (base and outer layer), in the player's own skin;
 * - geo/decay_anat_<tier>[_slim]: what the holes show, with depth: cavity walls of raw and dark muscle, bone, brain, and the
 *   ribs, teeth, jaw, hand and limb bones and the brain that sit in them (textures/entity/decay_anatomy.png).
 * The tier is the worse of a Decay walker's own rot (path level, DecayClient.tier) and, for any body under someone's decay,
 * how much of its life is gone (players in PvP, zombies and husks: the same build and skin layout as a player); when it
 * rots a tier further, the chunks that go fall off it. Rot never hinders its walker, it only shows.
 */
public final class DecayBody {
	private DecayBody() {}

	static final ResourceLocation ANATOMY = Maxi.id("textures/entity/decay_anatomy.png");
	static final Set<String> RIG_BONES = Set.of("body", "torso", "head", "right_arm", "right_forearm", "left_arm", "left_forearm",
			"right_leg", "right_shin", "left_leg", "left_shin");

	/** The id of the body whose own parts LivingRendererDecayMixin has hidden this draw (DecayLayer draws it carved), or -1. */
	public static int hidden = -1;

	/**
	 * How far a body is carved, 0 (whole) .. 4. A creature under someone's decay rots as its life runs out: a quarter of its
	 * health gone per tier, all the way down when it dies. A Decay walker's own body rots by path level (and never hinders it).
	 */
	public static int tier(LivingEntity e) {
		int own = e instanceof Player ? DecayClient.tier(e.getId()) : 0;
		return Math.max(own, healthTier(e));
	}

	/** The rot of a creature under decay by how much of its life is gone (0 when it carries no decay). */
	public static int healthTier(LivingEntity e) {
		if (DecayClient.intensity(e.getId()) <= 0.5f && !(e.isDeadOrDying() && DecayClient.wasRotting(e.getId()))) return 0;
		if (e.isDeadOrDying()) return 4;
		float lost = 1 - e.getHealth() / Math.max(1, e.getMaxHealth());
		return Math.min(4, 1 + (int) (lost * 4));
	}

	/** Whether a body can be drawn carved: players, and zombies and husks (the player's build and skin layout), not as babies. */
	public static boolean carvable(LivingEntity e) {
		if (e instanceof Player) return true;
		return (e instanceof net.minecraft.world.entity.monster.Zombie z) && !z.isBaby()
				&& !(e instanceof net.minecraft.world.entity.monster.ZombieVillager) && !(e instanceof net.minecraft.world.entity.monster.Drowned);
	}

	static final class Anim implements GeoAnimatable {
		private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
		@Override public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}
		@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
		@Override public double getTick(Object o) { return RenderUtil.getCurrentTick(); }
	}

	private static final Anim ANIM = new Anim();
	private static Map<String, PlayerRigRenderer.Joint> joints;
	private static ResourceLocation geo;
	private static ResourceLocation tex;
	/** How far the chunks falling off are (0..1), while a fall model is drawn; -1 otherwise. */
	private static float fall = -1;

	/** Ticks the chunks take to tear loose, fall and crumble when the body rots a tier further. */
	static final int FALL_TICKS = 34;
	/** Per player: the tier drawn, the tier it came from, the age it changed at. */
	private static final Map<Integer, int[]> SEEN = new HashMap<>();

	private static final GeoObjectRenderer<Anim> PASS = new GeoObjectRenderer<>(new GeoModel<Anim>() {
		@Override public ResourceLocation getModelResource(Anim a) { return geo; }
		@Override public ResourceLocation getTextureResource(Anim a) { return tex; }
		@Override public ResourceLocation getAnimationResource(Anim a) { return Maxi.id("animations/decay_head.animation.json"); }
	}) {
		@Override
		public void renderRecursively(PoseStack ps, Anim a, GeoBone bone, RenderType rt, MultiBufferSource buf, VertexConsumer vc,
		                              boolean isReRender, float pt, int light, int overlay, int colour) {
			if (fall >= 0 && bone.getName().matches("c\\d+") && !chunk(bone)) return;
			if (!RIG_BONES.contains(bone.getName())) { super.renderRecursively(ps, a, bone, rt, buf, vc, isReRender, pt, light, overlay, colour); return; }
			PlayerRigRenderer.Joint j = joints.get(bone.getName());
			if (j == null) return;
			ps.pushPose();
			ps.last().pose().set(j.pose());
			ps.last().normal().set(j.normal());
			for (GeoBone child : bone.getChildBones()) renderRecursively(ps, a, child, rt, buf, vc, isReRender, pt, light, overlay, colour);
			ps.popPose();
		}

		@Override
		public RenderType getRenderType(Anim a, ResourceLocation t, @Nullable MultiBufferSource buf, float pt) { return RenderType.entityTranslucent(t); }
	};

	/**
	 * A chunk falling off (bone c<n> of geo/decay_fall_skin / decay_fall_flesh): it shudders as it tears loose, then drops,
	 * tumbles and crumbles to nothing; each chunk on its own little delay and spin. False once it is gone.
	 */
	private static boolean chunk(GeoBone b) {
		int h = b.getName().hashCode() * 0x9E3779B1;
		float delay = ((h >>> 8) & 7) / 7f * 0.3f, u = Math.max(0, (fall - delay) / (1 - 0.3f));
		if (u >= 1) return false;
		float side = ((h >>> 3) & 1) == 0 ? 1 : -1, d = Math.max(0, (u - 0.18f) / 0.82f);
		float shake = u < 0.18f ? (float) Math.sin(fall * 140 + h) * 0.25f : 0;
		b.setPosX(shake + side * d * 3);
		b.setPosY(-d * d * 22);
		b.setPosZ(((h >>> 5) & 1) == 0 ? -d * 2.5f : d * 1.5f);
		b.setRotX(d * 1.8f * side);
		b.setRotZ(d * 1.2f * -side);
		float k = 1 - (float) Math.pow(d, 1.6);
		b.setScaleX(k); b.setScaleY(k); b.setScaleZ(k);
		return k > 0.03f;
	}

	/** Draws a player's carved body on the given joints (rig bone name -> matrix at that bone, as the rig would draw it). */
	static void render(AbstractClientPlayer p, int tier, Map<String, PlayerRigRenderer.Joint> js, MultiBufferSource buf, int light) {
		render(p, p.getSkin().texture(), p.getSkin().model() == PlayerSkin.Model.SLIM, tier, js, buf, light);
	}

	/** Draws a carved body in its own skin (a player's skin, a zombie's texture) on the given joints. */
	static void render(LivingEntity p, ResourceLocation skinTex, boolean isSlim, int tier, Map<String, PlayerRigRenderer.Joint> js, MultiBufferSource buf, int light) {
		joints = js;
		String slim = isSlim ? "_slim" : "";
		String sfx = tier + slim;
		PoseStack ps = new PoseStack();
		geo = Maxi.id("geo/decay_shell_" + sfx + ".geo.json");
		tex = skinTex;
		PASS.render(ps, ANIM, buf, null, null, light, 0);
		geo = Maxi.id("geo/decay_anat_" + sfx + ".geo.json");
		tex = ANATOMY;
		PASS.render(ps, ANIM, buf, null, null, light, 0);
		// the flesh that has just come away: chunks of the last tiers falling off
		var mc = net.minecraft.client.Minecraft.getInstance();
		float age = p.tickCount + mc.getTimer().getGameTimeDeltaPartialTick(false);
		int[] seen = SEEN.computeIfAbsent(p.getId(), k -> new int[]{tier, tier, -1000});
		if (tier > seen[0]) { seen[1] = seen[0]; seen[0] = tier; seen[2] = p.tickCount; torn(p); }
		else if (tier < seen[0]) { seen[0] = seen[1] = tier; seen[2] = -1000; }
		float f = (age - seen[2]) / FALL_TICKS;
		if (f < 0 || f >= 1) return;
		fall = f;
		for (int k = seen[1] + 1; k <= tier; k++) {
			geo = Maxi.id("geo/decay_fall_skin_" + k + slim + ".geo.json");
			tex = skinTex;
			PASS.render(ps, ANIM, buf, null, null, light, 0);
			geo = Maxi.id("geo/decay_fall_flesh_" + k + slim + ".geo.json");
			tex = ANATOMY;
			PASS.render(ps, ANIM, buf, null, null, light, 0);
		}
		fall = -1;
	}

	/** The moment the body rots further: a wet tearing and bits of flesh flying. */
	private static void torn(LivingEntity p) {
		var l = p.level();
		var c = p.position().add(0, 1.1, 0);
		for (int i = 0; i < 14; i++) l.addParticle(new net.minecraft.core.particles.ItemParticleOption(net.minecraft.core.particles.ParticleTypes.ITEM,
				new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ROTTEN_FLESH)), c.x, c.y + (l.random.nextDouble() - 0.5), c.z,
				(l.random.nextDouble() - 0.5) * 0.15, 0.08, (l.random.nextDouble() - 0.5) * 0.15);
		l.playLocalSound(c.x, c.y, c.z, net.minecraft.sounds.SoundEvents.SLIME_SQUISH, net.minecraft.sounds.SoundSource.PLAYERS, 0.8f, 0.5f, false);
		l.playLocalSound(c.x, c.y, c.z, net.minecraft.sounds.SoundEvents.HONEY_BLOCK_BREAK, net.minecraft.sounds.SoundSource.PLAYERS, 0.7f, 0.6f, false);
	}

	public static void forget(int id) { SEEN.remove(id); }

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
		out.put("body", new PlayerRigRenderer.Joint(new Matrix4f(ps.last().pose()), new Matrix3f(ps.last().normal()), new Vector3f()));
		ps.popPose();
		for (Object[] e : map) {
			ModelPart part = (ModelPart) e[1];
			ps.pushPose();
			part.translateAndRotate(ps);
			ps.translate(-part.x / 16f, -part.y / 16f, -part.z / 16f);
			ps.scale(-1, -1, 1);
			ps.translate(0, -1.501, 0);
			out.put((String) e[0], new PlayerRigRenderer.Joint(new Matrix4f(ps.last().pose()), new Matrix3f(ps.last().normal()), new Vector3f()));
			ps.popPose();
		}
		return out;
	}
}
