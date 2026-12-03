package com.maxi.paths.mirror;

import com.maxi.Maxi;
import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.net.Net;
import com.maxi.registry.ModParticles;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.IntPredicate;

/**
 * Flüssiges Metall (mirror_liquid, the mastery; plan 2026-12-03-mirror-path, "Mastery"): for 20 s the whole body is liquid chrome.
 * <ul>
 *   <li>Hits do no damage. Each one punches a visible hole into the body at the spot it struck (Net.MirrorHoleS2C; the client opens it,
 *       splashes and closes it again, MirrorBodyClient) and gives mercury. Projectiles fly through ({@link #passThrough}, from
 *       MirrorProjectileMixin). Fall damage becomes a splash. Only the void and /kill still get through. Hostile effects are shaken off.</li>
 *   <li>Blades: melee reach +mirror_liquid_reach blocks and mirror_liquid_damage_multiplier times the damage (attribute modifiers); the
 *       client runs the arm into a blade for each swing.</li>
 *   <li>Spiegelsprung is free and has no cooldown ({@link #free}, asked by MagicServer.cast).</li>
 *   <li>The walker's body look (passive tier by path level, and this mode) is sent as Net.MirrorBodyS2C to them and to everyone who sees them.</li>
 * </ul>
 * The activation cutscene is the camera's only (CalamityCutscene plan "mirror_liquid"); the player keeps control.
 */
public final class MirrorLiquid {
	private MirrorLiquid() {}

	/** Mode bits of Net.MirrorBodyS2C. */
	public static final int LIQUID = 1, STANDING = 2, CUTSCENE = 4;
	/** Ticks the body takes to run into chrome (the client's form front) and to melt back at the end. */
	public static final int FORM_TICKS = 36, MELT_TICKS = 30;

	private static final ResourceLocation REACH = Maxi.id("mirror_liquid_reach"), DAMAGE = Maxi.id("mirror_liquid_damage");

	private static final class St {
		final ServerPlayer p;
		final long start, end;
		St(ServerPlayer p, long start, long end) { this.p = p; this.start = start; this.end = end; }
	}

	private static final Map<UUID, St> ACTIVE = new HashMap<>();
	/** Last look sent per player: {entity id, tier, mode}. */
	private static final Map<UUID, int[]> LOOK = new HashMap<>();
	/** Projectile id -> game time it last went through a body: one hole per shot. */
	private static final Map<Integer, Long> PASSED = new HashMap<>();
	private static boolean inited;

	/** Set by the client (MirrorBodyClient): whether this player (entity id) is a liquid body now, so shots fly through there too. */
	public static volatile IntPredicate clientLiquid;

