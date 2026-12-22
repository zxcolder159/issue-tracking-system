import dayjs from 'dayjs'
import utc from 'dayjs/plugin/utc'
import { trashRetentionDays } from '~/constants/issue'
import type { CreateIssueInput } from '~/types/issue'

dayjs.extend(utc)

export function toIssueInput(form: CreateIssueInput) {
  return {
    ...form,
    startDate: dayjs(form.startDate).toISOString(),
    dueDate: dayjs(form.dueDate).toISOString(),
  }
}

export function formatIssueDate(value: string) {
  return dayjs(value).format('MMM D, YYYY')
}

export function trashDaysLeft(deletedAt: string) {
  const elapsedDays = dayjs.utc().diff(dayjs.utc(deletedAt), 'day')
  return Math.max(0, trashRetentionDays - elapsedDays)
}
