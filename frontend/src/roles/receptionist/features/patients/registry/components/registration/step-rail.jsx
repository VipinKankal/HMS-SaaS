'use strict';

import { Check, LockKeyhole } from 'lucide-react';

import { pad2 } from '../../lib/format';

export function StepRail({ steps, currentIndex, maxStep, onJump, draft }) {
  return (
    <aside className="sticky top-[88px]">
      <div className="panel px-6 pb-6 pt-6">
        <div className="flex items-center justify-between gap-3">
          <p className="eyebrow">Registration steps</p>
          <span className="font-mono text-[11.5px] text-ink-soft">
            {pad2(currentIndex + 1)} / {pad2(steps.length)}
          </span>
        </div>

        <ol
          className="registration-step-list mt-5 grid gap-2"
          style={{ listStyleType: 'none', marginLeft: 0, paddingLeft: 0 }}
        >
          {steps.map((step, index) => {
            const current = index === currentIndex;
            const done = !current && index <= maxStep;
            const reachable = index <= maxStep;
            return (
              <li key={step.id} className="registration-step-row relative">
                {index < steps.length - 1 && (
                  <span
                    aria-hidden="true"
                    className={`registration-step-line ${index < maxStep ? 'bg-brand-line' : 'bg-line'}`}
                  />
                )}
                <button
                  type="button"
                  onClick={() => {
                    if (reachable && !current) onJump(index);
                  }}
                  disabled={!reachable}
                  aria-current={current ? 'step' : void 0}
                  className={`registration-step-button relative flex w-full items-start gap-3 rounded-lg py-2 text-left ${reachable && !current ? 'cursor-pointer transition-colors hover:bg-mist' : 'cursor-default'}`}
                >
                  <span
                    className={`relative z-10 mt-0.5 grid size-7 shrink-0 place-items-center rounded-full border font-mono text-[11px] font-medium ${current ? 'border-brand bg-brand text-white' : done ? 'border-brand-line bg-brand-tint text-brand' : 'border-line bg-surface text-ink-faint'}`}
                  >
                    {done ? (
                      <Check size={14} strokeWidth={2.6} aria-hidden="true" />
                    ) : (
                      pad2(index + 1)
                    )}
                  </span>
                  <span className="min-w-0 flex-1">
                    <span
                      className={`block text-[13.5px] font-semibold leading-5 ${current ? 'text-ink' : done ? 'text-ink-soft' : 'text-ink-faint'}`}
                    >
                      {step.nav}
                    </span>
                    <span
                      className={`mt-0.5 block text-[12px] leading-snug ${current ? 'text-ink-soft' : 'text-ink-faint'}`}
                    >
                      {step.navHint}
                    </span>
                  </span>
                  {current && (
                    <span className="mt-0.5 shrink-0 rounded-full bg-brand-tint px-2 py-0.5 text-[10.5px] font-semibold text-brand">
                      Now
                    </span>
                  )}
                </button>
              </li>
            );
          })}
        </ol>

        <div className="mt-5 border-t border-line-soft pt-5">
          <div className="flex items-center justify-between gap-2">
            <p className="eyebrow">Live draft</p>
            <span className="text-[11px] font-semibold text-signal-strong">Draft — unsaved</span>
          </div>
          <dl className="registration-live-draft-list mt-3.5 grid gap-2.5">
            {draft.map((item) => (
              <div key={item.label} className="registration-live-draft-row">
                <dt className="text-[12px] text-ink-faint">{item.label}</dt>
                <dd
                  className={`text-[12.5px] font-medium ${item.value && item.value !== '\u2014' ? 'text-ink' : 'text-ink-faint'}`}
                >
                  {item.value || '\u2014'}
                </dd>
              </div>
            ))}
          </dl>
          <p className="mt-5 flex items-start gap-2 rounded-lg bg-mist px-3 py-2.5 text-[11.5px] leading-snug text-ink-soft">
            <LockKeyhole size={13} aria-hidden="true" className="mt-0.5 shrink-0 text-ink-faint" />
            This draft is not saved. Leaving this page may discard these details.
          </p>
        </div>
      </div>
    </aside>
  );
}
