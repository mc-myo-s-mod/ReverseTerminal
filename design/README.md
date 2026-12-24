# Reverse Terminal Part Art Workspace

## Files
- `reverse_terminal.bbmodel` — Blockbench project linked directly to the live textures under `common/src/main/resources/assets/reverseterminal/textures/part/`.
- `preview.bat` / `preview.ps1` — Renders a live isometric preview (`preview.png`) in Fluix, Orange, Cyan, and Red straight from the mod's actual JSON models and PNG textures (no need to launch Minecraft).

## Texture Map (`common/src/main/resources/assets/reverseterminal/textures/part/`)
| Texture | Size | Used On | Tint (`tintindex`) | Notes |
|---|---|---|---|---|
| `reverse_terminal_back.png` | 16x16 | Housing back/inner faces (Boxes 1–4) | None | Dark slate metal housing |
| `reverse_terminal_sides.png` | 16x16 | All side edges (Boxes 1–5) | None | Dark steel edge trim |
| `reverse_terminal_frame.png` | 32x32 | Attach front (`z=0`) & Box 2 front rim | None | White frame + top arrow (must not overlap `dark/medium/bright`) |
| `reverse_terminal_dark.png` | 32x32 | Attach front (`z=0`) | `1` (dark) | Cable dark shade |
| `reverse_terminal_medium.png` | 32x32 | Attach front (`z=0`) | `2` (medium) | Cable medium shade |
| `reverse_terminal_bright.png` | 32x32 | Attach front (`z=0`) | `3` (bright) | Cable bright shade |
| `reverse_terminal_front.png` | 32x32 | Item model front only | None | Combined Fluix front for inventory item |
| `reverse_terminal_socket.png` | 16x16 | Box 5 (`z=4..5`) cable face | None | Silver socket (center crystal pixels must stay transparent) |
| `reverse_terminal_socket_core.png` | 16x16 | Box 5 (`z=4..5`) center crystal | `2` (medium) | Must not overlap opaque pixels of `socket.png` |
| `reverse_terminal_socket_item.png` | 16x16 | Item model Box 5 cable face | None | Combined silver + Fluix crystal for inventory item |
| `reverse_terminal_accent.png` | 16x16 | Neck collar & rear flange 1px rim | `3` (bright) | White texture tinted by cable color |
| `reverse_terminal_accent_fluix.png` | 16x16 | Item model neck collar & rear rim | None | Fixed Fluix color for inventory item |
| `reverse_terminal_status_*.png` | 16x16 | Status LED overlay (`z=4..5`) | `1`/`3`/None | `active`, `powered`, `unpowered` |

## Workflow
1. Edit PNGs directly in Aseprite/Photoshop or open `design/reverse_terminal.bbmodel` in Blockbench.
2. Run `design/preview.bat` to inspect `design/preview.png` across 4 cable colors.
3. Run `cmd /c "gradlew.bat :forge-1-20-1:test --tests *RTModelTest* --console=plain"` to verify there are no overlapping opaque pixels on front/socket layers.
