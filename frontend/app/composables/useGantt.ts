import dayjs from 'dayjs'
import type { Issue } from '~/types/issue'

const daysPerWeek = 7
const minColumns = 4
const maxColumns = 8
const paddingDays = 2
const maxWeeksWithoutYear = 4

export function useGantt(issues: Ref<Issue[]>) {
  return computed(() => {
    const today = dayjs().startOf('day')
    const ranges = issues.value.map(issue => ({
      issue,
      start: dayjs(issue.startDate).startOf('day').diff(today, 'day'),
      end: dayjs(issue.dueDate).startOf('day').diff(today, 'day'),
    }))
    const timelineStart = Math.min(0, ...ranges.map(range => range.start)) - paddingDays
    const timelineEnd = Math.max(0, ...ranges.map(range => range.end)) + paddingDays
    const totalDays = timelineEnd - timelineStart + 1
    const weeksPerColumn = Math.ceil(totalDays / (maxColumns * daysPerWeek))
    const daysPerColumn = weeksPerColumn * daysPerWeek
    const columnCount = Math.max(minColumns, Math.ceil(totalDays / daysPerColumn))
    const percent = (days: number) => `${days * 100 / (columnCount * daysPerColumn)}%`

    const tickFormat = weeksPerColumn > maxWeeksWithoutYear ? 'MMM D, YY' : 'MMM D'
    const ticks = Array.from({ length: columnCount }, (_, index) => {
      const day = timelineStart + index * daysPerColumn
      return { day, label: today.add(day, 'day').format(tickFormat) }
    })
    const rows = ranges.map(({ issue, start, end }) => ({
      issue,
      dates: `${formatIssueDate(issue.startDate)} – ${formatIssueDate(issue.dueDate)}`,
      left: percent(start - timelineStart),
      width: percent(end - start + 1),
    }))

    return { ticks, rows, todayPosition: percent(0.5 - timelineStart) }
  })
}
