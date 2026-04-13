import React from 'react';
import DocumentCard from './DocumentCard';

const LiveResultFeed = ({ results }) => {
  if (!results.length) {
    return (
      <div className="empty-state">
        <h3>No results yet</h3>
        <p>Upload a packet zip to the S3 incoming folder to populate the live pipeline.</p>
      </div>
    );
  }

  return (
    <section className="results-grid">
      {results.map((result) => (
        <DocumentCard key={result.jobId} result={result} />
      ))}
    </section>
  );
};

export default LiveResultFeed;
