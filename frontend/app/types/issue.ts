import type { z } from 'zod'
import type { createIssueFormSchema, createIssueSchema, issueResponseSchema, assigneesSchema, trashedIssueSchema } from '~/schemas/issue'

export type CreateIssueForm = z.input<typeof createIssueFormSchema>
export type CreateIssueInput = z.input<typeof createIssueSchema>
export type IssuePatch = Partial<Omit<CreateIssueInput, 'projectId'>> & { targetStatusId?: number }
export type Issue = z.output<typeof issueResponseSchema>

export type TrashedIssue = z.output<typeof trashedIssueSchema>
export type Assignee = z.output<typeof assigneesSchema>[number]

export type IssueFilters = {
  search: string
  priority: CreateIssueInput['priority'] | null
  type: CreateIssueInput['type'] | null
  assignee: number | 'unassigned' | null
}
