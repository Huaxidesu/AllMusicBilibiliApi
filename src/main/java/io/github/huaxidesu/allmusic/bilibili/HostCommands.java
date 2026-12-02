package io.github.huaxidesu.allmusic.bilibili;

import com.coloryr.allmusic.server.core.AllMusic;
import com.coloryr.allmusic.server.core.command.CommandEX;
import com.coloryr.allmusic.server.core.command.ICommand;

import java.util.Map;

/**
 * 把子源命令挂到宿主的命令表。
 * <p>
 * 宿主版本未注册子源透传命令，因此这里按现有表结构补一个条目；条目只转发给本子源。
 */
final class HostCommands {

    /**
     * 新增的子命令名。
     */
    static final String NAME = "bcookie";

    private HostCommands() {
    }

    /**
     * 注册子命令，重复调用不会重复挂载。
     *
     * @param api 处理命令的子源
     */
    static void install(final BiliMusicSource api) {
        try {
            Map<String, ICommand> commands = CommandEX.commandAdminList;
            if (commands.containsKey(NAME)) {
                return;
            }
            commands.put(NAME, new ICommand() {
                @Override
                public void execute(Object sender, String name, String[] args) {
                    // 宿主把命令名本身放在参数首位，转发前去掉。
                    String[] rest = args;
                    if (args != null && args.length > 0 && NAME.equalsIgnoreCase(args[0])) {
                        rest = new String[args.length - 1];
                        System.arraycopy(args, 1, rest, 0, rest.length);
                    }
                    api.command(sender, NAME, rest);
                }

                @Override
                public java.util.List<String> tab(Object sender, String name, String[] args,
                                                  int cursor) {
                    return java.util.Collections.emptyList();
                }
            });
            if (AllMusic.log != null) {
                AllMusic.log.data("<light_purple>[Bilibili]<yellow>已注册命令 /music " + NAME);
            }
        } catch (Throwable e) {
            if (AllMusic.log != null) {
                AllMusic.log.data("<light_purple>[Bilibili]<red>注册命令失败：" + e.getMessage());
            }
        }
    }
}