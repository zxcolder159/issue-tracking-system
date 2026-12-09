package issue.tracker.system.api.dto;

import issue.tracker.system.core.model.User;

public record UserResponse(Long id, String name, String email) {

    public static UserResponse of(User user) {
        return new UserResponse(user.getId(), user.getName(), user.getEmail());
    }
}
