package com.maxi.paths.mirror;

import com.maxi.fx.Fx;
import com.maxi.magic.*;
import com.maxi.net.Net;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.monster.breeze.Breeze;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.entity.projectile.windcharge.AbstractWindCharge;
import net.minecraft.world.entity.projectile.windcharge.BreezeWindCharge;
import net.minecraft.world.entity.projectile.windcharge.WindCharge;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Abbild, the copy (plan 2026-12-03-mirror-path, "Abbild"): everything the Mirror walker catches or is hit by is kept for 60 s
 * (one slot, two with Doppeltes Abbild) and fired once from the walker's own hand by mirror_copy, in the vanilla way of the
 * creature it came from but with the walker as owner. A copy is either a mob kind (skeleton, creeper, ...; see {@link #kindOf})
 * or "spell:" plus the id of a Maxi skill that hit the walker. Chrome is only the glitter on top: nothing here breaks a block
 * (the shots carry MirrorParry.TAG, which the explosion and fire mixins read).
 * <p>
 * Spells: the last Maxi skill an attacker cast (noted when it is cast, MagicServer) is what a spell hit on a Mirror walker stores
 * (SpellDamage.hurt tells noteSpellHit); fired, it is cast through the skill registry as the walker at 60 % power, with the
 * resource of its path topped up for the cast and put back after, whatever path the walker walks. Mastery and secret skills
 * become a mirrored blow.
 */
public final class MirrorCopies {
	private MirrorCopies() {}

	/** kind: a mob kind ("skeleton", "creeper", ..., "blow") or "spell:<skill id>"; stack: the potion that hit (witch). */
	public record Copy(String kind, ItemStack stack, long expire) {}

	private static final Map<UUID, List<Copy>> COPIES = new HashMap<>();
	private record Cast(String id, long time) {}
	private static final Map<UUID, Cast> CAST = new HashMap<>();
	private static final class Trail { final Entity e; int left; Trail(Entity e, int left) { this.e = e; this.left = left; } }
	private static final List<Trail> TRAILS = new ArrayList<>();

	/** Kinds the table knows, for the demos (mirror_copy_<kind>). */
	public static final List<String> KINDS = List.of("skeleton", "stray", "bogged", "creeper", "blaze", "ghast", "evoker", "warden", "guardian", "shulker", "breeze", "witch", "wither", "spider", "blow", "spell");

	// ---------------------------------------------------------------- what a creature is, as a copy

	/** The copy kind of whoever (or whatever) attacked: the plan's table. Anything not in it is a mirrored blow. */
	public static String kindOf(Entity e) {
		if (e instanceof Stray) return "stray";
		if (e instanceof Bogged) return "bogged";
		if (e instanceof Skeleton) return "skeleton";
		if (e instanceof Creeper) return "creeper";
		if (e instanceof Blaze) return "blaze";
		if (e instanceof Ghast) return "ghast";
		if (e instanceof Evoker || e instanceof EvokerFangs) return "evoker";
		if (e instanceof Warden) return "warden";
		if (e instanceof Guardian) return "guardian";
		if (e instanceof Shulker) return "shulker";
		if (e instanceof Breeze) return "breeze";
		if (e instanceof Witch) return "witch";
		if (e instanceof WitherBoss) return "wither";
		if (e instanceof Spider) return "spider";
		return "blow";
	}

	/** The copy kind of a projectile: by its owner, or (no owner) by what it is. */
	public static String kindOfProjectile(Projectile pr) {
		Entity o = pr.getOwner();
		if (o != null && !(o instanceof Player)) return kindOf(o);
		if (pr instanceof AbstractArrow && !(pr instanceof ThrownTrident)) return "skeleton";
		if (pr instanceof SmallFireball) return "blaze";
		if (pr instanceof LargeFireball) return "ghast";
		if (pr instanceof WitherSkull) return "wither";
		if (pr instanceof ShulkerBullet) return "shulker";
		if (pr instanceof AbstractWindCharge) return "breeze";
		if (pr instanceof ThrownPotion) return "witch";
		return "blow";
	}

	// ---------------------------------------------------------------- the slots

	/** Keeps a copy for the walker (the oldest one goes when the slots are full) and tells the client. */
	public static void store(ServerPlayer p, String kind, ItemStack stack, boolean announce) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.MIRROR)) return;
		ServerLevel l = p.serverLevel();
		List<Copy> list = COPIES.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
		list.add(new Copy(kind, stack == null ? ItemStack.EMPTY : stack, l.getGameTime() + Mirror.ti("mirror_copy_expire_ticks")));
		int slots = Math.max(1, Mirror.ti(d.unlocked.contains("mirror_p_memory") ? "mirror_copy_slots_upgraded" : "mirror_copy_slots"));
		while (list.size() > slots) list.remove(0);
		sync(p);
		Vec3 at = p.position().add(0, p.getBbHeight() * 0.7, 0);
		Mirror.sound(l, at, SoundEvents.AMETHYST_BLOCK_CHIME, 0.5f, 1.9f);
		Mirror.sound(l, at, SoundEvents.HONEY_BLOCK_SLIDE, 0.25f, 1.6f);
		Mirror.chromeBurst(l, at, 5, 0.3);
		if (announce) MagicServer.tell(p, "msg.maxi.mirrorpath.copy_stored");
	}

	public static int count(ServerPlayer p) {
		List<Copy> list = COPIES.get(p.getUUID());
		return list == null ? 0 : list.size();
	}

	public static String lastKind(ServerPlayer p) {
		List<Copy> list = COPIES.get(p.getUUID());
		return list == null || list.isEmpty() ? null : list.get(list.size() - 1).kind();
	}

	/** Sends the stored copies (and how long each still lasts) to the walker's HUD. */
	public static void sync(ServerPlayer p) {
		List<Copy> list = COPIES.get(p.getUUID());
		long now = p.serverLevel().getGameTime();
		int n = list == null ? 0 : list.size();
		String[] kinds = new String[n];
		int[] ticks = new int[n];
		for (int i = 0; i < n; i++) { kinds[i] = list.get(i).kind(); ticks[i] = (int) Math.max(0, list.get(i).expire() - now); }
		if (ServerPlayNetworking.canSend(p, Net.MirrorS2C.TYPE)) ServerPlayNetworking.send(p, new Net.MirrorS2C(0, 0, kinds, ticks));
	}

	public static void forget(ServerPlayer p) {
		COPIES.remove(p.getUUID());
		CAST.remove(p.getUUID());
	}

	public static void clearState() {
		COPIES.clear();
		CAST.clear();
		TRAILS.clear();
	}

	/** Every server tick: copies run away after their time; the shots in flight glitter. */
	public static void tick(MinecraftServer server) {
		if (!COPIES.isEmpty() && server.getTickCount() % 10 == 0) {
			for (Iterator<Map.Entry<UUID, List<Copy>>> it = COPIES.entrySet().iterator(); it.hasNext(); ) {
				var en = it.next();
				ServerPlayer p = server.getPlayerList().getPlayer(en.getKey());
				if (p == null) { it.remove(); continue; }
				long now = p.serverLevel().getGameTime();
				if (en.getValue().removeIf(c -> c.expire() <= now)) {
					sync(p);
					Vec3 at = p.position().add(0, p.getBbHeight() * 0.7, 0);
					Mirror.sound(p.serverLevel(), at, SoundEvents.HONEY_BLOCK_BREAK, 0.4f, 1.4f);
					Mirror.chromeBurst(p.serverLevel(), at, 6, 0.3);
					MagicServer.tell(p, "msg.maxi.mirrorpath.copy_expired");
				}
				if (en.getValue().isEmpty()) it.remove();
			}
		}
		if (!TRAILS.isEmpty()) {
			for (Iterator<Trail> it = TRAILS.iterator(); it.hasNext(); ) {
				Trail t = it.next();
				if (t.e.isRemoved() || --t.left <= 0 || !(t.e.level() instanceof ServerLevel l)) { it.remove(); continue; }
				if (t.left % 2 == 0) MirrorFx.glint(l, t.e.position());
			}
		}
	}

	/** Lets a shot glitter in chrome for up to ticks while it flies. */
	public static void trail(Entity e, int ticks) {
		if (TRAILS.size() < 120) TRAILS.add(new Trail(e, ticks));
	}

	// ---------------------------------------------------------------- spells that hit you

	/** MagicServer: attacker cast this skill just now. */
	public static void noteCast(ServerPlayer p, String skill) {
		CAST.put(p.getUUID(), new Cast(skill, p.serverLevel().getGameTime()));
	}

	/** The skill the attacker cast last (within half a minute), or null. */
	public static String lastCast(ServerPlayer attacker) {
		Cast c = CAST.get(attacker.getUUID());
		return c != null && attacker.serverLevel().getGameTime() - c.time() < 600 ? c.id() : null;
	}

	/** SpellDamage: a player's spell hurt a player. A Mirror walker keeps that spell as a copy. */
	public static void noteSpellHit(ServerPlayer victim, ServerPlayer attacker) {
		if (victim == attacker || !MagicState.get(victim).has(PathType.MIRROR)) return;
		String id = lastCast(attacker);
		if (id != null) store(victim, "spell:" + id, null, true);
	}

	// ---------------------------------------------------------------- firing

	/** mirror_copy: fires the newest copy once. False (nothing paid) when there is none or nothing to aim at. */
	public static boolean fire(ServerPlayer p, MagicData d) {
		List<Copy> list = COPIES.get(p.getUUID());
		long now = p.serverLevel().getGameTime();
		if (list != null) list.removeIf(c -> c.expire() <= now);
		if (list == null || list.isEmpty()) { MagicServer.tell(p, "msg.maxi.mirrorpath.no_copy"); return false; }
		Copy c = list.get(list.size() - 1);
		ServerLevel l = p.serverLevel();
		Vec3 hand = Mirror.hand(p);
		boolean ok;
		if (c.kind().startsWith("spell:")) ok = spell(p, d, c.kind().substring(6));
		else ok = switch (c.kind()) {
			case "skeleton", "stray", "bogged" -> volley(p, c.kind());
			case "creeper" -> blast(p);
			case "blaze" -> blaze(p);
			case "ghast" -> ghast(p);
			case "evoker" -> fangs(p);
			case "warden" -> sonic(p);
			case "guardian" -> beam(p);
			case "shulker" -> bullets(p);
			case "breeze" -> wind(p);
			case "witch" -> potion(p, c.stack());
			case "wither" -> skulls(p);
			case "spider" -> web(p);
			default -> blow(p);
		};
		if (!ok) return false;
		list.remove(c);
		if (list.isEmpty()) COPIES.remove(p.getUUID());
		sync(p);
		// the copy runs out of the arm: a flash of chrome at the hand
		MirrorFx.form(l, hand, 0.9f);
		MirrorFx.splash(l, hand, p.getLookAngle(), 10);
		return true;
	}

	private static double range() { return Mirror.v("mirror_copy_range"); }

	private static Vec3 chest(Entity e) { return e.position().add(0, e.getBbHeight() * 0.6, 0); }

	/** Whatever the walker looks at: a creature, else the block or the empty distance. */
	private static Vec3 aimPoint(ServerPlayer p, LivingEntity t) { return t != null ? chest(t) : Targeting.lookPoint(p, range()); }

	/** The direction that makes a shot of the given speed and gravity (per tick) land on to. */
	private static Vec3 shot(Vec3 from, Vec3 to, double speed, double gravity) {
		Vec3 d = to.subtract(from);
		double t = d.length() / Math.max(0.1, speed);
		return new Vec3(d.x, d.y + 0.5 * gravity * t * t, d.z).normalize();
	}

	private static Vec3 yaw(Vec3 v, double deg) {
		double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
		return new Vec3(v.x * c - v.z * s, v.y, v.x * s + v.z * c);
	}

	private static float pvp() { return Mirror.v("mirror_pvp_copy_multiplier"); }

	/** Marks a shot as the walker's chrome: no blocks break, no fire is set, its damage counts as a copy's. */
	private static <T extends Entity> T mark(T e, float mult) {
		e.addTag(MirrorParry.TAG);
		MirrorParry.boost(e, mult, pvp());
		trail(e, 80);
		chrome(e);
		return e;
	}

	/** Tells everyone who can see the shot to draw it in chrome (client MirrorChromeClient, mixin MirrorChromeEntityMixin). */
	private static void chrome(Entity e) {
		if (!(e.level() instanceof ServerLevel sl)) return;
		Net.MirrorChromeS2C m = new Net.MirrorChromeS2C(new int[] {e.getId()});
		for (ServerPlayer sp : PlayerLookup.around(sl, e.position(), 160))
			if (ServerPlayNetworking.canSend(sp, Net.MirrorChromeS2C.TYPE)) ServerPlayNetworking.send(sp, m);
	}

	/** Copy damage on one target, by the rules of every copy (PvP is milder). */
	private static void hurt(ServerPlayer p, LivingEntity t, float dmg) {
		SpellDamage.hurt(t, p, p, PathType.MIRROR, t instanceof Player ? dmg * pvp() : dmg);
	}

	// ---- skeleton / stray / bogged: a volley of five arrows

	private static boolean volley(ServerPlayer p, String kind) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, range());
		Vec3 aim = aimPoint(p, t);
		int n = Math.max(1, Mirror.ti("mirror_copy_volley_arrows"));
		double speed = 2.4;
		float dmg = Mirror.v("mirror_copy_arrow_damage");
		Mirror.sound(l, Mirror.hand(p), SoundEvents.CROSSBOW_LOADING_END.value(), 0.8f, 1.5f);
		for (int i0 = 0; i0 < n; i0++) {
			final int i = i0;
			double off = (i - (n - 1) / 2.0) * 5.5;
			Scheduler.after(1 + i * 2, () -> {
				if (!p.isAlive()) return;
				Vec3 from = Mirror.hand(p);
				Vec3 dir = yaw(shot(from, aim, speed, 0.05), off);
				Arrow a = new Arrow(l, p, new ItemStack(Items.ARROW), null);
				a.setPos(from);
				a.shoot(dir.x, dir.y, dir.z, (float) speed, 0f);
				a.setBaseDamage(dmg / speed);
				a.pickup = AbstractArrow.Pickup.DISALLOWED;
				if (kind.equals("stray")) a.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 1));
				if (kind.equals("bogged")) a.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0));
				mark(a, 1f);
				l.addFreshEntity(a);
				Mirror.sound(l, from, SoundEvents.ARROW_SHOOT, 0.8f, 1.2f + 0.05f * i);
				Mirror.sound(l, from, SoundEvents.AMETHYST_BLOCK_CHIME, 0.35f, 1.6f + 0.06f * i);
				Mirror.chromeBurst(l, from, 3, 0.1);
			});
		}
		return true;
	}

	// ---- creeper: a chrome blast at the aimed spot, no block damage

	private static boolean blast(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, range());
		Vec3 at = t != null ? t.position().add(0, 0.1, 0) : Targeting.lookPoint(p, range());
		double radius = Mirror.v("mirror_copy_blast_radius");
		float dmg = Mirror.v("mirror_copy_blast_damage");
		Mirror.sound(l, at, SoundEvents.CREEPER_PRIMED, 1.0f, 1.5f);
		// the chrome gathers on the spot, swelling, then goes off
		Scheduler.repeat(0, 2, 5, i -> {
			double r = radius * (1.0 - i * 0.18);
			for (int k = 0; k < 10; k++) {
				double a = k * Mth.TWO_PI / 10 + i * 0.5;
				Vec3 out = new Vec3(Math.cos(a), 0.15 * (k % 3 - 1), Math.sin(a));
				Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, k % 3 == 0 ? 0.9f : 0.65f, 7, 0f), at.add(0, 0.6, 0).add(out.scale(r)), out.scale(-r / 7));
			}
			return true;
		});
		Scheduler.after(12, () -> {
			Mirror.sound(l, at, SoundEvents.GENERIC_EXPLODE.value(), 0.9f, 1.4f);
			Mirror.sound(l, at, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2f, 0.9f);
			Mirror.sound(l, at, SoundEvents.SHIELD_BLOCK, 0.8f, 1.1f);
			MirrorFx.splashSound(l, at, 1f);
			Fx.send(l, ParticleTypes.EXPLOSION, at.add(0, 0.6, 0), 3, radius * 0.25, 0);
			Fx.flash(l, at.add(0, 0.7, 0), Mirror.BRIGHT, 4.5f);
			MirrorFx.crown(l, at.add(0, 0.1, 0), radius * 0.9, 28);
			MirrorFx.crownModel(l, at, (float) Math.max(1.0, radius * 0.55));
			Mirror.chromeBurst(l, at.add(0, 0.8, 0), 26, radius * 0.3);
			Net.shake(l, at, 14, 0.5f, 10);
			for (LivingEntity v : Targeting.around(p, at, radius)) {
				double f = 1 - 0.6 * Math.min(1, v.position().distanceTo(at) / radius);
				hurt(p, v, (float) (dmg * f));
				SpellDamage.knock(v, at.add(0, -0.4, 0), 1.3 * f, 0.35);
				Mirror.chromeBurst(l, chest(v), 6, 0.2);
			}
		});
		return true;
	}

	// ---- blaze: three fireballs

	private static boolean blaze(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		Vec3 aim = aimPoint(p, Targeting.lookEntity(p, range()));
		for (int i = 0; i < 3; i++) {
			double off = (i - 1) * 4;
			Scheduler.after(1 + i * 4, () -> {
				if (!p.isAlive()) return;
				Vec3 from = Mirror.hand(p);
				Vec3 dir = yaw(shot(from, aim, 1.4, 0), off);
				SmallFireball f = new SmallFireball(l, p, dir);
				f.setPos(from.add(dir.scale(0.4)));
				mark(f, 1f);
				l.addFreshEntity(f);
				Mirror.sound(l, from, SoundEvents.BLAZE_SHOOT, 0.9f, 1.3f);
				Mirror.sound(l, from, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.4f, 1.7f);
				Mirror.chromeBurst(l, from, 3, 0.1);
			});
		}
		return true;
	}

	// ---- ghast: one big fireball

	private static boolean ghast(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		Vec3 aim = aimPoint(p, Targeting.lookEntity(p, range()));
		Mirror.sound(l, Mirror.hand(p), SoundEvents.GHAST_WARN, 0.9f, 1.5f);
		Scheduler.after(8, () -> {
			if (!p.isAlive()) return;
			Vec3 from = Mirror.hand(p);
			Vec3 dir = shot(from, aim, 1.2, 0);
			LargeFireball f = new LargeFireball(l, p, dir, 1);
			f.setPos(from.add(dir.scale(0.6)));
			mark(f, 1f);
			l.addFreshEntity(f);
			Mirror.sound(l, from, SoundEvents.GHAST_SHOOT, 1.0f, 1.4f);
			Mirror.sound(l, from, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.6f, 1.2f);
			Mirror.chromeBurst(l, from, 8, 0.15);
		});
		return true;
	}

	// ---- evoker: a line of fangs

	private static boolean fangs(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		Vec3 dir = Targeting.flat(p.getLookAngle());
		Mirror.sound(l, p.position(), SoundEvents.EVOKER_PREPARE_ATTACK, 0.9f, 1.4f);
		Mirror.sound(l, p.position(), SoundEvents.EVOKER_CAST_SPELL, 0.8f, 1.6f);
		float yaw = (float) Mth.atan2(dir.z, dir.x);
		int made = 0;
		for (int i = 0; i < 9; i++) {
			double dist = 1.6 + i * 1.3;
			Vec3 at = p.position().add(dir.scale(dist));
			BlockPos g = Targeting.ground(l, at.x, p.getY(), at.z);
			if (g == null) continue;
			EvokerFangs f = new EvokerFangs(l, at.x, g.getY() + 1.0, at.z, yaw, i * 2, p);
			mark(f, 5f / 6f);
			l.addFreshEntity(f);
			made++;
			Scheduler.after(2 + i * 2, () -> {
				Vec3 foot = new Vec3(at.x, g.getY() + 1.05, at.z);
				MirrorFx.crown(l, foot, 0.5, 8);
				MirrorFx.crownModel(l, foot, 0.45f);
			});
		}
		if (made == 0) { MagicServer.tell(p, "msg.maxi.mirrorpath.no_room"); return false; }
		return true;
	}

	// ---- warden: the sonic boom

	private static boolean sonic(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, range());
		Vec3 from = p.getEyePosition().add(0, -0.3, 0);
		Vec3 to = t != null ? chest(t) : Targeting.lookPoint(p, 15);
		Vec3 dir = to.subtract(from).normalize();
		double dist = Math.min(15, to.distanceTo(from));
		Mirror.sound(l, from, SoundEvents.WARDEN_SONIC_CHARGE, 1.0f, 1.4f);
		// the boom is one spike of chrome out of the hand: while the sound charges it is a stub that grows and swells (the metal gathers in the
		// arm), at the boom it shoots out to the target and stays 12 ticks, then runs back
		MirrorFormEntity[] spike = new MirrorFormEntity[1];
		Scheduler.repeat(0, 1, 13, i -> {
			if (!p.isAlive()) { if (spike[0] != null) spike[0].endIn(6); return false; }
			Vec3 h = Mirror.hand(p);
			Vec3 sd = (t != null && t.isAlive() ? chest(t) : to).subtract(h);
			if (sd.lengthSqr() < 0.25) return true;
			Vec3 n = sd.normalize();
			double k = (i + 1) / 13.0;
			double len = Mth.lerp(k, 1.0, 3.5);
			float th = (float) Mth.lerp(k, 0.3, 0.7);
			if (spike[0] == null) spike[0] = MirrorFx.spike(l, h, n, len, th, 14 + 18 + 4, -1);
			else {
				spike[0].setPos(h);
				spike[0].setYRot(MirrorFx.yawOf(n));
				spike[0].setXRot(MirrorFx.pitchOf(n));
				spike[0].size((float) len).height(th);
			}
			return true;
		});
		Scheduler.after(14, () -> {
			if (!p.isAlive()) return;
			Vec3 f = p.getEyePosition().add(0, -0.3, 0);
			Mirror.sound(l, f, SoundEvents.WARDEN_SONIC_BOOM, 1.4f, 1.25f);
			Mirror.sound(l, f, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.8f, 0.8f);
			// the spike shoots out to the target, as thick as the lance, and holds 12 ticks (then 6 ticks back into the hand)
			Vec3 h = Mirror.hand(p);
			Vec3 sd = (t != null && t.isAlive() ? chest(t) : to).subtract(h);
			if (sd.lengthSqr() > 0.25) {
				Vec3 n = sd.normalize();
				float len = (float) Math.min(15, sd.length());
				if (spike[0] == null || spike[0].isRemoved()) spike[0] = MirrorFx.spike(l, h, n, len, 1.0f, 18, -1);
				else {
					spike[0].setPos(h);
					spike[0].setYRot(MirrorFx.yawOf(n));
					spike[0].setXRot(MirrorFx.pitchOf(n));
					spike[0].size(len).height(1.0f);
					spike[0].endIn(18);
				}
			}
			for (int i = 1; i < (int) dist + 1; i++) {
				Vec3 at = f.add(dir.scale(i));
				l.sendParticles(ParticleTypes.SONIC_BOOM, at.x, at.y, at.z, 1, 0, 0, 0, 0);
				if (i % 2 == 0) Mirror.chromeBurst(l, at, 3, 0.12);
			}
			if (t != null && t.isAlive() && t.position().distanceTo(f) < 18) {
				hurt(p, t, Mirror.v("mirror_copy_sonic_damage"));
				double res = 1 - t.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE);
				t.push(dir.x * 2.5 * res, dir.y * 0.5 * res + 0.1, dir.z * 2.5 * res);
				t.hurtMarked = true;
				MirrorFx.splash(l, chest(t), dir, 14);
				MirrorFx.splashSound(l, chest(t), 1f);
			}
		});
		return true;
	}

	// ---- guardian: a beam that burns for 1.5 s

	private static boolean beam(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, range());
		if (t == null) { MagicServer.tell(p, "msg.maxi.mirrorpath.no_target"); return false; }
		int total = Math.max(5, Mirror.ti("mirror_copy_beam_ticks"));
		float dmg = Mirror.v("mirror_copy_beam_damage");
		Mirror.sound(l, p.position(), SoundEvents.GUARDIAN_ATTACK, 1.0f, 1.5f);
		// the beam is one chrome spike from the hand to the target that follows both and draws itself thicker as it charges
		MirrorFormEntity[] spike = new MirrorFormEntity[1];
		Scheduler.repeat(0, 1, total, i -> {
			if (!p.isAlive() || !t.isAlive() || t.level() != l || t.position().distanceTo(p.position()) > range() + 4) {
				if (spike[0] != null) spike[0].endIn(6);
				return false;
			}
			Vec3 a = Mirror.hand(p), b = chest(t);
			float charge = (i + 1f) / total;
			Vec3 bd = b.subtract(a);
			double blen = Math.max(0.5, bd.length());
			Vec3 bn = bd.scale(1.0 / blen);
			float thick = 0.5f + 0.5f * charge;
			if (spike[0] == null) spike[0] = MirrorFx.spike(l, a, bn, blen, thick, total + 6, -1);
			else {
				spike[0].setPos(a);
				spike[0].setYRot(MirrorFx.yawOf(bn));
				spike[0].setXRot(MirrorFx.pitchOf(bn));
				spike[0].size((float) blen).height(thick);
			}
			if (i % 3 == 0) Mirror.chromeBurst(l, b, 2 + (int) (charge * 4), 0.15);
			if (i % 6 == 0) Mirror.sound(l, b, SoundEvents.AMETHYST_BLOCK_CHIME, 0.4f + 0.5f * charge, 1.2f + charge);
			if (i == total - 1) {
				hurt(p, t, dmg);
				Mirror.sound(l, b, SoundEvents.GUARDIAN_HURT, 1.0f, 1.3f);
				Mirror.sound(l, b, SoundEvents.TRIDENT_HIT, 0.8f, 1.1f);
				MirrorFx.splash(l, b, b.subtract(a), 14);
			}
			return true;
		});
		return true;
	}

	// ---- shulker: three homing bullets

	private static boolean bullets(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, range());
		if (t == null) {
			double best = 1e9;
			for (LivingEntity c : Targeting.around(p, p.position(), 18)) { double dd = c.distanceToSqr(p); if (dd < best) { best = dd; t = c; } }
		}
		if (t == null) { MagicServer.tell(p, "msg.maxi.mirrorpath.no_target"); return false; }
		final LivingEntity target = t;
		Direction.Axis[] axes = {Direction.Axis.Y, Direction.Axis.X, Direction.Axis.Z};
		for (int i = 0; i < 3; i++) {
			Direction.Axis ax = axes[i];
			int k = i;
			Scheduler.after(1 + i * 3, () -> {
				if (!p.isAlive() || !target.isAlive()) return;
				Vec3 from = Mirror.hand(p).add(0, 0.25 * (k - 1), 0);
				ShulkerBullet b = new ShulkerBullet(l, p, target, ax);
				b.setPos(from);
				mark(b, 1f);
				l.addFreshEntity(b);
				Mirror.sound(l, from, SoundEvents.SHULKER_SHOOT, 0.9f, 1.4f);
				Mirror.chromeBurst(l, from, 4, 0.12);
			});
		}
		return true;
	}

	// ---- breeze: a burst of wind charges

	private static boolean wind(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		Vec3 aim = aimPoint(p, Targeting.lookEntity(p, range()));
		Mirror.sound(l, Mirror.hand(p), SoundEvents.BREEZE_INHALE, 0.9f, 1.6f);
		for (int i = 0; i < 4; i++) {
			double off = (i - 1.5) * 5;
			Scheduler.after(4 + i * 3, () -> {
				if (!p.isAlive()) return;
				Vec3 from = Mirror.hand(p);
				Vec3 dir = yaw(shot(from, aim, 1.5, 0), off);
				WindCharge w = new WindCharge(p, l, from.x, from.y, from.z);
				w.shoot(dir.x, dir.y, dir.z, 1.5f, 0f);
				mark(w, 1f);
				l.addFreshEntity(w);
				Mirror.sound(l, from, SoundEvents.BREEZE_SHOOT, 0.9f, 1.3f);
				Mirror.sound(l, from, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.4f, 1.8f);
				Mirror.chromeBurst(l, from, 4, 0.12);
			});
		}
		return true;
	}

	// ---- witch: the potion that hit you, thrown back

	private static boolean potion(ServerPlayer p, ItemStack stack) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, range());
		Vec3 aim = aimPoint(p, t);
		ItemStack s = stack == null || stack.isEmpty() ? PotionContents.createItemStack(Items.SPLASH_POTION, Potions.HARMING) : stack.copy();
		Vec3 from = Mirror.hand(p);
		ThrownPotion pot = new ThrownPotion(l, p);
		pot.setItem(s);
		pot.setPos(from);
		Vec3 dir = shot(from, aim, 1.0, 0.05);
		pot.shoot(dir.x, dir.y, dir.z, 1.0f, 0f);
		mark(pot, 1f);
		l.addFreshEntity(pot);
		Mirror.sound(l, from, SoundEvents.WITCH_THROW, 1.0f, 1.3f);
		Mirror.sound(l, from, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5f, 1.5f);
		return true;
	}

	// ---- wither: three skulls

	private static boolean skulls(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		Vec3 aim = aimPoint(p, Targeting.lookEntity(p, range()));
		for (int i = 0; i < 3; i++) {
			double off = (i - 1) * 7;
			Scheduler.after(1 + i * 5, () -> {
				if (!p.isAlive()) return;
				Vec3 from = Mirror.hand(p);
				Vec3 dir = yaw(shot(from, aim, 1.2, 0), off);
				WitherSkull s = new WitherSkull(l, p, dir);
				s.setPos(from.add(dir.scale(0.5)));
				mark(s, 1f);
				l.addFreshEntity(s);
				Mirror.sound(l, from, SoundEvents.WITHER_SHOOT, 0.8f, 1.5f);
				Mirror.sound(l, from, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.4f, 1.1f);
				Mirror.chromeBurst(l, from, 4, 0.12);
			});
		}
		return true;
	}

	// ---- spider: a web shot that holds the target (nothing is placed)

	private static boolean web(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, range());
		if (t == null) { MagicServer.tell(p, "msg.maxi.mirrorpath.no_target"); return false; }
		Vec3 from = Mirror.hand(p), to = chest(t);
		int ticks = Mirror.ti("mirror_copy_web_slow_ticks");
		Mirror.sound(l, from, SoundEvents.SPIDER_AMBIENT, 0.9f, 1.6f);
		Mirror.sound(l, from, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.5f, 1.7f);
		Vec3 d = to.subtract(from);
		// the thread is a thin spike of chrome that flies out of the hand in a few ticks
		if (d.lengthSqr() > 0.25) MirrorFx.spike(l, from, d.normalize(), d.length(), 0.14f, 12, -1);
		Scheduler.repeat(0, 1, 4, i -> {
			double a = i / 4.0, b = (i + 1) / 4.0;
			for (int k = 0; k <= 3; k++) Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.55f, 14, 0.3f), from.add(d.scale(Mth.lerp(k / 3.0, a, b))), new Vec3(0, -0.01, 0));
			return true;
		});
		Scheduler.after(4, () -> {
			if (!t.isAlive()) return;
			// the metal splashes over the target and holds it
			Vec3 c = chest(t);
			MirrorFx.crown(l, c, 0.5, 14);
			MirrorFx.crownModel(l, c, from.subtract(c), 0.7f);
			Mirror.chromeBurst(l, chest(t), 10, 0.3);
			Mirror.sound(l, chest(t), SoundEvents.COBWEB_PLACE, 1.0f, 0.9f);
			t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 4, false, true));
			t.addEffect(new MobEffectInstance(MobEffects.JUMP, ticks, 128, false, false));
			t.invulnerableTime = 0;
			SpellDamage.knock(t, p.position(), -0.4, 0.05);
		});
		return true;
	}

	// ---- anything else: a mirrored blow, a chrome fist strikes four times

	private static boolean blow(ServerPlayer p) {
		ServerLevel l = p.serverLevel();
		LivingEntity t = Targeting.lookEntity(p, Math.min(range(), 12));
		if (t == null) { MagicServer.tell(p, "msg.maxi.mirrorpath.no_target"); return false; }
		int hits = Math.max(1, Mirror.ti("mirror_copy_blow_hits"));
		float dmg = Mirror.v("mirror_copy_blow_damage");
		Mirror.sound(l, Mirror.hand(p), SoundEvents.HONEY_BLOCK_SLIDE, 0.8f, 1.4f);
		Scheduler.repeat(2, 5, hits, i -> {
			if (!p.isAlive() || !t.isAlive() || t.level() != l) return false;
			Vec3 a = Mirror.hand(p), b = chest(t);
			Vec3 dir = b.subtract(a).normalize();
			boolean last = i == hits - 1;
			// the fist flies out of the hand: a quick streak of chrome, then the blow
			if (b.subtract(a).lengthSqr() > 0.25) MirrorFx.spike(l, a, dir, b.subtract(a).length(), last ? 0.6f : 0.4f, 6, -1);
			for (int k = 0; k <= 4; k++) Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.6f, 10, 0.2f), a.add(b.subtract(a).scale(k / 4.0)), Vec3.ZERO);
			p.swing(InteractionHand.MAIN_HAND, true);
			hurt(p, t, last ? dmg * 1.5f : dmg);
			SpellDamage.knock(t, p.position(), last ? 1.1 : 0.25, last ? 0.3 : 0.05);
			MirrorFx.splash(l, b, dir, last ? 14 : 8);
			Mirror.sound(l, b, SoundEvents.PLAYER_ATTACK_STRONG, 0.9f, 0.8f + 0.1f * i);
			Mirror.sound(l, b, SoundEvents.ANVIL_LAND, 0.3f, 1.9f);
			Mirror.sound(l, b, SoundEvents.SHIELD_BLOCK, 0.5f, 1.2f);
			if (last) { MirrorFx.splashSound(l, b, 1f); Net.shake(l, b, 8, 0.25f, 5); }
			return true;
		});
		return true;
	}

	// ---- a spell that hurt you: cast again as you, at 60 %

	private static boolean spell(ServerPlayer p, MagicData d, String id) {
		Skill s = Skills.get(id);
		SkillNode n = Skills.node(id);
		// masteries, secret scrolls and the copy skills themselves are only a mirrored blow
		if (s == null || n == null || n.kind() == SkillNode.Kind.MASTERY || n.kind() == SkillNode.Kind.SECRET || id.equals("mirror_copy") || id.equals("mirror_parry")) return blow(p);
		PathType path = s.path();
		ServerLevel l = p.serverLevel();
		float pw = d.power(path) * Mirror.v("mirror_copy_spell_multiplier");
		float saved = res(d, path);
		noteCast(p, id);
		Mirror.sound(l, Mirror.hand(p), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0f, 1.2f);
		MirrorFx.splash(l, Mirror.hand(p), p.getLookAngle(), 12);
		if (s.channelled()) {
			int len = Math.min(s.maxHold() > 0 ? s.maxHold() : 60, 80);
			Net.pose(p, s.pose().ordinal(), 14, s.id());
			Scheduler.repeat(0, 1, len, i -> {
				if (!p.isAlive()) { setRes(d, path, saved); return false; }
				setRes(d, path, maxRes(d, path));
				boolean go;
				try { go = s.channel().tick(p, d, pw, i); } catch (Exception e) { com.maxi.Maxi.LOG.error("Copied channel failed", e); go = false; }
				if (i % 10 == 9) Net.pose(p, s.pose().ordinal(), 14, s.id());
				if (!go || i == len - 1) { setRes(d, path, saved); d.dirty = true; return false; }
				return true;
			});
			return true;
		}
		setRes(d, path, maxRes(d, path));
		boolean ok;
		try { ok = s.fn().cast(p, d, pw); } catch (Exception e) { com.maxi.Maxi.LOG.error("Copied spell failed", e); ok = false; }
		setRes(d, path, saved);
		d.dirty = true;
		if (ok && s.pose() != Pose.NONE) Net.pose(p, s.pose().ordinal(), s.poseTicks(), s.id());
		return ok;
	}

	private static float res(MagicData d, PathType t) {
		return switch (t) {
			case EARTH -> d.stamina; case BLOOD -> d.blood; case NECRO -> d.souls; case ALCHEMY -> d.reagents; case NATURE -> d.sap;
			case TIME -> d.chronos; case LIGHT -> d.light; case BONE -> d.essence; case FATE -> d.powder; case MIRROR -> d.mercury; case WIND -> d.breath;
		};
	}

	private static float maxRes(MagicData d, PathType t) {
		return switch (t) {
			case EARTH -> d.maxStamina(); case BLOOD -> d.maxBlood(); case NECRO -> d.maxSouls(); case ALCHEMY -> d.maxReagents(); case NATURE -> d.maxSap();
			case TIME -> d.maxChronos(); case LIGHT -> d.maxLight(); case BONE -> d.maxEssence(); case FATE -> d.maxPowder(); case MIRROR -> d.maxMercury(); case WIND -> d.maxBreath();
		};
	}

	private static void setRes(MagicData d, PathType t, float v) {
		switch (t) {
			case EARTH -> d.stamina = v; case BLOOD -> d.blood = v; case NECRO -> d.souls = Math.round(v); case ALCHEMY -> d.reagents = v; case NATURE -> d.sap = v;
			case TIME -> d.chronos = v; case LIGHT -> d.light = v; case BONE -> d.essence = v; case FATE -> d.powder = v; case MIRROR -> d.mercury = v; case WIND -> d.breath = v;
		}
	}
}
