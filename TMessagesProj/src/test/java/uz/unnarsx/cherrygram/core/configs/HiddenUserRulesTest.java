package uz.unnarsx.cherrygram.core.configs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static uz.unnarsx.cherrygram.chats.filters.HiddenUsers.HIDDEN;
import static uz.unnarsx.cherrygram.chats.filters.HiddenUsers.SPOILER;
import static uz.unnarsx.cherrygram.chats.filters.HiddenUsers.VISIBLE;

import org.junit.Test;

public class HiddenUserRulesTest {
    @Test
    public void fullHidingWinsEvenWhenBothListsContainTheSameId() {
        HiddenUserRules rules = new HiddenUserRules("9, 8000000001", "8000000001; 42");
        assertTrue(rules.getHasAny());
        assertTrue(rules.getHasFull());
        assertEquals(HIDDEN, rules.mode(8_000_000_001L));
        assertEquals(HIDDEN, rules.mode(42));
        assertEquals(SPOILER, rules.mode(9));
        assertEquals(VISIBLE, rules.mode(10));
    }

    @Test
    public void ignoreInvalidIdsWithoutMaskingChannelsOrUnrelatedUsers() {
        HiddenUserRules rules = new HiddenUserRules("8;9, 10\n11\t12", "0 -9 text 9223372036854775808");
        assertFalse(rules.getHasFull());
        for (long id = 8; id <= 12; id++) assertEquals(SPOILER, rules.mode(id));
        assertEquals(VISIBLE, rules.mode(-9));
        assertEquals(VISIBLE, rules.mode(0));
        assertEquals(VISIBLE, rules.mode(89));
    }

    @Test
    public void switchingAndRemovingRulesKeepsOtherIdsAndPreviousSnapshotIntact() {
        String partial = "7, 9; 7";
        String full = "8";
        HiddenUserRules before = new HiddenUserRules(partial, full);
        partial = HiddenUserRules.Companion.updated(partial, 7, false);
        full = HiddenUserRules.Companion.updated(full, 7, true);
        HiddenUserRules after = new HiddenUserRules(partial, full);
        assertEquals(SPOILER, before.mode(7));
        assertEquals(HIDDEN, after.mode(7));
        assertEquals(HIDDEN, after.mode(8));
        assertEquals(SPOILER, after.mode(9));
        full = HiddenUserRules.Companion.updated(full, 7, false);
        assertEquals(VISIBLE, new HiddenUserRules(partial, full).mode(7));
    }

    @Test
    public void disabledListsDoNotTriggerFiltering() {
        HiddenUserRules rules = new HiddenUserRules("", "  ");
        assertFalse(rules.getHasAny());
        assertFalse(rules.getHasFull());
        assertEquals(VISIBLE, rules.mode(1));
    }
}
