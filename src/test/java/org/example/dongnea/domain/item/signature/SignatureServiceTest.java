package org.example.dongnea.domain.item.signature;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SignatureServiceTest {
    @Test
    void 첫_A만_두번이고_이후에는_세번씩_순환한다() {
        String expected = "AABBBCCCDDDEEE" + "AAABBBCCCDDDEEE".repeat(2);
        for (int visit = 1; visit <= expected.length(); visit++) {
            assertEquals(expected.charAt(visit - 1), "ABCDE".charAt(SignatureService.slot(visit) - 1),
                    visit + "회차");
        }
    }
}
