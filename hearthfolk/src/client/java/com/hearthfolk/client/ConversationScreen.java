package com.hearthfolk.client;

import com.hearthfolk.net.ChoosePayload;
import com.hearthfolk.net.MenuPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;

import java.util.List;

/**
 * The click-through conversation menu: a portrait of whoever you are talking to, their name, job and how much
 * they like you (hearts), a speech bubble, and a grid of colour-coded choices.
 * The server sends "name \u0001 subtitle \u0001 hearts" in the name field; plain names work too.
 */
public class ConversationScreen extends Screen {
	private MenuPayload data;
	private String name = "";
	private String subtitle = "";
	private int hearts = -1;
	private String mood = "";

	private ConversationScreen(MenuPayload data) {
		super(Component.literal("Conversation"));
		this.data = data;
		parse();
	}

	private void parse() {
		String[] p = data.name().split("\u0001", -1);
		name = p[0];
		subtitle = p.length > 1 ? p[1] : "";
		hearts = -1;
		mood = p.length > 3 ? p[3] : "";
		if (p.length > 2) {
			try {
				hearts = Integer.parseInt(p[2]);
			} catch (NumberFormatException ignored) {
				hearts = -1;
			}
		}
	}

	public static void show(MenuPayload payload) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.screen instanceof ConversationScreen s && s.data.entityId() == payload.entityId()) {
			s.data = payload;
			s.parse();
			s.rebuildWidgets();
		} else {
			mc.setScreen(new ConversationScreen(payload));
		}
	}

	private static final int PANEL_W = 360;
	private static final int PORTRAIT_W = 86;

	private int panelTop;
	private int panelBottom;
	private int headerH;
	private List<FormattedCharSequence> lines = List.of();

	/** A button with a coloured edge so the kinds of choice are easy to tell apart. */
	private static final class ChoiceButton extends Button {
		private final int accent;

		ChoiceButton(int x, int y, int w, int h, String label, int accent, OnPress press) {
			super(x, y, w, h, Component.literal(label), press, DEFAULT_NARRATION);
			this.accent = accent;
		}

		@Override
		public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
			boolean hot = isHoveredOrFocused();
			g.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), hot ? 0xFF5A4630 : 0xFF2E261D);
			g.fill(getX(), getY(), getX() + 3, getY() + getHeight(), accent);
			g.fill(getX(), getY(), getX() + getWidth(), getY() + 1, hot ? 0xFFE9B36B : 0xFF4A3C2B);
			g.fill(getX(), getY() + getHeight() - 1, getX() + getWidth(), getY() + getHeight(), hot ? 0xFFE9B36B : 0xFF4A3C2B);
			net.minecraft.client.gui.Font f = Minecraft.getInstance().font;
			int tw = f.width(getMessage());
			g.drawString(f, getMessage(), getX() + 8 + Math.max(0, (getWidth() - 12 - tw) / 2), getY() + (getHeight() - 8) / 2,
					hot ? 0xFFFFFFFF : 0xFFE8DCC8);
		}
	}

	private static int accentFor(int id) {
		return switch (id) {
			case 3, 6, 9, 10, 4 -> 0xFFE57AA0;          // compliment, flirt, hug, kiss, joke: warm pink
			case 11, 14 -> 0xFFE9B36B;                  // trade, items: gold
			case 70, 71, 72, 73, 74, 75, 76 -> 0xFF7CC47A;   // healing and blessings: green
			case 8, 63, 64, 83 -> 0xFFD65A4A;           // quarrel, threats: red
			case 12, 5 -> 0xFF6FA8DC;                   // info, gossip: blue
			case 15 -> 0xFF999999;
			case 16, 90, 91, 92, 93, 94, 95, 96, 97, 98, 99, 100, 101 -> 0xFFB48CE0;   // questions: lilac                      // back
			default -> 0xFFC9A66B;
		};
	}

	@Override
	protected void init() {
		lines = font.split(Component.literal(data.line()), PANEL_W - PORTRAIT_W - 34);
		int n = data.ids().size() + 1;   // plus Goodbye
		int cols = n > 4 ? 2 : 1;
		int rows = (n + cols - 1) / cols;
		headerH = Math.max(96, 44 + lines.size() * 10 + 12);
		int total = headerH + 6 + rows * 24 + 8;
		panelTop = Math.max(6, Math.min(height - total - 6, height / 2 - total / 2));
		panelBottom = panelTop + total;
		int left = (width - PANEL_W) / 2;
		int bw = cols == 2 ? (PANEL_W - 24) / 2 : PANEL_W - 20;
		int y0 = panelTop + headerH + 6;
		for (int i = 0; i < n; i++) {
			int col = i % cols;
			int row = i / cols;
			int x = left + 10 + col * (bw + 4);
			int y = y0 + row * 24;
			if (i == n - 1) {
				addRenderableWidget(new ChoiceButton(x, y, bw, 20, "Goodbye", 0xFF999999, b -> onClose()));
			} else {
				final int id = data.ids().get(i);
				addRenderableWidget(new ChoiceButton(x, y, bw, 20, data.labels().get(i), accentFor(id),
						b -> ClientPlayNetworking.send(new ChoosePayload(data.entityId(), id))));
			}
		}
	}

	@Override
	public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.renderBackground(g, mouseX, mouseY, partialTick);
		int left = (width - PANEL_W) / 2;
		g.fill(left - 3, panelTop - 3, left + PANEL_W + 3, panelBottom + 3, 0xFFC9A66B);
		g.fill(left - 1, panelTop - 1, left + PANEL_W + 1, panelBottom + 1, 0xFF3A2E20);
		g.fill(left, panelTop, left + PANEL_W, panelBottom, 0xF01B1612);
		// portrait frame
		g.fill(left + 8, panelTop + 8, left + 8 + PORTRAIT_W, panelTop + headerH - 8, 0xFF2A3A4A);
		g.fill(left + 8, panelTop + headerH - 30, left + 8 + PORTRAIT_W, panelTop + headerH - 8, 0xFF22303D);
		// speech bubble
		int bx = left + PORTRAIT_W + 18;
		g.fill(bx, panelTop + 42, left + PANEL_W - 8, panelTop + headerH - 6, 0xFF2B241B);
		g.fill(bx, panelTop + 42, left + PANEL_W - 8, panelTop + 43, 0xFF6A573C);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		super.render(g, mouseX, mouseY, partialTick);
		int left = (width - PANEL_W) / 2;
		// portrait
		if (minecraft != null && minecraft.level != null && minecraft.level.getEntity(data.entityId()) instanceof LivingEntity le) {
			InventoryScreen.renderEntityInInventoryFollowsMouse(g, left + 8, panelTop + 8, left + 8 + PORTRAIT_W, panelTop + headerH - 8,
					36, 0.0625f, mouseX, mouseY, le);
		}
		int tx = left + PORTRAIT_W + 18;
		g.drawString(font, Component.literal(name), tx, panelTop + 9, 0xFFE9B36B);
		if (!subtitle.isEmpty()) g.drawString(font, Component.literal(subtitle), tx, panelTop + 21, 0xFFA8B4C0);
		if (hearts >= 0) {
			StringBuilder on = new StringBuilder();
			for (int i = 0; i < hearts; i++) on.append('♥');
			StringBuilder off = new StringBuilder();
			for (int i = hearts; i < 5; i++) off.append('♥');
			g.drawString(font, Component.literal(on.toString()), tx, panelTop + 31, 0xFFE5566E);
			g.drawString(font, Component.literal(off.toString()), tx + font.width(on.toString()), panelTop + 31, 0xFF4A4048);
			if (!mood.isEmpty()) g.drawString(font, Component.literal(mood), tx + font.width("♥♥♥♥♥") + 10, panelTop + 31, 0xFFC8B88A);
		}
		int y = panelTop + 48;
		for (FormattedCharSequence l : lines) {
			g.drawString(font, l, tx + 6, y, 0xFFFFFFFF);
			y += 10;
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
