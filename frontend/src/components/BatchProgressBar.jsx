import React from 'react';

const BatchProgressBar = ({ total, completed, review, failed }) => {
  const safeTotal = total || 0;
  const completedPct = safeTotal ? (completed / safeTotal) * 100 : 0;
  const reviewPct = safeTotal ? (review / safeTotal) * 100 : 0;
  const failedPct = safeTotal ? (failed / safeTotal) * 100 : 0;

  return (
    <div className="batch-progress">
      <div className="batch-progress-header">
        <h3>Batch Progress</h3>
        <p>{completed + review + failed} of {safeTotal} processed</p>
      </div>
      <div className="progress-bar">
        <span className="segment complete" style={{ width: `${completedPct}%` }} />
        <span className="segment review" style={{ width: `${reviewPct}%` }} />
        <span className="segment failed" style={{ width: `${failedPct}%` }} />
      </div>
      <div className="progress-legend">
        <span><i className="dot complete" /> Completed</span>
        <span><i className="dot review" /> Review</span>
        <span><i className="dot failed" /> Failed</span>
      </div>
    </div>
  );
};

export default BatchProgressBar;
