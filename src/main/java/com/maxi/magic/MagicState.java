package com.maxi.magic;

import com.maxi.Maxi;
import com.maxi.net.Net;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

public final class MagicState {
	public static final AttachmentType<MagicData> DATA = AttachmentRegistry.<MagicData>builder()
			.persistent(MagicData.CODEC)
			.copyOnDeath()
			.initializer(MagicData::new)
			.buildAndRegister(Maxi.id("magic"));

	/** Marks a raised mob as somebody's minion (owner UUID). Saved with the mob. */
	public static final AttachmentType<UUID> MINION_OWNER = AttachmentRegistry.<UUID>builder()
			.persistent(UUIDUtil.CODEC)
			.buildAndRegister(Maxi.id("minion_owner"));

	private MagicState() {}

	public static void init() {}

	public static MagicData get(Player p) {
		return p.getAttachedOrCreate(DATA);
	}

	public static UUID minionOwner(Entity e) {
		return e.getAttached(MINION_OWNER);
	}

	public static void sync(ServerPlayer p) {
		MagicData d = get(p);
		d.dirty = false;
		ServerPlayNetworking.send(p, new Net.SyncS2C(d.save()));
	}
}
