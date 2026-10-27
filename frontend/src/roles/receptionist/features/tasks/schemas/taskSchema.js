import { z } from 'zod'

export const taskSchema = z.object({
  title: z.string().trim().min(3, 'Enter a task title.').max(120, 'Keep the title under 120 characters.'),
  department: z.string().trim().min(1, 'Choose a team.'),
  priority: z.enum(['High', 'Normal', 'Low']),
  dueAt: z.string().min(1, 'Choose a due date and time.'),
  notes: z.string().trim().max(300, 'Keep notes under 300 characters.').optional().default(''),
})
