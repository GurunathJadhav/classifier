# Document Classification System

An AI-powered document classification and extraction system that automates the processing of documents uploaded to S3.

## 🚀 Overview

This project provides an automated pipeline for classifying documents (e.g., Invoices, ID Cards, Policies) and extracting relevant fields. It leverages AWS Bedrock for intelligent classification and AWS Textract for OCR and structured data extraction.

## 🏗️ Architecture

```mermaid
graph TD
    User["User/System"] -->|Uploads Document| S3["AWS S3 Bucket"]
    S3 -->|Trigger ObjectCreated| SNS["AWS SNS Topic"]
    SNS -->|Notifications| BE["Spring Boot Backend"]
    
    subgraph "Backend Processing"
        BE -->|Download| S3
        BE -->|"Extract Text (OCR)"| Textract["AWS Textract"]
        BE -->|"Classify Document"| Bedrock["AWS Bedrock (Claude)"]
        BE -->|Extract Fields| Bedrock
        BE -->|Store Results| DB["MySQL / H2"]
    end
    
    BE -->|"Real-time Updates"| WebSocket["WebSocket"]
    WebSocket -->|"Live Feed"| FE["React / Vite Frontend"]
    FE -->|Review/Approve| BE
```

## 🛠️ Tech Stack

### Backend
- **Framework**: Java Spring Boot 3.x
- **Infrastructure**: AWS SDK for Java (S3, SNS, Textract, Bedrock)
- **Database**: MySQL (Production), H2 (Development)
- **Communication**: WebSockets for real-time updates
- **Documentation**: Swagger/OpenAPI

### Frontend
- **Framework**: React.js with Vite
- **Styling**: Tailwind CSS
- **State Management**: React Hooks
- **Icons**: Lucide React

## ✨ Core Features

- **Automated Classification**: Uses LLMs (AWS Bedrock) to determine document types automatically.
- **Structured Extraction**: Extracts specific fields (e.g., Invoice Number, Date, Policy Holder) based on document type.
- **Manual Review Workflow**: Documents marked as "UNKNOWN" or requiring high confidence are routed to a manual review queue.
- **Real-time Dashboard**: Live feed of processing status and results via WebSockets.
- **AWS Native**: Seamless integration with S3 events and SNS notifications.

## ☁️ AWS Services Used

- **Amazon S3**: Storage for raw documents and processed results.
- **Amazon SNS**: Event-driven architecture for processing new uploads.
- **Amazon Textract**: High-accuracy OCR for text and form extraction.
- **Amazon Bedrock**: Generative AI for document classification and complex data extraction.

## ⚙️ Setup Instructions

### Backend
1. Navigate to the `backend` directory.
2. Configure AWS credentials in `.env` or application properties.
3. Run with Maven:
   ```bash
   mvn spring-boot:run
   ```

### Frontend
1. Navigate to the `frontend` directory.
2. Install dependencies:
   ```bash
   npm install
   ```
3. Start the development server:
   ```bash
   npm run dev
   ```
