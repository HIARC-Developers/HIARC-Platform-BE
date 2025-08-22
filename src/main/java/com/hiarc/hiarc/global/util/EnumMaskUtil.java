package com.hiarc.hiarc.global.util;

import java.util.List;

public class EnumMaskUtil {
    public static <E extends Enum<E>> int createMask(List<E> selected, E[] allValues) {
        int mask = 0;
        for (E value : selected) {
            for (int i = 0; i < allValues.length; i++) {
                if (allValues[i] == value) {
                    mask |= (1 << i);
                    break;
                }
            }
        }
        return mask;
    }
}
