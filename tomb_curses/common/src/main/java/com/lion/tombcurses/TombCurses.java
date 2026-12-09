package com.lion.tombcurses;

import com.lion.tombcurses.config.TombCursesConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TombCurses {
    public static final String MOD_ID = "tomb_curses";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private TombCurses() {}

    public static void init() {
        TombCursesConfig.load();
    }
}
