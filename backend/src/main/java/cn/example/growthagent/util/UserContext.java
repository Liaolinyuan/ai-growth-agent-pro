package cn.example.growthagent.util;

import cn.example.growthagent.entity.User;

/**
 * 线程级用户上下文，由 Interceptor 设置
 */
public final class UserContext {

    private static final ThreadLocal<User> CURRENT = new ThreadLocal<>();

    private UserContext() {}

    public static void set(User user) {
        CURRENT.set(user);
    }

    public static User get() {
        return CURRENT.get();
    }

    public static Long getUserId() {
        User u = get();
        return u != null ? u.id() : null;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
