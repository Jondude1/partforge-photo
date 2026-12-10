# Phone holder

A bridge that stands over the PartForge photo board and holds a Pixel 9 Pro XL in its case
(81 x 165 x 12.7 mm) screen-up, camera straight down, 245 mm above the middle of the board.
At that height the whole board fits in the photo with room to spare.

![The holder over the board](holder-preview.png)

## Print

| File | How many | Lay it |
|---|---|---|
| `holder-tray.stl` | 1 | as it comes, flat side down |
| `holder-post.stl` | 2 | as it comes, on its side |
| `holder-foot-right.stl` | 1 | as it comes |
| `holder-foot-left.stl` | 1 | as it comes |

Every part fits the Kobra S1's 250 mm bed and prints without supports. PLA or PETG, 0.2 mm
layers, 4 walls and 25% infill. The posts are 243 mm long, so place them along one side of
the bed. `holder-assembled-preview.stl` is the whole holder in place, for looking at only.

## Put it together

1. Push each post's bottom onto a foot's square peg. The feet are a left and right pair: the
   little stops face the board.
2. Lay the board on the table and stand the feet along its long edges, with the stops touching
   the paper's edges and the end stops at the board's top corners (the end the arrow points to).
3. Drop the tray onto the two posts: the keys on top of the posts go into the slots in the
   tray's arms.
4. Lay the phone in the tray screen-up, its top end (camera end) toward the window, so the
   camera looks down through it.

The tray stands right over the middle of the board, so turning the part between photos needs
nothing moved.

## Change it

`make_holder.py` makes all the files (`python3 make_holder.py .`, needs `manifold3d` and
`numpy`). The phone's size, the clearance and the camera height are at the top of the file.
