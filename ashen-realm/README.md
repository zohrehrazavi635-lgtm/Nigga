# ASHEN REALM — The Last Ember

A browser-based third-person 3D action RPG prototype with a dark fantasy / soulslike mood.

## Play
Enable GitHub Pages for this repository and set source to **Deploy from a branch → main → / (root)**. Then open:
`/ashen-realm/`

For local testing from the repository root:
```bash
python -m http.server 8000
```
Open `http://localhost:8000/ashen-realm/`.

## Controls
- WASD / arrows: move
- Mouse drag: rotate camera
- J / Enter / ATTACK: attack
- Space / DODGE: dodge
- E / REST: recover at the bonfire
- Touchscreen: movement pad and action buttons

## Tech
- Three.js 0.160 via jsDelivr CDN.
- 3D knight, enemies, ruins, arena and bonfire are generated as real-time meshes.
- `tools/build_knight.py` is an optional procedural asset pipeline using Python + trimesh. Python is not needed to play.
- Original prototype inspired by the broad soulslike genre; no Dark Souls assets are used.
- Internet access is required for the Three.js CDN.