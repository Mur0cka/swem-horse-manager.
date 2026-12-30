package ru.swemhm.core;

import java.util.LinkedHashMap;
import java.util.Map;

/** Идентификаторы пород совпадают с id сущностей и папками окрасов SWEM Addendum 1.1. */
public final class Breeds {
    public static final Map<String, String> NAMES = new LinkedHashMap<>();
    static {
        NAMES.put("american_quarter_horse", "Американская четвертьмильная");
        NAMES.put("arabian", "Арабская");
        NAMES.put("breton", "Бретонская");
        NAMES.put("donkey", "Осёл");
        NAMES.put("fjord", "Фьордская");
        NAMES.put("friesian", "Фризская");
        NAMES.put("irish_draught", "Ирландская упряжная");
        NAMES.put("kladruber", "Кладрубская");
        NAMES.put("knabstrupper", "Кнабструпская");
        NAMES.put("marwari", "Марвари");
        NAMES.put("mule", "Мул");
        NAMES.put("mustang", "Мустанг");
        NAMES.put("pegasus", "Пегас");
        NAMES.put("shire", "Шайр");
        NAMES.put("thoroughbred", "Чистокровная верховая");
        NAMES.put("turkoman", "Туркоманская");
        NAMES.put("warmblood", "Теплокровная");
    }
    private Breeds() {}
}
