package uz.unnarsx.cherrygram.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class ClientBadgesTest {
    @Test
    public void normalizeBotApiChannelsAndPreserveUserIds() {
        long[] ids = ClientBadges.parse("\uFEFF [8000000001, -1001234567890 ;\r\n-998 # channel\n42]");
        assertArrayEquals(new long[] {-1_234_567_890L, -998, 42, 8_000_000_001L}, ids);
    }

    @Test
    public void rejectMalformedServerResponsesInsteadOfPartiallyReplacingTheCache() {
        for (String invalid : new String[] {
                "<html>503</html>", "1\nerror", "0", "1-9", "9223372036854775808",
                "-1000000000000", "1000000000000", "-2000000000000", "[1 2", ",,"
        }) {
            assertNull(invalid, ClientBadges.parse(invalid));
        }
    }

    @Test
    public void allowAnIntentionallyEmptyList() {
        assertArrayEquals(new long[0], ClientBadges.parse("[]"));
        assertArrayEquals(new long[0], ClientBadges.parse("# No badges\n"));
    }
}
