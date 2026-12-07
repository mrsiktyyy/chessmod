package com.chessmod.server;

/** Persistent per-player chess statistics. */
public class PlayerProfile {
    public String name = "";
    public int wins = 0;
    public int losses = 0;
    public int draws = 0;
    public int games = 0;
    public int rating = 1200;

    public void recordWin() { wins++; games++; }
    public void recordLoss() { losses++; games++; }
    public void recordDraw() { draws++; games++; }

    public int winRatePercent() {
        return games == 0 ? 0 : (int) Math.round(100.0 * wins / games);
    }
}
