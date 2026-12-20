# Tailor Shop Self-Hosted Server

This is the standalone Node.js + Express + SQLite backend server for the **Tailor Shop** Android app. Because you host it yourself, you have complete control over your database, user accounts, designs, uploaded photos, and customer orders — no Firebase required.

## Quick Start (Local)

```bash
cd backend
npm install
npm start
```

The server starts on `http://localhost:3000`.

- From an **Android Emulator**, enter `http://10.0.2.2:3000/` in the app's **Server Settings** screen.
- From a **physical phone on the same Wi-Fi**, enter `http://<YOUR_COMPUTER_LAN_IP>:3000/`.
- In **production**, deploy to any Node.js host (Railway, Render, Fly.io, DigitalOcean, or a VPS with HTTPS) and enter your `https://` URL.

## First-Time Owner Setup

1. Start the server and open **Tailor Shop** on your phone.
2. Open **Account -> Server Settings**, enter your server URL, and tap **Test Connection**.
3. Switch to **Account -> Register** to create your sister's owner account (name, shop name, email, password, studio phone, and optional WhatsApp/address).
4. Once signed in, use **Studio** to create and edit designs with photos — they immediately appear on every device connected to this server.

## Environment Variables

Copy `.env.example` to `.env` if you want to customize:
- `PORT` (default `3000`)
- `DB_PATH` (default `./data/tailor-shop.db`)
- `UPLOAD_DIR` (default `./uploads`)
- `PUBLIC_BASE_URL` (recommended behind a reverse proxy so photo URLs use your HTTPS domain)
- `CORS_ORIGIN` (optional comma-separated web origins)
