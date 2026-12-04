package com.maxi.client.anim;

import com.maxi.Maxi;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.loading.object.BakedAnimations;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashMap;
import java.util.Map;

/**
 * Every Maxi player animation (skill poses, charge stances, weapon blows) plays on this rig instead of the vanilla player
 * model: the player model from blockbench/player_rig.bbmodel (tools/gen_player_rig.js), with elbows and knees, in the
 * player's own skin, animated by GeckoLib from animations/player_rig.animation.json. While a player has a clip (or is
 * fading back to rest) the rig is drawn in place of the vanilla model (PlayerRigRenderer); otherwise vanilla draws.
 */
public final class PlayerRig implements GeoAnimatable {
	public static final ResourceLocation ANIMATIONS = Maxi.id("animations/player_rig.animation.json");
	/** The Alchemist's clips (alchemy_*, charge_alchemy), from blockbench/alchemy_poses.bbmodel (tools/gen_alchemy_poses.js). */
	public static final ResourceLocation ALCHEMY_ANIMATIONS = Maxi.id("animations/alchemy.animation.json");
	/** Skeleton rip's clips for caster (rip_*) and victim (ripv_*), from blockbench/skeleton_rip.bbmodel. */
	public static final ResourceLocation RIP_ANIMATIONS = Maxi.id("animations/skeleton_rip.animation.json");
	/** Skeletal overgrowth's clips (ovg_*), body bones and growth bones in one file (blockbench/bone_overgrowth_anim.bbmodel). */
	public static final ResourceLocation OVERGROWTH_ANIMATIONS = Maxi.id("animations/bone_overgrowth.animation.json");
	/** Fate's pointing clips (fate_*, charge_fate), from blockbench/fate_poses.bbmodel (tools/gen_fate_poses.js). */
	public static final ResourceLocation FATE_ANIMATIONS = Maxi.id("animations/fate.animation.json");
	/** The Mirror path's clips (mirror_*: mirror_bloom), from blockbench/mirror_poses.bbmodel (tools/gen_mirror_poses.js). A missing file only means no clip: has() is false. */
	public static final ResourceLocation MIRROR_ANIMATIONS = Maxi.id("animations/mirror.animation.json");
	/** The Wind path's bending gestures (wind_*: combo, skills, the choking victim), from blockbench/wind_poses.bbmodel (tools/gen_wind_poses.js). */
	public static final ResourceLocation WIND_ANIMATIONS = Maxi.id("animations/wind.animation.json");
	/** Earth's and Necromancy's own clips (tools/gen_path_poses.js). */
	public static final ResourceLocation EARTH_ANIMATIONS = Maxi.id("animations/earth.animation.json"), NECRO_ANIMATIONS = Maxi.id("animations/necro.animation.json");
	private static final Map<Integer, PlayerRig> RIGS = new HashMap<>();

	public final int entityId;
	private String clip;
	private boolean loop, restart;
	private double speed = 1;
	/** Client game time at which a fade back to rest is over and the vanilla model takes over again (-1: not fading out). */
	private long releaseAt = -1;
	/** Whether the clip playing turns the weapon in the hand (right_item keyed): the weapon then sits where the clip puts it. */
	private boolean posesItem;
	private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

	private PlayerRig(int entityId) { this.entityId = entityId; }

	public static PlayerRig of(AbstractClientPlayer p) { return RIGS.computeIfAbsent(p.getId(), PlayerRig::new); }
	public static PlayerRig get(int entityId) { return RIGS.get(entityId); }

	/** Whether this player is drawn with the rig right now. */
	public static boolean active(int entityId) {
		PlayerRig r = RIGS.get(entityId);
		return r != null && r.clip != null;
	}

	public boolean posesItem() { return posesItem; }

	/** The clip as last asked for (OvergrowthRenderer plays the same on the growth): name (null: none), loop, speed, blend, and a count of play calls. */
	public String clip() { return clip; }
	public boolean loops() { return loop; }
	public double speed() { return speed; }
	public int fade() { return fade; }
	public int plays() { return plays; }
	private int plays;

