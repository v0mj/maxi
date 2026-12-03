package com.maxi.client.fx;

import com.maxi.paths.mirror.MirrorFormEntity;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

import java.util.HashSet;
import java.util.Set;

/**
 * Spiegelsprung on the client: a walker who is a puddle (a MirrorFormEntity FLOW stands for them) is not drawn as the player, and in
 * their own first person view the hands are not drawn either: what is seen is the chrome (MirrorFormRenderer draws the melting and
 * re-forming figure from the player's model itself and sets {@link #drawing} while it does, so the hide does not catch it).
 */
public final class MirrorFlowClient {
	private MirrorFlowClient() {}

	/** Ids of players who are a puddle right now (rebuilt every client tick). */
	public static final Set<Integer> HIDDEN = new HashSet<>();
	/** True while MirrorFormRenderer draws the chrome figure of a hidden player. */
	public static boolean drawing;

	public static void init() {
		ClientTickEvents.END_CLIENT_TICK.register(mc -> tick());
	}

	private static void tick() {
		HIDDEN.clear();
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null) return;
		for (Entity e : mc.level.entitiesForRendering()) if (e instanceof MirrorFormEntity f && f.kind() == MirrorFormEntity.FLOW && !f.isRemoved()) HIDDEN.add(f.ownerId());
	}

	/** The player is hidden from view this frame. */
	public static boolean hidden(Entity p) { return !drawing && !HIDDEN.isEmpty() && HIDDEN.contains(p.getId()); }

	/** The local player is a puddle: no first person hands. */
	public static boolean handsHidden() {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && !HIDDEN.isEmpty() && HIDDEN.contains(mc.player.getId());
	}
}
