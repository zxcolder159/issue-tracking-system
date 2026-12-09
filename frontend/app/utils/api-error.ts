import { FetchError } from 'ofetch'
import * as z from 'zod'

const problemDetailsSchema = z.object({ detail: z.string() })

export function getApiErrorMessage(error: unknown) {
  if (error instanceof FetchError) {
    const parsed = problemDetailsSchema.safeParse(error.data)
    if (parsed.success) return parsed.data.detail
    if (error.statusCode === 401) return String(error.request).includes('/auth/login')
      ? 'Incorrect email or password.'
      : 'Your session has expired. Please sign in again.'
    if (error.statusCode === 403) return 'You do not have permission to perform this action.'
    if (error.statusCode === 404) return 'This item is no longer available.'
  }
  return 'Could not complete the request. Please try again.'
}
