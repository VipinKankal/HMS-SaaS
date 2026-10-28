import React from 'react';
export function Card({title,children,action}){return <section className="card">{title&&<div className="card-head"><h2>{title}</h2>{action}</div>}{children}</section>}
export function Field({label,children}){return <label className="field"><span>{label}</span>{children}</label>}
export function Status({active}){return <span className={'badge '+(active?'success':'warning')}>{active?'Active':'Pending'}</span>}
export function Empty({children}){return <div className="empty">{children}</div>}
