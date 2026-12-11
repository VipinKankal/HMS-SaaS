'use client'

import './follow-up-scheduler.css'

import { useState } from 'react'
import { ChevronLeft, CalendarDays, ChevronRight } from 'lucide-react'

const demoToday = new Date(Date.UTC(2026, 9, 20))
const intervals = [
  { label: '2 weeks', days: 14 },
  { label: '4 weeks', days: 28 },
  { label: '6 weeks', days: 42 },
  { label: '3 months', days: 92 },
]
const times = [
  '8:00 AM',
  '8:30 AM',
  '9:00 AM',
  '9:30 AM',
  '10:00 AM',
  '10:30 AM',
  '1:15 PM',
  '2:00 PM',
  '2:30 PM',
]
const weekdays = ['Su', 'Mo', 'Tu', 'We', 'Th', 'Fr', 'Sa']
const isoDate = (date) => date.toISOString().slice(0, 10)
const formatDate = (value, options) =>
  new Intl.DateTimeFormat('en-US', { ...options, timeZone: 'UTC' }).format(
    new Date(`${value}T00:00:00Z`),
  )
export default function FollowUpScheduler({ date, time, onDateChange, onTimeChange }) {
  const selectedDate = new Date(`${date}T00:00:00Z`)
  const [month, setMonth] = useState(
    () => new Date(Date.UTC(selectedDate.getUTCFullYear(), selectedDate.getUTCMonth(), 1)),
  )
  const daysAway = Math.round((selectedDate.getTime() - demoToday.getTime()) / 86400000)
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
    const next = new Date(demoToday)
    next.setUTCDate(next.getUTCDate() + offset)
    setMonth(new Date(Date.UTC(next.getUTCFullYear(), next.getUTCMonth(), 1)))
    onDateChange(isoDate(next))
  }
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
                  className={isoDate(day) === date ? 'selected' : ''}
                  aria-label={formatDate(isoDate(day), {
                    weekday: 'long',
                    month: 'long',
                    day: 'numeric',
                    year: 'numeric',
                  })}
                  aria-pressed={isoDate(day) === date}
                  disabled={day < demoToday}
                  onClick={() => onDateChange(isoDate(day))}
                >
                  <span>{day.getUTCDate()}</span>
                  {day >= demoToday && day.getUTCDay() !== 0 && day.getUTCDay() !== 6 && (
                    <i aria-hidden="true" />
                  )}
                </button>
              ) : (
                <span key={`empty-${index}`} />
              ),
            )}
          </div>
          <p className="follow-up-calendar-note">
            <i /> Weekdays shown for illustration
          </p>
        </div>
        <div className="follow-up-availability">
          <div className="follow-up-selected-date">
            <span>SELECTED DATE</span>
            <h5>{formatDate(date, { weekday: 'long', month: 'long', day: 'numeric' })}</h5>
            <p>{daysAway === 0 ? 'Today' : `${daysAway} days from demo date`} · 30 min visit</p>
          </div>
          <h5 className="follow-up-times-title">Choose a time</h5>
          <div className="follow-up-times" role="group" aria-label="Follow-up time">
            {times.map((slot) => (
              <button
                type="button"
                key={slot}
                aria-pressed={time === slot}
                onClick={() => onTimeChange(slot)}
              >
                {slot}
              </button>
            ))}
          </div>
          <div className="follow-up-note">
            <CalendarDays size={17} aria-hidden="true" />
            <span>Demo selection only. This does not book an appointment.</span>
          </div>
        </div>
      </div>
    </section>
  )
}
