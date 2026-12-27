package zaia.season;

import java.time.LocalDate;

enum Season {
    NONE, WINTER, SUMMER, RAINY, AUTUMN;

    /** season of the real calendar date of this computer (or forced by config) */
    static Season now() {
        if (Cfg.FORCE != NONE) return Cfg.FORCE;
        return Cfg.of(LocalDate.now().getMonthValue());
    }
}
