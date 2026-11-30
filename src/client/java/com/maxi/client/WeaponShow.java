package com.maxi.client;

import com.maxi.client.fx.BloodFxClient;
import com.maxi.client.fx.HolyFxClient;
import com.maxi.client.fx.NatureFxClient;
import com.maxi.magic.PathType;
import com.maxi.magic.Skill;
import com.maxi.magic.Skills;
import com.maxi.paths.blood.NightEntity;
import com.maxi.registry.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

/**
 * The path weapons (light hammer, druid staff, blood scythe) are not items you carry: they appear in an empty
 * main hand only while you attack with them (the combo, and the hammer's leap and consecration; sx_ and hx_ poses are still frames for checks), and vanish a
 * moment after the last blow. The server tells everyone through PoseS2C; this keeps, per entity, which weapon
 * to draw and until when. The hand-item layer (third person) and the first-person renderer ask stack().
 */
public final class WeaponShow {
	private WeaponShow() {}

	/** Ticks a weapon stays after the pose ends, so a chained combo never blinks it away. */
	static int linger(Item w) { return 8; }

	private record Shown(Item item, int since, int until) {}
	private static final Map<Integer, Shown> SHOWN = new HashMap<>();
	/** Scythes drawn grown (the vampire lord's), by entity. */
	private static final Map<Integer, Boolean> GROWN = new HashMap<>();
	private static final ItemStack HAMMER = new ItemStack(ModItems.LIGHT_HAMMER), STAFF = new ItemStack(ModItems.DRUID_STAFF),
			SCYTHE = new ItemStack(ModItems.BLOOD_SCYTHE), SCYTHE_GROWN = new ItemStack(ModItems.BLOOD_SCYTHE), GLAIVE = new ItemStack(ModItems.BONE_GLAIVE);
	static { SCYTHE_GROWN.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(1)); }

	/** Which weapon a pose wields, or null. */
	static Item weaponFor(String anim) {
		if (anim.startsWith("light_m1_") || anim.startsWith("bx_") || anim.equals("light_leap") || anim.equals("light_leap_air") || anim.equals("light_leap_land") || anim.equals("light_consecrate")) return ModItems.LIGHT_HAMMER;
		if (anim.equals("nature_m1")) return ModItems.DRUID_STAFF;
		if (anim.startsWith("blood_m1_") || anim.startsWith("sx_")) return ModItems.BLOOD_SCYTHE;
		if (anim.startsWith("bone_m1_") || anim.startsWith("gx_")) return ModItems.BONE_GLAIVE;
		return null;
	}

	public static void onPose(Entity e, String anim, int ticks) {
		// the blade leaves your hand when you throw it (it flies as its own effect)
		if (anim.equals("light_throw")) { Shown s = SHOWN.remove(e.getId()); if (s != null) vanish(e, s.item()); return; }
		Item w = weaponFor(anim);
		if (w == null) return;
		Shown old = SHOWN.get(e.getId());
		boolean fresh = old == null || old.item() != w;
		if (fresh) appear(e, w);
		SHOWN.put(e.getId(), new Shown(w, fresh ? e.tickCount : old.since(), e.tickCount + ticks + linger(w)));
	}

	/** The stack to draw in this entity's main hand: the weapon while it is out (only into an empty hand), else the real item. */
	public static ItemStack stack(LivingEntity e, ItemStack real) {
		if (!real.isEmpty()) return real;
		Shown s = SHOWN.get(e.getId());
		if (s == null || e.tickCount > s.until()) return real;
		if (s.item() == ModItems.LIGHT_HAMMER) return HAMMER;
		if (s.item() == ModItems.DRUID_STAFF) return STAFF;
		if (s.item() == ModItems.BONE_GLAIVE) return GLAIVE;
		return GROWN.getOrDefault(e.getId(), false) ? SCYTHE_GROWN : SCYTHE;
	}

	/** Ticks the weapon takes to grow out of the hand, and to draw back into it before it is gone. */
	static final float GROW = 3f, SHRINK = 3f;

	/**
	 * How far the weapon in this entity's hand is drawn (0..1): it grows out of the grip as it appears and draws back
	 * in before it vanishes (renderers scale the model by this). 1 if the weapon is a real item.
	 */
	public static float drawn(Entity e, float pt) {
		Shown s = SHOWN.get(e.getId());
		if (s == null) return 1f;
		float t = e.tickCount + pt;
		float in = Mth.clamp((t - s.since()) / GROW, 0f, 1f), out = Mth.clamp((s.until() + 1 - t) / SHRINK, 0f, 1f);
		float k = Math.min(in, out);
		return k * k * (3 - 2 * k);
	}

	/** Whether this entity has any path weapon out right now. */
	public static boolean anyShowing(Entity e) {
		Shown s = SHOWN.get(e.getId());
		return s != null && showing(e, s.item());
	}

	/** Whether this entity has this weapon out right now. */
	public static boolean showing(Entity e, Item item) {
		Shown s = SHOWN.get(e.getId());
		return s != null && s.item() == item && e.tickCount <= s.until()
				&& !(e instanceof LivingEntity le && !le.getMainHandItem().isEmpty());
	}

	/** Every client tick: weapons whose time is up vanish (with a little burst); the lord's scythe is grown. */
	public static void tick() {
		var mc = Minecraft.getInstance();
		if (mc.level == null) { SHOWN.clear(); GROWN.clear(); return; }
		SHOWN.entrySet().removeIf(en -> {
			Entity e = mc.level.getEntity(en.getKey());
			if (e == null) return true;
			if (e.tickCount <= en.getValue().until()) return false;
			vanish(e, en.getValue().item());
			return true;
		});
		GROWN.clear();
		for (Entity e : mc.level.entitiesForRendering())
			if (e instanceof NightEntity n && n.kind() == NightEntity.WINGS && SHOWN.containsKey(n.ownerId())) GROWN.put(n.ownerId(), true);
	}

	static Vec3 hand(Entity e) {
		return e.position().add(0, e.getBbHeight() * 0.62, 0).add(Vec3.directionFromRotation(0, e.getYRot()).scale(0.45));
	}

	static void appear(Entity e, Item w) {
		Vec3 at = hand(e);
		if (w == ModItems.LIGHT_HAMMER) HolyFxClient.keyframe(e.level(), "motes", at);
		else if (w == ModItems.DRUID_STAFF) NatureFxClient.keyframe(e.level(), "growth", at);
		else if (w == ModItems.BONE_GLAIVE) com.maxi.client.fx.BoneFxClient.keyframe(e.level(), "bone_dust", at);
		else BloodFxClient.keyframe(e.level(), "mist", at);
	}

	static void vanish(Entity e, Item w) {
		Vec3 at = hand(e);
		if (w == ModItems.LIGHT_HAMMER) HolyFxClient.keyframe(e.level(), "motes", at);
		else if (w == ModItems.DRUID_STAFF) NatureFxClient.keyframe(e.level(), "leaves", at);
		else if (w == ModItems.BONE_GLAIVE) com.maxi.client.fx.BoneFxClient.keyframe(e.level(), "bone_dust", at);
		else BloodFxClient.keyframe(e.level(), "drops", at);
	}

	/**
	 * Which path's weapon an empty-handed attack calls: the path of the skill selected on the bar if it has a
	 * weapon, otherwise the first chosen path that has one; null without a weapon path.
	 */
	public static PathType attackPath() {
		var d = ClientMagic.DATA;
		int slot = ClientMagic.selected;
		if (slot >= 0 && slot < d.bar.length && d.bar[slot] != null) {
			Skill s = Skills.get(d.bar[slot]);
			if (s != null && armed(s.path()) && d.has(s.path())) return s.path();
		}
		for (PathType p : d.paths) if (armed(p)) return p;
		return null;
	}

	static boolean armed(PathType p) { return p == PathType.LIGHT || p == PathType.NATURE || p == PathType.BLOOD || p == PathType.BONE; }
}
