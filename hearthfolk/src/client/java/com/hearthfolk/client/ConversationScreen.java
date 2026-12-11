package com.hearthfolk.client;

import com.hearthfolk.net.ChoosePayload;
import com.hearthfolk.net.MenuPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** The click-through conversation menu: a line of dialogue and a grid of choices. */
public class ConversationScreen extends Screen {
	private MenuPayload data;

	private ConversationScreen(MenuPayload data) {
		super(Component.literal(data.name()));
		this.data = data;
	}

	public static void show(MenuPayload payload) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.screen instanceof ConversationScreen s && s.data.entityId() == payload.entityId()) {
			s.data = payload;
			s.rebuildWidgets();
		} else {
			mc.setScreen(new ConversationScreen(payload));
		}
	}

	private static final int PANEL_W = 320;

	private int panelTop;
	private int panelBottom;
	private List<FormattedCharSequence> lines = List.of();

	@Override
	protected void init() {
		lines = font.split(Component.literal(data.line()), PANEL_W - 20);
		int n = data.ids().size() + 1;   // plus Goodbye
		int cols = n > 5 ? 2 : 1;
		int rows = (n + cols - 1) / cols;
		int textH = 14 + lines.size() * 10 + 8;
		int total = textH + rows * 24 + 8;
		panelTop = Math.max(6, Math.min(height - total - 6, height / 2 - total / 2));
		panelBottom = panelTop + total;
		int left = (width - PANEL_W) / 2;
		int bw = cols == 2 ? (PANEL_W - 24) / 2 : PANEL_W - 20;
		int y0 = panelTop + textH;
		for (int i = 0; i < n; i++) {
			int col = i % cols;
			int row = i / cols;
			int x = left + 10 + col * (bw + 4);
			int y = y0 + row * 24;
			if (i == n - 1) {
				addRenderableWidget(Button.builder(Component.literal("Goodbye"), b -> onClose()).bounds(x, y, bw, 20).build());
			} else {
				final int id = data.ids().get(i);
				addRenderableWidget(Button.builder(Component.literal(data.labels().get(i)),
						b -> ClientPlayNetworking.send(new ChoosePayload(data.entityId(), id))).bounds(x, y, bw, 20).build());
			}
		}
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.renderBackground(g, mouseX, mouseY, partialTick);
		int left = (width - PANEL_W) / 2;
		g.fill(left - 2, panelTop - 2, left + PANEL_W + 2, panelBottom + 2, 0xFFC9A66B);
		g.fill(left, panelTop, left + PANEL_W, panelBottom, 0xEE1B1612);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		int left = (width - PANEL_W) / 2;
		g.drawString(font, Component.literal(data.name()), left + 10, panelTop + 6, 0xFFE9B36B);
		int y = panelTop + 20;
		for (FormattedCharSequence l : lines) {
			g.drawString(font, l, left + 10, y, 0xFFFFFFFF);
			y += 10;
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
