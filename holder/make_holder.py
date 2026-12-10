"""
Makes the STL files for the PartForge Camera phone holder.

The holder is a bridge that stands over the PartForge photo board: two feet beside the
board's long edges, two posts, and a tray across the top that holds a Pixel 9 Pro XL in its
case (81 x 165 x 12.7 mm) screen-up, with a window under the camera bar. The camera ends up
245 mm above the board, looking straight down at its middle, and the board fills the photo.

Assembly frame: z up from the table, origin at the middle of the board, y toward the top of
the board (the end its arrow points to), x across. The board is US Letter, 215.9 x 279.4 mm.

Every part fits the Kobra S1's 250 x 250 x 250 mm bed lying in the orientation written out,
and prints without supports.

Run:  python3 make_holder.py [output folder]
Needs: manifold3d, numpy
"""
import sys
import numpy as np
import manifold3d as m3

H = 245.0            # lens height above the board (top of the tray floor)
FLOOR = 3.0
WALL = 3.0
FLOOR_BOT = H - FLOOR          # 242: also the top of the posts
WALL_TOP = FLOOR_BOT + 12.0    # 254
PHONE_W, PHONE_L = 81.0, 165.0
FIT = 0.5                      # clearance around the phone
POCKET_W, POCKET_L = PHONE_W + 2 * FIT, PHONE_L + 2 * FIT
LENS_FROM_TOP = 24.0           # camera bar centre from the phone's top end, case included
Y_TOP = -LENS_FROM_TOP         # the phone's top end; its body runs toward +y
TOWER_X = 125.0                # post centre line
TOWER_Y = 62.0                 # under the phone's centre of mass, so it doesn't tip
POST_W, POST_D = 16.0, 20.0
KEY_X = 100.0                  # the key on each post that the tray drops onto
KEY_W, KEY_H = 7.6, 9.0
KEY_FIT = 0.2
FOOT_Z = 8.0
TENON = (10.0, 14.0, 14.0)     # x, y, height of the foot's tenon
TENON_FIT = 0.2
BOARD_HALF_W, BOARD_HALF_L = 215.9 / 2, 279.4 / 2
PAPER_FIT = 0.35


def box(x0, x1, y0, y1, z0, z1):
    return m3.Manifold.cube([x1 - x0, y1 - y0, z1 - z0]).translate([x0, y0, z0])


def prism(pts_xy, z0, z1):
    """A polygon in x-y extruded from z0 to z1."""
    pts = list(pts_xy)
    if sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(pts, pts[1:] + pts[:1])) < 0:
        pts.reverse()
    pts_xy = pts
    return m3.Manifold.extrude(m3.CrossSection([pts_xy]), z1 - z0).translate([0, 0, z0])


def profile_xz(pts_xz, y0, y1):
    """A polygon in x-z extruded along y from y0 to y1."""
    # Extrude along z with (x, y=z), then turn it so local y becomes world z.
    pts = [(x, z) for x, z in pts_xz]
    area = sum(a[0] * b[1] - b[0] * a[1] for a, b in zip(pts, pts[1:] + pts[:1]))
    if area < 0:
        pts.reverse()
    sol = m3.Manifold.extrude(m3.CrossSection([pts]), y1 - y0)
    return sol.rotate([90, 0, 0]).translate([0, y1, 0])


def tray():
    x_in = POCKET_W / 2
    x_out = x_in + WALL
    y0_in, y1_in = Y_TOP, Y_TOP + POCKET_L
    y0_out, y1_out = y0_in - WALL, y1_in + WALL
    body = box(-x_out, x_out, y0_out, y1_out, FLOOR_BOT, WALL_TOP)
    body -= box(-x_in, x_in, y0_in, y1_in, H, WALL_TOP + 1)
    # The window under the camera bar, wide enough for any of the lenses.
    body -= box(-36, 36, -22, 16, FLOOR_BOT - 1, H + 1)
    # A finger notch on each long side to lift the phone out, and a gap for the charging cable.
    for s in (-1, 1):
        body -= box(s * x_in - 5 if s > 0 else -x_out - 1, s * x_out + 1 if s > 0 else -x_in + 5,
                    TOWER_Y - 18, TOWER_Y + 18, H + 3, WALL_TOP + 1)
    body -= box(-12, 12, y1_in - 1, y1_out + 1, H + 2, WALL_TOP + 1)
    # The arms out to the posts, with a slot for each post's key.
    arm_y0, arm_y1 = TOWER_Y - 15, TOWER_Y + 15
    for s in (-1, 1):
        a = box(min(s * x_in, s * 110.0), max(s * x_in, s * 110.0), arm_y0, arm_y1, FLOOR_BOT, WALL_TOP)
        # Gussets between the arm and the wall, in plan.
        g1 = prism([(s * x_out, arm_y0 - 25), (s * (x_out + 26), arm_y0), (s * x_out, arm_y0)][::s], FLOOR_BOT, WALL_TOP)
        g2 = prism([(s * x_out, arm_y1 + 25), (s * x_out, arm_y1), (s * (x_out + 26), arm_y1)][::s], FLOOR_BOT, WALL_TOP)
        body += a + g1 + g2
    body -= box(-x_in, x_in, y0_in, y1_in, H, WALL_TOP + 1)   # keep the pocket clear of the arms
    for s in (-1, 1):
        cx = s * KEY_X
        body -= box(cx - KEY_W / 2 - KEY_FIT, cx + KEY_W / 2 + KEY_FIT,
                    TOWER_Y - POST_D / 2 - KEY_FIT, TOWER_Y + POST_D / 2 + KEY_FIT, FLOOR_BOT - 1, WALL_TOP + 1)
    return body


