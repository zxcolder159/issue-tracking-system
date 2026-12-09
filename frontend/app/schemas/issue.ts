import * as z from 'zod'
import { issueTypes, priorities } from '~/constants/issue'

const id = z.number().int().positive()

const issueFields = z.object({
  projectId: id,
  title: z.string().trim().min(1, 'Enter an issue title'),
  description: z.string().trim(),
  type: z.enum(issueTypes, { error: 'Select a type' }),
  priority: z.enum(priorities, { error: 'Select a priority' }),
  startDate: z.iso.datetime({ offset: true, error: 'Choose a start date' }),
  dueDate: z.iso.datetime({ offset: true, error: 'Choose a due date' }),
  assigneeUserId: id.nullable(),
})

const validDateRange = (issue: { startDate: string; dueDate: string }) =>
  Date.parse(issue.dueDate) >= Date.parse(issue.startDate)

const dateRangeError = {
  path: ['dueDate'],
  message: 'Due date cannot be earlier than start date',
}

export const createIssueSchema = issueFields.refine(validDateRange, dateRangeError)

export const createIssueFormSchema = issueFields.extend({
  type: issueFields.shape.type.optional().pipe(issueFields.shape.type),
  priority: issueFields.shape.priority.optional().pipe(issueFields.shape.priority),
  startDate: z.iso.date({ error: 'Choose a start date' }),
  dueDate: z.iso.date({ error: 'Choose a due date' }),
}).refine(validDateRange, dateRangeError)

export const issueSchema = z.object({
  ...issueFields.shape,
  id,
  statusId: id,
  status: z.string(),
  type: z.string(),
  priority: z.string(),
  assigneeName: z.string().nullable(),
  authorUserId: id,
  createdAt: z.iso.datetime({ offset: true }),
})

const namedEntitySchema = z.object({ id: z.number(), name: z.string() })
const issueMembershipSchema = z.object({ user: namedEntitySchema })
export const issueResponseSchema = z.object({
  id: z.number(),
  title: z.string(),
  description: z.string().nullable(),
  type: z.string(),
  priority: z.string(),
  startDate: z.string(),
  dueDate: z.string(),
  author: issueMembershipSchema,
  assignee: issueMembershipSchema.nullable(),
  project: namedEntitySchema,
  status: namedEntitySchema,
  createdAt: z.string(),
}).transform(issue => ({
  id: issue.id,
  title: issue.title,
  description: issue.description ?? '',
  type: issue.type,
  priority: issue.priority,
  startDate: issue.startDate,
  dueDate: issue.dueDate,
  projectId: issue.project.id,
  authorUserId: issue.author.user.id,
  assigneeUserId: issue.assignee?.user.id ?? null,
  assigneeName: issue.assignee?.user.name ?? null,
  statusId: issue.status.id,
  status: issue.status.name,
  createdAt: issue.createdAt,
}))

export const assigneesSchema = issueMembershipSchema.array().transform(members => members.map(member => member.user))
