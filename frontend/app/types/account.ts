import type { z } from 'zod'
import type { accountSchema, accountSummarySchema, loginSchema, registrationSchema } from '~/schemas/account'

export type Account = z.infer<typeof accountSchema>
export type AccountSummary = z.infer<typeof accountSummarySchema>
export type LoginInput = z.infer<typeof loginSchema>
export type RegistrationInput = z.infer<typeof registrationSchema>
