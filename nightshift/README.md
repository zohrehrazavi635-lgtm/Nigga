# MIDNIGHT MILE: City Courier

A top-down night-driving game built with Python and pygame-ce. Explore a large city, pick up packages, complete six timed deliveries, collect route bonuses, and build your courier career.

## Windows build

GitHub Actions packages a standalone Windows executable.

1. Open the repository's Actions tab.
2. Select Build Windows Game.
3. Open the latest successful run.
4. Download the Midnight-Mile-Windows artifact.
5. Extract it and run MidnightMile.exe.

## Run from source

Requires Python 3.10+.

    python -m pip install -r requirements.txt
    python main.py

## Controls

| Key | Action |
|---|---|
| W / Up | Accelerate |
| S / Down | Brake / reverse |
| A / Left | Steer left |
| D / Right | Steer right |
| E | Pick up / deliver package |
| Esc | Pause / resume |
| R | Restart while paused |
| Q | Return to title while paused |
| F11 | Toggle fullscreen |

## Features

- Large scrolling city with six named districts
- Vehicle acceleration, braking, reverse, steering and collisions
- Moving traffic
- Six linked delivery jobs with timed drop-offs
- Collectible route bonuses
- Live minimap, destination marker, speed and mission HUD
- Title, pause and completion screens
- Local career save for completed deliveries and best cash
- No external art or audio assets required

## Build

The included GitHub Actions workflow packages a standalone Windows executable with PyInstaller.

## License

MIT