def post():
    """The +x post; the other is the same part turned around."""
    x0, x1 = TOWER_X - POST_W / 2, TOWER_X + POST_W / 2
    y0, y1 = TOWER_Y - POST_D / 2, TOWER_Y + POST_D / 2
    stub_x0 = KEY_X - 8.0
    pts = [
        (x1, FOOT_Z), (x1, FLOOR_BOT),
        (KEY_X + KEY_W / 2, FLOOR_BOT), (KEY_X + KEY_W / 2, FLOOR_BOT + KEY_H - 1.0),
        (KEY_X + KEY_W / 2 - 1.0, FLOOR_BOT + KEY_H), (KEY_X - KEY_W / 2 + 1.0, FLOOR_BOT + KEY_H),
        (KEY_X - KEY_W / 2, FLOOR_BOT + KEY_H - 1.0), (KEY_X - KEY_W / 2, FLOOR_BOT),
        (stub_x0, FLOOR_BOT), (stub_x0, FLOOR_BOT - 12.0),
        (x0 - 22.0, FLOOR_BOT - 12.0),       # gusset under the stub
        (x0, FLOOR_BOT - 50.0), (x0, FOOT_Z),
    ]
    p = profile_xz(pts, y0, y1)
    tx, ty, th = TENON
    p -= box(TOWER_X - tx / 2 - TENON_FIT, TOWER_X + tx / 2 + TENON_FIT,
             TOWER_Y - ty / 2 - TENON_FIT, TOWER_Y + ty / 2 + TENON_FIT, FOOT_Z - 1, FOOT_Z + th + 1.0)
    return p


def foot(side):
    """The foot for side +1 (right of the board) or -1 (left). The two are mirror images."""
    fx0, fx1 = TOWER_X - POST_W / 2, TOWER_X - POST_W / 2 + 30.0
    f = box(fx0, fx1, TOWER_Y - 100, TOWER_Y + 100, 0, FOOT_Z)
    tx, ty, th = TENON
    f += box(TOWER_X - tx / 2, TOWER_X + tx / 2, TOWER_Y - ty / 2, TOWER_Y + ty / 2, FOOT_Z, FOOT_Z + th - 0.5)
    # Stops the board's long edge and its top corner rest against, so the camera ends up over
    # the middle of the board. They are 2 mm tall, low enough not to lift the paper.
    edge = BOARD_HALF_W + PAPER_FIT
    for y in (0.0, 100.0):
        f += box(edge, fx0 + 0.01, y - 3, y + 3, 0, 2)
    f += box(edge - 14, fx0 + 0.01, BOARD_HALF_L + PAPER_FIT, BOARD_HALF_L + PAPER_FIT + 6, 0, 2)
    # A groove across the top at the middle of the board.
    f -= box(fx0 - 1, fx1 + 1, -0.6, 0.6, FOOT_Z - 0.6, FOOT_Z + 1)
    if side < 0:
        f = f.mirror([1, 0, 0])
    return f


def onto_bed(part, rot):
    part = part.rotate(rot)
    lo, hi = np.array(part.bounding_box()[:3]), np.array(part.bounding_box()[3:])
    return part.translate([-lo[0], -lo[1], -lo[2]])


def save(part, path):
    mesh = part.to_mesh()
    v = np.asarray(mesh.vert_properties)[:, :3]
    t = np.asarray(mesh.tri_verts)
    tri = v[t]
    n = np.cross(tri[:, 1] - tri[:, 0], tri[:, 2] - tri[:, 0])
    n /= np.maximum(np.linalg.norm(n, axis=1, keepdims=True), 1e-12)
    rec = np.zeros(len(t), dtype=[("n", "<f4", 3), ("v", "<f4", (3, 3)), ("a", "<u2")])
    rec["n"] = n; rec["v"] = tri
    with open(path, "wb") as fh:
        fh.write(b"PartForge Camera holder".ljust(80, b" "))
        fh.write(np.uint32(len(t)).tobytes())
        fh.write(rec.tobytes())


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "."
    parts = {
        # name: (part, rotation onto the bed, how many to print)
        "holder-tray": (tray(), [0, 0, 0], 1),
        "holder-post": (post(), [90, 0, 0], 2),
        "holder-foot-right": (foot(1), [0, 0, 0], 1),
        "holder-foot-left": (foot(-1), [0, 0, 0], 1),
    }
    report = []
    for name, (p, rot, n) in parts.items():
        assert p.status() == m3.Error.NoError, name
        bed = onto_bed(p, rot)
        b = bed.bounding_box()
        size = [b[3] - b[0], b[4] - b[1], b[5] - b[2]]
        assert max(size) <= 250.0, (name, size)
        save(bed, f"{out}/{name}.stl")
        report.append(f"{name}: print {n}, {size[0]:.0f} x {size[1]:.0f} x {size[2]:.0f} mm, {p.volume() / 1000:.0f} cm3, genus {p.genus()}")
    # The whole holder in place, to check the fit.
    whole = tray() + post() + post().rotate([0, 0, 180]).translate([0, 2 * TOWER_Y, 0]) + foot(1) + foot(-1)
    save(whole, f"{out}/holder-assembled-preview.stl")
    print("\n".join(report))
