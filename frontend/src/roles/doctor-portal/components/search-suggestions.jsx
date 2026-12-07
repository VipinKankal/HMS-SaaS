'use client'

import './search-suggestions.css'

import { useState } from 'react'

export default function SearchSuggestions({
  id,
  label,
  value,
  onChange,
  suggestions,
  placeholder,
  required,
  maxLength,
}) {
  const [open, setOpen] = useState(false)
  const [activeIndex, setActiveIndex] = useState(-1)
  const matches = value.trim()
    ? suggestions
        .filter((suggestion) => suggestion.toLowerCase().includes(value.trim().toLowerCase()))
        .slice(0, 6)
    : []
  const visible = open && matches.length > 0
  const listId = `${id}-suggestions`
  const select = (suggestion) => {
    onChange(suggestion)
    setOpen(false)
    setActiveIndex(-1)
  }
  return (
    <div className="suggestion-search">
      <input
        id={id}
        aria-label={label}
        role="combobox"
        aria-autocomplete="list"
        aria-expanded={visible}
        aria-controls={visible ? listId : undefined}
        aria-activedescendant={
          visible && activeIndex >= 0 && activeIndex < matches.length
            ? `${listId}-${activeIndex}`
            : undefined
        }
        autoComplete="off"
        value={value}
        placeholder={placeholder}
        required={required}
        maxLength={maxLength}
        onFocus={() => setOpen(true)}
        onBlur={() => {
          setOpen(false)
          setActiveIndex(-1)
        }}
        onChange={(event) => {
          onChange(event.target.value)
          setOpen(true)
          setActiveIndex(-1)
        }}
        onKeyDown={(event) => {
          if (event.nativeEvent.isComposing || event.keyCode === 229) return
          if (event.key === 'ArrowDown' && matches.length) {
            event.preventDefault()
            setOpen(true)
            setActiveIndex((index) => (index + 1) % matches.length)
          }
          if (event.key === 'ArrowUp' && matches.length) {
            event.preventDefault()
            setOpen(true)
            setActiveIndex((index) => (index <= 0 ? matches.length - 1 : index - 1))
          }
          if (
            event.key === 'Enter' &&
            visible &&
            activeIndex >= 0 &&
            activeIndex < matches.length
          ) {
            event.preventDefault()
            select(matches[activeIndex])
          }
          if (event.key === 'Escape' && open) {
            event.preventDefault()
            setOpen(false)
            setActiveIndex(-1)
          }
        }}
      />
      {visible && (
        <ul
          id={listId}
          className="suggestion-list"
          role="listbox"
          aria-label={`${label} suggestions`}
        >
          {matches.map((suggestion, index) => (
            <li
              id={`${listId}-${index}`}
              key={suggestion}
              role="option"
              aria-selected={index === activeIndex}
              onMouseDown={(event) => event.preventDefault()}
              onClick={() => select(suggestion)}
            >
              {suggestion}
            </li>
          ))}
        </ul>
      )}
    </div>
  )
}
