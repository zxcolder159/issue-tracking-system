import type { z } from 'zod'
import type { statusSchema, transitionSchema } from '~/schemas/workflow'
import type { ProjectRole } from '~/types/project'

export type Status = z.infer<typeof statusSchema>
export type Transition = z.infer<typeof transitionSchema>
export type CreateTransitionInput = Omit<Transition, 'id'>
export type CreateStatusInput = {
  name: string
  connectToStatusIds: number[]
  allowedRoles: ProjectRole[]
}
