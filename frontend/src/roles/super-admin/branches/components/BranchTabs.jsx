const tabs = [
  ['ALL', 'All Branches'],
  ['ACTIVE', 'Active'],
  ['APPROVED', 'Approved'],
  ['INACTIVE', 'Inactive'],
  ['NEW_REQUEST', 'New Requests'],
];
export default function BranchTabs({ tab, onChange, visibleTabs }) {
  const displayedTabs = visibleTabs ? tabs.filter(([key]) => visibleTabs.includes(key)) : tabs;
  const activeTab = displayedTabs.some(([key]) => key === tab) ? tab : displayedTabs[0]?.[0];
  return (
    <div className="flex gap-1 overflow-x-auto rounded-xl border border-slate-200 bg-white p-1 shadow-sm">
      {displayedTabs.map(([key, label]) => (
        <button
          key={key}
          onClick={() => onChange(key)}
          className={`whitespace-nowrap rounded-lg px-4 py-2 text-sm font-semibold ${activeTab === key ? 'bg-blue-600 text-white shadow-sm' : 'text-slate-600 hover:bg-slate-100'}`}
        >
          {label}
        </button>
      ))}
    </div>
  );
}
