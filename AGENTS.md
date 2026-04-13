# Document Classification System

## Project Structure
- `backend/` - Spring Boot 3.2.3, Java 17, Maven
- `frontend/` - React 18, Vite 5, Tailwind CSS

## Commands

### Backend
```bash
cd backend && mvn spring-boot:run
```
- Runs on port 8080
- Uses H2 in-memory DB by default (no setup required)
- H2 console: `http://localhost:8080/h2-console`

### Frontend
```bash
cd frontend && npm install && npm run dev
```
- Dev server: `http://localhost:5173`

## AWS Integration
- Enabled via `APP_AWS_ENABLED=true` env var
- Bedrock classification enabled via `APP_BEDROCK_ENABLED=true`
- Classification threshold: `CLASSIFICATION_THRESHOLD=0.8`
- Local S3 mock directory: `./local-s3` (when AWS disabled)

## Key Document Types
- INSURANCE_POLICY, CLAIMS_DOCUMENT, MEDICAL_REPORT, INVOICE
- UNKNOWN triggers manual review workflow

## Document Job States
IN_PROGRESS -> REVIEW_REQUIRED/WAITING_TEXTRACT/COMPLETED/FAILED
REVIEW_REQUIRED -> WAITING_TEXTRACT/COMPLETED/REJECTED
WAITING_TEXTRACT -> COMPLETED/FAILED (via SNS callback)

## WebSocket
- Topic: `/topic/results`
- STOMP over SockJS for real-time updates to frontend

## Dependencies
- Lombok for boilerplate reduction
- AWS SDK v2.25.12 for S3, SNS, Textract, Bedrock, Rekognition
