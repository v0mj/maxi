package com.maxi.client.fx;

import com.maxi.client.ClientMagic;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;

/**
 * Atemraub's victim (paths/wind/WindBreath): while the server keeps sending the pose "wind_breath_victim", the player's rig loops
 * the flailing clip (PlayerCasting asks here like it asks RipClient), and the local victim cannot sprint.
 */
public final class WindVictimClient {
	private WindVictimClient() {}

	public static final String CLIP = "wind_breath_victim";

	/** {clip, speed, loop, fade} while this player's air is being pulled out, else null. */
	public static Object[] rig(AbstractClientPlayer p) {
		ClientMagic.PoseState s = ClientMagic.POSES.get(p.getId());
		if (s == null || !CLIP.equals(s.anim()) || p.tickCount - s.startAge() >= s.ticks()) return null;
		// no sprinting while choking (the server stops it too, the client would start it again)
		if (p == Minecraft.getInstance().player && p.isSprinting()) p.setSprinting(false);
		return new Object[]{CLIP, 1.0, true, 3};
	}
}
