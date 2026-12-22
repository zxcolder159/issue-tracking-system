import type { Issue, IssueFilters } from '~/types/issue'

export function useIssueFilters(issues: Ref<Issue[]>) {
  const filters = ref<IssueFilters>({ search: '', priority: null, type: null, assignee: null })
  const filteredIssues = computed(() => {
    const { search, priority, type, assignee } = filters.value
    const title = search.trim().toLowerCase()
    return issues.value.filter(issue =>
      (!title || issue.title.toLowerCase().includes(title))
      && (!priority || issue.priority === priority)
      && (!type || issue.type === type)
      && (!assignee || (issue.assigneeUserId ?? 'unassigned') === assignee))
  })

  return { filters, filteredIssues }
}
