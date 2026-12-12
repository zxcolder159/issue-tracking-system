import type { z } from 'zod'
import type { projectRoles } from '~/constants/project'
import type { membershipSchema, projectSchema, projectFormSchema, createProjectSchema } from '~/schemas/project'

export type Project = z.infer<typeof projectSchema>
export type ProjectInput = z.infer<typeof projectFormSchema>
export type CreateProjectInput = z.infer<typeof createProjectSchema>
export type Membership = z.infer<typeof membershipSchema>
export type ProjectRole = typeof projectRoles[number]
