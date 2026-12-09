package issue.tracker.system.api.dto;

import issue.tracker.system.core.model.SystemRole;
import issue.tracker.system.core.model.User;

public record AccountResponse(Long id, String name, String email, SystemRole systemRole) {

    public static AccountResponse of(User user) {
        return new AccountResponse(user.getId(), user.getName(), user.getEmail(), user.getSystemRole());
    }
}
