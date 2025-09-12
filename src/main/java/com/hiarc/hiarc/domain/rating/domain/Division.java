package com.hiarc.hiarc.domain.rating.domain;

public enum Division {
    DIV_1,
    DIV_2,
    DIV_3;

    public static Division getDivision(Integer division) {
        return switch (division) {
            case 1 -> DIV_1;
            case 2 -> DIV_2;
            case 3 -> DIV_3;
            default -> null;
        };
    }
}
