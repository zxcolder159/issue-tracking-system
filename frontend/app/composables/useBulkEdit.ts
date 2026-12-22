import dayjs from 'dayjs'
import { issueTypes, priorities } from '~/constants/issue'
import type { Issue } from '~/types/issue'

export function useBulkEdit(issues: Ref<Issue[]>) {
  function common<T>(read: (issue: Issue) => T) {
    const [first] = issues.value
    if (!first) return
    const value = read(first)
    return issues.value.every(issue => read(issue) === value) ? value : undefined
  }

  const initial = {
    targetStatusId: common(issue => issue.statusId),
    assigneeUserId: common(issue => issue.assigneeUserId),
    priority: common(issue => priorities.find(value => value === issue.priority)),
    type: common(issue => issueTypes.find(value => value === issue.type)),
    startDate: common(issue => dayjs(issue.startDate).format('YYYY-MM-DD')),
    dueDate: common(issue => dayjs(issue.dueDate).format('YYYY-MM-DD')),
  }
  const form = reactive({ ...initial })
  const patch = computed(() => issueChanges(initial, form))
  const invalidDates = computed(() => {
    const { startDate, dueDate, targetStatusId } = patch.value
    if (targetStatusId || (!startDate && !dueDate)) return false
    return issues.value.some(issue => dayjs(dueDate ?? issue.dueDate).isBefore(startDate ?? issue.startDate))
  })

  return { form, initial, patch, invalidDates }
}
