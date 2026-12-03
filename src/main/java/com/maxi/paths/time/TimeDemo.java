package com.maxi.paths.time;

import com.maxi.magic.*;
import com.maxi.net.Net;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Dev scenes of the real time zones (run through LightDemo, {@code /maxi demo show <name>}); both on the dark stage with their own foes:
 * <ul>
 *   <li>{@code time_stop_arrows}: three skeletons 14 to 16 blocks out shoot at you. At tick 30 you cast Time Stop: the arrows in flight hang
 *       in the air, the skeletons stand frozen with the bow drawn, a TNT primed above with 40 ticks of fuse left stops its fuse (it goes off
 *       40 ticks after time resumes; it hangs high so the stage floor is spared). You strike two frozen husks six times in all; at tick 130 time
 *       runs again and they are thrown back with every stored blow at once.</li>
 *   <li>{@code time_slow_arrows}: two skeletons 19 and 21 blocks out shoot at you across a Time Bubble 9 blocks ahead: the arrows crawl
 *       through it (about a third of their speed) and fly fast again on the far side.</li>
 * </ul>
 */
public final class TimeDemo {
	private TimeDemo() {}

	private static final Set<String> NAMES = Set.of("time_stop_arrows", "time_slow_arrows");

	public static boolean handles(String what) { return NAMES.contains(what); }

