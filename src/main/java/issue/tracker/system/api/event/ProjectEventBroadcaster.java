package issue.tracker.system.api.event;

import issue.tracker.system.core.event.ProjectChangedEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Рассылает real-time обновления доски и lifecycle подписчикам проекта через SSE.
 */
@Slf4j
@Component
public class ProjectEventBroadcaster {

    private static final long DEFAULT_TIMEOUT_MS = 30L * 60L * 1000L;

    private final Map<Long, List<SseEmitter>> emittersByProject = new ConcurrentHashMap<>();

    public SseEmitter subscribe(Long projectId) {
        SseEmitter emitter = new SseEmitter(DEFAULT_TIMEOUT_MS);
        emittersByProject.computeIfAbsent(projectId, key -> new CopyOnWriteArrayList<>()).add(emitter);

        Runnable cleanup = () -> remove(projectId, emitter);
        emitter.onCompletion(cleanup);
        emitter.onTimeout(() -> {
            cleanup.run();
            emitter.complete();
        });
        emitter.onError(error -> cleanup.run());

        try {
            emitter.send(SseEmitter.event().name("connected").data(Map.of("projectId", projectId)));
        } catch (IOException | IllegalStateException exception) {
            remove(projectId, emitter);
            emitter.complete();
        }
        return emitter;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void onProjectChanged(ProjectChangedEvent event) {
        List<SseEmitter> subscribers = emittersByProject.get(event.projectId());
        if (subscribers == null || subscribers.isEmpty()) {
            return;
        }
        for (SseEmitter emitter : subscribers) {
            try {
                emitter.send(SseEmitter.event().name(event.type()).data(event));
            } catch (IOException | IllegalStateException exception) {
                log.debug("Удаляем закрытый SSE-подписчик проекта {}", event.projectId(), exception);
                remove(event.projectId(), emitter);
                emitter.complete();
            }
        }
    }

    public int subscriberCount(Long projectId) {
        List<SseEmitter> subscribers = emittersByProject.get(projectId);
        return subscribers == null ? 0 : subscribers.size();
    }

    private void remove(Long projectId, SseEmitter emitter) {
        emittersByProject.computeIfPresent(projectId, (key, list) -> {
            list.remove(emitter);
            return list.isEmpty() ? null : list;
        });
    }
}
