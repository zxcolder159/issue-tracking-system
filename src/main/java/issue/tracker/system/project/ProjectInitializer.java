package issue.tracker.system.project;

/** Настраивает новый проект в транзакции его создания. */
public interface ProjectInitializer {
    void initialize(Project project);
}
