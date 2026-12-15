package issue.tracker.system.core.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Периодически окончательно удаляет задачи, которые провели в корзине 7 дней и дольше.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TrashCleanupScheduler {

    private final IssueService issueService;

    @Scheduled(fixedDelayString = "${app.trash.cleanup-interval:PT1H}")
    public void purgeExpiredTrash() {
        int removed = issueService.purgeExpiredTrash();
        if (removed > 0) {
            log.info("Очищено {} просроченных задач из корзины", removed);
        }
    }
}
