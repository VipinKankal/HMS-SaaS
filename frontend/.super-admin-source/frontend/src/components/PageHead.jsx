


export default function PageHead({ eyebrow, title, description, action }) { return <div className="page-head"><div><div className="eyebrow">{eyebrow || 'HMS SAAS / SUPER_ADMIN'}</div><h1>{title}</h1>{description && <p>{description}</p>}</div>{action && <div className="page-head-action">{action}</div>}</div>; }
