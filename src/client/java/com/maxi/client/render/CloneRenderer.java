package com.maxi.client.render;

import com.maxi.paths.illusion.CloneEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.InteractionHand;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Draws a CloneEntity as a double of its owner: the owner's skin (wide or slim), armour, held items, hat and sleeve overlays,
 * built like the vanilla PlayerRenderer. Two player models, one per arm width, picked per clone.
 * <ul>
 *   <li>Other players: a solid double (alpha 1 x CloneEntity.alpha(), faint for afterimages) with the owner's name tag.</li>
 *   <li>The owner: half see-through with a lavender shimmer, no name tag, so he can tell his clones from his body.</li>
 *   <li>Afterimage (frozen): pose held, very faint, violet for everyone, no name tag, no armour or items.</li>
 *   <li>Fades in over the first 8 ticks and out over the last 6 (steps out of the mirrors, steps back in).</li>
 * </ul>
 * The body goes through entityTranslucent while it is not fully solid. Armour and held items are vanilla layers and are not
 * made see-through: for the owner they stay solid; for others they are hidden while the double is faint (alpha below 0.6) so
 * they do not pop in front of a ghost.
 */
public class CloneRenderer extends LivingEntityRenderer<CloneEntity, PlayerModel<CloneEntity>> {
	private static final int LAVENDER = 0xC8B8F0, VIOLET = 0xB8A0F0;

	private final TintModel wide, slim;
	/** Per-draw state, set in render() before the layers and model run. */
	private float curAlpha = 1;
	private boolean curSlim;

