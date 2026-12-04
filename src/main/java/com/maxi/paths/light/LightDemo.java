package com.maxi.paths.light;

import com.maxi.magic.*;
import com.maxi.net.Net;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Dev demos for the paladin, driven through run/maxi_dev.txt when filming:
 * /maxi demo light (every spell in turn), /maxi demo m1 (the hammer combo),
 * /maxi demo show <skill|m1|reset|cleanup> (one ability on a dark stage at y=200 with fresh foes).
 */
public final class LightDemo {
	private LightDemo() {}

	private static Vec3 stage;
	private static float stageYaw;

	/** Gives the player the whole Light path, a full light bar and the hammer. */
	static void prepare(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.LIGHT)) d.paths.add(PathType.LIGHT);
		for (SkillNode n : Skills.of(PathType.LIGHT)) d.unlocked.add(n.id());
		d.light = d.maxLight();
		d.dirty = true;
		emptyHand(p);
	}

	/** Path weapons are drawn only for an empty-handed attack: put whatever is in hand into the inventory. */
	static void emptyHand(ServerPlayer p) {
		var held = p.getMainHandItem();
		if (held.isEmpty()) return;
		var copy = held.copy();
		p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.ItemStack.EMPTY);
		if (!p.getInventory().add(copy)) p.drop(copy, false);
	}

	static void cast(ServerPlayer p, int delay, String id, LivingEntity aim) {
		Scheduler.after(delay, () -> {
			if (!p.isAlive()) return;
			if (aim != null && aim.isAlive()) p.lookAt(EntityAnchorArgument.Anchor.EYES, aim.getEyePosition());
			Skill s = Skills.get(id);
			MagicData d = MagicState.get(p);
			d.light = d.maxLight();
			d.sap = d.maxSap();
			d.blood = d.maxBlood();
			d.omen = d.maxOmen();
			d.mercury = d.maxMercury();
			d.breath = d.maxBreath();
			d.souls = d.maxSouls();
			d.stamina = d.maxStamina();
			d.chronos = d.maxChronos();
			d.reagents = d.maxReagents();
			d.essence = d.maxEssence();
			if (s.channelled()) {
				// a held skill, the way a player holds it (slot 5): almost four seconds, then let go
				d.bar[4] = id;
				d.cooldowns.remove(id);
				MagicServer.startChannel(p, 4);
				Scheduler.after(75, () -> MagicServer.stopChannel(p));
				return;
			}
			if (s.fn().cast(p, d, d.power(s.path())) && s.pose() != Pose.NONE) Net.pose(p, s.pose().ordinal(), s.poseTicks(), s.id());
		});
	}

	static void combo(ServerPlayer p, int delay) {
		for (int i = 0; i < 3; i++) Scheduler.after(delay + i * 17, () -> Paladin.swing(p));
	}

	public static void run(ServerPlayer p) {
		prepare(p);
		List<Mob> foes = foes(p.serverLevel(), p.position(), p.getYRot(), false);
		LivingEntity mid = foes.get(Math.min(2, foes.size() - 1));
		cast(p, 10, "light_leap", mid);
		cast(p, 70, "light_consecrate", mid);
		cast(p, 130, "light_throw", mid);
		cast(p, 200, "light_judgement", mid);
		cast(p, 270, "light_bastion", mid);
		cast(p, 360, "light_avatar", mid);
		combo(p, 400);
	}

	public static void m1(ServerPlayer p) {
		prepare(p);
		foes(p.serverLevel(), p.position(), p.getYRot(), true);
		combo(p, 10);
	}

	/** Gives the player the whole Nature path, full sap and the staff (druid scenes). */
	static void prepareNature(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.NATURE)) d.paths.add(PathType.NATURE);
		for (SkillNode n : Skills.of(PathType.NATURE)) d.unlocked.add(n.id());
		d.sap = d.maxSap();
		d.dirty = true;
		emptyHand(p);
	}

	/** Gives the player the whole Blood path, full blood and the scythe (vampire scenes). */
	static void prepareBlood(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.BLOOD)) d.paths.add(PathType.BLOOD);
		for (SkillNode n : Skills.of(PathType.BLOOD)) d.unlocked.add(n.id());
		d.blood = d.maxBlood();
		d.dirty = true;
		emptyHand(p);
	}

	/** Gives the player the whole Mirror path and full mercury. */
	static void prepareMirror(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.MIRROR)) d.paths.add(PathType.MIRROR);
		for (SkillNode n : Skills.of(PathType.MIRROR)) d.unlocked.add(n.id());
		d.mercury = d.maxMercury();
		d.dirty = true;
		emptyHand(p);
	}

	/** Gives the player the whole Wind path (the hidden secrets too) and full breath; bare hands for the combo. */
	static void prepareWind(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.WIND)) d.paths.add(PathType.WIND);
		for (SkillNode n : Skills.of(PathType.WIND)) d.unlocked.add(n.id());
		d.breath = d.maxBreath();
		d.dirty = true;
		emptyHand(p);
	}

	/** Gives the player the whole Fate path and full omen. */
	static void prepareFate(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.FATE)) d.paths.add(PathType.FATE);
		for (SkillNode n : Skills.of(PathType.FATE)) d.unlocked.add(n.id());
		d.omen = d.maxOmen();
		d.dirty = true;
		emptyHand(p);
	}

	/** Gives the player the whole Alchemy path (secrets too) and full reagents. */
	static void prepareAlchemy(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.ALCHEMY)) d.paths.add(PathType.ALCHEMY);
		for (SkillNode n : Skills.of(PathType.ALCHEMY)) d.unlocked.add(n.id());
		d.reagents = d.maxReagents();
		d.dirty = true;
		emptyHand(p);
	}

	/** Gives the player the whole Bone path and full essence. */
	static void prepareBone(ServerPlayer p) {
		MagicData d = MagicState.get(p);
		if (!d.has(PathType.BONE)) d.paths.add(PathType.BONE);
		for (SkillNode n : Skills.of(PathType.BONE)) d.unlocked.add(n.id());
		d.essence = d.maxEssence();
		d.dirty = true;
		emptyHand(p);
	}

	static void boneCombo(ServerPlayer p, int delay, int rounds) {
		for (int i = 0; i < 3 * rounds; i++) Scheduler.after(delay + i * 14, () -> com.maxi.paths.bone.Ossuary.throwSpears(p, 0));
	}

	static void bloodCombo(ServerPlayer p, int delay, int rounds) {
		for (int i = 0; i < 3 * rounds; i++) Scheduler.after(delay + i * 15, () -> com.maxi.paths.blood.Vampire.swing(p));
	}

	/**
	 * Skeletal overgrowth, measured: the same hits (magic, a player's melee, an arrow, fall) on the victim (the player named
	 * Victim, else a husk 4 blocks ahead) before, while overgrown and after it has broken away; the health lost by each is
	 * written to the chat and the log. Overgrowth for 6 s here.
	 */
	static void overgrowthDamageTest(ServerPlayer p, ServerLevel l) {
		LivingEntity v = l.players().stream().filter(o -> o != p && o.getGameProfile().getName().equals("Victim")).findFirst().orElse(null);
		if (v == null) {
			Vec3 at = p.position().add(com.maxi.magic.Targeting.flat(p.getLookAngle()).normalize().scale(4));
			Mob m = EntityType.HUSK.create(l);
			m.moveTo(at.x, at.y, at.z, p.getYRot() + 180, 0);
			m.setNoAi(true);
			m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
			l.addFreshEntity(m);
			v = m;
		} else ((ServerPlayer) v).setGameMode(GameType.SURVIVAL);
		LivingEntity t = v;
		java.util.function.Consumer<String> round = when -> {
			StringBuilder sb = new StringBuilder("overgrowth dmg " + when + ":");
			Object[][] hits = {{"magic", l.damageSources().magic()}, {"melee", l.damageSources().playerAttack(p)},
					{"arrow", l.damageSources().arrow(null, p)}, {"fall", l.damageSources().fall()}};
			for (Object[] h : hits) {
				t.removeAllEffects();
				t.setHealth(t.getMaxHealth());
				t.invulnerableTime = 0;
				float before = t.getHealth();
				t.hurt((net.minecraft.world.damagesource.DamageSource) h[1], 10f);
				sb.append(' ').append(h[0]).append('=').append(String.format(java.util.Locale.ROOT, "%.2f", before - t.getHealth()));
			}
			t.setHealth(t.getMaxHealth());
			t.invulnerableTime = 0;
			com.maxi.Maxi.LOG.info(sb.toString());
			p.sendSystemMessage(net.minecraft.network.chat.Component.literal(sb.toString()));
		};
		Scheduler.after(5, () -> round.accept("before"));
		Scheduler.after(10, () -> com.maxi.paths.bone.BoneOvergrowthEntity.debugStart(l, p, t, 120));
		Scheduler.after(10 + com.maxi.paths.bone.BoneOvergrowthEntity.FORMED + 20, () -> round.accept("overgrown"));
		Scheduler.after(10 + com.maxi.paths.bone.BoneOvergrowthEntity.FORMED + 120 + com.maxi.paths.bone.BoneOvergrowthEntity.SHED + 10, () -> {
			round.accept("after (overgrown=" + com.maxi.paths.bone.BoneOvergrowthEntity.overgrown(t) + ")");
			if (t instanceof Mob) t.discard();
		});
	}

	public static void show(ServerPlayer p, String what) {
		// how a player whose skeleton was ripped out sees the screen
		if (what.equals("ripped")) { net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(p, new Net.RippedS2C(100)); return; }
		ServerLevel l = p.serverLevel();
		boolean nature = what.startsWith("nature"), blood = what.startsWith("blood"), bone = what.startsWith("bone"), alchemy = what.startsWith("alchemy"), fate = what.startsWith("fate"), mirror = what.startsWith("mirror"), wind = what.startsWith("wind");
		if (what.equals("reset") || what.equals("cleanup") || what.startsWith("pose_")) { /* keep the weapon in hand */ }
		else if (nature) prepareNature(p); else if (blood) prepareBlood(p); else if (bone) prepareBone(p); else if (fate) prepareFate(p); else if (mirror) prepareMirror(p); else if (wind) prepareWind(p); else if (alchemy) prepareAlchemy(p); else if (com.maxi.paths.time.TimeDemo.handles(what)) com.maxi.paths.time.TimeDemo.prepare(p); else prepare(p);
		p.setGameMode(GameType.CREATIVE);
		p.getAbilities().flying = false;
		p.onUpdateAbilities();
		if (what.equals("cleanup")) { if (stage != null) platform(l, false); stage = null; return; }
		// pose_<name>: hold a player animation for 3 s on the spot (for checking a pose on a still frame)
		if (what.startsWith("pose_")) { Net.pose(p, Pose.SELF.ordinal(), 80, what.substring(5)); return; }
		if (stage == null || what.equals("reset")) {
			if (stage != null) platform(l, false);
			stage = new Vec3(Math.floor(p.getX()) + 0.5, 200, Math.floor(p.getZ()) + 0.5);
			stageYaw = Math.round(p.getYRot() / 90f) * 90f;
			platform(l, true);
		} else repairPlatform(l);
		p.teleportTo(l, stage.x, stage.y, stage.z, stageYaw, 8f);
		for (HolyEntity h : l.getEntitiesOfClass(HolyEntity.class, p.getBoundingBox().inflate(60))) h.discard();
		for (var g : l.getEntitiesOfClass(com.maxi.paths.nature.GroveEntity.class, p.getBoundingBox().inflate(60))) g.discard();
		for (var g : l.getEntitiesOfClass(com.maxi.paths.blood.NightEntity.class, p.getBoundingBox().inflate(60))) g.discard();
		for (var g : l.getEntitiesOfClass(com.maxi.paths.bone.BoneEntity.class, p.getBoundingBox().inflate(60))) g.discard();
		for (var g : l.getEntitiesOfClass(com.maxi.paths.fate.CalamityEntity.class, p.getBoundingBox().inflate(80))) g.discard();
		com.maxi.paths.mirror.MirrorDoublesDemo.clear(p, l); // chrome test pieces and doubles of an earlier show
		com.maxi.paths.wind.WindDemo.clear(p, l); // wind effects of an earlier show (wind_air lives 5 min)
		if (what.equals("reset")) return;
		if (what.equals("bone_armor_dmg")) { overgrowthDamageTest(p, l); return; }
		if (what.equals("bone_storm_pvp") || what.equals("bone_armor_pvp")) {
			// skeleton rip on the other player online (two-client test): they stand 5 blocks ahead on the stage, facing you
			// the victim: a player named Victim if there is one (two-client tests), else the first other one
			ServerPlayer v = l.players().stream().filter(o -> o != p && o.getGameProfile().getName().equals("Victim")).findFirst()
					.orElse(l.players().stream().filter(o -> o != p).findFirst().orElse(null));
			if (v == null) { p.sendSystemMessage(net.minecraft.network.chat.Component.literal("bone_storm_pvp: no second player online")); return; }
			// foes left from other demos would stand in the way
			for (Mob m : l.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40))) m.discard();
			float yaw = stageYaw * net.minecraft.util.Mth.DEG_TO_RAD;
			Vec3 at = stage.add(-net.minecraft.util.Mth.sin(yaw) * 5, 0, net.minecraft.util.Mth.cos(yaw) * 5);
			v.setGameMode(GameType.SURVIVAL);
			v.teleportTo(l, at.x, at.y, at.z, stageYaw + 180, 0);
			v.setHealth(v.getMaxHealth());
			v.removeAllEffects();
			// anyone else online watches from the side (spectating), level with the space between the two
			Vec3 mid = stage.add(at).scale(0.5), side = new Vec3(net.minecraft.util.Mth.cos(yaw), 0, net.minecraft.util.Mth.sin(yaw));
			for (ServerPlayer o : l.players()) if (o != p && o != v) {
				Vec3 w = mid.add(side.scale(5.5)).add(0, 0.6, 0);
				Vec3 look = mid.add(0, 1, 0).subtract(w);
				o.setGameMode(GameType.SPECTATOR);
				o.teleportTo(l, w.x, w.y, w.z, (float) (Math.atan2(-look.x, look.z) * 180 / Math.PI), (float) -(Math.atan2(look.y, look.horizontalDistance()) * 180 / Math.PI));
			}
			cast(p, 20, what.substring(0, what.length() - 4), v);
			return;
		}
		// mirror_chrome / mirror_chrome_hole: a row of chrome test pieces, no foes (paths/mirror/MirrorDoublesDemo)
		if (what.startsWith("mirror_chrome")) { com.maxi.paths.mirror.MirrorDoublesDemo.chrome(p, l, stage, stageYaw, what.endsWith("_hole")); return; }
		// wind_air: one wind effect of every kind on an arc, to judge the air material (paths/wind/WindDemo)
		if (what.equals("wind_air")) { com.maxi.paths.wind.WindDemo.air(p, l, stage, stageYaw); return; }
		// wind_<skill> / wind_<skill>_storm: the Task 3 skills with their own foes (paths/wind/WindSkillDemo)
		if (com.maxi.paths.wind.WindSkillDemo.handles(what)) { com.maxi.paths.wind.WindSkillDemo.run(p, l, stage, stageYaw, what); return; }
		// wind_form / wind_spirit / wind_vacuum / wind_sonic / wind_crown / wind_secret: the Task 4 skills (paths/wind/WindSecretsDemo)
		if (com.maxi.paths.wind.WindSecretsDemo.handles(what)) { com.maxi.paths.wind.WindSecretsDemo.run(p, l, stage, stageYaw, what); return; }
		// time_stop_arrows / time_slow_arrows: real time zones with skeletons, arrows, TNT and husks (paths/time/TimeDemo)
		if (com.maxi.paths.time.TimeDemo.handles(what)) { com.maxi.paths.time.TimeDemo.run(p, l, what); return; }
		boolean close = what.equals("m1") || what.equals("nature_rebirth") || what.equals("light_consecrate") || what.equals("light_bastion") || what.equals("light_avatar")
				|| what.equals("blood_m1") || what.equals("bone_m1") || what.equals("bone_armor") || what.equals("bone_sovereign") || what.equals("blood_moon") || what.equals("blood_cloak") || what.equals("blood_lord")
				|| what.equals("alchemy_elixir") || what.equals("alchemy_stone") || what.equals("alchemy_homunculus")
				|| fate // Fate's misfortunes are small: the foes stand close so they read
				|| mirror // Mirror: parry and copy need the foes close enough to strike back
				|| what.equals("wind_m1"); // Wind: the bare-hand combo reaches only a few blocks
		List<Mob> foes = foes(l, stage, stageYaw, close, blood ? EntityType.VINDICATOR : EntityType.HUSK);
		// Transmutation turns only ordinary mobs into sheep (the stage foes are given boss-like health): make them ordinary
		if (what.equals("alchemy_transmute")) for (Mob m : foes) { m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(20); m.setHealth(20); }
		if (what.equals("nature_rebirth")) {
			// lethal damage a second after the seed is laid: the cocoon (and its cutscene) should catch it
			Scheduler.after(40, () -> { p.setGameMode(GameType.SURVIVAL); p.hurt(l.damageSources().magic(), 1000f); });
			Scheduler.after(150, () -> p.setGameMode(GameType.CREATIVE));
		}
		LivingEntity mid = foes.get(Math.min(2, foes.size() - 1));
		if (fate) {
			// Fate strikes only those who hunt you: the stage foes are set on you (not for a forced calamity: hunting foes
			// would pile up misfortune and set off calamities of their own over the one shown)
			if (!what.startsWith("fate_calamity_")) for (Mob m : foes) m.setTarget(p);
			// Reckoning needs blows to pay back: the foes strike you while you hold it
			if (what.equals("fate_reckoning")) {
				Scheduler.after(25, () -> p.setGameMode(GameType.SURVIVAL));
				Scheduler.repeat(30, 5, 12, i -> {
					Mob from = foes.get(i % foes.size());
					if (from.isAlive() && p.isAlive()) { p.invulnerableTime = 0; p.hurt(l.damageSources().mobAttack(from), 3f); p.heal(3f); p.setDeltaMovement(Vec3.ZERO); p.hurtMarked = true; } // no knockback off the stage
					return true;
				});
				Scheduler.after(100, () -> p.setGameMode(GameType.CREATIVE));
			}
		}
		// mobs without AI ignore being pushed: the chains must be able to drag them
		if (what.equals("blood_chains")) for (Mob m : foes) m.setNoAi(false);
		// fate_calamity_<id>: one manifestation of Fate's calamities (ids: Calamity.ids()) forced on the middle foe
		String calamity = what.startsWith("fate_calamity_") ? what.substring(14) : null;
		if (calamity != null && java.util.Set.of("flash_flood", "tornado", "wrong_step", "falling_timber", "meteor", "plane_crash", "container", "structural_failure", "cave_in").contains(calamity)) { if (mid instanceof Mob mm) mm.setNoAi(false); } // these push or need a walker
		if (calamity != null) {
			if (!com.maxi.paths.fate.Calamity.ids().contains(calamity)) { p.sendSystemMessage(net.minecraft.network.chat.Component.literal("fate_calamity: unknown id '" + calamity + "', known: " + com.maxi.paths.fate.Calamity.ids())); return; }
			Scheduler.after(28, () -> { if (mid.isAlive() && p.isAlive()) com.maxi.paths.fate.Calamity.force(calamity, p, mid); });
		}
		// mirror_parry / mirror_copy_<kind>: the parry's scene and the copies (paths/mirror/MirrorDemo)
		else if (mirror && com.maxi.paths.mirror.MirrorDemo.handles(what)) com.maxi.paths.mirror.MirrorDemo.run(p, l, mid, foes, what);
		else if (mirror && com.maxi.paths.mirror.MirrorSkillDemo.handles(what)) com.maxi.paths.mirror.MirrorSkillDemo.run(p, l, mid, foes, what); // Task 4: shards, wall, lance, prison, flow
		else if (what.equals("m1")) combo(p, 15);
		else if (what.equals("blood_m1")) bloodCombo(p, 25, 2);
		else if (what.equals("bone_m1")) boneCombo(p, 20, 2);
		else if (what.equals("wind_m1")) for (int i = 0; i < 3; i++) Scheduler.after(15 + i * 10, () -> com.maxi.paths.wind.WindSkills.palm(p));
		else if (what.equals("nature_m1")) for (int i = 0; i < 4; i++) { int k = i; Scheduler.after(15 + i * 12, () -> { p.lookAt(EntityAnchorArgument.Anchor.EYES, foes.get(k % foes.size()).getEyePosition()); com.maxi.paths.nature.Druid.shoot(p); }); }
		else if (Skills.get(what) != null) {
			cast(p, blood ? 25 : 15, what, mid);
			if (what.equals("light_avatar")) combo(p, 60);
			if (what.equals("blood_moon")) bloodCombo(p, 70, 1);
			if (what.equals("bone_sovereign")) boneCombo(p, 50, 2);
			if (what.equals("blood_lord")) {
				// rise on the new wings and strike from the air
				Scheduler.after(40, () -> { p.getAbilities().flying = true; p.onUpdateAbilities(); p.teleportTo(p.getX(), p.getY() + 1.6, p.getZ()); });
				bloodCombo(p, 70, 1);
			}
			if (what.equals("blood_cloak")) bloodCombo(p, 75, 1);
			if (what.equals("mirror_doubles")) com.maxi.paths.mirror.MirrorDoublesDemo.hits(p, foes);
			if (what.equals("light_aegis")) {
				// the foes loose arrows at you, so the shield has something to throw back
				Scheduler.repeat(25, 6, 14, i -> {
					Mob from = foes.get(i % foes.size());
					if (!from.isAlive() || !p.isAlive()) return true;
					var arrow = new net.minecraft.world.entity.projectile.Arrow(l, from, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), null);
					Vec3 to = p.getEyePosition().subtract(from.getEyePosition());
					arrow.setPos(from.getEyePosition().add(to.normalize()));
					arrow.shoot(to.x, to.y + to.horizontalDistance() * 0.05, to.z, 1.8f, 0);
					l.addFreshEntity(arrow);
					return true;
				});
			}
		}
	}

	/** Five still husks in front (three right up close for melee), sturdy enough to survive a scene. */
	static List<Mob> foes(ServerLevel l, Vec3 o, float yawDeg, boolean close) { return foes(l, o, yawDeg, close, EntityType.HUSK); }

	static List<Mob> foes(ServerLevel l, Vec3 o, float yawDeg, boolean close, EntityType<? extends Mob> type) {
		for (Mob m : l.getEntitiesOfClass(Mob.class, new net.minecraft.world.phys.AABB(o, o).inflate(48), x -> x instanceof Enemy)) m.discard();
		float yaw = yawDeg * ((float) Math.PI / 180f);
		Vec3 fwd = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)), side = new Vec3(-fwd.z, 0, fwd.x);
		Vec3[] at = close
				? new Vec3[]{o.add(fwd.scale(2.6)).add(side.scale(-1)), o.add(fwd.scale(2.8)).add(side.scale(1)), o.add(fwd.scale(3.2))}
				: new Vec3[]{o.add(fwd.scale(8)).add(side.scale(-3)), o.add(fwd.scale(9)).add(side.scale(2)), o.add(fwd.scale(10)), o.add(fwd.scale(12)).add(side.scale(-2)), o.add(fwd.scale(12)).add(side.scale(3))};
		List<Mob> out = new ArrayList<>();
		for (Vec3 a : at) {
			Mob m = type.create(l);
			if (m == null) continue;
			BlockPos g = Targeting.ground(l, a.x, a.y + 2, a.z);
			m.moveTo(a.x, g == null ? a.y : g.getY() + 1, a.z, yawDeg + 180, 0);
			m.setPersistenceRequired();
			m.setNoAi(true);
			m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
			m.setHealth(400);
			l.addFreshEntity(m);
			out.add(m);
		}
		return out;
	}

	/** Fills any gap in the stage floor (a block knocked out by a test would let the player fall through). */
	private static void repairPlatform(ServerLevel l) {
		BlockPos c = BlockPos.containing(stage.x, stage.y - 1, stage.z);
		var state = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
		for (BlockPos b : BlockPos.betweenClosed(c.offset(-22, 0, -22), c.offset(22, 0, 22)))
			if (!l.getBlockState(b).is(Blocks.POLISHED_DEEPSLATE)) l.setBlock(b, state, 2);
	}

	private static void platform(ServerLevel l, boolean place) {
		BlockPos c = BlockPos.containing(stage.x, stage.y - 1, stage.z);
		var state = place ? Blocks.POLISHED_DEEPSLATE.defaultBlockState() : Blocks.AIR.defaultBlockState();
		for (BlockPos b : BlockPos.betweenClosed(c.offset(-22, 0, -22), c.offset(22, 0, 22))) l.setBlock(b, state, 2);
	}
}
