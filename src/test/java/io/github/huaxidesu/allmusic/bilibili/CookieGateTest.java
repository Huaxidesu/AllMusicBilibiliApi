package io.github.huaxidesu.allmusic.bilibili;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class CookieGateTest {

    @Test
    public void adminListAllowsNamedPlayer() {
        assertTrue(CookieGate.allowed("Huaxidesu",
                new HashSet<String>(Arrays.asList("Huaxidesu", "other")), true, false));
    }

    @Test
    public void adminListIsCaseInsensitive() {
        assertTrue(CookieGate.allowed("huaxidesu",
                new HashSet<String>(Collections.singletonList("Huaxidesu")), true, false));
    }

    @Test
    public void consoleIsAlwaysAllowed() {
        assertTrue(CookieGate.allowed(null, Collections.<String>emptySet(), false, true));
    }

    @Test
    public void opPermissionAllows() {
        assertTrue(CookieGate.allowed("someone",
                Collections.<String>emptySet(), true, false));
    }

    @Test
    public void ordinaryPlayerDenied() {
        assertFalse(CookieGate.allowed("someone",
                Collections.<String>emptySet(), false, false));
    }

    @Test
    public void missingNameDenied() {
        assertFalse(CookieGate.allowed(null,
                Collections.<String>emptySet(), false, false));
    }
}
