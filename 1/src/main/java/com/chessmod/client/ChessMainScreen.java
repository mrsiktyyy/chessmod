package com.chessmod.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class ChessMainScreen extends Screen {
    private static final int W = 460;
    private static final int H = 300;

    private static final int PANEL = 0xFF1b1b24;
    private static final int PANEL_ROW = 0xFF262634;
    private static final int BORDER = 0xFF5a5a7a;
    private static final int ACCENT = 0xFF6ee7ff;
    private static final int TEXT = 0xFFE8E8F0;
    private static final int TEXT_DIM = 0xFF9a9ab0;
    private static final int BTN = 0xFF2a4a6a;
    private static final int BTN_OK = 0xFF2e6e3e;
    private static final int BTN_WARN = 0xFF7a3a3a;

    private int tab = 0;
    private final List<Hit> hits = new ArrayList<>();

    public ChessMainScreen() {
        super(Text.literal("Chess Mod"));
    }

    @Override
    public void init() {
        super.init();
        ClientState.requestLobby();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        this.renderBackground(ctx, mouseX, mouseY, delta);
        hits.clear();

        int left = (this.width - W) / 2;
        int top = (this.height - H) / 2;

        ctx.fill(left - 2, top - 2, left + W + 2, top + H + 2, BORDER);
        ctx.fill(left, top, left + W, top + H, PANEL);
        ctx.drawText(this.textRenderer, Text.literal("Chess Mod"), left + 12, top + 8, ACCENT, false);

        String[] tabs = {"Profile", "Players", "Rooms"};
        int tabY = top + 26, tabH = 22, tabW = W / 3;
        for (int i = 0; i < tabs.length; i++) {
            int tx = left + i * tabW;
            boolean active = i == tab;
            boolean hover = in(mouseX, mouseY, tx, tabY, tx + tabW, tabY + tabH);
            ctx.fill(tx, tabY, tx + tabW, tabY + tabH,
                    active ? ACCENT : (hover ? 0xFF34344a : PANEL_ROW));
            ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(tabs[i]), tx + tabW / 2,
                    tabY + 7, active ? 0xFF101018 : TEXT);
            hits.add(new Hit(tx, tabY, tx + tabW, tabY + tabH, "tab", String.valueOf(i)));
        }

        int cy = tabY + tabH;
        ctx.fill(left, cy, left + W, top + H, 0xFF141420);
        int cx = left + 14, cw = W - 28;
        int rowY = cy + 12;
        switch (tab) {
            case 0 -> drawProfile(ctx, cx, rowY, cw);
            case 1 -> drawPlayers(ctx, cx, rowY, cw, mouseX, mouseY);
            case 2 -> drawRooms(ctx, cx, rowY, cw, mouseX, mouseY);
            default -> { }
        }

        // bottom bar
        int by = top + H - 26;
        button(ctx, left + 14, by, 90, 18, "Refresh", "refresh", "", BTN, mouseX, mouseY);
        button(ctx, left + W - 104, by, 90, 18, "Close", "close", "", BTN_WARN, mouseX, mouseY);

        drawToast(ctx, left, top, W, H);
    }

    private void drawProfile(DrawContext ctx, int cx, int y, int cw) {
        JsonObject lob = ClientState.lobby;
        if (!lob.has("self")) {
            ctx.drawText(this.textRenderer, Text.literal("Loading..."), cx + 8, y + 6, TEXT_DIM, false);
            return;
        }
        JsonObject s = lob.getAsJsonObject("self");
        y = stat(ctx, cx, y, cw, "Name", getStr(s, "name"));
        y = stat(ctx, cx, y, cw, "ELO rating", String.valueOf(getInt(s, "rating")));
        y = stat(ctx, cx, y, cw, "Games played", String.valueOf(getInt(s, "games")));
        y = stat(ctx, cx, y, cw, "Wins", String.valueOf(getInt(s, "wins")));
        stat(ctx, cx, y, cw, "Win rate", getInt(s, "winRate") + "%");
    }

    private int stat(DrawContext ctx, int cx, int y, int cw, String label, String value) {
        int rowH = 26;
        ctx.fill(cx, y, cx + cw, y + rowH, PANEL_ROW);
        ctx.drawText(this.textRenderer, Text.literal(label), cx + 8, y + (rowH - 8) / 2, TEXT_DIM, false);
        int vw = this.textRenderer.getWidth(value);
        ctx.drawText(this.textRenderer, Text.literal(value), cx + cw - 8 - vw, y + (rowH - 8) / 2, TEXT, false);
        return y + rowH + 4;
    }

    private void drawPlayers(DrawContext ctx, int cx, int y, int cw, int mx, int my) {
        JsonObject lob = ClientState.lobby;
        if (!lob.has("players")) {
            ctx.drawText(this.textRenderer, Text.literal("Loading..."), cx + 8, y + 6, TEXT_DIM, false);
            return;
        }
        JsonArray arr = lob.getAsJsonArray("players");
        int rowH = 28;
        int shown = 0;
        int maxY = (this.height - H) / 2 + H - 60;
        for (JsonElement el : arr) {
            JsonObject p = el.getAsJsonObject();
            String name = getStr(p, "name");
            if (name.equals(ClientState.myName)) continue;
            ctx.fill(cx, y, cx + cw, y + rowH, PANEL_ROW);
            ctx.drawText(this.textRenderer, Text.literal(name), cx + 8, y + 5, TEXT, false);
            String sub = "ELO " + getInt(p, "rating") + "   |   " + getInt(p, "winRate") + "% win";
            ctx.drawText(this.textRenderer, Text.literal(sub), cx + 8, y + 15, TEXT_DIM, false);
            button(ctx, cx + cw - 92, y + 4, 84, 20, "Challenge", "challenge", name, BTN_OK, mx, my);
            y += rowH + 4;
            shown++;
            if (y > maxY) break;
        }
        if (shown == 0) {
            ctx.drawText(this.textRenderer, Text.literal("No other players online."), cx + 8, y + 6, TEXT_DIM, false);
        }
    }

    private void drawRooms(DrawContext ctx, int cx, int y, int cw, int mx, int my) {
        JsonObject lob = ClientState.lobby;
        if (!lob.has("rooms")) {
            ctx.drawText(this.textRenderer, Text.literal("Loading..."), cx + 8, y + 6, TEXT_DIM, false);
            return;
        }
        JsonArray arr = lob.getAsJsonArray("rooms");
        int rowH = 30;
        int shown = 0;
        int maxY = (this.height - H) / 2 + H - 60;
        for (JsonElement el : arr) {
            JsonObject r = el.getAsJsonObject();
            int id = getInt(r, "id");
            String you = getStr(r, "you");
            String status = getStr(r, "status");
            String title = "#" + id + "   " + getStr(r, "white") + "  vs  " + getStr(r, "black");
            String subst = status.equals("waiting") ? "Waiting for opponent" : "In progress";
            ctx.fill(cx, y, cx + cw, y + rowH, PANEL_ROW);
            ctx.drawText(this.textRenderer, Text.literal(title), cx + 8, y + 5, TEXT, false);
            ctx.drawText(this.textRenderer, Text.literal(subst), cx + 8, y + 16, TEXT_DIM, false);
            int bx = cx + cw - 92;
            if (status.equals("waiting")) {
                if (you.equals("white") || you.equals("black")) {
                    button(ctx, bx, y + 5, 84, 20, "Accept", "accept", String.valueOf(id), BTN_OK, mx, my);
                    button(ctx, bx - 90, y + 5, 84, 20, "Cancel", "cancel", String.valueOf(id), BTN_WARN, mx, my);
                } else {
                    button(ctx, bx, y + 5, 84, 20, "Spectate", "join", String.valueOf(id), BTN, mx, my);
                }
            } else {
                if (you.equals("white") || you.equals("black") || you.equals("spectator")) {
                    button(ctx, bx, y + 5, 84, 20, "Open", "open", String.valueOf(id), BTN_OK, mx, my);
                } else {
                    button(ctx, bx, y + 5, 84, 20, "Spectate", "join", String.valueOf(id), BTN, mx, my);
                }
            }
            y += rowH + 4;
            shown++;
            if (y > maxY) break;
        }
        if (shown == 0) {
            ctx.drawText(this.textRenderer, Text.literal("No open rooms. Challenge someone in Players."),
                    cx + 8, y + 6, TEXT_DIM, false);
        }
    }

    private void drawToast(DrawContext ctx, int left, int top, int w, int h) {
        if (ClientState.toast == null) return;
        if (System.currentTimeMillis() - ClientState.toastTime > 4000L) {
            ClientState.toast = null;
            return;
        }
        int tw = this.textRenderer.getWidth(ClientState.toast) + 16;
        int tx = left + (w - tw) / 2;
        int ty = top + h - 52;
        ctx.fill(tx, ty, tx + tw, ty + 16, 0xE0202030);
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(ClientState.toast), left + w / 2, ty + 4, ACCENT);
    }

    private void button(DrawContext ctx, int x, int y, int w, int h, String label, String action,
                        String data, int color, int mx, int my) {
        boolean hover = in(mx, my, x, y, x + w, y + h);
        ctx.fill(x, y, x + w, y + h, hover ? lighten(color) : color);
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(label), x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
        hits.add(new Hit(x, y, x + w, y + h, action, data));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubleClick) {
        double mx = click.x();
        double my = click.y();
        for (Hit h : hits) {
            if (h.contains(mx, my)) {
                onHit(h);
                return true;
            }
        }
        return super.mouseClicked(click, doubleClick);
    }

    private void onHit(Hit h) {
        switch (h.action) {
            case "tab" -> tab = Integer.parseInt(h.data);
            case "close" -> this.close();
            case "refresh" -> ClientState.requestLobby();
            case "challenge" -> {
                JsonObject o = new JsonObject();
                o.addProperty("action", "challenge");
                o.addProperty("opponent", h.data);
                ClientState.sendAction(o);
            }
            case "accept" -> roomAction("accept", h.data);
            case "cancel" -> roomAction("cancel", h.data);
            case "join" -> {
                roomAction("join", h.data);
                if (this.client != null) this.client.setScreen(new ChessGameScreen());
            }
            case "open" -> {
                roomAction("open", h.data);
                if (this.client != null) this.client.setScreen(new ChessGameScreen());
            }
            default -> { }
        }
    }

    private void roomAction(String action, String id) {
        JsonObject o = new JsonObject();
        o.addProperty("action", action);
        try {
            o.addProperty("room", Integer.parseInt(id));
        } catch (NumberFormatException e) {
            return;
        }
        ClientState.sendAction(o);
    }

    private static boolean in(double mx, double my, int x1, int y1, int x2, int y2) {
        return mx >= x1 && mx < x2 && my >= y1 && my < y2;
    }

    private static int lighten(int c) {
        int a = (c >>> 24) & 255;
        int r = Math.min(255, ((c >> 16) & 255) + 28);
        int g = Math.min(255, ((c >> 8) & 255) + 28);
        int b = Math.min(255, (c & 255) + 28);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static String getStr(JsonObject o, String k) {
        return o.has(k) ? o.get(k).getAsString() : "";
    }

    private static int getInt(JsonObject o, String k) {
        return o.has(k) ? o.get(k).getAsInt() : 0;
    }

    private static final class Hit {
        final int x1, y1, x2, y2;
        final String action, data;

        Hit(int x1, int y1, int x2, int y2, String action, String data) {
            this.x1 = x1;
            this.y1 = y1;
            this.x2 = x2;
            this.y2 = y2;
            this.action = action;
            this.data = data;
        }

        boolean contains(double mx, double my) {
            return mx >= x1 && mx < x2 && my >= y1 && my < y2;
        }
    }
}


