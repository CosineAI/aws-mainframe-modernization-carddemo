package com.carddemo.util;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

public class ZonedDecimalTest {
    @Test
    void parsePositiveOverpunch() {
        assertEquals(new BigDecimal("194.00"), ZonedDecimal.parse("00000001940{", 2));
        assertEquals(new BigDecimal("0.00"), ZonedDecimal.parse("00000000000{", 2));
        assertEquals(new BigDecimal("1.23"), ZonedDecimal.parse("00000000012C", 2)); // 'C' => +3
    }

    @Test
    void parseNegativeOverpunch() {
        assertEquals(new BigDecimal("-91.90"), ZonedDecimal.parse("00000000919}", 2));
        assertEquals(new BigDecimal("-0.00"), ZonedDecimal.parse("00000000000}", 2));
        assertEquals(new BigDecimal("-12.34"), ZonedDecimal.parse("00000000123M", 2)); // 'M' => -4
    }
}
