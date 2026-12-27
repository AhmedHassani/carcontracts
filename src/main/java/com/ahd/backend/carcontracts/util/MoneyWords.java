package com.ahd.backend.carcontracts.util;

import com.ahd.backend.carcontracts.company.enums.PaymentCompanyType;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Amounts written the way they appear on a contract: as digits with thousands separators and the
 * currency ("15,000,000 د.ع"), and spelled out in Arabic ("خمسة عشر مليون دينار عراقي فقط").
 *
 * Arabic numbers do not simply chain together, so this follows the usual rules:
 * 1 and 2 are said as "دينار واحد" / "ديناران" rather than counted, 3–10 take the plural
 * ("خمسة دنانير"), 11 upwards take the singular ("خمسة عشر ديناراً"), and the tens are read
 * after the units ("واحد وعشرون").
 */
public final class MoneyWords {

    private MoneyWords() {
    }

    private static final String[] ONES = {
            "", "واحد", "اثنان", "ثلاثة", "أربعة", "خمسة", "ستة", "سبعة", "ثمانية", "تسعة",
            "عشرة", "أحد عشر", "اثنا عشر", "ثلاثة عشر", "أربعة عشر", "خمسة عشر",
            "ستة عشر", "سبعة عشر", "ثمانية عشر", "تسعة عشر"
    };
    private static final String[] TENS = {
            "", "", "عشرون", "ثلاثون", "أربعون", "خمسون", "ستون", "سبعون", "ثمانون", "تسعون"
    };
    private static final String[] HUNDREDS = {
            "", "مائة", "مائتان", "ثلاثمائة", "أربعمائة", "خمسمائة",
            "ستمائة", "سبعمائة", "ثمانمائة", "تسعمائة"
    };

    /** The three forms each scale word takes: singular, dual, and the form used for 3–10. */
    private record Scale(String singular, String dual, String plural) {
    }

    private static final Scale[] SCALES = {
            null, // units
            new Scale("ألف", "ألفان", "آلاف"),
            new Scale("مليون", "مليونان", "ملايين"),
            new Scale("مليار", "ملياران", "مليارات"),
            new Scale("تريليون", "تريليونان", "تريليونات"),
    };

    private record Currency(String symbol, String singular, String dual, String plural, String counted) {
    }

    private static final Currency IQD =
            new Currency("د.ع", "دينار عراقي", "ديناران عراقيان", "دنانير عراقية", "ديناراً عراقياً");
    private static final Currency USD =
            new Currency("$", "دولار أمريكي", "دولاران أمريكيان", "دولارات أمريكية", "دولاراً أمريكياً");

    private static Currency currencyOf(PaymentCompanyType type) {
        return type == PaymentCompanyType.USD ? USD : IQD;
    }

    /** The symbol on its own: "د.ع" or "$". */
    public static String symbol(PaymentCompanyType type) {
        return currencyOf(type).symbol();
    }

    /**
     * Digits with thousands separators and the currency after them, e.g. "15,000,000 د.ع".
     * Returns an empty string when there is no amount.
     */
    public static String formatted(BigDecimal amount, PaymentCompanyType type) {
        if (amount == null) {
            return "";
        }
        DecimalFormat df = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.US));
        return df.format(amount) + " " + currencyOf(type).symbol();
    }

    /**
     * The amount spelled out, e.g. "خمسة عشر مليون دينار عراقي فقط".
     * Fractions are dropped: contracts here are written in whole units.
     */
    public static String inWords(BigDecimal amount, PaymentCompanyType type) {
        if (amount == null) {
            return "";
        }
        Currency currency = currencyOf(type);
        BigDecimal abs = amount.abs().setScale(0, RoundingMode.HALF_UP);
        long value = abs.longValueExact();

        String words;
        if (value == 0) {
            words = "صفر " + currency.plural();
        } else if (value == 1) {
            words = currency.singular() + " واحد";   // "دينار عراقي واحد", not "واحد دينار"
        } else if (value == 2) {
            words = currency.dual();                  // "ديناران عراقيان" already means two
        } else {
            words = spell(value) + " " + currencyName(value, currency);
        }

        String sign = amount.signum() < 0 ? "سالب " : "";
        return sign + words + " فقط";
    }

    /**
     * How the currency itself is said after a given count: 3–10 take the plural, 11–99 the
     * singular accusative, and a number ending in a round hundred/thousand/million takes the
     * plain singular ("خمسة عشر مليون دينار عراقي", not "ديناراً").
     */
    private static String currencyName(long value, Currency currency) {
        long lastTwo = value % 100;
        if (lastTwo == 0) return currency.singular();
        if (lastTwo == 1) return currency.singular();
        if (lastTwo == 2) return currency.dual();
        if (lastTwo <= 10) return currency.plural();
        return currency.counted();
    }

    /** The number itself in words. */
    private static String spell(long value) {
        if (value == 0) {
            return "صفر";
        }
        // split into groups of three digits: units, thousands, millions, ...
        java.util.List<String> parts = new java.util.ArrayList<>();
        int scaleIndex = 0;
        long rest = value;
        java.util.List<Integer> groups = new java.util.ArrayList<>();
        while (rest > 0) {
            groups.add((int) (rest % 1000));
            rest /= 1000;
        }
        for (int i = groups.size() - 1; i >= 0; i--) {
            int group = groups.get(i);
            scaleIndex = i;
            if (group == 0) {
                continue;
            }
            parts.add(scaleIndex == 0 ? underThousand(group) : withScale(group, SCALES[scaleIndex]));
        }
        return String.join(" و", parts);
    }

    /** A group of three digits together with its scale word (ألف / مليون / ...). */
    private static String withScale(int group, Scale scale) {
        if (group == 1) {
            return scale.singular();
        }
        if (group == 2) {
            return scale.dual();
        }
        if (group >= 3 && group <= 10) {
            return underThousand(group) + " " + scale.plural();
        }
        return underThousand(group) + " " + scale.singular();
    }

    /** A number from 1 to 999 in words. */
    private static String underThousand(int n) {
        java.util.List<String> parts = new java.util.ArrayList<>();
        int hundreds = n / 100;
        int rest = n % 100;
        if (hundreds > 0) {
            parts.add(HUNDREDS[hundreds]);
        }
        if (rest > 0) {
            if (rest < 20) {
                parts.add(ONES[rest]);
            } else {
                int unit = rest % 10;
                int ten = rest / 10;
                // Arabic says the unit before the ten: "واحد وعشرون"
                parts.add(unit > 0 ? ONES[unit] + " و" + TENS[ten] : TENS[ten]);
            }
        }
        return String.join(" و", parts);
    }
}
