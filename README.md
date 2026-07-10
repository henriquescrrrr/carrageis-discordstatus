# DiscordStatus

Discord server status integration for Minecraft Paper/Purpur servers.  
Everything configured in **one `config.yml`** — no web panel, no external services.

---

## Quick Start

### 1. Build the plugin

```bash
./gradlew shadowJar
# Output: build/libs/DiscordStatus-1.0.jar
```

### 2. Install

Copy `DiscordStatus-1.0.jar` to your server's `plugins/` folder.

### 3. Configure

Start your server once to generate the config, then stop it and edit:

```
plugins/DiscordStatus/config.yml
```

You need to set **three things**:

```yaml
bot:
  token: "YOUR_BOT_TOKEN_HERE"   # from Discord Developer Portal
  guildId: "123456789"           # right-click server → Copy Server ID
  channelId: "123456789"         # right-click channel → Copy Channel ID
```

### 4. Get a bot token

1. Go to [discord.com/developers/applications](https://discord.com/developers/applications)
2. **New Application** → name it whatever you want
3. Go to **Bot** tab → **Reset Token** → copy the token
4. Paste it in `config.yml` under `bot.token`
5. No privileged intents are required — the bot never reads message content, so you can leave
   **Message Content Intent** *off*.
6. Go to **OAuth2** → **URL Generator**:
   - Scopes: `bot`, `applications.commands`
   - Bot Permissions: `Send Messages`, `Embed Links`
7. Copy the generated URL, open it in your browser, and invite the bot to your server

### 5. Start

Start your server. You should see:

```
[DiscordStatus] Starting Discord bot...
[DiscordStatus] Discord bot connected as YourBot!
[DiscordStatus] DiscordStatus enabled successfully!
```

---

## Features

- 🤖 Discord bot starts/stops with the Minecraft server
- 📊 **Single persistent status embed** — edits one message, no spam
- 📝 Lifecycle messages: Starting → Ready ✅ → Shutdown ❌
- 🔧 Maintenance detection (MaintenancePlugin reflection + state.yml fallback)
- 🎮 Discord presence showing player count
- ⚡ `/status` slash command
- 🌍 Localization: en_US + pt_PT
- 🎨 Fully customizable embeds, colors, templates in config.yml

---

## Full config.yml Reference

```yaml
bot:
  token: "YOUR_BOT_TOKEN_HERE"
  guildId: ""
  channelId: ""

server:
  ip: "play.example.com"

features:
  lifecycleMessages: true     # send starting/ready/shutdown messages
  statusEmbed: true           # persistent editable status embed
  showTps: true               # show TPS in embed

intervals:
  presence: 30                # seconds between presence updates
  embed: 30                   # seconds between embed edits
  maintenancePoll: 3          # seconds between maintenance checks

statusMessage:
  mode: "EDIT_EXISTING"       # or "DELETE_AND_REPOST"

lifecycle:
  cleanupMinutes: 0           # auto-delete lifecycle messages (0 = never)

presence:
  template: "with {online}/{max} players"

embed:
  title: "📊 Server Status"
  color: "#00FF00"
  footer: "Last updated"
  thumbnailUrl: ""

templates:
  starting:
    title: "🔄 Server Starting"
    description: "The Minecraft server is starting up..."
    color: "#FFA500"
  ready:
    title: "✅ Server Online"
    description: "The Minecraft server is now open and ready to play!"
    color: "#00FF00"
  stopping:
    title: "❌ Server Closing"
    description: "The Minecraft server is shutting down."
    color: "#FF0000"
  maintenance-on:
    title: "🔧 Maintenance Mode Enabled"
    description: "Maintenance mode.\n**Reason:** {reason}"
    color: "#FF8C00"
  maintenance-off:
    title: "✅ Maintenance Mode Disabled"
    description: "Maintenance over. Welcome back!"
    color: "#00FF00"

language: "en_US"
```

### Placeholders

| Placeholder | Where | Description |
|-------------|-------|-------------|
| `{online}` | presence, templates | Online player count |
| `{max}` | presence, templates | Max players |
| `{tps}` | presence | Server TPS |
| `{server_ip}` | presence, templates | Display IP from config |
| `{reason}` | maintenance templates | Maintenance reason |

---

## Commands

| Command | Permission | Description |
|---------|-----------|-------------|
| `/discordstatus reload` | `discordstatus.admin` | Reload config.yml and reconnect bot |
| `/discordstatus status` | `discordstatus.admin` | Force update the status embed |
| `/discordstatus test` | `discordstatus.admin` | Send a test lifecycle message |

Alias: `/ds`

---

## Maintenance Detection

Automatically detects maintenance mode from **MaintenancePlugin**:

1. **Reflection API** (preferred) — calls `isMaintenanceEnabled()` and `getMaintenanceReason()` on the plugin
2. **state.yml fallback** — reads `plugins/MaintenancePlugin/state.yml`

Console tells you which method is active on startup.

---

## Troubleshooting

| Problem | Fix |
|---------|-----|
| "DiscordStatus is not configured!" | Set `bot.token`, `bot.guildId`, `bot.channelId` in config.yml |
| "Bot token not set" | Paste your token from Discord Developer Portal |
| "Channel ID not set" | Right-click channel → Copy Channel ID |
| Bot connects but no messages | Check channel ID is correct, bot has Send Messages + Embed Links perms |
| "Could not find Discord channel" | Bot isn't in that guild, or channel ID is wrong |
| Status embed spam | Make sure `statusMessage.mode` is `EDIT_EXISTING` (default) |

---

## Requirements

- Paper or Purpur **1.21.x**
- Java **21**
- Discord bot with Send Messages + Embed Links permissions