	/** The animation file of the clip playing (some paths keep their clips in their own file). */
	public ResourceLocation animationFile() { return file(clip); }
	static ResourceLocation file(String clip) {
		if (clip != null && clip.startsWith("rip")) return RIP_ANIMATIONS;
		if (clip != null && (clip.startsWith("alchemy_") || clip.equals("charge_alchemy"))) return ALCHEMY_ANIMATIONS;
		if (clip != null && clip.startsWith("ovg_")) return OVERGROWTH_ANIMATIONS;
		if (clip != null && (clip.startsWith("fate_") || clip.equals("charge_fate"))) return FATE_ANIMATIONS;
		if (clip != null && clip.startsWith("mirror_")) return MIRROR_ANIMATIONS;
		if (clip != null && clip.startsWith("wind_")) return WIND_ANIMATIONS;
		if (clip != null && clip.startsWith("earth_")) return EARTH_ANIMATIONS;
		if (clip != null && clip.startsWith("necro_")) return NECRO_ANIMATIONS;
		return ANIMATIONS;
	}

	/** Whether the rig has a clip of this name. */
	public static boolean has(String name) { return animation(name) != null; }

	static Animation animation(String name) {
		BakedAnimations all = GeckoLibCache.getBakedAnimations().get(file(name));
		return all == null || name == null ? null : all.getAnimation(name);
	}

	/** Plays clip, blending into it over fade ticks, at speed (1 = as authored); loop or hold the last frame. */
	public static void play(AbstractClientPlayer p, String clip, int fade, double speed, boolean loop) {
		PlayerRig r = of(p);
		Animation a = animation(clip);
		if (a == null) return;
		r.restart = clip.equals(r.clip);
		r.plays++;
		r.clip = clip;
		r.loop = loop;
		r.speed = speed;
		r.fade = Math.max(0, fade);
		r.releaseAt = -1;
		r.posesItem = false;
		for (var b : a.boneAnimations()) if (b.boneName().equals("right_item")) { r.posesItem = true; break; }
	}

	public static void speed(AbstractClientPlayer p, double speed) { of(p).speed = speed; }

	/** Blends back into the rest pose over fade ticks, then hands the player back to the vanilla model. */
	public static void stop(AbstractClientPlayer p, int fade) {
		PlayerRig r = RIGS.get(p.getId());
		if (r == null || r.clip == null || r.releaseAt >= 0) return;
		play(p, "rest", fade, 1, false);
		var level = Minecraft.getInstance().level;
		r.releaseAt = (level == null ? 0 : level.getGameTime()) + Math.max(1, fade) + 1;
	}

	private int fade;

	/** Every client tick: rigs whose fade to rest is over are released; rigs of players that are gone are dropped. */
	public static void tick() {
		var level = Minecraft.getInstance().level;
		if (level == null) { RIGS.clear(); return; }
		long now = level.getGameTime();
		RIGS.values().removeIf(r -> {
			if (level.getEntity(r.entityId) == null) return true;
			if (r.releaseAt >= 0 && now >= r.releaseAt) { r.clip = null; r.releaseAt = -1; }
			return false;
		});
	}

	@Override
	public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
		AnimationController<PlayerRig> c = new AnimationController<>(this, "main", 0, state -> {
			if (clip == null) return PlayState.STOP;
			var ctl = state.getController();
			// GeckoLib counts the blend in clip time (scaled by the speed): give it the blend in real ticks
			if (speed > 0) ctl.transitionLength((int) Math.round(fade * speed));
			ctl.setAnimationSpeed(speed);
			if (restart) { restart = false; ctl.forceAnimationReset(); }
			return state.setAndContinue(loop ? RawAnimation.begin().thenLoop(clip) : RawAnimation.begin().thenPlayAndHold(clip));
		});
		// "particle_effects" keyframes fire glow effects from a hand or a foot
		c.setParticleKeyframeHandler(event -> RigFx.keyframe(entityId, event.getKeyframeData().getEffect(), event.getKeyframeData().getLocator()));
		controllers.add(c);
	}

	@Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
	@Override public double getTick(Object o) { return software.bernie.geckolib.util.RenderUtil.getCurrentTick(); }
}
