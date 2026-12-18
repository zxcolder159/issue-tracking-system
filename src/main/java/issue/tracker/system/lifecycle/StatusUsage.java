package issue.tracker.system.lifecycle;

import java.util.List;

/** Активные задачи, которым нужно сменить статус при удалении колонки. */
public interface StatusUsage {
    List<? extends Assignment> findByStatusIdAndDeletedAtNull(Long statusId);

    interface Assignment {
        void setStatus(Status status);
    }
}
