package com.hearthfolk.net;

import com.hearthfolk.HearthfolkMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the player clicked an option in the conversation menu. */
public record ChoosePayload(int entityId, int option) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<ChoosePayload> TYPE = new CustomPacketPayload.Type<>(HearthfolkMod.id("choose"));

	public static final StreamCodec<RegistryFriendlyByteBuf, ChoosePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ChoosePayload::entityId,
			ByteBufCodecs.VAR_INT, ChoosePayload::option,
			ChoosePayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
