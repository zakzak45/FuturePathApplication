# FuturePath Architecture

## Overview

FuturePath is a web application for South African learners seeking study and funding support.
It has a React frontend and a Spring Boot backend.

## Components

- Frontend: React 18, Vite, Tailwind CSS, React Router.
- Backend: Spring Boot 3.2, Java 17, Spring Security, Spring Data JPA.
- Database: H2 for development, PostgreSQL for production.
- Authentication: bearer tokens stored as hashed sessions (AuthSession).

## Modules

- Auth: registration, login, logout, two-factor authentication.
- Students: profiles and documents.
- Application requests: student support requests.
- Institutions and courses: seeded reference data.
- Bursaries: funding opportunities.

## Security

- Passwords hashed with BCrypt.
- Session tokens hashed with SHA-256 and stored server side.
- Role-based access control (STUDENT, ADMIN).
- Two-factor authentication (TOTP) available for all accounts.

## Deployment

- Render via render.yaml (Docker backend, static frontend).
