# OpsLens AI Frontend

Dark, responsive React frontend for the OpsLens AI application monitoring platform.

## Prerequisites

- Node.js 20+
- OpsLens backend running at `http://localhost:8080`

## Setup

```bash
npm install
cp .env.example .env
npm run dev
```

Open `http://localhost:5173`.

## Environment

`VITE_API_BASE_URL=/api/v1`. The Vite development server proxies `/api` requests to `http://localhost:8080`, avoiding browser CORS issues during local development. Restart Vite after changing `.env`.

## Scripts

- `npm run dev` - start Vite
- `npm run build` - type-check and build production assets
- `npm run lint` - run the strict TypeScript check
- `npm run test` - run Vitest and React Testing Library
- `npm run preview` - preview the production build

## Test users

- `admin@opslens.ai / Admin@12345`
- `dev@opslens.ai / DevPass@123`
- `other@opslens.ai / Other@123`

## Structure

The app uses React Router, Axios interceptors, AuthContext, custom data hooks, Tailwind UI components, React Hook Form, Zod, and Sonner notifications.
