const titles = {
  branches: 'Branches',
  departments: 'Departments',
  'price-management': 'Price Management',
}

export function HospitalAdminAuxiliaryScreen({ module }) {
  const title = titles[module] || 'Hospital Admin'
  return (
    <main className="page-content">
      <div className="breadcrumbs"><span>Hospital Admin</span><strong>{title}</strong></div>
      <section className="admin-panel" style={{ padding: 24, marginTop: 20 }}>
        <span className="eyebrow">WORKSPACE</span>
        <h2>{title}</h2>
        <p>The original {title} screen was not included in the uploaded ZIP.</p>
        <p className="muted-cell">This placeholder only resolves the missing import. No workflow or business logic has been invented.</p>
      </section>
    </main>
  )
}
