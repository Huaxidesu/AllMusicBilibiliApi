package io.github.huaxidesu.allmusic.bilibili;

import java.util.Locale;
import java.util.Set;

/**
 * 判断谁可以修改 Cookie。
 * <p>
 * 宿主转发到子源的命令没有权限校验，这里按管理员名单、op 权限与控制台三种来源把关。
 */
final class CookieGate {

    private CookieGate() {
    }

    /**
     * 判断是否允许执行。
     *
     * @param playerName 执行者名字；控制台为 null
     * @param adminList  配置中的管理员名单
     * @param hasOp      是否具备 op 级权限
     * @param console    是否为控制台
     * @return 允许时返回 true
     */
    static boolean allowed(String playerName, Set<String> adminList, boolean hasOp,
                           boolean console) {
        if (console) {
            return true;
        }
        if (playerName == null || playerName.isEmpty()) {
            return false;
        }
        if (hasOp) {
            return true;
        }
        if (adminList == null) {
            return false;
        }
        String name = playerName.toLowerCase(Locale.ROOT);
        for (String item : adminList) {
            if (item != null && item.toLowerCase(Locale.ROOT).equals(name)) {
                return true;
            }
        }
        return false;
    }
}
