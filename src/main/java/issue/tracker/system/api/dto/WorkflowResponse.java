package issue.tracker.system.api.dto;

import java.util.List;

public record WorkflowResponse(List<StatusDto> statuses, List<TransitionResponse> transitions) {
}
