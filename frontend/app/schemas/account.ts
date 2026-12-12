import * as z from 'zod'

export const loginSchema = z.object({
  email: z.email('Enter a valid email').trim(),
  password: z.string().min(1, 'Enter your password'),
})
export const registrationSchema = loginSchema.extend({
  name: z.string().trim().min(1, 'Enter your name').max(255),
  password: z.string()
    .refine(value => [...value].length >= 8, 'Use at least 8 characters')
    .refine(value => new TextEncoder().encode(value).length <= 72, 'Password must be at most 72 bytes'),
})

export const accountSchema = z.object({
  id: z.number(), name: z.string(), email: z.string(), systemRole: z.enum(['USER', 'ADMIN']),
})
export const accountSummarySchema = accountSchema.omit({ systemRole: true })
