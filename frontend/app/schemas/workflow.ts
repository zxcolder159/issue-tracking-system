import * as z from 'zod'
import { projectRoles } from '~/constants/project'

export const statusSchema = z.object({ id: z.number(), name: z.string(), order: z.number(), projectId: z.number() })
export const deletionPreviewSchema = z.object({
  canDelete: z.boolean(),
  issueCount: z.number(),
  disconnectsGraph: z.boolean(),
})
export const transitionSchema = z.object({
  id: z.number(), fromStatusId: z.number(), toStatusId: z.number(), allowedRoles: z.array(z.enum(projectRoles)),
})
export const workflowSchema = z.object({ statuses: statusSchema.array(), transitions: transitionSchema.array() })
