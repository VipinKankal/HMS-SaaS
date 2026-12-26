import './follow-up-scheduler.css'

import { useMemo, useState, useEffect } from 'react'
import { Clock, ChevronLeft, CalendarDays, ChevronRight } from 'lucide-react'

const intervals = [
  { label: '2 weeks', days: 14 },
  { label: '4 weeks', days: 28 },
  { label: '6 weeks', days: 42 },
  { label: '3 months', days: 92 },
]
const weekdays = ['Su', 'Mo', 'Tu', 'We', 'Th', 'Fr', 'Sa']

const isoDate = (date) => date.toISOString().slice(0, 10)

function getRealToday() {
  const now = new Date()
  return new Date(Date.UTC(now.getFullYear(), now.getMonth(), now.getDate()))
}

function to24HourInput(value, fallbackDate = new Date()) {
  if (typeof value === 'string' && value.trim()) {
    const trimmed = value.trim()

    const hhmm = trimmed.match(/^(\d{1,2}):(\d{2})(?::\d{2})?$/)
    if (hhmm) {
      const h = Number(hhmm[1])
      const m = Number(hhmm[2])
      if (h >= 0 && h <= 23 && m >= 0 && m <= 59) {
        return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}`
      }
    }

    const ampm = trimmed.match(/^(\d{1,2}):(\d{2})\s*(AM|PM)$/i)
    if (ampm) {
      let h = Number(ampm[1])
      const m = Number(ampm[2])
      const period = ampm[3].toUpperCase()
      if (period === 'PM' && h !== 12) h += 12
      if (period === 'AM' && h === 12) h = 0
      if (h >= 0 && h <= 23 && m >= 0 && m <= 59) {
        return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}`
      }
    }
  }

  return `${String(fallbackDate.getHours()).padStart(2, '0')}:${String(
    fallbackDate.getMinutes(),
  ).padStart(2, '0')}`
}

function parseUtcDate(value, fallback) {
  if (typeof value === 'string' && value.trim()) {
    const match = value.trim().match(/^(\d{4}-\d{2}-\d{2})/)
    if (match) {
      const parsed = new Date(`${match[1]}T00:00:00Z`)
      if (!Number.isNaN(parsed.getTime())) return parsed
    }
    const direct = new Date(value)
    if (!Number.isNaN(direct.getTime())) {
      return new Date(Date.UTC(direct.getUTCFullYear(), direct.getUTCMonth(), direct.getUTCDate()))
    }
  }
  return fallback
}

const formatDate = (value, options, fallback) => {
  const safeDate = parseUtcDate(value, fallback)
  return new Intl.DateTimeFormat('en-US', { ...options, timeZone: 'UTC' }).format(safeDate)
}

