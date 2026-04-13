import React from 'react';

const QueueOverview = ({ queues }) => {
  if (!queues.length) {
    return (
      <div className="empty-state">
        <h3>No queue data yet</h3>
        <p>Queue metrics will appear once the backend can read SQS attributes.</p>
      </div>
    );
  }

  return (
    <section className="queue-grid">
      {queues.map((queue) => (
        <article key={queue.queueName} className="queue-card">
          <p>{queue.queueName}</p>
          <strong>{queue.visibleMessages}</strong>
          <span>Visible messages</span>
          <div className="queue-meta">
            <span>In flight</span>
            <strong>{queue.inFlightMessages}</strong>
          </div>
        </article>
      ))}
    </section>
  );
};

export default QueueOverview;
