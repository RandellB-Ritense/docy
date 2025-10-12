# Docy UI - React Frontend

This is the React + TypeScript + Vite frontend for the Docy implementation engineer copilot.

## Prerequisites

- Node.js 18+ and npm
- Java 21+ (for the backend)

## Architecture

- **Frontend**: React 18 + TypeScript + Vite (runs on port 5173 in dev mode)
- **Backend**: Spring Boot Kotlin API (runs on port 8082)
- **Agent Core**: Spring Boot service (runs on port 8081)

The frontend proxies `/api` requests to the backend on port 8082, which in turn communicates with agent-core on port 8081.

## Setup

### 1. Install Dependencies

```bash
cd frontend
npm install
```

### 2. Start the Backend

From the `ui-app` directory:

```bash
cd ..
./gradlew bootRun
```

The backend will start on `http://localhost:8082`

Make sure the agent-core service is running on port 8081.

### 3. Start the Frontend Dev Server

In a new terminal, from the `frontend` directory:

```bash
npm run dev
```

The frontend will start on `http://localhost:5173`

## Development

- Frontend dev server: `http://localhost:5173`
- Hot reload is enabled - changes will be reflected immediately
- API requests are proxied to the backend automatically

## Building for Production

```bash
npm run build
```

This creates optimized production files in the `dist` directory.

## Project Structure

```
frontend/
├── src/
│   ├── App.tsx           # Main application component
│   ├── App.css           # Component styles
│   ├── main.tsx          # Application entry point
│   ├── index.css         # Global styles
│   ├── types.ts          # TypeScript type definitions
│   └── useStreamAnswer.ts # Custom hook for SSE streaming
├── index.html            # HTML template
├── vite.config.ts        # Vite configuration
├── tsconfig.json         # TypeScript configuration
└── package.json          # Dependencies
```

## Features

- Project selection from dropdown (fetched from `/api/projects`)
- Question input with multi-line textarea
- Real-time streaming answers via Server-Sent Events (SSE)
- Display of plan, answer, verify steps, and metadata
- Material-UI components for modern UI
- Error handling for connection issues

## API Endpoints

- `GET /api/projects` - Returns list of available projects
- `GET /api/ask/stream?projectId=X&question=Y&traceId=Z` - SSE stream for answers
