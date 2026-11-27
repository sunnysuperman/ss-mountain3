package com.sunnysuperman.mountain.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.sunnysuperman.mountain.validation.validator.MobileNumberUtils;

class MobileNumberUtilsTest {
    private static final String SAMPLE_SUBSCRIBER_NUMBER = "0".repeat(4) + "5678";
    private static final String SAMPLE_CN_NUMBER = "138" + SAMPLE_SUBSCRIBER_NUMBER;

    @Test
    void validatesMainlandNumbersWithoutAcceptingACommaAsADigit() {
        assertTrue(MobileNumberUtils.isValidChinaPhoneNumber(SAMPLE_CN_NUMBER));
        assertTrue(MobileNumberUtils.isValidChinaPhoneNumber("199" + SAMPLE_SUBSCRIBER_NUMBER));
        assertFalse(MobileNumberUtils.isValidChinaPhoneNumber("1,8" + SAMPLE_SUBSCRIBER_NUMBER));
        assertFalse(MobileNumberUtils.isValidChinaPhoneNumber("128" + SAMPLE_SUBSCRIBER_NUMBER));
        assertFalse(MobileNumberUtils.isValidChinaPhoneNumber(null));
        assertFalse(MobileNumberUtils.isValidChinaPhoneNumber("138"));
    }

    @Test
    void formatsCountryCodesAndMasksNumbers() {
        String withCountryCode = "86-" + SAMPLE_CN_NUMBER;
        assertEquals("+86" + SAMPLE_CN_NUMBER, MobileNumberUtils.formatE164(SAMPLE_CN_NUMBER));
        assertEquals(SAMPLE_CN_NUMBER, MobileNumberUtils.format(withCountryCode));
        assertEquals(withCountryCode, MobileNumberUtils.format(SAMPLE_CN_NUMBER, false));
        assertEquals("1-2125550100", MobileNumberUtils.format("1-2125550100"));
        assertEquals("86-138****5678", MobileNumberUtils.mask(withCountryCode));
        assertNull(MobileNumberUtils.formatE164("bad-number"));
        assertNull(MobileNumberUtils.getNumberComponents(""));
        assertNull(MobileNumberUtils.getNumberComponents(null));
    }
}
