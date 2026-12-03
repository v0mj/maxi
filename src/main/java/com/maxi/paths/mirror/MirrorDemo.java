package com.maxi.paths.mirror;

import com.maxi.magic.*;
import com.maxi.net.Net;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Dev scenes of the parry and the copies (run through LightDemo, {@code /maxi demo show <name>}):
 * <ul>
 *   <li>{@code mirror_parry}: a skeleton 9 blocks ahead looses an arrow (an ordinary parry), a husk strikes (the blow goes back), a
 *       second arrow comes and the demo forces a perfect parry (slow-motion, flash);</li>
 *   <li>{@code mirror_copy_<kind>}: stores that kind of copy and fires it at the middle foe (kinds: {@link MirrorCopies#KINDS}).</li>
 *   <li>{@code mirror_liquid} (Task 5): the mastery. Cast at the middle foe (the cutscene and the pour), then for 8 s the husks strike and
 *       two skeletons from the sides loose arrows: holes open in the body and flow shut, the arrows fly through, the arms run out into
 *       blades for a swing now and then. The mastery runs on to its end and melts away.</li>
 * </ul>
 */
public final class MirrorDemo {
	private MirrorDemo() {}

	public static boolean handles(String what) {
		return what.equals("mirror_parry") || what.equals("mirror_liquid") || (what.startsWith("mirror_copy_") && MirrorCopies.KINDS.contains(what.substring(12)));
	}

	/** foes: the husks LightDemo put in front of the player (mid is the middle one). */
	public static void run(ServerPlayer p, ServerLevel l, LivingEntity mid, List<Mob> foes, String what) {
		if (what.equals("mirror_parry")) parry(p, l, mid, foes);
		else if (what.equals("mirror_liquid")) liquid(p, l, mid, foes);
		else copy(p, l, mid, foes, what.substring(12));
	}

	private static void look(ServerPlayer p, LivingEntity at) {
		if (at != null && at.isAlive()) p.lookAt(EntityAnchorArgument.Anchor.EYES, at.getEyePosition());
	}

	private static void parry(ServerPlayer p, ServerLevel l, LivingEntity mid, List<Mob> foes) {
		Vec3 look = Vec3.directionFromRotation(0, p.getYRot()).multiply(1, 0, 1).normalize();
		Vec3 at = p.position().add(look.scale(9));
		Mob shooter = EntityType.SKELETON.create(l);
		if (shooter == null) return;
		shooter.moveTo(at.x, p.getY(), at.z, p.getYRot() + 180, 0);
		shooter.setNoAi(true);
		shooter.setPersistenceRequired();
		shooter.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
		shooter.setHealth(400);
		l.addFreshEntity(shooter);
		Skill parry = Skills.get("mirror_parry");
		Mob striker = foes.get(Math.min(1, foes.size() - 1));
		// the three scenes happen to a survivor, so the hurt hook sees them
		Scheduler.after(5, () -> { p.setGameMode(GameType.SURVIVAL); p.setHealth(p.getMaxHealth()); });
		// 1: an arrow, an ordinary parry
		Scheduler.after(25, () -> arrow(l, shooter, p));
		Scheduler.after(27, () -> open(p, parry, shooter));
		// 2: a blow, thrown back at the husk
		Scheduler.after(75, () -> open(p, parry, striker));
		Scheduler.after(76, () -> {
			if (!p.isAlive() || !striker.isAlive()) return;
			p.invulnerableTime = 0;
			p.hurt(l.damageSources().mobAttack(striker), 6f);
		});
		// 3: another arrow, a perfect parry forced
		Scheduler.after(125, () -> { arrow(l, shooter, p); MirrorParry.forcePerfect(p); });
		Scheduler.after(127, () -> open(p, parry, shooter));
		Scheduler.after(190, () -> { p.setGameMode(GameType.CREATIVE); p.setHealth(p.getMaxHealth()); shooter.discard(); });
	}

	/** The run of the mastery scene that is current: tasks of an older run (a repeated demo call) end themselves. */
	private static int liquidRun;

	/**
	 * Mastery scene: see the class comment. Every call starts fresh (a mastery still running is ended, cooldown and mercury are full). The
	 * foes wait out of sight while the camera rides the pour and come back to their places after it. The player is a survivor only while
	 * the body really is liquid, and nothing strikes them otherwise (a cast that failed must not end in a death).
	 */
	private static void liquid(ServerPlayer p, ServerLevel l, LivingEntity mid, List<Mob> foes) {
		Skill liquid = Skills.get("mirror_liquid");
		int run = ++liquidRun;
		MirrorLiquid.stop(p);
		MagicData d0 = MagicState.get(p);
		d0.cooldowns.remove(liquid.id());
		d0.mercury = d0.maxMercury();
		if (p.isAlive()) { p.setGameMode(GameType.CREATIVE); p.setHealth(p.getMaxHealth()); }
		Vec3 look = Vec3.directionFromRotation(0, p.getYRot()).multiply(1, 0, 1).normalize();
		Vec3 right = new Vec3(-look.z, 0, look.x);
		List<Mob> archers = new java.util.ArrayList<>();
		for (int side = -1; side <= 1; side += 2) {
			Mob sk = EntityType.SKELETON.create(l);
			if (sk == null) continue;
			Vec3 at = p.position().add(look.scale(1.5)).add(right.scale(7.0 * side));
			sk.moveTo(at.x, p.getY(), at.z, p.getYRot() + (side > 0 ? 90 : -90), 0);
			sk.setNoAi(true);
			sk.setPersistenceRequired();
			sk.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
			sk.setHealth(400);
			l.addFreshEntity(sk);
			archers.add(sk);
		}
		// the husks stand right in front of the player: the camera of the pour would sit inside them, so they wait far behind the scene
		// (the same line, 16 blocks on) until the camera is back
		Vec3 away = look.scale(16);
		List<Vec3> homes = new java.util.ArrayList<>();
		for (Mob m : foes) {
			homes.add(m.position());
			m.setInvulnerable(true);
			m.moveTo(m.getX() + away.x, m.getY(), m.getZ() + away.z, m.getYRot(), m.getXRot());
		}
		int back = 76, from = 84;
		Scheduler.after(back, () -> {
			for (int i = 0; i < foes.size(); i++) {
				Mob m = foes.get(i);
				if (!m.isAlive()) continue;
				Vec3 h = homes.get(i);
				m.moveTo(h.x, h.y, h.z, m.getYRot(), m.getXRot());
				m.setInvulnerable(false);
				l.sendParticles(net.minecraft.core.particles.ParticleTypes.POOF, h.x, h.y + 1.0, h.z, 10, 0.3, 0.6, 0.3, 0.03);
			}
		});
		// the cast; only a body that really is liquid makes the player a survivor, so the hurt hook sees the blows
		Scheduler.after(8, () -> {
			if (run != liquidRun) return;
			boolean cast = open(p, liquid, mid);
			if (cast && MirrorLiquid.active(p)) { p.setGameMode(GameType.SURVIVAL); p.setHealth(p.getMaxHealth()); }
		});
		// the husks strike (every 9 ticks, from the three sides in turn), the skeletons shoot through the body (every 12): all of it only
		// while the body is liquid
		Scheduler.repeat(from, 9, 18, i -> {
			if (run != liquidRun || !p.isAlive() || !MirrorLiquid.active(p)) return false;
			Mob striker = foes.isEmpty() ? null : foes.get(i % foes.size());
			if (striker == null || !striker.isAlive()) return true;
			p.invulnerableTime = 0;
			p.hurt(l.damageSources().mobAttack(striker), 5f + (i % 3) * 3f);
			return true;
		});
		Scheduler.repeat(from + 4, 12, 13, i -> {
			if (run != liquidRun || !p.isAlive() || !MirrorLiquid.active(p) || archers.isEmpty()) return false;
			arrow(l, archers.get(i % archers.size()), p);
			return true;
		});
		// the arms run out into blades for a swing now and then
		Scheduler.repeat(from + 2, 22, 7, i -> {
			if (run != liquidRun || !p.isAlive() || !MirrorLiquid.active(p)) return false;
			p.swing(i % 2 == 0 ? net.minecraft.world.InteractionHand.MAIN_HAND : net.minecraft.world.InteractionHand.OFF_HAND, true);
			return true;
		});
		Scheduler.after(from + 190, () -> {
			for (Mob a : archers) a.discard();
			if (run == liquidRun && p.isAlive()) { p.setGameMode(GameType.CREATIVE); p.setHealth(p.getMaxHealth()); }
		});
	}

	/** The way a player casts it: aim, open the window, play the pose. */
	private static boolean open(ServerPlayer p, Skill s, LivingEntity aim) {
		if (!p.isAlive()) return false;
		look(p, aim);
		MagicData d = MagicState.get(p);
		d.mercury = d.maxMercury();
		d.cooldowns.remove(s.id());
		boolean cast = s.fn().cast(p, d, d.power(s.path()));
		if (cast && s.pose() != Pose.NONE) Net.pose(p, s.pose().ordinal(), s.poseTicks(), s.id());
		return cast;
	}

	private static void arrow(ServerLevel l, Mob from, ServerPlayer to) {
		if (!from.isAlive() || !to.isAlive()) return;
		var arrow = new Arrow(l, from, new ItemStack(Items.ARROW), null);
		Vec3 d = to.getEyePosition().subtract(from.getEyePosition());
		arrow.setPos(from.getEyePosition().add(d.normalize()));
		arrow.shoot(d.x, d.y + d.horizontalDistance() * 0.05, d.z, 1.8f, 0);
		l.addFreshEntity(arrow);
		l.playSound(null, from.blockPosition(), net.minecraft.sounds.SoundEvents.SKELETON_SHOOT, net.minecraft.sounds.SoundSource.HOSTILE, 1f, 1f);
	}

	private static void copy(ServerPlayer p, ServerLevel l, LivingEntity mid, List<Mob> foes, String kind) {
		Skill fire = Skills.get("mirror_copy");
		Scheduler.after(8, () -> {
			look(p, mid);
			String k = kind.equals("spell") ? "spell:light_throw" : kind;
			ItemStack stack = kind.equals("witch") ? net.minecraft.world.item.alchemy.PotionContents.createItemStack(Items.SPLASH_POTION, net.minecraft.world.item.alchemy.Potions.HARMING) : ItemStack.EMPTY;
			MirrorCopies.store(p, k, stack, false);
		});
		// the target stands 8 blocks out and still, so the chrome copy is seen in flight (the husks walk up to the player otherwise); the other
		// husks stand back too, behind and to the sides of it, so nothing is close to the camera
		Scheduler.after(30, () -> {
			if (!p.isAlive()) return;
			Vec3 f = Vec3.directionFromRotation(0, p.getYRot()).multiply(1, 0, 1).normalize();
			Vec3 side = new Vec3(-f.z, 0, f.x);
			int n = 0;
			for (Mob m : foes) {
				if (!m.isAlive()) continue;
				boolean target = m == mid;
				Vec3 at = p.position().add(f.scale(target ? 8 : 12)).add(side.scale(target ? 0 : (n++ % 2 == 0 ? -3.5 : 3.5)));
				m.setNoAi(true);
				m.moveTo(at.x, p.getY(), at.z, p.getYRot() + 180, 0);
				m.setDeltaMovement(Vec3.ZERO);
			}
		});
		Scheduler.after(35, () -> {
			if (!p.isAlive()) return;
			look(p, mid);
			MagicData d = MagicState.get(p);
			d.mercury = d.maxMercury();
			// the demo calls fire() itself, not the skill, so the arm that the skill would turn to chrome is turned here
			MirrorArm.pulse(p, 18);
			if (MirrorCopies.fire(p, d) && fire.pose() != Pose.NONE) Net.pose(p, fire.pose().ordinal(), fire.poseTicks(), fire.id());
		});
	}
}
