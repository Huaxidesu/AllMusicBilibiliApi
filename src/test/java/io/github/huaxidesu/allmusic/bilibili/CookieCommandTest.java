package io.github.huaxidesu.allmusic.bilibili;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class CookieCommandTest {

    @Test
    public void setSubcommand() {
        CookieCommand command = CookieCommand.parse(new String[]{"set", "SESSDATA", "abc"});
        assertEquals(CookieCommand.Action.SET, command.action());
        assertEquals("SESSDATA", command.name());
        assertEquals("abc", command.value());
    }

    @Test
    public void removeSubcommand() {
        CookieCommand command = CookieCommand.parse(new String[]{"remove", "SESSDATA"});
        assertEquals(CookieCommand.Action.REMOVE, command.action());
        assertEquals("SESSDATA", command.name());
    }

    @Test
    public void clearSubcommand() {
        assertEquals(CookieCommand.Action.CLEAR,
                CookieCommand.parse(new String[]{"clear"}).action());
    }

    @Test
    public void statusSubcommand() {
        assertEquals(CookieCommand.Action.STATUS,
                CookieCommand.parse(new String[]{"status"}).action());
    }

    @Test
    public void importSubcommandJoinsRest() {
        CookieCommand command = CookieCommand.parse(
                new String[]{"import", "buvid3=x;", "SESSDATA=y"});
        assertEquals(CookieCommand.Action.IMPORT, command.action());
        assertEquals("buvid3=x; SESSDATA=y", command.value());
    }

    @Test
    public void emptyArgsRequestsHelp() {
        assertEquals(CookieCommand.Action.HELP, CookieCommand.parse(new String[]{}).action());
        assertEquals(CookieCommand.Action.HELP, CookieCommand.parse(null).action());
    }

    @Test
    public void unknownSubcommandRequestsHelp() {
        assertEquals(CookieCommand.Action.HELP,
                CookieCommand.parse(new String[]{"bogus"}).action());
    }

    @Test
    public void setWithoutValueIsRejected() {
        assertNull(CookieCommand.parse(new String[]{"set", "SESSDATA"}));
    }

    @Test
    public void removeWithoutNameIsRejected() {
        assertNull(CookieCommand.parse(new String[]{"remove"}));
    }

    @Test
    public void leadingCookieTokenIsSkipped() {
        // 宿主转发 /music api bilibili cookie set ... 时首参数为 cookie。
        CookieCommand command = CookieCommand.parse(
                new String[]{"cookie", "set", "SESSDATA", "abc"});
        assertEquals(CookieCommand.Action.SET, command.action());
        assertEquals("SESSDATA", command.name());
        assertEquals("abc", command.value());
    }

    @Test
    public void leadingRegisteredNameIsSkipped() {
        // /music bcookie set ... 经宿主转发后首参数为 bcookie。
        CookieCommand command = CookieCommand.parse(
                new String[]{"bcookie", "set", "SESSDATA", "abc"});
        assertEquals(CookieCommand.Action.SET, command.action());
        assertEquals("SESSDATA", command.name());
    }

    @Test
    public void onlyCookieTokenRequestsHelp() {
        assertEquals(CookieCommand.Action.HELP,
                CookieCommand.parse(new String[]{"cookie"}).action());
    }

    @Test
    public void subcommandIsCaseInsensitive() {
        assertEquals(CookieCommand.Action.STATUS,
                CookieCommand.parse(new String[]{"STATUS"}).action());
    }
}