package com.mangovanilla.tablegames.uno;

/** Lobby settings of one UNO table. Pure data, no Bukkit code. */
public final class UnoSettings {

    public static final int MIN_TURN_SECONDS = 10;
    public static final int MAX_TURN_SECONDS = 120;
    public static final int DEFAULT_TURN_SECONDS = 30;

    public enum BotDifficulty {
        EASY("Easy"),
        NORMAL("Normal"),
        HARD("Hard");

        private final String label;

        BotDifficulty(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public BotDifficulty lower() {
            return ordinal() == 0 ? this : values()[ordinal() - 1];
        }

        public BotDifficulty higher() {
            return ordinal() == values().length - 1 ? this : values()[ordinal() + 1];
        }
    }

    private boolean stacking = false;
    private boolean drawUntilPlayable = false;
    private boolean sevenZero = false;
    private int botCount = 0;
    private BotDifficulty difficulty = BotDifficulty.NORMAL;
    private int turnSeconds = DEFAULT_TURN_SECONDS;

    public boolean isStacking() {
        return stacking;
    }

    public void setStacking(boolean stacking) {
        this.stacking = stacking;
    }

    public boolean isDrawUntilPlayable() {
        return drawUntilPlayable;
    }

    public void setDrawUntilPlayable(boolean drawUntilPlayable) {
        this.drawUntilPlayable = drawUntilPlayable;
    }

    public boolean isSevenZero() {
        return sevenZero;
    }

    public void setSevenZero(boolean sevenZero) {
        this.sevenZero = sevenZero;
    }

    public int getBotCount() {
        return botCount;
    }

    public void setBotCount(int botCount) {
        this.botCount = Math.max(0, botCount);
    }

    public BotDifficulty getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(BotDifficulty difficulty) {
        this.difficulty = difficulty;
    }

    public int getTurnSeconds() {
        return turnSeconds;
    }

    public void setTurnSeconds(int seconds) {
        this.turnSeconds = Math.max(MIN_TURN_SECONDS, Math.min(MAX_TURN_SECONDS, seconds));
    }

    public void reset() {
        stacking = false;
        drawUntilPlayable = false;
        sevenZero = false;
        botCount = 0;
        difficulty = BotDifficulty.NORMAL;
        turnSeconds = DEFAULT_TURN_SECONDS;
    }
}