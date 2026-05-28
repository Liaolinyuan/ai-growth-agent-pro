package cn.example.growthagent.service;

import cn.example.growthagent.entity.User;
import cn.example.growthagent.exception.BusinessException;
import cn.example.growthagent.util.UserContext;
import org.springframework.stereotype.Service;

/**
 * Centralizes access to the authenticated user so controllers stay thin.
 */
@Service
public class CurrentUserService {

    public User currentUser() {
        User user = UserContext.get();
        if (user == null) {
            throw BusinessException.unauthorized("未登录");
        }
        return user;
    }

    public Long currentUserId() {
        return currentUser().id();
    }

    public boolean isAdmin() {
        return "ADMIN".equals(currentUser().role());
    }

    public void requireAdmin() {
        if (!isAdmin()) {
            throw BusinessException.forbidden("仅管理员可操作");
        }
    }
}