	/** The Time path, full chronos, an empty hand. */
	public static void prepare(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.TIME)) d.paths.add(PathType.TIME);
		for (SkillNode n : Skills.of(PathType.TIME)) d.unlocked.add(n.id());
		d.chronos = d.maxChronos();
		d.dirty = true;
		var held = p.getMainHandItem();
		if (!held.isEmpty()) {
			var copy = held.copy();
			p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
			if (!p.getInventory().add(copy)) p.drop(copy, false);
		}
	}

	public static void run(ServerPlayer p, ServerLevel l, String what) {
		TimeZones.endAll(l); // an earlier scene's zone must not hold this one
		for (Entity e : l.getEntities((Entity) null, p.getBoundingBox().inflate(60), x -> x instanceof Enemy || x instanceof PrimedTnt || x instanceof AbstractArrow || x instanceof TimeFxEntity)) e.discard();
		switch (what) {
			case "time_stop_arrows" -> stopArrows(p, l);
			case "time_slow_arrows" -> slowArrows(p, l);
			default -> {}
		}
	}

	// ---------------------------------------------------------------- helpers

	private static Vec3 fwd(ServerPlayer p) { return Vec3.directionFromRotation(0, p.getYRot()).multiply(1, 0, 1).normalize(); }

	private static float yawTo(Vec3 from, Vec3 to) { return (float) (Math.atan2(-(to.x - from.x), to.z - from.z) * 180 / Math.PI); }

	/** A skeleton that stands still with a bow in hand (fire-proof: the stage is in daylight); it draws and looses by script. */
	private static Skeleton skeleton(ServerLevel l, Vec3 at, Vec3 toward) {
		Skeleton s = EntityType.SKELETON.create(l);
		s.moveTo(at.x, at.y, at.z, yawTo(at, toward), 0);
		s.setPersistenceRequired();
		s.setNoAi(true);
		s.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
		s.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 20 * 120, 0, false, false));
		s.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
		s.setHealth(400);
		l.addFreshEntity(s);
		return s;
	}

	private static void draw(Skeleton s) {
		if (!s.isAlive()) return;
		s.setAggressive(true);
		s.startUsingItem(InteractionHand.MAIN_HAND);
	}

	/** The skeleton looses an arrow at the player's chest, and draws again at once. */
	private static void loose(ServerLevel l, Skeleton s, ServerPlayer p) {
		if (!s.isAlive() || !p.isAlive()) return;
		s.stopUsingItem();
		Arrow arrow = new Arrow(l, s, new ItemStack(Items.ARROW), null);
		Vec3 d = p.position().add(0, 1.2, 0).subtract(s.getEyePosition());
		arrow.setPos(s.getEyePosition().add(d.normalize().scale(0.8)));
		arrow.shoot(d.x, d.y + d.horizontalDistance() * 0.04, d.z, 1.7f, 0);
		l.addFreshEntity(arrow);
		l.playSound(null, s.blockPosition(), SoundEvents.SKELETON_SHOOT, SoundSource.HOSTILE, 1f, 1f);
		draw(s);
	}

	private static void cast(ServerPlayer p, String id) {
		if (!p.isAlive()) return;
		Skill s = Skills.get(id);
		MagicData d = MagicState.get(p);
		d.chronos = d.maxChronos();
		d.cooldowns.remove(id);
		if (s.fn().cast(p, d, d.power(s.path())) && s.pose() != Pose.NONE) Net.pose(p, s.pose().ordinal(), s.poseTicks(), s.id());
	}

	private static void look(ServerPlayer p, Entity at) {
		if (at != null && at.isAlive()) p.lookAt(EntityAnchorArgument.Anchor.EYES, at.position().add(0, at.getBbHeight() * 0.6, 0));
	}

	// ---------------------------------------------------------------- the scenes

	private static void stopArrows(ServerPlayer p, ServerLevel l) {
		Vec3 f = fwd(p), side = new Vec3(-f.z, 0, f.x), at = p.position();
		// off to the sides and far ahead, so nothing in the line of fire is between them and you
		double[][] where = {{10, -10}, {12, 10}, {14, 0}};
		List<Skeleton> sk = new ArrayList<>();
		for (double[] w : where) sk.add(skeleton(l, at.add(f.scale(w[0])).add(side.scale(w[1])), at));
		Scheduler.after(2, () -> { for (Skeleton s : sk) draw(s); });
		// arrows in flight at the moment of the cast (tick 30): they leave at ticks 16 to 27 and need 8 to 11 ticks
		int[] shots = {16, 19, 22, 25, 27};
		for (int i = 0; i < shots.length; i++) { int k = i; Scheduler.after(shots[i], () -> loose(l, sk.get(k % sk.size()), p)); }
		// a primed TNT high above, still 40 ticks from going off when time stops there; it hangs 6 blocks over the floor so the stage is spared
		Scheduler.after(1, () -> {
			Vec3 t = at.add(f.scale(4)).add(0, 6.5, 0);
			PrimedTnt tnt = new PrimedTnt(l, t.x, t.y, t.z, null);
			tnt.setFuse(70);
			tnt.setNoGravity(true);
			tnt.setDeltaMovement(Vec3.ZERO);
			l.addFreshEntity(tnt);
		});
		// two husks within reach (their AI is on, so a blow sends them flying when time runs again)
		List<Mob> husks = new ArrayList<>();
		Scheduler.after(22, () -> {
			for (int i = 0; i < 2; i++) {
				Vec3 h = at.add(f.scale(3.3)).add(side.scale(i == 0 ? -1.6 : 1.6));
				Mob m = EntityType.HUSK.create(l);
				m.moveTo(h.x, h.y, h.z, yawTo(h, at), 0);
				m.setPersistenceRequired();
				m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
				m.setHealth(400);
				l.addFreshEntity(m);
				husks.add(m);
			}
		});
		Scheduler.after(30, () -> cast(p, "time_stop"));
		// the sword for the scripted blows (an empty hand would only tickle)
		Scheduler.after(34, () -> p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD)));
		for (int i = 0; i < 6; i++) {
			int k = i;
			Scheduler.after(42 + i * 14, () -> {
				if (husks.isEmpty()) return;
				Mob h = husks.get(k % husks.size());
				look(p, h);
				p.resetAttackStrengthTicker();
				p.swing(InteractionHand.MAIN_HAND, true);
				p.attack(h);
			});
		}
		Scheduler.after(125, () -> p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY));
	}

	private static void slowArrows(ServerPlayer p, ServerLevel l) {
		Vec3 f = fwd(p), side = new Vec3(-f.z, 0, f.x), at = p.position();
		List<Skeleton> sk = new ArrayList<>();
		sk.add(skeleton(l, at.add(f.scale(19)).add(side.scale(-3)), at));
		sk.add(skeleton(l, at.add(f.scale(21)).add(side.scale(3)), at));
		Scheduler.after(2, () -> { for (Skeleton s : sk) draw(s); });
		// the bubble sits on the floor 9 blocks ahead (4.5 blocks across): the arrows enter it 13 blocks out and leave it 4 blocks in front of you
		Scheduler.after(6, () -> {
			p.lookAt(EntityAnchorArgument.Anchor.EYES, at.add(f.scale(9)));
			cast(p, "time_slow");
		});
		for (int i = 0; i < 8; i++) { int k = i; Scheduler.after(14 + i * 10, () -> loose(l, sk.get(k % sk.size()), p)); }
	}
}
