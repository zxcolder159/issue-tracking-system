package issue.tracker.system.api.controller;

import issue.tracker.system.api.event.ProjectEventBroadcaster;
import issue.tracker.system.core.model.User;
import issue.tracker.system.core.service.AccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Поток real-time событий проекта (SSE) для мгновенного обновления доски,
 * списка и диаграммы Ганта у других участников (UC-21, UC-27, UC-29).
 */
@RestController
@RequestMapping("/api/projects/{projectId}")
@RequiredArgsConstructor
public class ProjectEventController {

    private final AccessService accessService;
    private final ProjectEventBroadcaster broadcaster;

    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal(expression = "actor") User actor,
                             @PathVariable Long projectId) {
        accessService.requireProjectAccess(actor, projectId);
        return broadcaster.subscribe(projectId);
    }
}
