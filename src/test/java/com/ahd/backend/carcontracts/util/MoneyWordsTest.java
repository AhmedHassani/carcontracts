package com.ahd.backend.carcontracts.util;

import com.ahd.backend.carcontracts.company.enums.PaymentCompanyType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class MoneyWordsTest {

    private static BigDecimal amount(String v) {
        return new BigDecimal(v);
    }

    @Test
    void formatsWithSeparatorsAndSymbol() {
        assertEquals("15,000,000 د.ع", MoneyWords.formatted(amount("15000000"), PaymentCompanyType.IQD));
        assertEquals("15,000 $", MoneyWords.formatted(amount("15000"), PaymentCompanyType.USD));
        assertEquals("0 د.ع", MoneyWords.formatted(BigDecimal.ZERO, PaymentCompanyType.IQD));
        assertEquals("1,250,500 د.ع", MoneyWords.formatted(amount("1250500"), PaymentCompanyType.IQD));
        assertEquals("", MoneyWords.formatted(null, PaymentCompanyType.IQD));
    }

    @Test
    void spellsTheExampleFromTheRequest() {
        assertEquals("خمسة عشر مليون دينار عراقي فقط",
                MoneyWords.inWords(amount("15000000"), PaymentCompanyType.IQD));
        assertEquals("خمسة عشر ألف دولار أمريكي فقط",
                MoneyWords.inWords(amount("15000"), PaymentCompanyType.USD));
    }

    @Test
    void usesTheRightCurrencyFormForSmallCounts() {
        assertEquals("دينار عراقي واحد فقط", MoneyWords.inWords(amount("1"), PaymentCompanyType.IQD));
        assertEquals("ديناران عراقيان فقط", MoneyWords.inWords(amount("2"), PaymentCompanyType.IQD));
        assertEquals("خمسة دنانير عراقية فقط", MoneyWords.inWords(amount("5"), PaymentCompanyType.IQD));
        assertEquals("خمسة عشر ديناراً عراقياً فقط", MoneyWords.inWords(amount("15"), PaymentCompanyType.IQD));
    }

    @Test
    void spellsTensWithTheUnitFirst() {
        assertEquals("واحد وعشرون ديناراً عراقياً فقط",
                MoneyWords.inWords(amount("21"), PaymentCompanyType.IQD));
        assertEquals("مائة وخمسة وثلاثون ديناراً عراقياً فقط",
                MoneyWords.inWords(amount("135"), PaymentCompanyType.IQD));
    }

    @Test
    void spellsThousandsAndMillions() {
        assertEquals("ألف دينار عراقي فقط", MoneyWords.inWords(amount("1000"), PaymentCompanyType.IQD));
        assertEquals("ألفان دينار عراقي فقط", MoneyWords.inWords(amount("2000"), PaymentCompanyType.IQD));
        assertEquals("ثلاثة آلاف دينار عراقي فقط", MoneyWords.inWords(amount("3000"), PaymentCompanyType.IQD));
        assertEquals("مليون دينار عراقي فقط", MoneyWords.inWords(amount("1000000"), PaymentCompanyType.IQD));
        assertEquals("خمسة وعشرون مليون دينار عراقي فقط",
                MoneyWords.inWords(amount("25000000"), PaymentCompanyType.IQD));
    }

    @Test
    void joinsGroupsWithWaw() {
        assertEquals("مليون وخمسمائة ألف دينار عراقي فقط",
                MoneyWords.inWords(amount("1500000"), PaymentCompanyType.IQD));
        assertEquals("ثلاثة عشر مليون وسبعمائة وخمسون ألف دينار عراقي فقط",
                MoneyWords.inWords(amount("13750000"), PaymentCompanyType.IQD));
    }

    @Test
    void handlesZeroRoundingAndNull() {
        assertEquals("صفر دنانير عراقية فقط", MoneyWords.inWords(BigDecimal.ZERO, PaymentCompanyType.IQD));
        // contracts are written in whole units, so fractions are rounded away
        assertEquals("خمسة دنانير عراقية فقط",
                MoneyWords.inWords(new BigDecimal("4.6"), PaymentCompanyType.IQD));
        assertEquals("", MoneyWords.inWords(null, PaymentCompanyType.IQD));
    }
}
