package com.maxi.paths.fate;

import com.maxi.fx.Fx;
import com.maxi.fx.Sfx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.magic.Pose;
import com.maxi.magic.Scheduler;
import com.maxi.magic.Skills;
import com.maxi.magic.SpellDamage;
import com.maxi.magic.Targeting;
import com.maxi.net.Net;
import com.maxi.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The Zuendung path's skills (plan 2026-12-04-bomb-path). Task 2: the seven actives; marks live in {@link BombMarks}, every
 * explosion goes through {@link BombBlast}, the passives in {@link FatePassives}.
 * <ul>
 *   <li>fate_blast Knall: the free first skill, a NORMAL blast right where you look (up to fate_blast_range).</li>
 *   <li>fate_combo Zuendschlaege: the empty-hand left click, 3 punches of your own; every punch marks (an Erste Bombe main mark).</li>
 *   <li>fate_bomb Erste Bombe: mark what you look at (sneak: contact mark; sneak at nothing: a contact mark on yourself), or with
 *   nothing new in sight detonate your main marks (that press costs nothing).</li>
 *   <li>fate_seeker Suchbombe ({@link SeekerBomb}), fate_bubbles Luftblasen ({@link BubbleBomb}), fate_jump Sprengsprung,
 *   fate_chain Kettenzuendung, fate_coin Splittermuenze ({@link BombCoin}, {@link Shrapnel}).</li>
 * </ul>
 * Task 3 owns fate_loop, fate_rain, fate_twin and the hidden secrets (lasting effects, no entry here).
 * <p>
 * Standless (2026-12-04): there is no spirit; the walker's own hands do the work, through the generic caster poses and the
 * vanilla arm swing. A touch is an ember spark line from the hand to the target and a small spark ring on it ({@link #touchFx}).
 */
public final class FateSkills {
	private FateSkills() {}

	public static void register() {
		BombMarks.init();
		FatePassives.init();
		Skills.skill("fate_blast", 15, 20, Pose.NONE, 0, FateSkills::blast); // the snap clip is played in blast()
		// Zuendschlaege: the left click with an empty hand (Net.WeaponSwingC2S); from the bar the same blow, with the arm swing
		Skills.skill("fate_combo", 0, 8, Pose.NONE, 8, (p, d, pw) -> { combo(p, true); return true; });
		Skills.skill("fate_bomb", 10, 10, Pose.NONE, 0, FateSkills::bomb); // point (mark) or snap (detonate): played in bomb()
		Skills.skill("fate_seeker", 30, 300, Pose.PUSH, 12, FateSkills::seeker);
		Skills.skill("fate_bubbles", 25, 240, Pose.PUSH, 12, FateSkills::bubbles);
		Skills.skill("fate_jump", 15, 60, Pose.LEAP, 8, FateSkills::jump);
		Skills.skill("fate_chain", 30, 200, Pose.RAISE, 14, FateSkills::chain);
		Skills.skill("fate_coin", 20, 160, Pose.THRUST, 10, FateSkills::coin);
		// Task 3: the mastery Zeitschleife (BombLoop), the scroll secrets (BombScrolls), the hidden secrets (BombSecrets)
		Skills.skill("fate_loop", 80, 2400, Pose.RAISE, 20, BombLoop::cast);
		// scroll secrets
		Skills.skill("fate_rain", 50, 900, Pose.RAISE, 16, BombScrolls::rain);
		Skills.skill("fate_twin", 40, 1200, Pose.SELF, 14, BombScrolls::twin);
		BombLoop.init();
		BombScrolls.init();
		BombSecrets.init();
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(srv -> { COMBO.clear(); FatePassives.clear(); });
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((h, srv) -> { COMBO.remove(h.player.getUUID()); FatePassives.forget(h.player.getUUID()); });
	}

	// ================================================================ Zuendschlaege

	/** Each walker's combo: the next blow (0..2), the game time of the last one, and when the next may come. */
	private static final Map<UUID, long[]> COMBO = new HashMap<>();

	/** The empty-hand left click (Net.WeaponSwingC2S): the client has swung the arm already. */
	public static void combo(ServerPlayer p) { combo(p, false); }

	/**
	 * Zuendschlaege: your own fists, three blows on the foe in front (reach fate_combo_reach): a jab, a hook, a heavy palm (the
	 * push pose). Every blow that lands marks the foe (BombMarks.punch: a main mark, a full set drops the oldest). Nobody in reach:
	 * the fist strikes the air in a puff of smoke. The combo resets after fate_combo_reset_ticks. swing: swing the arm for everyone,
	 * the walker too (the skill bar, the demos).
	 */
	public static boolean combo(ServerPlayer p, boolean swing) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.FATE) || !d.unlocked.contains("fate_combo") || p.isSpectator() || !p.isAlive()) return false;
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		long[] c = COMBO.computeIfAbsent(p.getUUID(), k -> new long[]{0, Long.MIN_VALUE / 2, 0});
		if (now < c[2] && now >= c[1]) return false; // still mid-blow
		if (now - c[1] > Fate.ti("fate_combo_reset_ticks") || now < c[1]) c[0] = 0;
		int blow = (int) c[0];
		c[0] = (blow + 1) % 3;
		c[1] = now;
		c[2] = now + (blow == 2 ? 10 : 6);
		if (swing) p.swing(InteractionHand.MAIN_HAND, true);
		if (blow == 2) Net.pose(p, Pose.PUSH.ordinal(), 10, "fate_combo"); // the heavy palm
		LivingEntity t = Targeting.lookEntity(p, Fate.v("fate_combo_reach"));
		Vec3 hand = hand(p);
		Sfx.play(l, hand, SoundEvents.PLAYER_ATTACK_SWEEP, 0.35f, 1.5f + blow * 0.15f);
		// the fist trails a few embers
		Fx.send(l, Fate.EMBER, hand.add(p.getLookAngle().scale(0.4)), 2 + blow, 0.08, 0.02);
		if (t == null) {
			// strikes the air at arm's length
			Vec3 puff = p.getEyePosition().add(p.getLookAngle().scale(1.6)).add(0, -0.3, 0);
			l.sendParticles(ParticleTypes.SMOKE, puff.x, puff.y, puff.z, 4, 0.1, 0.1, 0.1, 0.02);
			l.sendParticles(ParticleTypes.SMALL_FLAME, puff.x, puff.y, puff.z, 1 + blow, 0.08, 0.08, 0.08, 0.02);
			return true;
		}
		float dmg = (float) Fate.v("fate_combo_" + (blow + 1));
		// the blow lands as the arm reaches out
		Scheduler.after(2, () -> {
			if (!p.isAlive() || !t.isAlive() || t.level() != p.level()) return;
			Vec3 at = t.position().add(0, t.getBbHeight() * 0.55, 0);
			if (SpellDamage.hurt(t, p, p, PathType.FATE, dmg)) {
				SpellDamage.knock(t, p.position(), blow == 2 ? 0.55 : 0.25, blow == 2 ? 0.2 : 0.05);
				l.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 6 + blow * 3, 0.2, 0.25, 0.2, 0.25);
				l.sendParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 2 + blow, 0.15, 0.2, 0.15, 0.03);
				l.sendParticles(ParticleTypes.SMOKE, at.x, at.y, at.z, 3, 0.15, 0.2, 0.15, 0.02);
				Fx.send(l, Fate.SPARK, at, 3 + blow * 2, 0.2, 0.05);
				Sfx.play(l, at, blow == 2 ? SoundEvents.PLAYER_ATTACK_STRONG : SoundEvents.PLAYER_ATTACK_KNOCKBACK, 0.7f, 1.1f - blow * 0.1f);
			}
			if (t.isAlive()) BombMarks.punch(p, t); // touching is marking: every punch leaves a bomb (a main mark)
		});
		return true;
	}

	// ================================================================ Knall

	/**
	 * Knall: a NORMAL blast right where you look: the creature you aim at, else the block (up to fate_blast_range), else the point
	 * that far out in the air. A flash in the hand, an ember spark line to the spot, a short fuse hiss, then the blast (fate_mark_radius,
	 * fate_mark_damage). Heat as every blast; when big-ready it is the Grossbombe (BombBlast).
	 */
	private static boolean blast(ServerPlayer p, MagicData d, float pw) {
		ServerLevel l = p.serverLevel();
		double range = Fate.v("fate_blast_range");
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		LivingEntity t = lookAny(p, range) instanceof LivingEntity le && le != p ? le : null;
		Vec3 at;
		if (t != null) at = mid(t);
		else {
			BlockHitResult r = l.clip(new ClipContext(eye, eye.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			at = r.getType() == HitResult.Type.BLOCK ? r.getLocation().add(Vec3.atLowerCornerOf(r.getDirection().getNormal()).scale(0.3))
					: eye.add(look.scale(range));
		}
		// the snap (clip fate_snap, 10 ticks: the click lands at tick 5, with the blast)
		snap(p);
		Vec3 h = hand(p);
		handFlash(l, h, 0.45f);
		touchFx(l, h, at, t != null ? ring(t) : 0.5);
		Sfx.play(l, h, ModSounds.BOMB_FUSE, 0.6f, 1.6f);
		Sfx.play(l, at, ModSounds.BOMB_FUSE, 0.8f, 1.4f);
		Scheduler.after(5, () -> {
			if (!p.isAlive() || p.level() != l) return;
			boolean on = t != null && t.isAlive() && t.level() == l;
			BombBlast.explode(p, l, on ? mid(t) : at, (float) Fate.v("fate_mark_radius"), (float) Fate.v("fate_mark_damage"), BombBlast.Kind.NORMAL,
					on ? t : null, false);
		});
		return true;
	}

	// ================================================================ Erste Bombe

	private static boolean bomb(ServerPlayer p, MagicData d, float pw) {
		ServerLevel l = p.serverLevel();
		boolean sneak = p.isShiftKeyDown();
		double range = Fate.v("fate_bomb_range");
		Entity e = lookAny(p, range);
		BlockHitResult bh = null;
		if (e == null) {
			Vec3 eye = p.getEyePosition();
			BlockHitResult r = l.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			if (r.getType() == HitResult.Type.BLOCK) bh = r;
		}
		BlockPos bp = bh == null ? null : bh.getBlockPos();
		List<BombMarks.Mark> mains = BombMarks.mains(p);
		boolean newTarget = e != null ? mains.stream().noneMatch(m -> e.getUUID().equals(m.entity))
				: bp != null && mains.stream().noneMatch(m -> bp.equals(m.block));

		if (!newTarget || (e == null && bh == null && !sneak)) {
			// nothing new in sight: you snap your fingers and every main mark goes off; this press is free
			if (mains.isEmpty()) {
				Sfx.play(l, hand(p), SoundEvents.FIRE_EXTINGUISH, 0.4f, 1.8f);
				return false;
			}
			snap(p);
			Scheduler.after(5, () -> { if (p.isAlive()) { handFlash(l, hand(p), 0.5f); Sfx.play(l, hand(p), ModSounds.BOMB_MARK, 0.9f, 0.7f); } });
			for (int i = 0; i < mains.size(); i++) {
				BombMarks.Mark m = mains.get(i);
				Scheduler.after(5 + i * 3, () -> { if (p.isAlive() && BombMarks.has(p, m)) BombMarks.detonate(p, m); });
			}
			refund(p, d, "fate_bomb");
			return true;
		}
		if (e == null && bh == null) {
			// sneak at nothing: a contact mark on yourself (Lebende Lunte carries it; it never hurts you)
			BombMarks.mark(p, p, true);
			return true;
		}
		// you point (clip fate_point): as the arm is out, an ember spark line runs from your hand to it, a spark ring, the mark clicks on
		Net.pose(p, Pose.PUSH.ordinal(), 10, "fate_point");
		Scheduler.after(2, () -> {
			if (!p.isAlive() || p.level() != l) return;
			if (e != null) {
				if (e.isRemoved()) return;
				touchFx(l, hand(p), mid(e), ring(e));
				BombMarks.mark(p, e, sneak);
			} else {
				touchFx(l, hand(p), Vec3.atCenterOf(bp), 0.65);
				BombMarks.markBlock(p, l, bp, sneak);
			}
		});
		return true;
	}

	/** The first entity of any kind under the crosshair (mobs, players, items, the Suchbombe), not the owner's own helpers. */
	static Entity lookAny(ServerPlayer p, double range) {
		Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
		Vec3 end = eye.add(look.scale(range));
		BlockHitResult block = p.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
		if (block.getType() != HitResult.Type.MISS) end = block.getLocation();
		AABB box = p.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0);
		EntityHitResult r = ProjectileUtil.getEntityHitResult(p, eye, end, box, x -> x != p && !x.isSpectator()
				&& !(x instanceof BubbleBomb) && !(x instanceof BombCoin) && (x.isPickable() || x instanceof ItemEntity), range * range);
		if (r != null) return r.getEntity();
		return Targeting.lookEntity(p, range); // aim assist for creatures
	}

	/** The press cost nothing after all (Erste Bombe's detonation): the powder MagicServer.pay takes right after is given first. */
	private static void refund(ServerPlayer p, MagicData d, String id) {
		if (p.getAbilities().instabuild) return;
		var s = Skills.get(id);
		if (s != null) { d.powder += com.maxi.Config.cost(s); d.dirty = true; }
	}

	// ================================================================ Suchbombe

	private static boolean seeker(ServerPlayer p, MagicData d, float pw) {
		ServerLevel l = p.serverLevel();
		// it rolls out of your hand
		Vec3 from = hand(p);
		SeekerBomb.spawn(p, from);
		Sfx.play(l, from, ModSounds.BOMB_SEEKER, 0.9f, 1.0f);
		Sfx.play(l, from, ModSounds.BOMB_FUSE, 0.5f, 1.4f);
		l.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 6, 0.15, 0.15, 0.15, 0.02);
		l.sendParticles(ParticleTypes.ELECTRIC_SPARK, from.x, from.y, from.z, 6, 0.15, 0.15, 0.15, 0.1);
		Fx.send(l, Fate.EMBER, from, 5, 0.2, 0.03);
		// its line, as a subtitle only (bomb.seeker carries "Schau her")
		return true;
	}

	// ================================================================ Luftblasen

	private static boolean bubbles(ServerPlayer p, MagicData d, float pw) {
		ServerLevel l = p.serverLevel();
		boolean hidden = d.unlocked.contains("fate_p_bubbles");
		int n = Fate.ti(hidden ? "fate_bubbles_count_upgraded" : "fate_bubbles_count");
		// blown from your hand
		Vec3 look = p.getLookAngle();
		Vec3 base = hand(p).add(look.scale(0.3));
		l.sendParticles(ParticleTypes.CLOUD, base.x, base.y, base.z, 3, 0.06, 0.06, 0.06, 0.02);
		Sfx.play(l, base, SoundEvents.BREEZE_INHALE, 0.3f, 1.8f);
		Vec3 right = new Vec3(-look.z, 0, look.x);
		right = right.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : right.normalize();
		for (int i = 0; i < n; i++) {
			int k = i;
			Vec3 r = right;
			Scheduler.after(1 + i * 2, () -> {
				if (!p.isAlive() || p.level() != l) return;
				double off = (k - (n - 1) / 2.0) * 0.35;
				Vec3 at = base.add(r.scale(off)).add(0, (l.random.nextDouble() - 0.5) * 0.4, 0);
				Vec3 dir = p.getLookAngle().add(r.scale(off * 0.25)).add(0, 0.05 + (l.random.nextDouble() - 0.5) * 0.1, 0).normalize();
				BubbleBomb.spawn(p, at, dir.scale(0.22), hidden);
				if (!hidden || k == 0) Sfx.play(l, at, ModSounds.BOMB_BUBBLE, 0.5f, 1.2f + k * 0.08f);
				if (!hidden) l.sendParticles(ParticleTypes.BUBBLE_POP, at.x, at.y, at.z, 3, 0.1, 0.1, 0.1, 0.02);
			});
		}
		return true;
	}

	// ================================================================ Sprengsprung

	private static boolean jump(ServerPlayer p, MagicData d, float pw) {
		if (!FatePassives.canJump(p)) return false; // once in the air until you land
		ServerLevel l = p.serverLevel();
		Vec3 feet = p.position().add(0, 0.1, 0);
		BombBlast.explode(p, l, feet, (float) Fate.v("fate_small_radius"), (float) Fate.v("fate_small_damage"), BombBlast.Kind.SMALL);
		Vec3 fwd = Targeting.flat(p.getLookAngle()).scale(Fate.v("fate_jump_forward"));
		p.setDeltaMovement(fwd.x, Fate.v("fate_jump_up"), fwd.z);
		p.hurtMarked = true;
		p.fallDistance = 0;
		FatePassives.jumped(p);
		l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, feet.x, feet.y, feet.z, 3, 0.2, 0.05, 0.2, 0.02);
		return true;
	}

	// ================================================================ Kettenzuendung

	private static boolean chain(ServerPlayer p, MagicData d, float pw) {
		ServerLevel l = p.serverLevel();
		Set<UUID> followed = new HashSet<>();
		int lit = BombMarks.chain(p, Fate.v("fate_chain_range"), (m, r) -> {
			// one step of chaining: every hostile mob the blast caught is briefly marked and pops a moment later
			for (LivingEntity x : r.hit()) {
				if (!x.isAlive() || !(x instanceof Enemy) || x.getUUID().equals(m.entity) || !followed.add(x.getUUID())) continue;
				Vec3 at0 = x.position().add(0, x.getBbHeight() + 0.2, 0);
				Sfx.play(l, at0, ModSounds.BOMB_MARK, 0.5f, 1.4f);
				l.sendParticles(ParticleTypes.ELECTRIC_SPARK, at0.x, at0.y, at0.z, 5, 0.15, 0.1, 0.15, 0.06);
				Fx.send(l, Fate.EMBER, at0, 3, 0.15, 0.02);
				Scheduler.after(Fate.ti("fate_chain_follow_ticks"), () -> {
					if (!p.isAlive() || !x.isAlive() || x.level() != l) return;
					BombBlast.explode(p, l, x.position().add(0, x.getBbHeight() * 0.5, 0), (float) Fate.v("fate_small_radius"),
							(float) Fate.v("fate_small_damage"), BombBlast.Kind.SMALL, x, true);
				});
			}
		});
		if (lit == 0) {
			Sfx.play(l, hand(p), SoundEvents.FIRE_EXTINGUISH, 0.4f, 1.8f);
			return false; // no marks in range: nothing spent
		}
		// your raised hand flares
		Vec3 h = raisedHand(p);
		handFlash(l, h, 0.8f);
		Sfx.play(l, h, ModSounds.BOMB_FUSE, 1.0f, 0.9f);
		l.sendParticles(ParticleTypes.ELECTRIC_SPARK, h.x, h.y, h.z, 10, 0.2, 0.2, 0.2, 0.15);
		return true;
	}

	// ================================================================ Splittermuenze

	private static boolean coin(ServerPlayer p, MagicData d, float pw) {
		ServerLevel l = p.serverLevel();
		Vec3 from = hand(p);
		BombCoin.throwFrom(p, from, p.getLookAngle());
		Sfx.play(l, from, ModSounds.BOMB_COIN, 0.7f, 1.5f);
		Sfx.play(l, from, SoundEvents.ARROW_SHOOT, 0.4f, 1.8f);
		l.sendParticles(ParticleTypes.ELECTRIC_SPARK, from.x, from.y, from.z, 4, 0.05, 0.05, 0.05, 0.1);
		Fx.send(l, Fate.SPARK, from, 3, 0.08, 0.04);
		return true;
	}

	// ================================================================ shared

	/** The middle of a body. */
	static Vec3 mid(Entity e) { return e.position().add(0, e.getBbHeight() * 0.5, 0); }

	/** The spark ring's radius round a body. */
	static double ring(Entity e) { return e.getBbWidth() * 0.5 + 0.35; }

	/**
	 * A touch from afar: an ember spark line from the hand to at, sparks off the fingertips and a small spark ring round at (radius r).
	 * No sound: the mark clicks (bomb.mark) on its own.
	 */
	public static void touchFx(ServerLevel l, Vec3 from, Vec3 at, double r) {
		Vec3 d = at.subtract(from);
		int n = Mth.clamp((int) (d.length() / 0.28), 2, 40);
		for (int i = 0; i <= n; i++) Fx.send(l, i % 2 == 0 ? Fate.SPARK : Fate.EMBER, from.add(d.scale(i / (double) n)), 1, 0.03, 0.004);
		l.sendParticles(ParticleTypes.ELECTRIC_SPARK, from.x, from.y, from.z, 3, 0.05, 0.05, 0.05, 0.05);
		Fx.ring(l, at, r, 0xFFB45A, 14, 0.13f, 0.03);
		l.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 5, r * 0.4, 0.15, r * 0.4, 0.06);
	}

	/**
	 * The whole touch without a cast (demos, scripted marks): the push pose, the spark line and ring; mark: e becomes a main mark
	 * (returned), else only the click sounds.
	 */
	public static BombMarks.Mark touch(ServerPlayer p, Entity e, boolean mark) {
		if (!p.isAlive() || e.isRemoved()) return null;
		ServerLevel l = p.serverLevel();
		Net.pose(p, Pose.PUSH.ordinal(), 10, "fate_point");
		touchFx(l, hand(p), mid(e), ring(e));
		if (mark) return BombMarks.mark(p, e, false);
		Sfx.play(l, mid(e), ModSounds.BOMB_MARK, 0.8f, 1.1f);
		return null;
	}

	/** The detonation gesture: the hand comes up and snaps (clip fate_snap, 10 ticks; the click is at tick 5) with a click sound on it. */
	public static void snap(ServerPlayer p) {
		Net.pose(p, Pose.PUSH.ordinal(), 10, "fate_snap");
		ServerLevel l = p.serverLevel();
		Scheduler.after(5, () -> { if (p.isAlive() && p.level() == l) Sfx.play(l, hand(p), net.minecraft.sounds.SoundEvents.TRIPWIRE_CLICK_ON, 1.0f, 1.9f); });
	}

	/** A flash in the hand: an ember flash, sparks, a lick of flame. */
	public static void handFlash(ServerLevel l, Vec3 at, float size) {
		Fx.flash(l, at, 0xFFB45A, size);
		l.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6, 0.1, 0.1, 0.1, 0.08);
		l.sendParticles(ParticleTypes.SMALL_FLAME, at.x, at.y, at.z, 2, 0.06, 0.06, 0.06, 0.01);
		Fx.send(l, Fate.EMBER, at, 4, 0.12, 0.03);
	}

	/** Where the raised hand is (Pose.RAISE): above the head, on the side of the main arm. */
	static Vec3 raisedHand(ServerPlayer p) {
		Vec3 f = Targeting.flat(p.getLookAngle());
		Vec3 right = new Vec3(-f.z, 0, f.x);
		double side = p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 0.35 : -0.35;
		return p.position().add(0, p.getBbHeight() + 0.55, 0).add(f.scale(0.15)).add(right.scale(side));
	}

	/** Where the casting hand is: a little in front of the chest, on the side of the main arm. */
	static Vec3 hand(ServerPlayer p) {
		Vec3 look = p.getLookAngle();
		Vec3 right = new Vec3(-look.z, 0, look.x);
		right = right.lengthSqr() < 1e-6 ? Vec3.ZERO : right.normalize();
		return p.getEyePosition().add(look.scale(0.7)).add(right.scale(p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT ? 0.3 : -0.3)).add(0, -0.45, 0);
	}
}
