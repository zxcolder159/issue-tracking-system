package issue.tracker.system.api.dto;

import issue.tracker.system.core.model.ProjectRole;

public record AddMember(Long userId, ProjectRole role) {
}
