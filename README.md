
# ServerStasis

**A lightweight NeoForge server-only mod that freezes the game tick when no players are online.**

## ❄️ What It Does

ServerStasis automatically:
- **Freezes the server tick** when the last player logs out
- **Unfreezes it** as soon as a player joins again

It uses:
- `/tick freeze` and `/tick unfreeze` commands internally
- A short delay after logout (20 ticks = 1 second) before freezing

## ✅ Features

- Server-only — does **not** require clients to install
- Zero configuration
- Reduces CPU usage when idle
- Works on NeoForge 21.1.194+

## 📦 Installation

1. Drop `serverstasis-1.0.0.jar` into your server’s `mods/` folder.
2. Ensure your server uses **NeoForge 21.1.194+**.
3. Start the server as normal.

No setup needed.

## ⚠️ Requirements

- Minecraft **1.21.1**
- **NeoForge 21.1.194** or higher
- Works with other mods — doesn't touch world data or interfere with gameplay

## 🔄 How It Works

- On server start:
  - If **0 players are online**, the server is frozen.
- When **a player joins**, ticking resumes.
- When **the last player logs out**, it waits 20 ticks and then freezes again.

## 👨‍💻 Author

Created by **Hrodebert81** 
Mod idea, code, and testing by user initiative

## 📖 License

MIT License

---
