package issue.tracker.system.api.dto;

import issue.tracker.system.core.model.Membership;
import issue.tracker.system.core.model.ProjectRole;

public record MemberResponse(Long id, ProjectRole role, UserResponse user, Long projectId) {

    public static MemberResponse of(Membership member) {
        return new MemberResponse(member.getId(), member.getRole(), UserResponse.of(member.getUser()),
                member.getProject().getId());
    }
}