	public CloneRenderer(EntityRendererProvider.Context ctx) {
		super(ctx, new TintModel(ctx.bakeLayer(ModelLayers.PLAYER), false), 0.5f);
		this.wide = (TintModel) this.model;
		this.slim = new TintModel(ctx.bakeLayer(ModelLayers.PLAYER_SLIM), true);
		HumanoidModel<CloneEntity> innerW = new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR));
		HumanoidModel<CloneEntity> outerW = new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR));
		HumanoidModel<CloneEntity> innerS = new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_SLIM_INNER_ARMOR));
		HumanoidModel<CloneEntity> outerS = new HumanoidModel<>(ctx.bakeLayer(ModelLayers.PLAYER_SLIM_OUTER_ARMOR));
		HumanoidArmorLayer<CloneEntity, PlayerModel<CloneEntity>, HumanoidModel<CloneEntity>> armorW =
				new HumanoidArmorLayer<>(this, innerW, outerW, ctx.getModelManager());
		HumanoidArmorLayer<CloneEntity, PlayerModel<CloneEntity>, HumanoidModel<CloneEntity>> armorS =
				new HumanoidArmorLayer<>(this, innerS, outerS, ctx.getModelManager());
		this.addLayer(new Gate(this, armorW, armorS, true));
		ItemInHandRenderer hands = ctx.getItemInHandRenderer();
		this.addLayer(new Gate(this, new ItemInHandLayer<>(this, hands), null, false));
	}

	/** Skin of the owner, or the default skin when he is not in the tab list (left, other dimension...). */
	private static PlayerSkin skin(CloneEntity e) {
		UUID id = e.owner();
		if (id == null) return DefaultPlayerSkin.get(new UUID(0, 0));
		var conn = Minecraft.getInstance().getConnection();
		PlayerInfo info = conn == null ? null : conn.getPlayerInfo(id);
		return info != null ? info.getSkin() : DefaultPlayerSkin.get(id);
	}

	private static boolean isOwner(CloneEntity e) {
		var me = Minecraft.getInstance().player;
		return me != null && e.owner() != null && e.owner().equals(me.getUUID());
	}

	@Override
	public ResourceLocation getTextureLocation(CloneEntity e) { return skin(e).texture(); }

	/** Fade in over 8 ticks, out over the last 6. */
	private static float fade(CloneEntity e, float pt) {
		float t = e.tickCount + pt;
		float in = Mth.clamp(t / 8f, 0, 1), out = Mth.clamp((e.life() - t) / 6f, 0, 1);
		return Math.min(in, out);
	}

	@Override
	public void render(CloneEntity e, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
		boolean owner = isOwner(e), frozen = e.frozen();
		float a = e.alpha() * fade(e, pt) * (owner && !frozen ? 0.5f : 1f);
		if (a <= 0.01f) return;
		curAlpha = a;
		curSlim = skin(e).model() == PlayerSkin.Model.SLIM;
		TintModel m = curSlim ? slim : wide;
		this.model = m;
		this.shadowRadius = frozen ? 0 : 0.5f;
		this.shadowStrength = Math.min(1, a);

		int rgb = 0xFFFFFF;
		if (frozen) rgb = VIOLET;
		else if (owner) rgb = LAVENDER;
		m.tint = ((int) (Mth.clamp(a, 0, 1) * 255) << 24) | rgb;

		// held items / arms like a player: ITEM pose when something is in the hand
		boolean rightMain = e.getMainArm() == HumanoidArm.RIGHT;
		HumanoidModel.ArmPose mainPose = e.getItemInHand(InteractionHand.MAIN_HAND).isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
		HumanoidModel.ArmPose offPose = e.getItemInHand(InteractionHand.OFF_HAND).isEmpty() ? HumanoidModel.ArmPose.EMPTY : HumanoidModel.ArmPose.ITEM;
		m.rightArmPose = rightMain ? mainPose : offPose;
		m.leftArmPose = rightMain ? offPose : mainPose;
		m.crouching = e.isCrouching();
		m.hat.visible = m.jacket.visible = m.leftSleeve.visible = m.rightSleeve.visible = m.leftPants.visible = m.rightPants.visible = true;
		m.frozen = frozen;

		super.render(e, yaw, pt, ps, buf, light);
		m.tint = 0;
	}

	@Override
	@Nullable
	protected RenderType getRenderType(CloneEntity e, boolean bodyVisible, boolean translucent, boolean glowing) {
		ResourceLocation tex = getTextureLocation(e);
		if (curAlpha < 0.999f || e.frozen()) return RenderType.entityTranslucent(tex);
		return glowing ? RenderType.outline(tex) : RenderType.entityCutoutNoCull(tex);
	}

	/** Like a player's name tag for others; none for the owner, afterimages and faint doubles. */
	@Override
	protected boolean shouldShowName(CloneEntity e) {
		if (e.frozen() || isOwner(e) || !e.hasCustomName() || curAlpha < 0.5f) return false;
		return super.shouldShowName(e);
	}

	@Override
	protected void scale(CloneEntity e, PoseStack ps, float pt) {
		// same 0.9375 scale vanilla applies to players
		ps.scale(0.9375f, 0.9375f, 0.9375f);
	}

	/** The player model with a colour override (the vanilla render path passes plain white) and a switch that freezes the pose. */
	private static final class TintModel extends PlayerModel<CloneEntity> {
		int tint;
		boolean frozen;

		TintModel(net.minecraft.client.model.geom.ModelPart root, boolean slim) { super(root, slim); }

		@Override
		public void setupAnim(CloneEntity e, float limbSwing, float limbSwingAmount, float ageInTicks, float headYaw, float headPitch) {
			if (frozen) super.setupAnim(e, 0, 0, 0, headYaw, headPitch);
			else super.setupAnim(e, limbSwing, limbSwingAmount, ageInTicks, headYaw, headPitch);
		}

		@Override
		public void renderToBuffer(PoseStack ps, VertexConsumer vc, int light, int overlay, int color) {
			super.renderToBuffer(ps, vc, light, overlay, tint != 0 ? tint : color);
		}
	}

	/** Draws a vanilla layer (or, for armour, the wide or slim one) only when the clone is solid enough and not an afterimage. */
	private static final class Gate extends RenderLayer<CloneEntity, PlayerModel<CloneEntity>> {
		private final CloneRenderer parent;
		private final RenderLayer<CloneEntity, PlayerModel<CloneEntity>> a, b;
		private final boolean armour;

		Gate(CloneRenderer parent, RenderLayer<CloneEntity, PlayerModel<CloneEntity>> a, @Nullable RenderLayer<CloneEntity, PlayerModel<CloneEntity>> b, boolean armour) {
			super(parent);
			this.parent = parent;
			this.a = a;
			this.b = b;
			this.armour = armour;
		}

		@Override
		public void render(PoseStack ps, MultiBufferSource buf, int light, CloneEntity e, float limbSwing, float limbSwingAmount,
		                   float pt, float age, float headYaw, float headPitch) {
			if (e.frozen()) return;
			if (!isOwner(e) && parent.curAlpha < 0.6f) return;
			RenderLayer<CloneEntity, PlayerModel<CloneEntity>> l = armour && parent.curSlim && b != null ? b : a;
			l.render(ps, buf, light, e, limbSwing, limbSwingAmount, pt, age, headYaw, headPitch);
		}
	}
}