	public static void init() {
		if (inited) return;
		inited = true;
		ServerTickEvents.END_SERVER_TICK.register(MirrorLiquid::tick);
		// the first hook that sees the blow: a body of liquid metal takes no harm, it takes a hole (the void and /kill still do)
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((e, src, amount) -> !(e instanceof ServerPlayer p) || !absorb(p, src, amount));
		ServerPlayConnectionEvents.JOIN.register((h, sender, server) -> { LOOK.remove(h.player.getUUID()); sync(h.player, false); });
		ServerPlayConnectionEvents.DISCONNECT.register((h, server) -> {
			St s = ACTIVE.remove(h.player.getUUID());
			if (s != null) strip(h.player);
			LOOK.remove(h.player.getUUID());
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(s -> clearState());
		// a new life or a new world: the client of that walker has none of the looks that were sent before, so they are sent again
		ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> resend(newP));
		ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((p, from, to) -> resend(p));
		// a viewer who begins to see a Mirror walker: its look at once (a body already standing does not form again)
		EntityTrackingEvents.START_TRACKING.register((e, viewer) -> {
			if (!(e instanceof ServerPlayer p)) return;
			int tier = tierOf(MagicState.get(p)), mode = ACTIVE.containsKey(p.getUUID()) ? LIQUID | STANDING : 0;
			if (tier > 0 || mode != 0) ServerPlayNetworking.send(viewer, new Net.MirrorBodyS2C(p.getId(), tier, mode));
		});
	}

	/** Ends a running mastery of this walker at once, the way it ends when its time is up (dev demos start each scene fresh). */
	public static void stop(ServerPlayer p) {
		St s = ACTIVE.get(p.getUUID());
		if (s != null) end(s);
	}

	/** Server stop: no state outlives its world. */
	public static void clearState() { ACTIVE.clear(); LOOK.clear(); PASSED.clear(); }

	// ---------------------------------------------------------------- what other code asks

	/** Whether this walker is a body of liquid metal now. */
	public static boolean active(Entity e) { return e instanceof ServerPlayer p && ACTIVE.containsKey(p.getUUID()); }

	/** Spiegelsprung costs nothing and has no cooldown while the body is liquid (MagicServer.cast). */
	public static boolean free(ServerPlayer p, String skillId) { return "mirror_flow".equals(skillId) && ACTIVE.containsKey(p.getUUID()); }

	/** How far a walker's own skin has turned to chrome, 0 (no Mirror path) .. 4, by path level (tier 1 at 1, 2 at 6, 3 at 12, 4 at 20). */
	public static int tierOf(MagicData d) {
		if (!d.has(PathType.MIRROR)) return 0;
		int lvl = d.level(PathType.MIRROR);
		return lvl >= 20 ? 4 : lvl >= 12 ? 3 : lvl >= 6 ? 2 : 1;
	}

	// ---------------------------------------------------------------- the cast

	/** The mastery: the body runs into chrome (cutscene for the walker), the blades and the protection start. */
	public static boolean start(ServerPlayer p, MagicData d) {
		if (ACTIVE.containsKey(p.getUUID())) { p.displayClientMessage(Component.translatable("msg.maxi.mirrorpath.liquid_active"), true); return false; }
		ServerLevel l = p.serverLevel();
		long now = l.getGameTime();
		ACTIVE.put(p.getUUID(), new St(p, now, now + FORM_TICKS + Mirror.ti("mirror_liquid_ticks")));
		mod(p, Attributes.ENTITY_INTERACTION_RANGE, REACH, Mirror.v("mirror_liquid_reach"), AttributeModifier.Operation.ADD_VALUE);
		mod(p, Attributes.ATTACK_DAMAGE, DAMAGE, Mirror.v("mirror_liquid_damage_multiplier") - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
		for (MobEffectInstance e : new ArrayList<>(p.getActiveEffects())) if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) p.removeEffect(e.getEffect());
		p.clearFire();
		Vec3 feet = p.position(), chest = feet.add(0, 1.0, 0);
		// the pour: the metal runs up the body from the feet, a ring of beads on the ground, a low chime under it
		MirrorFx.form(l, feet, 1.3f);
		MirrorFx.crown(l, feet.add(0, 0.05, 0), 0.8, 12);
		MirrorFx.crownModel(l, feet, 1.3f);
		Mirror.sound(l, chest, SoundEvents.BEACON_ACTIVATE, 0.55f, 1.7f);
		Mirror.sound(l, chest, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.9f, 0.8f);
		Mirror.chromeBurst(l, chest, 22, 0.45);
		Fx.send(l, ParticleTypes.END_ROD, chest, 14, 0.4, 0.05);
		send(p, tierOf(d), LIQUID, true);
		// the blades come out as the metal closes over the face, the ring splashes again when the body is whole
		com.maxi.magic.Scheduler.after(FORM_TICKS, () -> {
			if (!ACTIVE.containsKey(p.getUUID()) || !p.isAlive()) return;
			MirrorFx.crown(l, p.position().add(0, 0.05, 0), 1.1, 14);
			Mirror.sound(l, p.position().add(0, 1, 0), SoundEvents.TRIDENT_RETURN, 0.7f, 1.6f);
			Mirror.sound(l, p.position().add(0, 1, 0), SoundEvents.ANVIL_PLACE, 0.25f, 1.9f);
		});
		return true;
	}

	/** The body runs down and into the ground; the passive look stays. */
	private static void end(St s) {
		ServerPlayer p = s.p;
		ACTIVE.remove(p.getUUID());
		strip(p);
		if (!p.isAlive() || p.hasDisconnected()) return;
		ServerLevel l = p.serverLevel();
		Vec3 feet = p.position();
		MirrorFx.crown(l, feet.add(0, 0.05, 0), 0.9, 12);
		MirrorFx.crownModel(l, feet, 1.1f);
		MirrorFx.splashSound(l, feet, 1.1f);
		Mirror.sound(l, feet.add(0, 1, 0), SoundEvents.BUCKET_FILL_LAVA, 0.55f, 1.5f);
		Mirror.chromeBurst(l, feet.add(0, 0.9, 0), 18, 0.4);
		sync(p, false);
	}

	private static void mod(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a, ResourceLocation id, double amount, AttributeModifier.Operation op) {
		AttributeInstance inst = p.getAttribute(a);
		if (inst == null) return;
		inst.removeModifier(id);
		if (amount != 0) inst.addTransientModifier(new AttributeModifier(id, amount, op));
	}

	private static void strip(ServerPlayer p) {
		mod(p, Attributes.ENTITY_INTERACTION_RANGE, REACH, 0, AttributeModifier.Operation.ADD_VALUE);
		mod(p, Attributes.ATTACK_DAMAGE, DAMAGE, 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
	}

	// ---------------------------------------------------------------- the tick

	private static void tick(MinecraftServer server) {
		long now = server.overworld().getGameTime();
		if (!PASSED.isEmpty() && now % 40 == 0) PASSED.values().removeIf(t -> now - t > 40);
		// every second: the walker's passive look (path level) is kept up to date for everyone who sees them
		if (now % 20 == 7) for (ServerPlayer p : server.getPlayerList().getPlayers()) sync(p, false);
		if (ACTIVE.isEmpty()) return;
		for (Iterator<St> it = ACTIVE.values().iterator(); it.hasNext(); ) {
			St s = it.next();
			ServerPlayer p = s.p;
			if (!p.isAlive() || p.hasDisconnected() || p.isRemoved()) {
				// died (the void, /kill) or left: the metal is gone at once, and everyone who saw it is told
				it.remove();
				strip(p);
				LOOK.remove(p.getUUID());
				if (!p.hasDisconnected()) send(p, tierOf(MagicState.get(p)), 0, false);
				continue;
			}
			ServerLevel l = p.serverLevel();
			long t = l.getGameTime();
			if (t >= s.end) { it.remove(); end(s); continue; }
			// burning, drowning, poison, wither: the metal shakes them off
			if (p.isOnFire()) p.clearFire();
			p.setAirSupply(p.getMaxAirSupply());
			if (t % 5 == 0) for (MobEffectInstance e : new ArrayList<>(p.getActiveEffects())) if (e.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) p.removeEffect(e.getEffect());
			// liquid body: beads run off it now and then, a glint now and then
			Fx.except = p; // not on the walker's own camera
			if (t % 4 == 0) {
				var r = l.random;
				Vec3 at = p.position().add((r.nextDouble() - 0.5) * 0.5, 0.2 + r.nextDouble() * 1.4, (r.nextDouble() - 0.5) * 0.5);
				Fx.moving(l, Fx.opt(ModParticles.MERCURY_DROP, 0xFFFFFF, 0.5f + r.nextFloat() * 0.4f, 18, 1f), at, new Vec3(0, -0.02, 0));
			}
			if (t % 12 == 0) Fx.send(l, ParticleTypes.END_ROD, p.position().add(0, 0.9, 0), 1, 0.35, 0.01);
			Fx.except = null;
			// the last second: the metal starts to sag
			if (s.end - t == 20) Mirror.sound(l, p.position().add(0, 1, 0), SoundEvents.SLIME_SQUISH, 0.6f, 0.7f);
		}
	}

	// ---------------------------------------------------------------- hits

	/** A blow on a body of liquid metal: true if it was absorbed (a hole opens, no damage). The void and /kill go through. */
	private static boolean absorb(ServerPlayer p, DamageSource src, float amount) {
		if (!ACTIVE.containsKey(p.getUUID())) return false;
		if (src.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || src.is(DamageTypes.GENERIC_KILL)) return false;
		ServerLevel l = p.serverLevel();
		Vec3 feet = p.position();
		if (src.is(DamageTypeTags.IS_FALL)) {
			// a fall is a splash: you land as a puddle and run together again
			MirrorFx.crown(l, feet.add(0, 0.05, 0), 0.8, 10);
			MirrorFx.crownModel(l, feet, 1.0f);
			MirrorFx.splashSound(l, feet, 1.0f);
			return true;
		}
		Vec3 from = null;
		Entity direct = src.getDirectEntity();
		if (direct != null && direct != p) from = direct instanceof LivingEntity le ? le.getEyePosition() : direct.position();
		else if (src.getSourcePosition() != null) from = src.getSourcePosition();
		else if (src.getEntity() != null && src.getEntity() != p) from = src.getEntity().getEyePosition();
		if (from != null) {
			Vec3 toward = from.subtract(feet.add(0, 0.9, 0));
			Vec3 flat = new Vec3(toward.x, 0, toward.z);
			flat = flat.lengthSqr() < 1e-4 ? Vec3.directionFromRotation(0, p.getYRot()) : flat.normalize();
			// the spot on the body that faces the blow, at the height the blow came from
			double y = Mth.clamp(from.y, feet.y + 0.25, feet.y + 1.65);
			Vec3 at = new Vec3(feet.x + flat.x * 0.28, y, feet.z + flat.z * 0.28);
			Vec3 blow = toward.lengthSqr() < 1e-4 ? flat.scale(-1) : toward.normalize().scale(-1);
			hole(p, at, amount, blow);
		}
		return true;
	}

	/** A hole at a world point: sent to everyone who sees the walker, with the metal that flies off, the sound and the mercury it gives. */
	private static void hole(ServerPlayer p, Vec3 at, float amount, Vec3 blow) {
		ServerLevel l = p.serverLevel();
		float radius = Mirror.v("mirror_liquid_hole_radius") * Mth.clamp(0.75f + amount / 16f, 0.75f, 1.7f);
		Vec3 feet = p.position();
		Net.MirrorHoleS2C msg = new Net.MirrorHoleS2C(p.getId(), (float) (at.x - feet.x), (float) (at.y - feet.y), (float) (at.z - feet.z), radius,
				(float) blow.x, (float) blow.y, (float) blow.z);
		ServerPlayNetworking.send(p, msg);
		for (ServerPlayer sp : PlayerLookup.tracking(p)) ServerPlayNetworking.send(sp, msg);
		// the metal flies off the way the blow went, a little thrown back at the attacker
		// the walker sees the hole on their body, not a spray of metal on their camera
		Fx.except = p;
		try {
			MirrorFx.splash(l, at, blow, 9);
			MirrorFx.splash(l, at, blow.scale(-1), 3);
			MirrorFx.glint(l, at);
		} finally { Fx.except = null; }
		MirrorFx.splashSound(l, at, 1.0f);
		Mirror.sound(l, at, SoundEvents.AMETHYST_BLOCK_HIT, 0.8f, 1.5f);
		Mirror.gain(p, Mirror.v("mirror_mercury_per_hit_mastery"));
	}

	/**
	 * A projectile that reaches a body of liquid metal flies through it (MirrorProjectileMixin on Projectile.hitTargetOrDeflectSelf): the
	 * hit is not handled and the shot goes on. On the server it opens the hole, once per shot; the client only asks (so no arrow bounces
	 * off while the server lets it pass).
	 */
	public static boolean passThrough(Entity target, Projectile proj, EntityHitResult hit) {
		if (!(target instanceof Player) || proj.getOwner() == target) return false;
		if (proj.level().isClientSide) {
			IntPredicate c = clientLiquid;
			return c != null && c.test(target.getId());
		}
		if (!(target instanceof ServerPlayer p) || !ACTIVE.containsKey(p.getUUID())) return false;
		long now = p.serverLevel().getGameTime();
		Long last = PASSED.put(proj.getId(), now);
		if (last == null || now - last > 6) {
			Vec3 v = proj.getDeltaMovement();
			Vec3 blow = v.lengthSqr() < 1e-6 ? Vec3.directionFromRotation(0, proj.getYRot()) : v.normalize();
			Vec3 at = hit.getLocation();
			double y = Mth.clamp(at.y, p.getY() + 0.2, p.getY() + 1.7);
			hole(p, new Vec3(at.x, y, at.z), 4f, blow);
		}
		return true;
	}

	// ---------------------------------------------------------------- the look

	/** Sends p's body look (tier, mode) to them and to everyone who sees them, when it changed. cutscene: to the walker only, once. */
	private static void sync(ServerPlayer p, boolean cutscene) {
		MagicData d = MagicState.get(p);
		int tier = tierOf(d), mode = ACTIVE.containsKey(p.getUUID()) ? LIQUID : 0;
		int[] old = LOOK.get(p.getUUID());
		if (!cutscene && old != null && old[0] == p.getId() && old[1] == tier && old[2] == mode) return;
		if (old == null && tier == 0 && mode == 0) { LOOK.put(p.getUUID(), new int[]{p.getId(), 0, 0}); return; }
		send(p, tier, mode, cutscene);
	}

	/** The walker's look once more, whatever was sent before (respawn, other dimension): a body that stands is sent standing, it does not form again. */
	private static void resend(ServerPlayer p) {
		LOOK.remove(p.getUUID());
		int tier = tierOf(MagicState.get(p)), mode = ACTIVE.containsKey(p.getUUID()) ? LIQUID | STANDING : 0;
		if (tier > 0 || mode != 0) send(p, tier, mode, false);
		else LOOK.put(p.getUUID(), new int[]{p.getId(), 0, 0});
	}

	private static void send(ServerPlayer p, int tier, int mode, boolean cutscene) {
		LOOK.put(p.getUUID(), new int[]{p.getId(), tier, mode & ~STANDING});
		ServerPlayNetworking.send(p, new Net.MirrorBodyS2C(p.getId(), tier, cutscene ? mode | CUTSCENE : mode));
		Net.MirrorBodyS2C others = new Net.MirrorBodyS2C(p.getId(), tier, mode);
		for (ServerPlayer sp : PlayerLookup.tracking(p)) ServerPlayNetworking.send(sp, others);
	}
}
