import * as z from 'zod'

export const accountSchema = z.object({
  id: z.number(), name: z.string(), email: z.string(), systemRole: z.enum(['USER', 'ADMIN']),
})
