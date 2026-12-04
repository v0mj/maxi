package com.maxi.client.render;

import com.maxi.Maxi;
import com.maxi.client.WeaponShow;
import com.maxi.client.anim.PlayerRig;
import com.maxi.registry.ModItems;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.RenderUtil;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Draws a player on the Maxi player rig (PlayerRig) in place of the vanilla model: the rig from geo/player_rig.geo.json
 * (or player_rig_slim for slim skins) in the player's own skin, turned to the body's yaw at the vanilla player scale, then
 * the items in the hands. A weapon whose clip turns it (right_item keyed: blade and scythe blows, the light poses) sits
 * where the clip puts it, at the same spot as in the Blockbench rig; anything else is held like vanilla holds it, at the
 * end of the forearm. In first person only the weapon of a blow is drawn (itemOnly).
 */
public final class PlayerRigRenderer {
	private PlayerRigRenderer() {}

	static final ResourceLocation WIDE = Maxi.id("geo/player_rig.geo.json"), SLIM = Maxi.id("geo/player_rig_slim.geo.json");

	/** Bones whose pose is kept every frame: for the held items and for particle keyframes (RigFx). */
	static final Set<String> TRACKED = Set.of("right_item", "body", "torso", "head", "right_arm", "right_forearm", "left_arm", "left_forearm",
			"right_leg", "right_shin", "left_leg", "left_shin");

	/** The last drawn pose of each tracked bone, per player: the matrix at the bone and its pivot (model units). */
	public record Joint(Matrix4f pose, org.joml.Matrix3f normal, Vector3f pivot) {}
	public static final Map<Integer, Map<String, Joint>> JOINTS = new HashMap<>();

	private static AbstractClientPlayer drawing;
	/** The player's skin is not drawn (a Mirror walker whose whole body is liquid chrome). */
	private static boolean carved;
	private static boolean itemOnly;
	/** The Mirror path's body: only the base layer of the skin is drawn (the second layer lies over the metal and would hide it). */
	private static boolean smoothBody;
	/** The Mirror path's arm morph draws only these bones (null: all of them), the top bone swollen by swellXZ / swellY, and keeps no joints. */
	private static Set<String> onlyBones;
	private static String swellBone;
	private static float swellXZ = 1f, swellY = 1f;

