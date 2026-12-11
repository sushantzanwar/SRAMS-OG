import React from 'react';
import RepairPriorityTable from './RepairPriorityTable.jsx';

export default function RepairPriorityPanel({
  records = [],
  totalRoads = 0,
  loading = false,
  error = '',
  onSelectRecord,
}) {
  const showTopCaption = !loading && !error && records.length > 0 && totalRoads > records.length;

  return (
    <section
      className="srams-workspace-card srams-priority-panel"
      aria-labelledby="repair-priority-heading"
    >
      <div className="srams-workspace-header">
        <h2 id="repair-priority-heading" className="srams-workspace-title">
          Repair Priority
        </h2>
      </div>

      {showTopCaption && (
        <p className="srams-drawer-muted" style={{ margin: '0 0 0.5rem 0', fontSize: '0.82rem' }}>
          Showing top {records.length} of {totalRoads} roads
        </p>
      )}

      <RepairPriorityTable
        records={records}
        loading={loading}
        error={error}
        onSelectRecord={onSelectRecord}
      />
    </section>
  );
}
