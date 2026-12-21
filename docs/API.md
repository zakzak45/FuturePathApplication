# FuturePath API

## Auth

- POST /api/auth/login
- POST /api/auth/admin/login
- POST /api/auth/register
- POST /api/auth/forgot-password
- POST /api/auth/reset-password
- POST /api/auth/logout
- GET /api/auth/2fa/status
- POST /api/auth/2fa/setup
- POST /api/auth/2fa/verify
- POST /api/auth/2fa/disable

Registration validates the phone number (South African format) and the ID number (13-digit SA ID with Luhn check, or passport). Passwords must be at least 8 characters.

## Students

- GET /api/students/{id}
- GET /api/students/{id}/documents
- POST /api/students/{id}/documents

## Application Requests

- GET /api/application-requests
- GET /api/application-requests/student/{studentId}
- POST /api/application-requests

## Institutions, Courses, Bursaries

- GET /api/institutions
- GET /api/institutions/type/{type}
- GET /api/courses
- GET /api/bursaries

## Payments

- POST /api/payments/checkout/{requestId} (student owner or admin; returns a Stripe checkout URL)
- POST /api/payments/webhook (Stripe webhook; marks the request as paid)

## Admin

- GET /api/admin/students (admin only)
- DELETE /api/admin/students/{id} (admin only)

Status changes send an email and, when configured, an SMS to the student.
