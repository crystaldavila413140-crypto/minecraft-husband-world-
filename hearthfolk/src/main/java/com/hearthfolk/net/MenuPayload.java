package com.hearthfolk.net;

import com.hearthfolk.HearthfolkMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** Server to client: open (or refresh) a conversation menu with a line of dialogue and a list of clickable options. */
public record MenuPayload(int entityId, String name, String line, List<Integer> ids, List<String> labels) implements CustomPacketPayload {
	public static final CustomPacketPayload.Type<MenuPayload> TYPE = new CustomPacketPayload.Type<>(HearthfolkMod.id("menu"));

	public static final StreamCodec<RegistryFriendlyByteBuf, MenuPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, MenuPayload::entityId,
			ByteBufCodecs.STRING_UTF8, MenuPayload::name,
			ByteBufCodecs.STRING_UTF8, MenuPayload::line,
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), MenuPayload::ids,
			ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), MenuPayload::labels,
			MenuPayload::new);

	@Override
	public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}
