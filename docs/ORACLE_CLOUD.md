# Move the backend from Render to Oracle Cloud

This guide moves the Spring Boot backend to an Oracle Cloud Always Free compute instance.
The frontend can stay on Render or move to any static host.

## 1. What you need

- An Oracle Cloud account (free tier is enough).
- The GitHub repo with this project.
- Your Render PostgreSQL data (optional, only if you want to keep it).
- The secret values from `docs/SECRETS.md` (Stripe, mail, SMS, demo accounts).

## 2. Create the compute instance

1. Sign in to Oracle Cloud.
2. Go to **Compute > Instances > Create instance**.
3. Choose an **Always Free** shape:
   - `VM.Standard.A1.Flex` (ARM) is recommended: 1 OCPU and 6 GB RAM free.
   - Or `VM.Standard.E2.1.Micro` (AMD): 1/8 OCPU and 1 GB RAM free.
4. Use **Ubuntu 22.04** as the image.
5. Add your SSH public key.
6. Create the instance and note its public IP.

## 3. Open the firewall ports

In the instance's subnet security list, add ingress rules:

- TCP 22 (SSH) from your IP.
- TCP 80 and 443 (HTTP/HTTPS) from anywhere.
- TCP 8080 from anywhere (only if you do not use a reverse proxy).

Also open the same ports in the Ubuntu firewall later.

## 4. SSH in and install software

```bash
ssh ubuntu@<PUBLIC_IP>
sudo apt update && sudo apt upgrade -y
sudo apt install -y openjdk-21-jdk postgresql postgresql-contrib nginx certbot python3-certbot-nginx ufw
```

Enable the firewall:

```bash
sudo ufw allow OpenSSH
sudo ufw allow 80
sudo ufw allow 443
sudo ufw allow 8080
sudo ufw enable
```

## 5. Set up PostgreSQL

```bash
sudo -u postgres psql
```

Inside psql:

```sql
CREATE USER futurepath WITH PASSWORD 'change-me-strong-password';
CREATE DATABASE futurepathdb OWNER futurepath;
\q
```

Allow local connections (default is fine for same machine). Set the database URL:

```text
jdbc:postgresql://localhost:5432/futurepathdb
```

### Migrate data from Render (optional)

On Render, download a backup of `futurepathapplication-db`, then:

```bash
pg_restore -h localhost -U futurepath -d futurepathdb render-backup.dump
```

If you skip this, the app starts with an empty database.

## 6. Build the backend

On your own machine (or on the VM):

```bash
cd backend
mvn -B package -DskipTests
```

Copy the jar to the VM:

```bash
scp target/futurepath-backend-1.0.0.jar ubuntu@<PUBLIC_IP>:/opt/futurepath/
```

On the VM:

```bash
sudo mkdir -p /opt/futurepath
sudo chown ubuntu:ubuntu /opt/futurepath
```

## 7. Create the environment file

Create `/opt/futurepath/.env`:

```bash
DATABASE_URL=jdbc:postgresql://localhost:5432/futurepathdb
SPRING_JPA_HIBERNATE_DDL_AUTO=update
SPRING_JPA_SHOW_SQL=false
CORS_ALLOWED_ORIGINS=https://your-frontend-url
FRONTEND_URL=https://your-frontend-url
MAIL_HOST=...
MAIL_PORT=587
MAIL_USERNAME=...
MAIL_PASSWORD=...
MAIL_FROM=no-reply@futurepath.co.za
STRIPE_SECRET_KEY=...
STRIPE_WEBHOOK_SECRET=...
SMS_PROVIDER=twilio
TWILIO_ACCOUNT_SID=...
TWILIO_AUTH_TOKEN=...
TWILIO_FROM_NUMBER=...
FUTUREPATH_DEMO_ADMIN_EMAIL=...
FUTUREPATH_DEMO_ADMIN_PASSWORD=...
```

Protect the file:

```bash
chmod 600 /opt/futurepath/.env
```

## 8. Run the backend as a service

Create `/etc/systemd/system/futurepath.service`:

```ini
[Unit]
Description=FuturePath Backend
After=network.target postgresql.service

[Service]
User=ubuntu
WorkingDirectory=/opt/futurepath
EnvironmentFile=/opt/futurepath/.env
ExecStart=/usr/bin/java -jar /opt/futurepath/futurepath-backend-1.0.0.jar
Restart=always
RestartSec=5

[Install]
WantedBy=multi-user.target
```

Enable and start:

```bash
sudo systemctl daemon-reload
sudo systemctl enable futurepath
sudo systemctl start futurepath
sudo systemctl status futurepath
```

Check logs:

```bash
sudo journalctl -u futurepath -f
```

## 9. Add HTTPS with nginx (recommended)

Create `/etc/nginx/sites-available/futurepath`:

```nginx
server {
    listen 80;
    server_name api.yourdomain.com;

    location / {
        proxy_pass http://127.0.0.1:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

Enable and reload:

```bash
sudo ln -s /etc/nginx/sites-available/futurepath /etc/nginx/sites-enabled/
sudo nginx -t
sudo systemctl reload nginx
```

Get a free SSL certificate:

```bash
sudo certbot --nginx -d api.yourdomain.com
```

## 10. Point the frontend to the new backend

Update `VITE_API_BASE_URL` to `https://api.yourdomain.com/api` (or `http://<IP>:8080/api` if no domain).

Rebuild and republish the frontend.

## 11. Update Stripe webhook

In the Stripe dashboard, set the webhook endpoint to:

```text
https://api.yourdomain.com/api/payments/webhook
```

## 12. Stop using Render (optional)

Once the Oracle backend is live and tested, delete the Render web service to avoid duplicate charges.
Keep the Render database until you confirm the migration worked.

## Quick checks

- `curl https://api.yourdomain.com/api/institutions/type/UNIVERSITY` returns 200.
- Register a student and log in.
- Test password reset email.
- Test a Stripe payment in test mode.

## Notes

- Oracle Always Free instances can be reclaimed if idle for 7 days on some shapes; keep the service active.
- Back up PostgreSQL regularly with `pg_dump`.
- Keep secrets in `/opt/futurepath/.env` only, never in Git.