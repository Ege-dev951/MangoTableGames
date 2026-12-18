package com.mangovanilla.tablegames.table;

public enum TableType {
    UNO("UNO TABLE", 4),
    CHESS("CHESS TABLE", 2);

    private final String title;
    private final int seats;

    TableType(String title, int seats) {
        this.title = title;
        this.seats = seats;
    }

    public String getTitle() {
        return title;
    }

    public int getSeats() {
        return seats;
    }
}