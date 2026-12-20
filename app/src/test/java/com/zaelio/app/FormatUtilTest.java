package com.zaelio.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import org.junit.Test;

public class FormatUtilTest {
    @Test
    public void formatMsUsesHoursMinutesSeconds() {
        assertEquals("01:02:03", FormatUtil.formatMs(3_723_000));
    }

    @Test
    public void numericParsingAcceptsDecimalCommaOrPointButNeverInvalidFallbacks() {
        assertEquals(42L, FormatUtil.toLong("42"));
        assertEquals(0L, FormatUtil.toLong("nope"));
        for (String value : new String[]{"2,5", "2.5", " 2.5 ", "2.5e0"}) {
            assertEquals(2.5, FormatUtil.parseDouble(value), 0);
        }
        for (String value : new String[]{"nope", "NaN", "Infinity", "1e999", "2,5.0", "2,5,0"}) {
            assertThrows(IllegalArgumentException.class, () -> FormatUtil.parseDouble(value));
        }
        assertNull(FormatUtil.parseValue("", "float"));
        assertNull(FormatUtil.parseValue(" ", "int"));
        assertNull(FormatUtil.parseValue("", "string"));
        assertEquals(" ", FormatUtil.parseValue(" ", "string"));
        assertEquals(-2.5, (Double) FormatUtil.parseValue("-2,5", "float"), 0);
        assertEquals(Long.MIN_VALUE, FormatUtil.parseValue(String.valueOf(Long.MIN_VALUE), "int"));
        assertThrows(IllegalArgumentException.class, () -> FormatUtil.parseValue("9223372036854775808", "int"));
        assertThrows(IllegalArgumentException.class, () -> FormatUtil.parseValue("2.5", "int"));
        assertThrows(IllegalArgumentException.class, () -> FormatUtil.parseValue("-1", "duration"));
    }

    @Test
    public void adjustmentsPreserveLongPrecisionAndRejectOverflow() {
        assertEquals("3.000", FormatUtil.adjustNumber("2,5", "float", .5, true, 3));
        assertEquals("-3.0", FormatUtil.adjustNumber("-2,5", "float", .5, false, 1));
        assertEquals("9007199254740994", FormatUtil.adjustNumber("9007199254740993", "int", 1, true, 1));
        assertEquals("9223372036854775806", FormatUtil.adjustNumber(String.valueOf(Long.MAX_VALUE), "int", 1, false, 1));
        assertEquals("1", FormatUtil.adjustNumber("", "int", 1, true, 1));
        assertThrows(ArithmeticException.class, () -> FormatUtil.adjustNumber(String.valueOf(Long.MAX_VALUE), "int", 1, true, 1));
        assertThrows(ArithmeticException.class, () -> FormatUtil.adjustNumber(String.valueOf(Long.MIN_VALUE), "int", 1, false, 1));
        assertThrows(IllegalArgumentException.class, () -> FormatUtil.adjustNumber("broken", "float", 1, true, 1));
        assertThrows(IllegalArgumentException.class, () -> FormatUtil.adjustNumber("1e308", "float", 1e308, true, 1));
    }
}
