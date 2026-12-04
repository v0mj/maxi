package com.maxi.paths.wind;

import com.maxi.fx.Fx;
import com.maxi.magic.MagicData;
import com.maxi.magic.MagicState;
import com.maxi.magic.PathType;
import com.maxi.magic.Pose;
import com.maxi.magic.Skills;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The Wind path's spells (plan 2026-12-03-wind-path). Task 1: stubs that only sound and puff a little air, so the tree builds and
 * every skill can be bound and cast. The real spells replace them task by task:
 *   wind_palm      Luftstoss: the bare-hand left-click combo (palm, kick sickle, two-hand push) (Task 3)
 *   wind_dash      Windsprung (Task 3)
 *   wind_ward      Wirbelwand (Task 3)
 *   wind_breath    Atemraub, held (Task 3; calls WindSecrets.onBreathCast)
 *   wind_sickle    Windsichel (Task 3)
 *   wind_tornado   Wirbelsturm (Task 3)
 *   wind_burst     Druckwelle (Task 3)
 *   wind_form      Sturmgestalt, mastery (Task 4)
 *   wind_spirit    Windgeist, scroll (Task 4)
 *   wind_vacuum    Vakuum, scroll (Task 4)
 *   wind_sonic     Schallbruch, hidden (Task 4)
 *   wind_crown     Sturmkrone, hidden (Task 4)
 * Every wind skill uses the storm charge through Wind.consumeStorm. Passives (wind_p_*) are read where they apply:
 * MagicData.maxBreath (Tiefer Atem), MagicData.power (Herr der Winde), Wind (Rueckenwind), the later tasks (the rest).
 */
public final class WindSkills {
	private WindSkills() {}

	public static void register() {
		// Luftstoss: the left click with an empty hand (Net.WeaponSwingC2S); from the bar the same blow. It plays its own clips.
		Skills.skill("wind_palm", 0, 8, Pose.NONE, 8, (p, d, pw) -> { palm(p); return true; });
		// pose ticks: every wind clip strikes at 40 %, the air leaves the hand then (WindCombat.strike)
		Skills.skill("wind_dash", 15, 60, Pose.LEAP, 6, WindCombat::dash);
		Skills.skill("wind_ward", 25, 240, Pose.SELF, 10, WindCombat::ward);
		// held: up to 4 s (6 s with Lange Stille); the channel itself decides when it ends
		Skills.channel("wind_breath", 10, 200, Pose.CHANNEL, 122, WindBreath::tick);
		Skills.skill("wind_sickle", 20, 100, Pose.SWEEP, 12, WindCombat::sickle);
		Skills.skill("wind_tornado", 40, 400, Pose.RAISE, 16, WindCombat::tornado);
		Skills.skill("wind_burst", 30, 240, Pose.SLAM, 14, WindCombat::burst);
		// Task 4 (mastery, scrolls, hidden secrets): WindForm, WindSpirit, WindVacuum, WindStorm; WindForm.init owns their tick and cleanup
		WindForm.init();
		Skills.skill("wind_form", 80, 2400, Pose.RAISE, WindFormEntity.FORM_TICKS, WindForm::cast);
		Skills.skill("wind_spirit", 40, 900, Pose.RAISE, 16, WindSpirit::cast);
		// held: aimed at a creature, 0.9 s of sucking (WindVacuum.FORM), then the bubble for up to 5 s (wind_vacuum_ticks)
		Skills.channel("wind_vacuum", 45, 600, Pose.PUSH, WindVacuum.FORM + 100 + 12, WindVacuum::tick);
		Skills.skill("wind_sonic", 0, 300, Pose.PUSH, WindStorm.SONIC_POSE, WindStorm::sonic);
		Skills.skill("wind_crown", 50, 1200, Pose.RAISE, 20, WindStorm::crown);
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(srv -> { Wind.clear(); WindCombat.clear(); WindBreath.clear(); WindAirJump.clear(); });
		net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((h, srv) -> { Wind.forget(h.player); WindCombat.forget(h.player.getUUID()); WindBreath.forget(h.player.getUUID()); WindAirJump.forget(h.player.getUUID()); });
		net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(srv -> { WindCombat.tick(srv); WindBreath.tick(srv); });
		// Federfall, the soft landing after Windsprung, Wirbelwand against melee blows
		net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.ALLOW_DAMAGE.register(WindCombat::allowDamage);
	}

	/** Luftstoss, the empty-hand left click (Net.WeaponSwingC2S): one blow of the three-hit combo (WindCombat.palm). */
	public static void palm(ServerPlayer p) { WindCombat.palm(p); }

	/** Stand-in spell: a breeze sound and a puff of air at the hand. Always succeeds. */
	private static boolean stub(ServerPlayer p, SoundEvent s, float pitch, int puffs) {
		ServerLevel l = p.serverLevel();
		Vec3 at = Wind.hand(p);
		Wind.sound(l, at, s, 0.8f, pitch);
		Wind.sound(l, at, SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), 0.3f, 1.4f);
		Fx.send(l, ParticleTypes.GUST, at.add(p.getLookAngle().scale(0.6)), 1, 0, 0);
		Fx.send(l, ParticleTypes.CLOUD, at, puffs, 0.2, 0.03);
		return true;
	}
}
