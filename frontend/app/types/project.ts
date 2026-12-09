import type { z } from 'zod'
import type {
  accountSchema, accountSummarySchema, membershipSchema, projectSchema,
  projectFormSchema, createProjectSchema, statusSchema, transitionSchema, projectRoles,
} from '~/schemas/project'

export type Account = z.infer<typeof accountSchema>
export type AccountSummary = z.infer<typeof accountSummarySchema>
export type Project = z.infer<typeof projectSchema>
export type ProjectInput = z.infer<typeof projectFormSchema>
export type CreateProjectInput = z.infer<typeof createProjectSchema>
export type Membership = z.infer<typeof membershipSchema>
export type Status = z.infer<typeof statusSchema>
export type Transition = z.infer<typeof transitionSchema>
export type ProjectRole = typeof projectRoles[number]
