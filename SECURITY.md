# Security Policy

## Reporting a Vulnerability

Email: security@example.com (TODO: replace with real contact)

Please report security vulnerabilities privately. Do not open public issues.

## Supported Versions

Currently supporting: main branch

## Security Practices

- JWT access + refresh tokens
- BCrypt password hashing (strength 12)
- Admin 2FA with TOTP
- Rate limiting
- CORS allowlist
- CSP headers
- Input validation

## What Contributors Must Never Commit

- API keys or secrets
- .env files with real credentials
- JWT_SECRET values
- Database passwords
- Private keys
- Access tokens
