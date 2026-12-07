package com.chessmod.client;

import com.chessmod.game.ChessBoard;
import com.google.gson.JsonObject;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Click;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class ChessGameScreen extends Screen {
    private static final int CHAT_W = 236;
    private static final int GAP = 12;

    private static final int TEXT = 0xFFE8E8F0;
    private static final int TEXT_DIM = 0xFF9a9ab0;
    private static final int ACCENT = 0xFF6ee7ff;
    private static final int BTN = 0xFF2a4a6a;
    private static final int BTN_OK = 0xFF2e6e3e;
    private static final int BTN_WARN = 0xFF7a3a3a;

    private final List<Hit> hits = new ArrayList<>();

    private int sq = 36;
    private int bLeft, bTop;

    // derived from ClientState each frame
    private ChessBoard board;
    private String fen = "";
    private String role = "none";
    private String status = "waiting";
    private String result = "ongoing";
    private String turn = "w";
    private String whiteName = "";
    private String blackName = "";
    private boolean flip = false;

    private int selFile = -1;
    private int selRank = -1;

    private boolean chatFocused = false;
    private final StringBuilder chatBuf = new StringBuilder();

    public ChessGameScreen() {
        super(Text.literal("Chess Game"));
    }

    @Override
    public void init() {
        super.init();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private void updateDerived() {
        JsonObject g = ClientState.game;
        role = g.has("you") ? g.get("you").getAsString() : "none";
        status = g.has("status") ? g.get("status").getAsString() : "waiting";
        result = g.has("result") ? g.get("result").getAsString() : "ongoing";
        turn = g.has("turn") ? g.get("turn").getAsString() : "w";
        whiteName = g.has("white") ? g.get("white").getAsString() : "White";
        blackName = g.has("black") ? g.get("black").getAsString() : "Black";
        String f = g.has("board") ? g.get("board").getAsString() : "";
        if (f.isEmpty()) {
            board = null;
            fen = "";
        } else if (!f.equals(fen)) {
            fen = f;
            board = ChessBoard.fromFen(f);
        }
        flip = role.equals("black");
    }

    private boolean canMove() {
        boolean active = status.equals("active");
        boolean participant = role.equals("white") || role.equals("black");
        boolean myTurn = (role.equals("white") && turn.equals("w")) || (role.equals("black") && turn.equals("b"));
        return active && participant && myTurn;
    }

    private boolean canChat() {
        return role.equals("white") || role.equals("black");
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        this.renderBackground(ctx, mouseX, mouseY, delta);
        hits.clear();
        updateDerived();

        sq = Math.min(38, (this.height - 56) / 8);
        if (sq < 18) sq = 18;
        int boardSize = 8 * sq;
        int totalW = boardSize + GAP + CHAT_W;
        int left = (this.width - totalW) / 2;
        int top = (this.height - boardSize) / 2;
        bLeft = left;
        bTop = top;

        drawBoard(ctx);
        drawChat(ctx, left + boardSize + GAP, top, CHAT_W, boardSize, mouseX, mouseY);
        drawToast(ctx, left, top, totalW, boardSize);
    }

    private void drawBoard(DrawContext ctx) {
        int size = sq * 8;
        for (int j = 0; j < 8; j++) {
            for (int i = 0; i < 8; i++) {
                int x = bLeft + i * sq;
                int y = bTop + j * sq;
                boolean light = ((i + j) & 1) == 0;
                ctx.fill(x, y, x + sq, y + sq, light ? 0xFFEEDDB8 : 0xFFB58863);
                int[] fr = cellToSquare(i, j);
                int file = fr[0], rank = fr[1];
                if (selFile == file && selRank == rank) {
                    ctx.fill(x, y, x + sq, y + sq, 0x66FFD54A);
                }
                if (board != null) {
                    char pc = board.pieceAt(file, rank);
                    if (pc != 0) {
                        String letter = String.valueOf(Character.toUpperCase(pc));
                        int color = Character.isUpperCase(pc) ? 0xFFFFFFFF : 0xFF101010;
                        int tw = this.textRenderer.getWidth(letter);
                        ctx.drawText(this.textRenderer, Text.literal(letter), x + (sq - tw) / 2, y + (sq - 8) / 2, color, true);
                    }
                }
            }
        }
        // border
        ctx.fill(bLeft - 1, bTop - 1, bLeft + size + 1, bTop, 0xFF5a5a7a);
        ctx.fill(bLeft - 1, bTop + size, bLeft + size + 1, bTop + size + 1, 0xFF5a5a7a);
        ctx.fill(bLeft - 1, bTop, bLeft, bTop + size, 0xFF5a5a7a);
        ctx.fill(bLeft + size, bTop, bLeft + size + 1, bTop + size, 0xFF5a5a7a);
    }

    private int[] cellToSquare(int col, int row) {
        if (!flip) {
            return new int[]{col, 7 - row};
        }
        return new int[]{7 - col, row};
    }

    private void drawChat(DrawContext ctx, int left, int top, int w, int h, int mx, int my) {
        ctx.fill(left, top, left + w, top + h, 0xFF141420);
        ctx.fill(left, top, left + w, top + 1, 0xFF5a5a7a);

        ctx.drawText(this.textRenderer, Text.literal(fit(whiteName + " vs " + blackName, w - 12)), left + 6, top + 6, TEXT, false);
        String sub;
        if (status.equals("finished")) {
            sub = "Finished - " + resultLabel(result);
        } else if (status.equals("waiting")) {
            sub = "Waiting for opponent...";
        } else {
            sub = "Turn: " + (turn.equals("w") ? whiteName : blackName);
        }
        ctx.drawText(this.textRenderer, Text.literal(fit(sub, w - 12)), left + 6, top + 18, ACCENT, false);
        ctx.drawText(this.textRenderer, Text.literal("You: " + roleLabel(role)), left + 6, top + 30, TEXT_DIM, false);

        int msgTop = top + 44;
        int inputH = canChat() ? 18 : 14;
        int btnH = 18;
        int inputY = top + h - inputH - btnH - 6;
        int lineH = 10;
        int maxLines = Math.max(1, (inputY - 4 - msgTop) / lineH);

        List<String[]> msgs = ClientState.chat;
        int start = Math.max(0, msgs.size() - maxLines);
        int y = msgTop;
        for (int k = start; k < msgs.size(); k++) {
            String[] m = msgs.get(k);
            String line;
            int col;
            if ("system".equals(m[0])) {
                line = "* " + m[1];
                col = ACCENT;
            } else {
                line = m[0] + ": " + m[1];
                col = TEXT;
            }
            ctx.drawText(this.textRenderer, Text.literal(fit(line, w - 12)), left + 6, y, col, false);
            y += lineH;
        }

        if (canChat()) {
            ctx.fill(left + 6, inputY, left + w - 6, inputY + inputH, chatFocused ? 0xFF20304a : 0xFF202028);
            String shown = chatFocused ? (chatBuf.toString() + (blink() ? "_" : "")) : "Press T to chat";
            int c = chatFocused ? TEXT : TEXT_DIM;
            ctx.drawText(this.textRenderer, Text.literal(fit(shown, w - 20)), left + 10, inputY + 5, c, false);
            hits.add(new Hit(left + 6, inputY, left + w - 6, inputY + inputH, "focus", ""));
        } else {
            ctx.drawText(this.textRenderer, Text.literal("Spectators: view only"), left + 6, inputY + 3, TEXT_DIM, false);
        }

        int by = top + h - btnH - 2;
        int bw = (w - 18) / 2;
        button(ctx, left + 6, by, bw, btnH, "Menu", "menu", "", BTN, mx, my);
        if ((role.equals("white") || role.equals("black")) && status.equals("active")) {
            button(ctx, left + 12 + bw, by, bw, btnH, "Resign", "resign", "", BTN_WARN, mx, my);
        } else if (role.equals("spectator")) {
            button(ctx, left + 12 + bw, by, bw, btnH, "Leave", "leave", "", BTN_WARN, mx, my);
        } else {
            button(ctx, left + 12 + bw, by, bw, btnH, "Refresh", "refresh", "", BTN, mx, my);
        }
    }

    private String roleLabel(String r) {
        return switch (r) {
            case "white" -> "White";
            case "black" -> "Black";
            case "spectator" -> "Spectator";
            default -> "None";
        };
    }

    private String resultLabel(String r) {
        return switch (r) {
            case "white_win" -> "White wins";
            case "black_win" -> "Black wins";
            case "draw" -> "Draw";
            default -> "Ongoing";
        };
    }

    private boolean blink() {
        return (System.currentTimeMillis() / 500L) % 2L == 0L;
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
        if (board != null && canMove()) {
            int size = sq * 8;
            if (mx >= bLeft && mx < bLeft + size && my >= bTop && my < bTop + size) {
                int col = (int) ((mx - bLeft) / sq);
                int row = (int) ((my - bTop) / sq);
                onBoardClick(col, row);
                return true;
            }
        }
        return super.mouseClicked(click, doubleClick);
    }

    private void onBoardClick(int col, int row) {
        if (board == null) return;
        int[] fr = cellToSquare(col, row);
        int file = fr[0], rank = fr[1];
        char pc = board.pieceAt(file, rank);
        boolean own = pc != 0 && (Character.isUpperCase(pc) == role.equals("white"));
        if (selFile < 0) {
            if (own) { selFile = file; selRank = rank; }
            return;
        }
        if (own && !(file == selFile && rank == selRank)) {
            selFile = file;
            selRank = rank;
            return;
        }
        String from = alg(selFile, selRank);
        String to = alg(file, rank);
        ChessBoard probe = ChessBoard.fromFen(fen);
        if (probe.tryMove(from, to, "q")) {
            JsonObject o = new JsonObject();
            o.addProperty("action", "move");
            o.addProperty("room", ClientState.currentRoom());
            o.addProperty("from", from);
            o.addProperty("to", to);
            o.addProperty("promo", "q");
            ClientState.sendAction(o);
        }
        selFile = -1;
        selRank = -1;
    }

    private void onHit(Hit h) {
        switch (h.action) {
            case "menu" -> {
                if (this.client != null) this.client.setScreen(new ChessMainScreen());
            }
            case "resign" -> {
                JsonObject o = new JsonObject();
                o.addProperty("action", "resign");
                o.addProperty("room", ClientState.currentRoom());
                ClientState.sendAction(o);
            }
            case "leave" -> {
                ClientState.leaveGame(ClientState.currentRoom());
                if (this.client != null) this.client.setScreen(new ChessMainScreen());
            }
            case "refresh" -> {
                JsonObject o = new JsonObject();
                o.addProperty("action", "open");
                o.addProperty("room", ClientState.currentRoom());
                ClientState.sendAction(o);
            }
            case "focus" -> chatFocused = true;
            default -> { }
        }
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int keyCode = input.key();
        if (chatFocused) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                sendChat();
                chatFocused = false;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                chatFocused = false;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                if (chatBuf.length() > 0) chatBuf.deleteCharAt(chatBuf.length() - 1);
                return true;
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_T && canChat()) {
            chatFocused = true;
            chatBuf.setLength(0);
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        if (chatFocused) {
            if (input.isValidChar() && chatBuf.length() < 200) chatBuf.append(input.asString());
            return true;
        }
        return super.charTyped(input);
    }

    private void sendChat() {
        String t = chatBuf.toString().trim();
        if (!t.isEmpty() && canChat()) {
            JsonObject o = new JsonObject();
            o.addProperty("action", "chat");
            o.addProperty("room", ClientState.currentRoom());
            o.addProperty("text", t);
            ClientState.sendAction(o);
        }
        chatBuf.setLength(0);
    }

    private void button(DrawContext ctx, int x, int y, int w, int h, String label, String action,
                        String data, int color, int mx, int my) {
        boolean hover = in(mx, my, x, y, x + w, y + h);
        ctx.fill(x, y, x + w, y + h, hover ? lighten(color) : color);
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(label), x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
        hits.add(new Hit(x, y, x + w, y + h, action, data));
    }

    private void drawToast(DrawContext ctx, int left, int top, int w, int h) {
        if (ClientState.toast == null) return;
        if (System.currentTimeMillis() - ClientState.toastTime > 4000L) {
            ClientState.toast = null;
            return;
        }
        int tw = this.textRenderer.getWidth(ClientState.toast) + 16;
        int tx = left + (w - tw) / 2;
        if (tx < 4) tx = 4;
        int ty = top + h + 6;
        if (ty + 16 > this.height) ty = this.height - 20;
        ctx.fill(tx, ty, tx + tw, ty + 16, 0xE0202030);
        ctx.drawCenteredTextWithShadow(this.textRenderer, Text.literal(ClientState.toast), left + w / 2, ty + 4, ACCENT);
    }

    private String fit(String s, int maxW) {
        if (s == null) return "";
        if (this.textRenderer.getWidth(s) <= maxW) return s;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (this.textRenderer.getWidth(sb.toString() + ch) > maxW - 8) break;
            sb.append(ch);
        }
        return sb.append("..").toString();
    }

    private static String alg(int file, int rank) {
        return "" + (char) ('a' + file) + (char) ('1' + rank);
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