export default function FollowUpScheduler({ date, time, onDateChange, onTimeChange }) {
  const [now, setNow] = useState(() => new Date())

  useEffect(() => {
    const timer = setInterval(() => setNow(new Date()), 60000)
    return () => clearInterval(timer)
  }, [])

  const today = useMemo(
    () => new Date(Date.UTC(now.getFullYear(), now.getMonth(), now.getDate())),
    [now],
  )
  const todayIso = isoDate(today)
  const nowTime24 = `${String(now.getHours()).padStart(2, '0')}:${String(
    now.getMinutes(),
  ).padStart(2, '0')}`

  const selectedDate = parseUtcDate(date, today)
  const selectedIso = isoDate(selectedDate)
  const isToday = selectedIso === todayIso

  const timeValue = useMemo(() => to24HourInput(time, now), [time, now])

  const [month, setMonth] = useState(
    () => new Date(Date.UTC(selectedDate.getUTCFullYear(), selectedDate.getUTCMonth(), 1)),
  )

  useEffect(() => {
    const [year, monthNumber] = selectedIso.split('-').map(Number)
    setMonth(new Date(Date.UTC(year, monthNumber - 1, 1)))
  }, [selectedIso])

  const daysAway = Math.round((selectedDate.getTime() - today.getTime()) / 86400000)
  const interval = intervals.find((item) => item.days === daysAway)?.label
  const firstDay = month.getUTCDay()
  const daysInMonth = new Date(
    Date.UTC(month.getUTCFullYear(), month.getUTCMonth() + 1, 0),
  ).getUTCDate()
  const days = Array.from({ length: firstDay + daysInMonth }, (_, index) =>
    index < firstDay
      ? null
      : new Date(Date.UTC(month.getUTCFullYear(), month.getUTCMonth(), index - firstDay + 1)),
  )

  const selectInterval = (offset) => {
    const next = getRealToday()
    next.setUTCDate(next.getUTCDate() + offset)
    while (next.getUTCDay() === 0 || next.getUTCDay() === 6) {
      next.setUTCDate(next.getUTCDate() + 1)
    }
    setMonth(new Date(Date.UTC(next.getUTCFullYear(), next.getUTCMonth(), 1)))
    onDateChange?.(isoDate(next))
  }

  const getDaysLabel = () => {
    if (daysAway === 0) return 'Today'
    if (daysAway === 1) return 'Tomorrow'
    if (daysAway < 0) return `${Math.abs(daysAway)} days ago`
    return `${daysAway} days from today`
  }

  const isPastTimeForToday = isToday && timeValue < nowTime24

  return (
    <section className="follow-up-card" aria-labelledby="follow-up-title">
      <div className="follow-up-heading">
        <span className="follow-up-heading-icon">
          <CalendarDays size={19} aria-hidden="true" />
        </span>
        <div>
          <h4 id="follow-up-title">Follow-up visit</h4>
          <p>Choose a date and time for the next visit.</p>
        </div>
      </div>

      <div className="follow-up-interval">
        <span>Return in</span>
        <div className="follow-up-interval-options" role="group" aria-label="Return interval">
          {intervals.map((item) => (
            <button
              type="button"
              key={item.label}
              aria-pressed={interval === item.label}
              onClick={() => selectInterval(item.days)}
            >
              {item.label}
            </button>
          ))}
        </div>
      </div>

      <div className="follow-up-layout">
        <div className="follow-up-calendar">
          <div className="follow-up-month">
            <button
              type="button"
              aria-label="Previous month"
              onClick={() =>
                setMonth(new Date(Date.UTC(month.getUTCFullYear(), month.getUTCMonth() - 1, 1)))
              }
            >
              <ChevronLeft size={16} />
            </button>
            <strong>
              {new Intl.DateTimeFormat('en-US', {
                month: 'long',
                year: 'numeric',
                timeZone: 'UTC',
              }).format(month)}
            </strong>
            <button
              type="button"
              aria-label="Next month"
              onClick={() =>
                setMonth(new Date(Date.UTC(month.getUTCFullYear(), month.getUTCMonth() + 1, 1)))
              }
            >
              <ChevronRight size={16} />
            </button>
          </div>

          <div className="follow-up-calendar-grid" aria-label="Calendar">
            {weekdays.map((day, index) => (
              <span className="follow-up-weekday" key={`${day}-${index}`}>
                {day}
              </span>
            ))}
            {days.map((day, index) =>
              day ? (
                <button
                  type="button"
                  key={isoDate(day)}
                  className={isoDate(day) === selectedIso ? 'selected' : ''}
                  aria-label={formatDate(
                    isoDate(day),
                    {
                      weekday: 'long',
                      month: 'long',
                      day: 'numeric',
                      year: 'numeric',
                    },
                    today,
                  )}
                  aria-pressed={isoDate(day) === selectedIso}
                  disabled={day < today || day.getUTCDay() === 0 || day.getUTCDay() === 6}
                  onClick={() => onDateChange?.(isoDate(day))}
                >
                  <span>{day.getUTCDate()}</span>
                  {day >= today && day.getUTCDay() !== 0 && day.getUTCDay() !== 6 && (
                    <i aria-hidden="true" />
                  )}
                </button>
              ) : (
                <span key={`empty-${index}`} />
              ),
            )}
          </div>
          <p className="follow-up-calendar-note">
            <i /> Weekdays available for follow-up
          </p>
        </div>

        <div className="follow-up-availability">
          <div className="follow-up-time-picker">
            <label htmlFor="follow-up-time-input" className="follow-up-times-title">
              Pick time
            </label>
            <div className="follow-up-time-row">
              <Clock size={16} aria-hidden="true" />
              <input
                id="follow-up-time-input"
                type="time"
                value={timeValue}
                min={isToday ? nowTime24 : undefined}
                onChange={(e) => onTimeChange?.(e.target.value)}
              />
              <button
                type="button"
                onClick={() => {
                  const current = new Date()
                  const hhmm = `${String(current.getHours()).padStart(2, '0')}:${String(
                    current.getMinutes(),
                  ).padStart(2, '0')}`
                  onTimeChange?.(hhmm)
                }}
              >
                Now
              </button>
            </div>
          </div>
          <div className="follow-up-note">
            <CalendarDays size={17} aria-hidden="true" />
            <span>
              Current time:{' '}
              {now.toLocaleTimeString('en-US', { hour: 'numeric', minute: '2-digit' })}
            </span>
          </div>
        </div>
      </div>
    </section>
  )
}