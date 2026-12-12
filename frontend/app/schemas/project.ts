import * as z from 'zod'
import { projectRoles } from '~/constants/project'
import { accountSummarySchema } from '~/schemas/account'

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
