package com.hearthfolk.net;

import com.hearthfolk.entity.HearthmanEntity;
import com.hearthfolk.entity.MarauderEntity;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

import java.util.ArrayList;
import java.util.List;

/** Networking for the click-through conversation menus. */
public final class HearthNet {
	/** One clickable choice. */
	public record Opt(int id, String label) {}

	public static void init() {
		PayloadTypeRegistry.playS2C().register(MenuPayload.TYPE, MenuPayload.CODEC);
		PayloadTypeRegistry.playC2S().register(ChoosePayload.TYPE, ChoosePayload.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(ChoosePayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			Entity e = player.level().getEntity(payload.entityId());
			if (e == null || !e.isAlive() || e.distanceToSqr(player) > 100.0) return;
			if (e instanceof HearthmanEntity h) h.choose(player, payload.option());
			else if (e instanceof MarauderEntity m) m.choose(player, payload.option());
			else if (e instanceof com.hearthfolk.entity.BanditEntity b) b.choose(player, payload.option());
		});
	}

	public static void open(ServerPlayer player, Entity speaker, String name, String line, List<Opt> options) {
		List<Integer> ids = new ArrayList<>();
		List<String> labels = new ArrayList<>();
		for (Opt o : options) {
			ids.add(o.id());
			labels.add(o.label());
		}
		String shown = name;
		if (speaker instanceof HearthmanEntity h) {
			String[] lands = {"Maple Hollow", "Maple Coast", "Frostbloom Hollow", "Fairy Glen"};
			String land = lands[Math.max(0, Math.min(3, h.getRegion()))];
			int hearts = Math.max(0, Math.min(5, Math.max(0, h.getFeeling(player.getUUID())) / 2));
			String skill = h.skillTitle();
			shown = name + "\u0001" + (skill.isEmpty() ? "" : skill + " ") + h.getJob().title + " \u00b7 " + land + "\u0001" + hearts
					+ "\u0001" + h.talkLine();
		}
		ServerPlayNetworking.send(player, new MenuPayload(speaker.getId(), shown, line, ids, labels));
	}

	private HearthNet() {}
}
