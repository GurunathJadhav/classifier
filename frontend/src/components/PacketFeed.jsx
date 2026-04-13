import React from 'react';

const percent = (value, total) => {
  if (!total) return 0;
  return (value / total) * 100;
};

const PacketFeed = ({ packets }) => {
  if (!packets.length) {
    return (
      <div className="empty-state">
        <h3>No packets yet</h3>
        <p>New packet zips from the S3 incoming folder will appear here.</p>
      </div>
    );
  }

  return (
    <section className="packet-list">
      {packets.map((packet) => (
        <article key={packet.packetId} className="packet-card">
          <div className="packet-head">
            <div>
              <p>{packet.fileName}</p>
              <h3>{packet.status}</h3>
            </div>
            <strong>{packet.totalDocuments} docs</strong>
          </div>
          <div className="packet-bar">
            <span className="segment complete" style={{ width: `${percent(packet.completedDocuments, packet.totalDocuments)}%` }} />
            <span className="segment review" style={{ width: `${percent(packet.reviewDocuments, packet.totalDocuments)}%` }} />
            <span className="segment exception" style={{ width: `${percent(packet.exceptionDocuments, packet.totalDocuments)}%` }} />
            <span className="segment failed" style={{ width: `${percent(packet.failedDocuments, packet.totalDocuments)}%` }} />
          </div>
          <div className="packet-stats">
            <span>Completed {packet.completedDocuments}</span>
            <span>Review {packet.reviewDocuments}</span>
            <span>Exception {packet.exceptionDocuments}</span>
            <span>Failed {packet.failedDocuments}</span>
            <span>Processing {packet.processingDocuments}</span>
          </div>
        </article>
      ))}
    </section>
  );
};

export default PacketFeed;
