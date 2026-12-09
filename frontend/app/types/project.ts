import type { z } from 'zod'
import type { accountSchema } from '~/schemas/project'

export type Account = z.infer<typeof accountSchema>

export interface Member {
  id: number
  name: string
}

export interface Project {
  id: number
  name: string
  key: string
}

export interface Status {
  id: number
  name: string
}
