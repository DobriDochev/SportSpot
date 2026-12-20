# SportSpot Frontend

Frontend application built with React, TypeScript, and Vite.

## Prerequisites

- Node.js 24.x
- npm

## Getting started

From the repository root:

1. Navigate to the frontend directory: `cd frontend`
2. Install dependencies: `npm install`
3. Create local environment configuration: `Copy-Item .env.example .env`
4. Start the development server: `npm run dev`
5. Open http://localhost:5173

## Environment variables

`VITE_API_BASE_URL` configures the backend API address.

Default value: `http://localhost:8080/api/v1`

The local `.env` file must not be committed to Git. Use `.env.example` as the shared template.

## Available scripts

- `npm run dev` - Start development server.
- `npm run build` - Create production build and check TypeScript.
- `npm run lint` - Run ESLint.
- `npm run preview` - Preview production build.

## Main routes

- `/` - Home
- `/facilities` - Sports facilities
- `/events` - Community events
- `/login` - Login
- `/register` - Registration
- `/owner` - Owner dashboard
- `/complaints` - Complaint form (players only)
- `/admin` - Admin dashboard
- `/invite/:token` - Event invitation
- `*` - Not found

Some pages are placeholders for functionality planned in future development tasks.
