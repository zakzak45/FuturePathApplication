# Secrets management

Do not commit real secrets. `backend/.env.local` is ignored by Git.

For local development, copy `backend/.env.local.example` to `backend/.env.local` and fill in values.

For production, store secrets in a secrets manager such as AWS Secrets Manager, Google Secret Manager, Azure Key Vault, or HashiCorp Vault. Inject them as environment variables (`MAIL_PASSWORD`, `STRIPE_SECRET_KEY`, `TWILIO_AUTH_TOKEN`, etc.) when the app starts. The backend reads all secrets from environment variables, so no code change is needed.