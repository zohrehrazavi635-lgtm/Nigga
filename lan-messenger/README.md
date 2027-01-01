# LanWave
Android LAN messenger prototype. One phone hosts a room on the local Wi-Fi network; other phones connect using its local IP address. No cloud account or internet server is used.

## Included in this first build
- Persian RTL chat interface, chat bubbles and message timestamps
- Host / join by local IP (TCP port 38765)
- Text messages, emoji/sticker quick panel
- Share images, videos and GIFs as attachments
- Share current coordinates (location permission required)
- Simple group polls with selectable options
- Light/dark themes
- Search visible chat history

## Notes
All participants must be on the same Wi-Fi network. The host phone must keep the app open while the room is active. This is a local-network prototype, not Telegram's cloud service: it has no accounts, cloud sync, end-to-end encryption, push notifications, or background server. Only share files and location with people you trust on your local network.
