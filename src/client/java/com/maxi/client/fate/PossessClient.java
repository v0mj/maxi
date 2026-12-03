package com.maxi.client.fate;

import com.maxi.client.fx.HolyFxClient;
import com.maxi.net.Net;
import com.maxi.paths.fate.FateSpirit;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

/**
 * Spirit mode of the Fate path, client side. While the server says the local player's spirit is flown: the camera moves into
 * the spirit (the vanilla renderer skips the camera entity in first person), the player's own walking is locked (RipLockMixin
 * asks locked()), the keys and the look go to the server every tick (Net.PossessInputC2S) and the camera follows the player's
 * mouse every frame (FateSpirit.VIEW). When the flag drops or the spirit is gone, the camera goes back to the player.
 */
public final class PossessClient {
	private PossessClient() {}

	private static FateSpirit spirit;
	private static boolean controlling;
	private static long since;
	private static int searchIn;

	public static void init() {
		FateSpirit.VIEW = new FateSpirit.ViewHook() {
			@Override public boolean controls(FateSpirit s) { return controlling && s == spirit && Minecraft.getInstance().player != null; }
			@Override public float yaw(FateSpirit s, float pt) { return Minecraft.getInstance().player.getViewYRot(pt); }
			@Override public float pitch(FateSpirit s, float pt) { return Minecraft.getInstance().player.getViewXRot(pt); }
		};
		ClientTickEvents.END_CLIENT_TICK.register(PossessClient::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> reset());
	}

	/** The local player steers their spirit: no walking, no jumping, camera in the spirit. */
	public static boolean controlling() { return controlling; }

	/** For RipLockMixin: the player's own movement input is dropped. */
	public static boolean locked() { return controlling; }

	/** Client ticks since spirit mode began (the vignette fades in with it). */
	public static long age(Minecraft mc) { return mc.level == null ? 0 : mc.level.getGameTime() - since; }

	private static void reset() {
		spirit = null;
		controlling = false;
		searchIn = 0;
	}

	private static void tick(Minecraft mc) {
		if (mc.level == null || mc.player == null) { reset(); return; }
		if (spirit != null && (spirit.isRemoved() || spirit.level() != mc.level)) spirit = null;
		if (spirit == null && --searchIn <= 0) {
			searchIn = 5;
			for (Entity e : mc.level.entitiesForRendering()) {
				if (e instanceof FateSpirit f && mc.player.getUUID().equals(f.ownerId())) { spirit = f; break; }
			}
		}
		boolean want = spirit != null && spirit.possessed();
		if (want && !controlling) {
			controlling = true;
			since = mc.level.getGameTime();
			mc.setCameraEntity(spirit);
		} else if (!want && controlling) {
			controlling = false;
			mc.setCameraEntity(mc.player);
		}
		if (!controlling) return;
		// something else (a death screen, a respawn) may have taken the camera back: put it into the spirit again
		if (mc.getCameraEntity() != spirit) mc.setCameraEntity(spirit);
		boolean free = mc.screen == null;
		var o = mc.options;
		float fwd = free ? (o.keyUp.isDown() ? 1 : 0) - (o.keyDown.isDown() ? 1 : 0) : 0;
		float str = free ? (o.keyLeft.isDown() ? 1 : 0) - (o.keyRight.isDown() ? 1 : 0) : 0;
		ClientPlayNetworking.send(new Net.PossessInputC2S(fwd, str, free && o.keyJump.isDown(), free && o.keyShift.isDown(), mc.player.getYRot(), mc.player.getXRot()));
		// the spirit's own light goes out with its renderer in first person: keep it burning
		HolyFxClient.lasting(spirit.getId(), spirit.position().add(0, 1.6, 0), 3.5f, 0.2f, 0.85f, 0.7f, 0.35f);
	}
}
