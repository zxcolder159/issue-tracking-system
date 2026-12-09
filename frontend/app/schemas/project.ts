import * as z from 'zod'

export const projectRoles = ['PROJECT_LEAD', 'DEVELOPER', 'QA'] as const
export const accountSchema = z.object({
  id: z.number(), name: z.string(), email: z.string(), systemRole: z.enum(['USER', 'ADMIN']),
})
export const accountSummarySchema = accountSchema.omit({ systemRole: true })
export const projectSchema = z.object({ id: z.number(), name: z.string(), description: z.string().nullable() })
export const projectFormSchema = z.object({
  name: z.string().trim().min(1, 'Enter a project name').max(255),
  description: z.string(),
})
export const createProjectSchema = projectFormSchema.extend({
  leadUserId: z.number({ error: 'Select a project lead' }).int().positive(),
})
export const membershipSchema = z.object({
  id: z.number(), role: z.enum(projectRoles), user: accountSummarySchema, projectId: z.number(),
})
export const statusSchema = z.object({ id: z.number(), name: z.string(), order: z.number(), projectId: z.number() })
export const transitionSchema = z.object({
  id: z.number(), fromStatusId: z.number(), toStatusId: z.number(), allowedRoles: z.array(z.enum(projectRoles)),
})
export const workflowSchema = z.object({ statuses: statusSchema.array(), transitions: transitionSchema.array() })
