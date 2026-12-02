package io.github.huaxidesu.allmusic.bilibili;

import java.util.Locale;

/**
 * 解析 B 站 Cookie 管理子命令。
 * <p>
 * 与宿主 {@code /music api <apiname> ...} 的转发方式对应：这里只处理
 * {@code <apiname>} 之后的参数。
 */
public final class CookieCommand {

    /**
     * 命令动作。
     */
    public enum Action {
        SET,
        REMOVE,
        CLEAR,
        STATUS,
        IMPORT,
        HELP
    }

    private final Action action;
    private final String name;
    private final String value;

    private CookieCommand(Action action, String name, String value) {
        this.action = action;
        this.name = name;
        this.value = value;
    }

    /**
     * 解析子命令。
     *
     * @param args 子命令之后的参数
     * @return 解析结果；参数不足以构成动作时返回 null
     */
    public static CookieCommand parse(String[] args) {
        if (args == null || args.length == 0) {
            return new CookieCommand(Action.HELP, null, null);
        }
        String[] rest = args;
        if ("cookie".equalsIgnoreCase(args[0]) || HostCommands.NAME.equalsIgnoreCase(args[0])) {
            // 宿主把 cookie 作为第一个参数转发进来，这里跳过它。
            rest = new String[args.length - 1];
            System.arraycopy(args, 1, rest, 0, rest.length);
            if (rest.length == 0) {
                return new CookieCommand(Action.HELP, null, null);
            }
        }
        String sub = rest[0].toLowerCase(Locale.ROOT);
        if ("status".equals(sub)) {
            return new CookieCommand(Action.STATUS, null, null);
        }
        if ("clear".equals(sub)) {
            return new CookieCommand(Action.CLEAR, null, null);
        }
        if ("set".equals(sub)) {
            if (rest.length < 3) {
                return null;
            }
            return new CookieCommand(Action.SET, rest[1], rest[2]);
        }
        if ("remove".equals(sub)) {
            if (rest.length < 2) {
                return null;
            }
            return new CookieCommand(Action.REMOVE, rest[1], null);
        }
        if ("import".equals(sub)) {
            return new CookieCommand(Action.IMPORT, null, join(rest, 1));
        }
        return new CookieCommand(Action.HELP, null, null);
    }

    private static String join(String[] args, int from) {
        StringBuilder builder = new StringBuilder();
        for (int i = from; i < args.length; i++) {
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(args[i]);
        }
        return builder.toString().trim();
    }

    public Action action() {
        return action;
    }

    public String name() {
        return name;
    }

    public String value() {
        return value;
    }
}