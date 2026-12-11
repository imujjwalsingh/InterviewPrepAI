# InterviewPrep AI: frontend

React 19 + Vite + TypeScript + Tailwind 4, Monaco editor (bundled locally) and STOMP over WebSocket.

| Script | What it does |
|---|---|
| `npm install` | install dependencies |
| `npm run dev` | dev server on http://localhost:5173 (proxies `/api` and `/ws` to `localhost:8080`) |
| `npm run build` | type-check (`tsc -b`) and build to `dist/` |
| `npm run typecheck` | type-check only |
| `npm run preview` | serve the production build locally |

In Docker (`docker compose up`), the image built from `Dockerfile` serves `dist/` with nginx on port 80
(published as 3000) and proxies `/api` and `/ws` to `interview-service:8080`.
