import type { CreateIssueInput } from '~/types/issue'

export function toIssueInput(form: CreateIssueInput) {
  return {
    ...form,
    startDate: new Date(`${form.startDate}T00:00:00`).toISOString(),
    dueDate: new Date(`${form.dueDate}T00:00:00`).toISOString(),
  }
}
