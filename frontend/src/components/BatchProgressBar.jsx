import React from 'react';

const BatchProgressBar = ({ total, completed, review, exception, failed }) => {
  const safeTotal = total || 0;
  const completedPct = safeTotal ? (completed / safeTotal) * 100 : 0;
  const reviewPct = safeTotal ? (review / safeTotal) * 100 : 0;
  const exceptionPct = safeTotal ? (exception / safeTotal) * 100 : 0;
  const failedPct = safeTotal ? (failed / safeTotal) * 100 : 0;
  const processing = Math.max(0, safeTotal - completed - review - exception - failed);

  return (
    <div className="batch-progress">
      <div className="batch-progress-header">
        <h3>Document Progress</h3>
        <p>{safeTotal - processing} of {safeTotal} routed</p>
      </div>
      <div className="progress-bar">
        <span className="segment complete" style={{ width: `${completedPct}%` }} />
        <span className="segment review" style={{ width: `${reviewPct}%` }} />
        <span className="segment exception" style={{ width: `${exceptionPct}%` }} />
        <span className="segment failed" style={{ width: `${failedPct}%` }} />
      </div>
      <div className="progress-legend">
        <span><i className="dot complete" /> Completed</span>
        <span><i className="dot review" /> Review</span>
        <span><i className="dot exception" /> Exception</span>
        <span><i className="dot failed" /> Failed</span>
      </div>
    </div>
  );
};

export default BatchProgressBar;
