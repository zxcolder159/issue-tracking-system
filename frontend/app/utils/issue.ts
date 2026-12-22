import dayjs from 'dayjs'
import utc from 'dayjs/plugin/utc'
import { trashRetentionDays } from '~/constants/issue'
import type { CreateIssueInput, IssuePatch } from '~/types/issue'

dayjs.extend(utc)

export function toIssueInput(form: CreateIssueInput) {
  return {
    ...form,
    startDate: dayjs(form.startDate).toISOString(),
    dueDate: dayjs(form.dueDate).toISOString(),
  }
}

export function issueChanges(initial: IssuePatch, values: IssuePatch) {
  const changes: IssuePatch = {}
  function copyChanged<K extends keyof IssuePatch>(key: K) {
    if (values[key] !== initial[key]) changes[key] = values[key]
  }

  for (const key of ['title', 'description', 'priority', 'type', 'assigneeUserId', 'targetStatusId'] as const) {
    copyChanged(key)
  }
  for (const key of ['startDate', 'dueDate'] as const) {
    const date = values[key]
    if (date && date !== initial[key]) changes[key] = dayjs(date).toISOString()
  }
  return changes
}

export function formatIssueDate(value: string) {
  return dayjs(value).format('MMM D, YYYY')
}

export function trashDaysLeft(deletedAt: string) {
  const elapsedDays = dayjs.utc().diff(dayjs.utc(deletedAt), 'day')
  return Math.max(0, trashRetentionDays - elapsedDays)
}