	private static final GeoObjectRenderer<PlayerRig> RENDERER = new GeoObjectRenderer<>(new GeoModel<PlayerRig>() {
		@Override public ResourceLocation getModelResource(PlayerRig r) { return drawing != null && drawing.getSkin().model() == PlayerSkin.Model.SLIM ? SLIM : WIDE; }
		@Override public ResourceLocation getTextureResource(PlayerRig r) { return drawing != null ? drawing.getSkin().texture() : ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png"); }
		@Override public ResourceLocation getAnimationResource(PlayerRig r) { return r.animationFile(); }
	}) {
		@Override
		public void preRender(PoseStack ps, PlayerRig a, BakedGeoModel model, @Nullable MultiBufferSource buf, @Nullable VertexConsumer vc,
		                      boolean isReRender, float pt, int light, int overlay, int colour) {
			super.preRender(ps, a, model, buf, vc, isReRender, pt, light, overlay, colour);
			ps.translate(-0.5f, -0.51f, -0.5f); // the object renderer centres on a block; the rig stands on the origin
			// the pointing finger is Fate's alone: every other clip keeps the plain fist
			boolean point = a.clip() != null && (a.clip().startsWith("fate_") || a.clip().equals("charge_fate"));
			model.getBone("right_finger").ifPresent(b -> b.setHidden(!point));
		}

		@Override
		public void renderRecursively(PoseStack ps, PlayerRig a, GeoBone bone, RenderType rt, MultiBufferSource buf, VertexConsumer vc,
		                              boolean isReRender, float pt, int light, int overlay, int colour) {
			if (!isReRender && onlyBones == null && TRACKED.contains(bone.getName())) {
				ps.pushPose();
				RenderUtil.prepMatrixForBone(ps, bone);
				JOINTS.computeIfAbsent(a.entityId, k -> new HashMap<>()).put(bone.getName(),
						new Joint(new Matrix4f(ps.last().pose()), new org.joml.Matrix3f(ps.last().normal()), new Vector3f(bone.getPivotX(), bone.getPivotY(), bone.getPivotZ())));
				ps.popPose();
			}
			if (onlyBones != null && bone.getName().equals(swellBone) && (swellXZ != 1f || swellY != 1f)) {
				// the liquid arm is a little swollen: scaled round the shoulder, the forearm below follows
				float sx = bone.getScaleX(), sy = bone.getScaleY(), sz = bone.getScaleZ();
				bone.setScaleX(sx * swellXZ);
				bone.setScaleY(sy * swellY);
				bone.setScaleZ(sz * swellXZ);
				try {
					super.renderRecursively(ps, a, bone, rt, buf, vc, isReRender, pt, light, overlay, colour);
				} finally {
					bone.setScaleX(sx);
					bone.setScaleY(sy);
					bone.setScaleZ(sz);
				}
				return;
			}
			super.renderRecursively(ps, a, bone, rt, buf, vc, isReRender, pt, light, overlay, colour);
		}

		@Override
		public void renderCubesOfBone(PoseStack ps, GeoBone bone, VertexConsumer vc, int light, int overlay, int colour) {
			if (itemOnly || carved) return;
			if (onlyBones != null && !onlyBones.contains(bone.getName())) return;
			if (!smoothBody) { super.renderCubesOfBone(ps, bone, vc, light, overlay, colour); return; }
			// smooth metal: the first cube of a bone is the body's own layer, the second one the sleeve / jacket / pants / hat over it
			if (bone.isHidden()) return;
			var cubes = bone.getCubes();
			if (cubes.isEmpty()) return;
			ps.pushPose();
			renderCube(ps, cubes.get(0), vc, light, overlay, colour);
			ps.popPose();
		}
	};

	/** Whether this player is drawn with the rig now. */
	public static boolean handles(AbstractClientPlayer p) { return PlayerRig.active(p.getId()) && !p.isSpectator(); }

	/** Draws the player on the rig at the current pose stack origin (the player's feet). */
	public static void render(AbstractClientPlayer p, float pt, PoseStack ps, MultiBufferSource buf, int light, boolean onlyItem) {
		long perfT0 = com.maxi.client.perf.ClientPerf.begin();
		try {
			render0(p, pt, ps, buf, light, onlyItem);
		} finally {
			com.maxi.client.perf.ClientPerf.end("PlayerRigRenderer.render", perfT0);
		}
	}

	private static void render0(AbstractClientPlayer p, float pt, PoseStack ps, MultiBufferSource buf, int light, boolean onlyItem) {
		PlayerRig rig = PlayerRig.of(p);
		ps.pushPose();
		ps.mulPose(Axis.YP.rotationDegrees(180 - Mth.rotLerp(pt, p.yBodyRotO, p.yBodyRot)));
		ps.scale(0.9375f, 0.9375f, 0.9375f);
		drawing = p;
		itemOnly = onlyItem;
		ResourceLocation skin = p.getSkin().texture();
		// a Mirror walker whose whole body is liquid chrome: no skin (MirrorBodyLayer draws the metal)
		// (a Wind walker whose whole body is wind, Sturmgestalt: no skin either; WindBodyLayer draws the wind)
		carved = (!onlyItem && !(buf instanceof ChromeBuffers) && (com.maxi.client.fx.MirrorBodyClient.skinHidden(p) || com.maxi.client.fx.WindBodyClient.skinHidden(p)));
		RENDERER.render(ps, rig, buf, RenderType.entityTranslucent(skin), null, light, pt);
		carved = false;
		if (!onlyItem) MirrorBodyLayer.rigPass(p, rig, ps, buf, light, pt);
		if (!onlyItem) WindBodyLayer.rigPass(p, rig, ps, buf, light, pt);
		itemOnly = false;
		drawing = null;
		ps.popPose();
		renderItems(p, rig, buf, light, onlyItem);
		// skeletal overgrowth: the bone grown out of the body, on the bones just drawn
		if (!onlyItem) OvergrowthRenderer.render(p, rig, pt, buf, light);
	}

	/**
	 * Draws the rig once more with a chrome render type (the Mirror path's body, MirrorBodyLayer.rigPass): same transform as the skin pass,
	 * called from inside render0 while the pose stack is at the rig. smooth: only the base layer of the skin, no sleeves / jacket / pants / hat.
	 */
	static void chromePass(PoseStack ps, PlayerRig rig, MultiBufferSource buf, RenderType rt, int light, float pt, boolean smooth) {
		boolean c = carved, o = itemOnly, sm = smoothBody;
		carved = false;
		itemOnly = false;
		smoothBody = smooth;
		try {
			RENDERER.render(ps, rig, buf, rt, null, light, pt);
		} finally {
			carved = c;
			itemOnly = o;
			smoothBody = sm;
		}
	}

	/**
	 * Draws one arm of the rig (upper arm and forearm, both layers of the skin) in the chrome render type rt, swollen by swellXZ across and
	 * swellY along (round the shoulder): the Mirror skills' arm morph (MirrorBodyLayer.rigPass). Keeps no joints.
	 */
	static void armPass(PoseStack ps, PlayerRig rig, MultiBufferSource buf, RenderType rt, boolean left, float swellXZ, float swellY, int light, float pt) {
		boolean c = carved, o = itemOnly, sm = smoothBody;
		Set<String> ob = onlyBones;
		String sb = swellBone;
		float oxz = PlayerRigRenderer.swellXZ, oy = PlayerRigRenderer.swellY;
		carved = false;
		itemOnly = false;
		smoothBody = false;
		onlyBones = left ? Set.of("left_arm", "left_forearm") : Set.of("right_arm", "right_forearm");
		swellBone = left ? "left_arm" : "right_arm";
		PlayerRigRenderer.swellXZ = swellXZ;
		PlayerRigRenderer.swellY = swellY;
		try {
			RENDERER.render(ps, rig, buf, rt, null, light, pt);
		} finally {
			carved = c;
			itemOnly = o;
			smoothBody = sm;
			onlyBones = ob;
			swellBone = sb;
			PlayerRigRenderer.swellXZ = oxz;
			PlayerRigRenderer.swellY = oy;
		}
	}

	/** Where an item sits on the rig's right_item bone in a blow (Blockbench rig: blade_root / scythe root), and its scale. */
	static float[] weaponMount(ItemStack s) {
		if (s.is(ModItems.BLOOD_SCYTHE)) return new float[]{-6.804f, 0.85f};
		return new float[]{4f, 1f};
	}

	static void renderItems(AbstractClientPlayer p, PlayerRig rig, MultiBufferSource buf, int light, boolean onlyItem) {
		Map<String, Joint> j = JOINTS.get(p.getId());
		if (j == null) return;
		var mc = Minecraft.getInstance();
		ItemStack main = WeaponShow.stack(p, p.getMainHandItem()), off = onlyItem ? ItemStack.EMPTY : p.getOffhandItem();
		PoseStack ps = new PoseStack();
		BloodScytheRenderer.holder = p;
		WeaponShow.rigHand = true;
		try {
			if (!main.isEmpty()) {
				Joint item = j.get("right_item"), fore = j.get("right_forearm");
				ps.pushPose();
				if (rig.posesItem() && item != null) {
					// as the clip poses it: the item's own model at its mount on the hand bone
					ps.last().pose().set(item.pose());
					ps.last().normal().set(item.normal());
					float[] m = weaponMount(main);
					ps.translate(item.pivot().x / 16f, (item.pivot().y + m[0]) / 16f, item.pivot().z / 16f);
					ps.scale(m[1], m[1], m[1]);
					mc.getItemRenderer().renderStatic(p, main, ItemDisplayContext.NONE, false, ps, buf, p.level(), light, OverlayTexture.NO_OVERLAY, p.getId());
				} else if (fore != null) held(mc, p, main, fore, false, ps, buf, light);
				ps.popPose();
			}
			if (!off.isEmpty() && j.get("left_forearm") != null) {
				ps.pushPose();
				held(mc, p, off, j.get("left_forearm"), true, ps, buf, light);
				ps.popPose();
			}
		} finally {
			WeaponShow.rigHand = false;
			BloodScytheRenderer.holder = null;
		}
	}

	/** An item held like the vanilla model holds it (ItemInHandLayer), at the end of the forearm. */
	static void held(Minecraft mc, AbstractClientPlayer p, ItemStack s, Joint fore, boolean left, PoseStack ps, MultiBufferSource buf, int light) {
		ps.last().pose().set(fore.pose());
		ps.last().normal().set(fore.normal());
		ps.translate(fore.pivot().x / 16f, fore.pivot().y / 16f, fore.pivot().z / 16f);
		// the vanilla arm's space is upside down; from the elbow the hand is 6 px further along the forearm
		ps.scale(-1, -1, 1);
		ps.mulPose(Axis.XP.rotationDegrees(-90));
		ps.mulPose(Axis.YP.rotationDegrees(180));
		ps.translate((left ? -1 : 1) / 16f, 0.125f, -6 / 16f);
		mc.getItemRenderer().renderStatic(p, s, left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND,
				left, ps, buf, p.level(), light, OverlayTexture.NO_OVERLAY, p.getId());
	}

	/** World position of a tracked bone's pivot plus an offset (model px) along it, for particle keyframes; null if not drawn yet. */
	public static Vec3 point(int entityId, String bone, float dy) {
		Map<String, Joint> j = JOINTS.get(entityId);
		Joint b = j == null ? null : j.get(bone);
		if (b == null) return null;
		Vector3f v = b.pose().transformPosition(new Vector3f(b.pivot().x / 16f, (b.pivot().y + dy) / 16f, b.pivot().z / 16f));
		Vec3 cam = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
		return cam.add(v.x, v.y, v.z);
	}

	public static void forget(int entityId) { JOINTS.remove(entityId); }
}
