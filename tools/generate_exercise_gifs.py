"""Generate 32 lightweight 3D shaded animated exercise GIFs for GymApp."""

from pathlib import Path
import math
import numpy as np
from PIL import Image, ImageDraw

OUT_DIR = Path(__file__).resolve().parents[1] / "app" / "src" / "main" / "assets" / "exercises"
PREVIEW_DIR = Path(
    r"C:\Users\Francisco\.gemini\antigravity\brain\bf78c3d9-e2ad-446d-a28c-42211ea04535\scratch"
)

W, H = 384, 384
FINAL_SIZE = (192, 192)
N_FRAMES = 16
FRAME_MS = 90

BG_COLOR = np.array([14.0, 17.0, 22.0], dtype=np.float32)
BODY_COLOR = np.array([155.0, 165.0, 178.0], dtype=np.float32)
JOINT_COLOR = np.array([196.0, 204.0, 214.0], dtype=np.float32)
HEAD_COLOR = np.array([185.0, 194.0, 206.0], dtype=np.float32)
HIGHLIGHT_COLOR = np.array([56.0, 148.0, 255.0], dtype=np.float32)
BAR_COLOR = np.array([180.0, 190.0, 202.0], dtype=np.float32)
PLATE_COLOR = np.array([48.0, 128.0, 235.0], dtype=np.float32)
BENCH_COLOR = np.array([46.0, 54.0, 66.0], dtype=np.float32)
FRAME_COLOR = np.array([82.0, 90.0, 102.0], dtype=np.float32)
CABLE_COLOR = np.array([140.0, 152.0, 168.0], dtype=np.float32)

LIGHT_DIR = np.array([-0.42, 0.72, 0.55], dtype=np.float32)
LIGHT_DIR /= np.linalg.norm(LIGHT_DIR)
HALF_VEC = LIGHT_DIR + np.array([0.0, 0.0, 1.0], dtype=np.float32)
HALF_VEC /= np.linalg.norm(HALF_VEC)


def v3(x, y, z):
    return np.array([x, y, z], dtype=np.float32)


def lerp(a, b, t):
    return a * (1.0 - t) + b * t


def norm(v):
    n = np.linalg.norm(v)
    return v / n if n > 1e-6 else v3(0.0, 1.0, 0.0)


def make_camera(az_deg=32.0, el_deg=17.0, dist=4.1, target=v3(0.0, 0.92, 0.0)):
    az = math.radians(az_deg)
    el = math.radians(el_deg)
    ca, sa = math.cos(az), math.sin(az)
    ce, se = math.cos(el), math.sin(el)
    # World-to-camera rotation: yaw around Y, then pitch around X.
    ry = np.array([[ca, 0.0, -sa], [0.0, 1.0, 0.0], [sa, 0.0, ca]], dtype=np.float32)
    rx = np.array([[1.0, 0.0, 0.0], [0.0, ce, -se], [0.0, se, ce]], dtype=np.float32)
    rot = rx @ ry
    return rot, dist, target


def project(pt, cam):
    rot, dist, target = cam
    rel = pt - target
    c = rot @ rel
    # Camera looks toward -Z in view space; depth is dist - c[2].
    z = max(0.35, dist - float(c[2]))
    focal = 540.0
    sx = W * 0.5 + float(c[0]) * focal / z
    sy = H * 0.52 - float(c[1]) * focal / z
    scale = focal / z
    return sx, sy, z, scale


def draw_capsule(img, zbuf, cam, p0, p1, r, color, spec_strength=0.35):
    ax, ay, az, sa = project(p0, cam)
    bx, by, bz, sb = project(p1, cam)
    ra = r * sa
    rb = r * sb
    rmax = max(ra, rb)
    x0 = max(0, int(math.floor(min(ax, bx) - rmax - 1)))
    x1 = min(W, int(math.ceil(max(ax, bx) + rmax + 2)))
    y0 = max(0, int(math.floor(min(ay, by) - rmax - 1)))
    y1 = min(H, int(math.ceil(max(ay, by) + rmax + 2)))
    if x1 <= x0 or y1 <= y0:
        return

    xs = np.arange(x0, x1, dtype=np.float32)[None, :]
    ys = np.arange(y0, y1, dtype=np.float32)[:, None]
    dx = bx - ax
    dy = by - ay
    seg_len2 = dx * dx + dy * dy
    if seg_len2 > 1e-4:
        t = np.clip(((xs - ax) * dx + (ys - ay) * dy) / seg_len2, 0.0, 1.0)
    else:
        t = np.zeros_like(xs + ys)

    cx = ax + t * dx
    cy = ay + t * dy
    rt = ra + t * (rb - ra)
    vx = xs - cx
    vy = ys - cy
    dist2 = vx * vx + vy * vy
    mask = dist2 <= (rt * rt)
    if not np.any(mask):
        return

    rt_safe = np.maximum(rt, 1e-4)
    nx = vx / rt_safe
    ny = -vy / rt_safe
    nz = np.sqrt(np.maximum(0.0, 1.0 - nx * nx - ny * ny))

    z_center = az + t * (bz - az)
    z_hit = z_center - nz * r

    sub_z = zbuf[y0:y1, x0:x1]
    vis = mask & (z_hit < sub_z)
    if not np.any(vis):
        return

    ndotl = np.maximum(0.0, nx * LIGHT_DIR[0] + ny * LIGHT_DIR[1] + nz * LIGHT_DIR[2])
    ndoth = np.maximum(0.0, nx * HALF_VEC[0] + ny * HALF_VEC[1] + nz * HALF_VEC[2])
    rim = np.power(1.0 - nz, 2.2) * 0.18
    shade = 0.28 + 0.72 * ndotl + rim
    spec = spec_strength * np.power(ndoth, 22.0) * 255.0

    shaded = np.clip(
        color[None, None, :] * shade[:, :, None] + spec[:, :, None],
        0.0,
        255.0,
    )
    sub_img = img[y0:y1, x0:x1]
    sub_img[vis] = shaded[vis]
    sub_z[vis] = z_hit[vis]


def draw_sphere(img, zbuf, cam, center, r, color, spec_strength=0.35):
    draw_capsule(img, zbuf, cam, center, center, r, color, spec_strength)


def draw_floor_and_shadow(cam, shadow_center=v3(0.0, 0.0, 0.0), shadow_rx=0.45, shadow_rz=0.32):
    base = Image.new("RGB", (W, H), (14, 17, 22))
    draw = ImageDraw.Draw(base)
    # Perspective gym floor grid.
    grid_pts = [-1.4, -0.7, 0.0, 0.7, 1.4]
    for g in grid_pts:
        x0, y0, _, _ = project(v3(g, 0.0, -1.4), cam)
        x1, y1, _, _ = project(v3(g, 0.0, 1.4), cam)
        draw.line((x0, y0, x1, y1), fill=(26, 32, 42), width=1)
        x2, y2, _, _ = project(v3(-1.4, 0.0, g), cam)
        x3, y3, _, _ = project(v3(1.4, 0.0, g), cam)
        draw.line((x2, y2, x3, y3), fill=(26, 32, 42), width=1)

    # Projected elliptical contact shadow on the floor.
    poly = []
    for k in range(20):
        ang = 2.0 * math.pi * k / 20.0
        px = shadow_center[0] + shadow_rx * math.cos(ang)
        pz = shadow_center[2] + shadow_rz * math.sin(ang)
        sx, sy, _, _ = project(v3(px, 0.005, pz), cam)
        poly.append((sx, sy))
    draw.polygon(poly, fill=(8, 10, 14))
    return np.array(base, dtype=np.float32)


def draw_barbell(img, zbuf, cam, left_hand, right_hand, bar_ext=0.42, plate_r=0.17):
    axis = norm(right_hand - left_hand)
    p_left = left_hand - axis * bar_ext
    p_right = right_hand + axis * bar_ext
    draw_capsule(img, zbuf, cam, p_left, p_right, 0.017, BAR_COLOR, 0.55)
    for sign, end in ((-1.0, p_left), (1.0, p_right)):
        inward = end - sign * axis * 0.07
        draw_capsule(img, zbuf, cam, inward, inward + sign * axis * 0.035, plate_r, PLATE_COLOR, 0.45)
        draw_capsule(
            img,
            zbuf,
            cam,
            inward + sign * axis * 0.04,
            inward + sign * axis * 0.065,
            plate_r * 0.76,
            FRAME_COLOR,
            0.35,
        )


def draw_dumbbell(img, zbuf, cam, hand, axis_dir=v3(0.0, 0.0, 1.0)):
    ax = norm(axis_dir)
    p0 = hand - ax * 0.11
    p1 = hand + ax * 0.11
    draw_capsule(img, zbuf, cam, p0, p1, 0.016, BAR_COLOR, 0.5)
    draw_capsule(img, zbuf, cam, p0 - ax * 0.035, p0, 0.055, PLATE_COLOR, 0.4)
    draw_capsule(img, zbuf, cam, p1, p1 + ax * 0.035, 0.055, PLATE_COLOR, 0.4)


def draw_bench(img, zbuf, cam, y_top=0.45, incline_deg=0.0, z_center=0.0):
    ang = math.radians(incline_deg)
    # Seat / flat base + backrest + legs.
    draw_capsule(img, zbuf, cam, v3(-0.12, 0.0, z_center - 0.38), v3(-0.12, y_top, z_center - 0.38), 0.025, FRAME_COLOR)
    draw_capsule(img, zbuf, cam, v3(0.12, 0.0, z_center - 0.38), v3(0.12, y_top, z_center - 0.38), 0.025, FRAME_COLOR)
    draw_capsule(img, zbuf, cam, v3(-0.12, 0.0, z_center + 0.38), v3(-0.12, y_top, z_center + 0.38), 0.025, FRAME_COLOR)
    draw_capsule(img, zbuf, cam, v3(0.12, 0.0, z_center + 0.38), v3(0.12, y_top, z_center + 0.38), 0.025, FRAME_COLOR)
    if incline_deg > 1.0:
        draw_capsule(img, zbuf, cam, v3(0.0, y_top, z_center - 0.05), v3(0.0, y_top, z_center + 0.25), 0.12, BENCH_COLOR, 0.2)
        back_end = v3(0.0, y_top + 0.68 * math.sin(ang), z_center - 0.05 - 0.68 * math.cos(ang))
        draw_capsule(img, zbuf, cam, v3(0.0, y_top, z_center - 0.05), back_end, 0.12, BENCH_COLOR, 0.2)
    else:
        draw_capsule(img, zbuf, cam, v3(0.0, y_top, z_center - 0.52), v3(0.0, y_top, z_center + 0.52), 0.13, BENCH_COLOR, 0.2)


def draw_pullup_rack(img, zbuf, cam, bar_y=2.05, bar_z=0.0):
    draw_capsule(img, zbuf, cam, v3(-0.52, 0.0, bar_z), v3(-0.52, bar_y, bar_z), 0.028, FRAME_COLOR)
    draw_capsule(img, zbuf, cam, v3(0.52, 0.0, bar_z), v3(0.52, bar_y, bar_z), 0.028, FRAME_COLOR)
    draw_capsule(img, zbuf, cam, v3(-0.54, bar_y, bar_z), v3(0.54, bar_y, bar_z), 0.022, BAR_COLOR, 0.55)


def draw_cable_tower(img, zbuf, cam, pulley_pt, handle_pts, tower_z=-0.85, tower_x=0.0):
    draw_capsule(img, zbuf, cam, v3(tower_x, 0.0, tower_z), v3(tower_x, 2.05, tower_z), 0.032, FRAME_COLOR)
    draw_capsule(img, zbuf, cam, v3(tower_x - 0.22, 0.0, tower_z), v3(tower_x + 0.22, 0.0, tower_z), 0.026, FRAME_COLOR)
    draw_sphere(img, zbuf, cam, pulley_pt, 0.04, PLATE_COLOR, 0.45)
    for hp in handle_pts:
        draw_capsule(img, zbuf, cam, pulley_pt, hp, 0.008, CABLE_COLOR, 0.2)


def solve_ik_2bone(root, target, l1, l2, bend_hint):
    """Analytic 2-bone IK solver in 3D."""
    diff = target - root
    d = float(np.linalg.norm(diff))
    d = max(0.05, min(d, l1 + l2 - 0.01))
    dir_v = diff / max(float(np.linalg.norm(diff)), 1e-6)
    cos_a = max(-1.0, min(1.0, (l1 * l1 + d * d - l2 * l2) / (2.0 * l1 * d)))
    sin_a = math.sqrt(max(0.0, 1.0 - cos_a * cos_a))
    # Orthogonalize bend_hint against dir_v.
    ortho = bend_hint - dir_v * float(np.dot(bend_hint, dir_v))
    if np.linalg.norm(ortho) < 1e-5:
        ortho = v3(0.0, 0.0, 1.0)
    else:
        ortho = norm(ortho)
    mid = root + dir_v * (l1 * cos_a) + ortho * (l1 * sin_a)
    return mid


def default_standing_pose(hip_y=0.92, torso_lean_deg=0.0, knee_flex=0.0, shoulder_w=0.20):
    lean = math.radians(torso_lean_deg)
    pelvis = v3(0.0, hip_y, 0.0)
    up_t = v3(0.0, math.cos(lean), math.sin(lean))
    mid_spine = pelvis + up_t * 0.24
    chest = pelvis + up_t * 0.48
    neck = pelvis + up_t * 0.58
    head = pelvis + up_t * 0.72

    l_hip = pelvis + v3(-0.10, -0.02, 0.0)
    r_hip = pelvis + v3(0.10, -0.02, 0.0)
    l_ankle = v3(-0.12, 0.05, 0.0)
    r_ankle = v3(0.12, 0.05, 0.0)
    l_knee = solve_ik_2bone(l_hip, l_ankle, 0.43, 0.43, v3(-0.04, 0.0, 1.0))
    r_knee = solve_ik_2bone(r_hip, r_ankle, 0.43, 0.43, v3(0.04, 0.0, 1.0))

    l_sh = chest + v3(-shoulder_w, 0.04, 0.0)
    r_sh = chest + v3(shoulder_w, 0.04, 0.0)
    l_wrist = l_sh + v3(-0.05, -0.50, 0.05)
    r_wrist = r_sh + v3(0.05, -0.50, 0.05)
    l_elbow = solve_ik_2bone(l_sh, l_wrist, 0.28, 0.26, v3(-0.2, 0.0, -1.0))
    r_elbow = solve_ik_2bone(r_sh, r_wrist, 0.28, 0.26, v3(0.2, 0.0, -1.0))

    return {
        "pelvis": pelvis,
        "mid_spine": mid_spine,
        "chest": chest,
        "neck": neck,
        "head": head,
        "l_sh": l_sh,
        "r_sh": r_sh,
        "l_elbow": l_elbow,
        "r_elbow": r_elbow,
        "l_wrist": l_wrist,
        "r_wrist": r_wrist,
        "l_hip": l_hip,
        "r_hip": r_hip,
        "l_knee": l_knee,
        "r_knee": r_knee,
        "l_ankle": l_ankle,
        "r_ankle": r_ankle,
    }


def apply_arms_ik(pose, l_target, r_target, l_hint=v3(-0.4, -0.2, -0.7), r_hint=v3(0.4, -0.2, -0.7)):
    pose["l_wrist"] = l_target
    pose["r_wrist"] = r_target
    pose["l_elbow"] = solve_ik_2bone(pose["l_sh"], l_target, 0.29, 0.27, l_hint)
    pose["r_elbow"] = solve_ik_2bone(pose["r_sh"], r_target, 0.29, 0.27, r_hint)


def apply_legs_ik(pose, l_ankle, r_ankle, l_hint=v3(-0.08, 0.1, 1.0), r_hint=v3(0.08, 0.1, 1.0)):
    pose["l_ankle"] = l_ankle
    pose["r_ankle"] = r_ankle
    pose["l_knee"] = solve_ik_2bone(pose["l_hip"], l_ankle, 0.44, 0.44, l_hint)
    pose["r_knee"] = solve_ik_2bone(pose["r_hip"], r_ankle, 0.44, 0.44, r_hint)


def render_pose(cam, pose, muscle_group, extra_fn=None, shadow_center=v3(0.0, 0.0, 0.0)):
    img = draw_floor_and_shadow(cam, shadow_center=shadow_center)
    zbuf = np.full((H, W), 1e6, dtype=np.float32)

    hl_chest = HIGHLIGHT_COLOR if muscle_group == "Chest" else BODY_COLOR
    hl_back = HIGHLIGHT_COLOR if muscle_group == "Back" else BODY_COLOR
    hl_core = HIGHLIGHT_COLOR if muscle_group == "Core" else BODY_COLOR
    hl_glute = HIGHLIGHT_COLOR if muscle_group == "Glutes" else BODY_COLOR
    hl_quad = HIGHLIGHT_COLOR if muscle_group in ("Legs", "Glutes") else BODY_COLOR
    hl_calf = HIGHLIGHT_COLOR if muscle_group == "Legs" else BODY_COLOR
    hl_sh = HIGHLIGHT_COLOR if muscle_group == "Shoulders" else JOINT_COLOR
    hl_arm = HIGHLIGHT_COLOR if muscle_group == "Arms" else BODY_COLOR
    hl_upper_arm = HIGHLIGHT_COLOR if muscle_group in ("Arms", "Chest", "Back", "Shoulders") else BODY_COLOR

    # Torso & head
    draw_capsule(img, zbuf, cam, pose["pelvis"], pose["mid_spine"], 0.105, hl_glute if muscle_group == "Glutes" else hl_core)
    draw_capsule(img, zbuf, cam, pose["mid_spine"], pose["chest"], 0.125, hl_chest if muscle_group == "Chest" else hl_back)
    draw_capsule(img, zbuf, cam, pose["chest"], pose["neck"], 0.055, BODY_COLOR)
    draw_sphere(img, zbuf, cam, pose["head"], 0.105, HEAD_COLOR, 0.4)

    # Shoulders & arms
    for side in ("l", "r"):
        sh = pose[f"{side}_sh"]
        el = pose[f"{side}_elbow"]
        wr = pose[f"{side}_wrist"]
        draw_sphere(img, zbuf, cam, sh, 0.068, hl_sh)
        draw_capsule(img, zbuf, cam, sh, el, 0.052, hl_upper_arm)
        draw_sphere(img, zbuf, cam, el, 0.044, JOINT_COLOR)
        draw_capsule(img, zbuf, cam, el, wr, 0.042, hl_arm)
        draw_sphere(img, zbuf, cam, wr, 0.036, JOINT_COLOR)

    # Pelvis & legs
    for side in ("l", "r"):
        hp = pose[f"{side}_hip"]
        kn = pose[f"{side}_knee"]
        ak = pose[f"{side}_ankle"]
        draw_sphere(img, zbuf, cam, hp, 0.068, hl_glute if muscle_group == "Glutes" else BODY_COLOR)
        draw_capsule(img, zbuf, cam, hp, kn, 0.068, hl_quad)
        draw_sphere(img, zbuf, cam, kn, 0.054, JOINT_COLOR)
        draw_capsule(img, zbuf, cam, kn, ak, 0.048, hl_calf)
        draw_capsule(img, zbuf, cam, ak, ak + v3(0.0, -0.02, 0.10), 0.038, FRAME_COLOR)

    if extra_fn is not None:
        extra_fn(img, zbuf, cam, pose)

    return np.clip(img, 0, 255).astype(np.uint8)


# --- Exercise kinematics (phase s in [0, 1], 0 = start, 1 = peak contraction) ---

def pose_bench_press(s):
    # Supine on bench along Z axis (head toward -Z, knees toward +Z).
    y_b = 0.56
    pose = {
        "pelvis": v3(0.0, y_b, 0.05),
        "mid_spine": v3(0.0, y_b + 0.02, -0.18),
        "chest": v3(0.0, y_b + 0.04, -0.40),
        "neck": v3(0.0, y_b + 0.02, -0.52),
        "head": v3(0.0, y_b + 0.03, -0.66),
        "l_sh": v3(-0.20, y_b + 0.05, -0.40),
        "r_sh": v3(0.20, y_b + 0.05, -0.40),
        "l_hip": v3(-0.10, y_b - 0.01, 0.08),
        "r_hip": v3(0.10, y_b - 0.01, 0.08),
        "l_knee": v3(-0.18, y_b - 0.05, 0.48),
        "r_knee": v3(0.18, y_b - 0.05, 0.48),
        "l_ankle": v3(-0.18, 0.05, 0.54),
        "r_ankle": v3(0.18, 0.05, 0.54),
    }
    bar_y = lerp(y_b + 0.18, y_b + 0.58, s)
    apply_arms_ik(
        pose,
        v3(-0.29, bar_y, -0.34),
        v3(0.29, bar_y, -0.34),
        v3(-0.8, -0.4, 0.2),
        v3(0.8, -0.4, 0.2),
    )

    def extra(img, zbuf, cam, p):
        draw_bench(img, zbuf, cam, y_top=y_b - 0.06, incline_deg=0.0, z_center=-0.2)
        draw_barbell(img, zbuf, cam, p["l_wrist"], p["r_wrist"])

    return make_camera(38, 22, 3.6, v3(0.0, 0.65, -0.1)), pose, extra, v3(0.0, 0.0, -0.1)


def pose_incline_db_press(s):
    y_b = 0.50
    ang = math.radians(38.0)
    up = v3(0.0, math.sin(ang), -math.cos(ang))
    pelvis = v3(0.0, y_b, 0.08)
    pose = {
        "pelvis": pelvis,
        "mid_spine": pelvis + up * 0.23,
        "chest": pelvis + up * 0.46,
        "neck": pelvis + up * 0.57,
        "head": pelvis + up * 0.71,
        "l_hip": pelvis + v3(-0.10, -0.02, 0.03),
        "r_hip": pelvis + v3(0.10, -0.02, 0.03),
        "l_knee": v3(-0.17, y_b - 0.08, 0.45),
        "r_knee": v3(0.17, y_b - 0.08, 0.45),
        "l_ankle": v3(-0.17, 0.05, 0.52),
        "r_ankle": v3(0.17, 0.05, 0.52),
    }
    pose["l_sh"] = pose["chest"] + v3(-0.20, 0.02, 0.04)
    pose["r_sh"] = pose["chest"] + v3(0.20, 0.02, 0.04)
    l_t = pose["l_sh"] + v3(lerp(-0.10, 0.03, s), lerp(0.14, 0.48, s), lerp(0.12, 0.14, s))
    r_t = pose["r_sh"] + v3(lerp(0.10, -0.03, s), lerp(0.14, 0.48, s), lerp(0.12, 0.14, s))
    apply_arms_ik(pose, l_t, r_t, v3(-0.7, -0.3, -0.3), v3(0.7, -0.3, -0.3))

    def extra(img, zbuf, cam, p):
        draw_bench(img, zbuf, cam, y_top=y_b - 0.05, incline_deg=38.0, z_center=0.1)
        draw_dumbbell(img, zbuf, cam, p["l_wrist"], v3(1.0, 0.0, 0.2))
        draw_dumbbell(img, zbuf, cam, p["r_wrist"], v3(1.0, 0.0, -0.2))

    return make_camera(36, 18, 3.6, v3(0.0, 0.75, 0.0)), pose, extra, v3(0.0, 0.0, 0.1)


def pose_cable_fly(s):
    pose = default_standing_pose(hip_y=0.90, torso_lean_deg=12.0)
    pose["l_ankle"] = v3(-0.15, 0.05, -0.18)
    pose["r_ankle"] = v3(0.15, 0.05, 0.22)
    apply_legs_ik(pose, pose["l_ankle"], pose["r_ankle"])
    spread = lerp(0.56, 0.07, s)
    fwd = lerp(0.10, 0.44, s)
    l_t = pose["chest"] + v3(-spread, -0.06, fwd)
    r_t = pose["chest"] + v3(spread, -0.06, fwd)
    apply_arms_ik(pose, l_t, r_t, v3(-0.4, 0.0, -0.7), v3(0.4, 0.0, -0.7))

    def extra(img, zbuf, cam, p):
        draw_cable_tower(img, zbuf, cam, v3(-0.85, 1.45, -0.35), [p["l_wrist"]], -0.35, -0.85)
        draw_cable_tower(img, zbuf, cam, v3(0.85, 1.45, -0.35), [p["r_wrist"]], -0.35, 0.85)

    return make_camera(22, 16, 4.1, v3(0.0, 0.95, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_push_up(s):
    body_lift = lerp(0.19, 0.47, s)
    ankle_y = 0.08
    l_sh = v3(-0.19, body_lift, 0.36)
    r_sh = v3(0.19, body_lift, 0.36)
    chest = v3(0.0, body_lift, 0.36)
    pelvis = v3(0.0, lerp(0.16, 0.30, s), -0.12)
    pose = {
        "pelvis": pelvis,
        "mid_spine": lerp(pelvis, chest, 0.5),
        "chest": chest,
        "neck": chest + v3(0.0, 0.03, 0.11),
        "head": chest + v3(0.0, 0.06, 0.24),
        "l_sh": l_sh,
        "r_sh": r_sh,
        "l_hip": pelvis + v3(-0.09, -0.02, 0.0),
        "r_hip": pelvis + v3(0.09, -0.02, 0.0),
        "l_knee": lerp(pelvis + v3(-0.10, -0.02, 0.0), v3(-0.11, ankle_y, -0.68), 0.52),
        "r_knee": lerp(pelvis + v3(0.10, -0.02, 0.0), v3(0.11, ankle_y, -0.68), 0.52),
        "l_ankle": v3(-0.11, ankle_y, -0.68),
        "r_ankle": v3(0.11, ankle_y, -0.68),
    }
    apply_arms_ik(
        pose,
        v3(-0.24, 0.04, 0.36),
        v3(0.24, 0.04, 0.36),
        v3(-0.6, 0.5, -0.5),
        v3(0.6, 0.5, -0.5),
    )
    return make_camera(38, 20, 3.6, v3(0.0, 0.35, -0.1)), pose, None, v3(0.0, 0.0, -0.1)


def pose_chest_dips(s):
    y_off = lerp(-0.28, 0.04, s)
    pose = default_standing_pose(hip_y=0.98 + y_off, torso_lean_deg=18.0)
    apply_legs_ik(pose, v3(-0.11, 0.34 + y_off, -0.24), v3(0.11, 0.34 + y_off, -0.24), v3(-0.05, 0.0, 1.0), v3(0.05, 0.0, 1.0))
    apply_arms_ik(pose, v3(-0.28, 1.05, 0.02), v3(0.28, 1.05, 0.02), v3(-0.3, 0.2, -0.9), v3(0.3, 0.2, -0.9))

    def extra(img, zbuf, cam, p):
        draw_capsule(img, zbuf, cam, v3(-0.29, 0.0, -0.25), v3(-0.29, 1.05, -0.25), 0.024, FRAME_COLOR)
        draw_capsule(img, zbuf, cam, v3(0.29, 0.0, -0.25), v3(0.29, 1.05, -0.25), 0.024, FRAME_COLOR)
        draw_capsule(img, zbuf, cam, v3(-0.29, 1.05, -0.35), v3(-0.29, 1.05, 0.35), 0.024, BAR_COLOR)
        draw_capsule(img, zbuf, cam, v3(0.29, 1.05, -0.35), v3(0.29, 1.05, 0.35), 0.024, BAR_COLOR)

    return make_camera(34, 16, 4.0, v3(0.0, 0.95, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_deadlift(s):
    lean = lerp(52.0, 4.0, s)
    hip_y = lerp(0.72, 0.92, s)
    pose = default_standing_pose(hip_y=hip_y, torso_lean_deg=lean)
    pose["pelvis"] += v3(0.0, 0.0, lerp(-0.16, 0.0, s))
    shift = pose["pelvis"] - v3(0.0, hip_y, 0.0)
    for k in ("mid_spine", "chest", "neck", "head", "l_sh", "r_sh", "l_hip", "r_hip"):
        pose[k] += shift
    apply_legs_ik(pose, v3(-0.14, 0.05, 0.05), v3(0.14, 0.05, 0.05))
    bar_y = lerp(0.22, 0.78, s)
    bar_z = lerp(0.18, 0.16, s)
    apply_arms_ik(pose, v3(-0.24, bar_y, bar_z), v3(0.24, bar_y, bar_z))

    def extra(img, zbuf, cam, p):
        draw_barbell(img, zbuf, cam, p["l_wrist"], p["r_wrist"], plate_r=0.18)

    return make_camera(38, 16, 4.0, v3(0.0, 0.85, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_barbell_row(s):
    pose = default_standing_pose(hip_y=0.82, torso_lean_deg=54.0)
    pose["pelvis"] += v3(0.0, 0.0, -0.14)
    for k in ("mid_spine", "chest", "neck", "head", "l_sh", "r_sh", "l_hip", "r_hip"):
        pose[k] += v3(0.0, 0.0, -0.14)
    apply_legs_ik(pose, v3(-0.14, 0.05, 0.02), v3(0.14, 0.05, 0.02))
    bar_y = lerp(0.55, 0.85, s)
    bar_z = lerp(0.30, 0.12, s)
    apply_arms_ik(pose, v3(-0.25, bar_y, bar_z), v3(0.25, bar_y, bar_z), v3(-0.2, 0.4, -0.8), v3(0.2, 0.4, -0.8))

    def extra(img, zbuf, cam, p):
        draw_barbell(img, zbuf, cam, p["l_wrist"], p["r_wrist"], plate_r=0.15)

    return make_camera(38, 17, 3.9, v3(0.0, 0.82, 0.05)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_lat_pulldown(s):
    pose = default_standing_pose(hip_y=0.52, torso_lean_deg=-10.0)
    apply_legs_ik(pose, v3(-0.14, 0.05, 0.36), v3(0.14, 0.05, 0.36), v3(-0.05, 0.5, 1.0), v3(0.05, 0.5, 1.0))
    bar_y = lerp(1.66, 1.08, s)
    apply_arms_ik(pose, v3(-0.34, bar_y, 0.06), v3(0.34, bar_y, 0.06), v3(-0.6, -0.2, -0.4), v3(0.6, -0.2, -0.4))

    def extra(img, zbuf, cam, p):
        draw_bench(img, zbuf, cam, y_top=0.45, incline_deg=0.0, z_center=0.0)
        pulley = v3(0.0, 2.02, 0.06)
        draw_cable_tower(img, zbuf, cam, pulley, [0.5 * (p["l_wrist"] + p["r_wrist"])], -0.42, 0.0)
        draw_capsule(img, zbuf, cam, p["l_wrist"] - v3(0.12, 0.0, 0.0), p["r_wrist"] + v3(0.12, 0.0, 0.0), 0.018, BAR_COLOR, 0.5)

    return make_camera(34, 16, 4.1, v3(0.0, 1.05, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_pull_up(s):
    y_lift = lerp(0.0, 0.42, s)
    pose = default_standing_pose(hip_y=0.92 + y_lift, torso_lean_deg=-6.0)
    apply_legs_ik(pose, v3(-0.11, 0.16 + y_lift, -0.14), v3(0.11, 0.16 + y_lift, -0.14), v3(-0.04, 0.0, 1.0), v3(0.04, 0.0, 1.0))
    apply_arms_ik(pose, v3(-0.30, 2.04, 0.0), v3(0.30, 2.04, 0.0), v3(-0.5, -0.2, 0.4), v3(0.5, -0.2, 0.4))

    def extra(img, zbuf, cam, p):
        draw_pullup_rack(img, zbuf, cam, bar_y=2.06, bar_z=0.0)

    return make_camera(30, 15, 4.3, v3(0.0, 1.15, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_seated_cable_row(s):
    pose = default_standing_pose(hip_y=0.50, torso_lean_deg=lerp(18.0, -4.0, s))
    apply_legs_ik(pose, v3(-0.14, 0.40, 0.72), v3(0.14, 0.40, 0.72), v3(-0.04, 0.8, 0.3), v3(0.04, 0.8, 0.3))
    hz = lerp(0.62, 0.16, s)
    hy = lerp(0.84, 0.78, s)
    apply_arms_ik(pose, v3(-0.10, hy, hz), v3(0.10, hy, hz), v3(-0.3, 0.0, -0.8), v3(0.3, 0.0, -0.8))

    def extra(img, zbuf, cam, p):
        draw_bench(img, zbuf, cam, y_top=0.43, incline_deg=0.0, z_center=-0.05)
        pulley = v3(0.0, 0.76, 1.05)
        draw_cable_tower(img, zbuf, cam, pulley, [0.5 * (p["l_wrist"] + p["r_wrist"])], 1.1, 0.0)

    return make_camera(42, 18, 4.0, v3(0.0, 0.72, 0.35)), pose, extra, v3(0.0, 0.0, 0.1)


def pose_db_row(s):
    # Right arm rows dumbbell while left hand supports on bench.
    pose = default_standing_pose(hip_y=0.78, torso_lean_deg=65.0)
    pose["pelvis"] += v3(0.05, 0.0, -0.18)
    for k in ("mid_spine", "chest", "neck", "head", "l_sh", "r_sh", "l_hip", "r_hip"):
        pose[k] += v3(0.05, 0.0, -0.18)
    apply_legs_ik(pose, v3(-0.12, 0.46, -0.12), v3(0.22, 0.05, -0.05))
    r_y = lerp(0.36, 0.80, s)
    apply_arms_ik(pose, v3(-0.12, 0.48, 0.25), v3(0.26, r_y, 0.16), v3(-0.3, 0.4, 0.4), v3(0.3, 0.4, -0.8))

    def extra(img, zbuf, cam, p):
        draw_bench(img, zbuf, cam, y_top=0.44, incline_deg=0.0, z_center=0.0)
        draw_dumbbell(img, zbuf, cam, p["r_wrist"], v3(0.0, 0.0, 1.0))

    return make_camera(48, 20, 3.8, v3(0.05, 0.72, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_back_squat(s):
    hip_y = lerp(0.92, 0.50, s)
    lean = lerp(8.0, 30.0, s)
    pose = default_standing_pose(hip_y=hip_y, torso_lean_deg=lean)
    pose["pelvis"] += v3(0.0, 0.0, lerp(0.0, -0.18, s))
    shift = v3(0.0, 0.0, lerp(0.0, -0.18, s))
    for k in ("mid_spine", "chest", "neck", "head", "l_sh", "r_sh", "l_hip", "r_hip"):
        pose[k] += shift
    apply_legs_ik(pose, v3(-0.16, 0.05, 0.04), v3(0.16, 0.05, 0.04), v3(-0.08, 0.2, 1.0), v3(0.08, 0.2, 1.0))
    bar_c = pose["chest"] + v3(0.0, 0.07, -0.09)
    apply_arms_ik(pose, bar_c + v3(-0.31, 0.0, 0.0), bar_c + v3(0.31, 0.0, 0.0), v3(-0.4, -0.5, -0.6), v3(0.4, -0.5, -0.6))

    def extra(img, zbuf, cam, p):
        draw_barbell(img, zbuf, cam, p["l_wrist"], p["r_wrist"], bar_ext=0.35, plate_r=0.17)

    return make_camera(38, 16, 4.0, v3(0.0, 0.85, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_romanian_deadlift(s):
    lean = lerp(8.0, 62.0, s)
    pose = default_standing_pose(hip_y=0.90, torso_lean_deg=lean)
    back_shift = v3(0.0, 0.0, lerp(0.0, -0.18, s))
    for k in ("pelvis", "mid_spine", "chest", "neck", "head", "l_sh", "r_sh", "l_hip", "r_hip"):
        pose[k] += back_shift
    apply_legs_ik(pose, v3(-0.14, 0.05, 0.0), v3(0.14, 0.05, 0.0))
    bar_y = lerp(0.76, 0.36, s)
    apply_arms_ik(pose, v3(-0.24, bar_y, 0.14), v3(0.24, bar_y, 0.14))

    def extra(img, zbuf, cam, p):
        draw_barbell(img, zbuf, cam, p["l_wrist"], p["r_wrist"], plate_r=0.16)

    return make_camera(42, 16, 4.0, v3(0.0, 0.82, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_leg_press(s):
    # Reclined seat at -Z, pressing sled at +Z upward.
    pose = default_standing_pose(hip_y=0.45, torso_lean_deg=-42.0)
    pose["pelvis"] = v3(0.0, 0.42, -0.18)
    up = v3(0.0, math.cos(math.radians(-42)), math.sin(math.radians(-42)))
    pose["mid_spine"] = pose["pelvis"] + up * 0.24
    pose["chest"] = pose["pelvis"] + up * 0.48
    pose["neck"] = pose["pelvis"] + up * 0.58
    pose["head"] = pose["pelvis"] + up * 0.72
    pose["l_sh"] = pose["chest"] + v3(-0.19, 0.03, 0.0)
    pose["r_sh"] = pose["chest"] + v3(0.19, 0.03, 0.0)
    pose["l_hip"] = pose["pelvis"] + v3(-0.10, 0.0, 0.04)
    pose["r_hip"] = pose["pelvis"] + v3(0.10, 0.0, 0.04)
    apply_arms_ik(pose, v3(-0.24, 0.42, 0.05), v3(0.24, 0.42, 0.05))
    ext = lerp(0.0, 0.34, s)
    foot_l = v3(-0.13, 0.78 + ext * 0.7, 0.34 + ext * 0.7)
    foot_r = v3(0.13, 0.78 + ext * 0.7, 0.34 + ext * 0.7)
    apply_legs_ik(pose, foot_l, foot_r, v3(-0.08, 0.8, -0.3), v3(0.08, 0.8, -0.3))

    def extra(img, zbuf, cam, p):
        draw_bench(img, zbuf, cam, y_top=0.40, incline_deg=42.0, z_center=-0.25)
        plate_c = 0.5 * (p["l_ankle"] + p["r_ankle"]) + v3(0.0, 0.06, 0.08)
        draw_capsule(img, zbuf, cam, plate_c + v3(-0.24, -0.14, 0.0), plate_c + v3(0.24, 0.14, 0.0), 0.04, PLATE_COLOR, 0.35)
        draw_capsule(img, zbuf, cam, v3(0.0, 0.25, -0.15), plate_c + v3(0.0, 0.15, 0.15), 0.024, FRAME_COLOR)

    return make_camera(50, 18, 3.9, v3(0.0, 0.72, 0.15)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_bulgarian_split_squat(s):
    hip_y = lerp(0.90, 0.58, s)
    pose = default_standing_pose(hip_y=hip_y, torso_lean_deg=12.0)
    apply_legs_ik(
        pose,
        v3(-0.13, 0.05, 0.32),
        v3(0.13, 0.46, -0.45),
        v3(-0.04, 0.1, 1.0),
        v3(0.04, -0.2, 1.0),
    )
    apply_arms_ik(pose, pose["l_sh"] + v3(-0.06, -0.48, 0.06), pose["r_sh"] + v3(0.06, -0.48, 0.06))

    def extra(img, zbuf, cam, p):
        draw_bench(img, zbuf, cam, y_top=0.42, incline_deg=0.0, z_center=-0.62)
        draw_dumbbell(img, zbuf, cam, p["l_wrist"])
        draw_dumbbell(img, zbuf, cam, p["r_wrist"])

    return make_camera(42, 17, 4.0, v3(0.0, 0.80, -0.05)), pose, extra, v3(0.0, 0.0, 0.1)


def pose_leg_extension(s):
    pose = default_standing_pose(hip_y=0.52, torso_lean_deg=-10.0)
    apply_arms_ik(pose, v3(-0.24, 0.48, 0.12), v3(0.24, 0.48, 0.12))
    ang = lerp(-80.0, -5.0, s)
    rad = math.radians(ang)
    l_ak = pose["l_hip"] + v3(-0.02, 0.44 * math.sin(rad), 0.38 + 0.44 * math.cos(rad))
    r_ak = pose["r_hip"] + v3(0.02, 0.44 * math.sin(rad), 0.38 + 0.44 * math.cos(rad))
    pose["l_knee"] = pose["l_hip"] + v3(-0.02, 0.02, 0.38)
    pose["r_knee"] = pose["r_hip"] + v3(0.02, 0.02, 0.38)
    pose["l_ankle"] = l_ak
    pose["r_ankle"] = r_ak

    def extra(img, zbuf, cam, p):
        draw_bench(img, zbuf, cam, y_top=0.46, incline_deg=0.0, z_center=0.08)
        draw_capsule(img, zbuf, cam, p["l_ankle"] + v3(-0.08, 0.04, 0.03), p["r_ankle"] + v3(0.08, 0.04, 0.03), 0.035, PLATE_COLOR)

    return make_camera(45, 18, 3.8, v3(0.0, 0.72, 0.2)), pose, extra, v3(0.0, 0.0, 0.1)


def pose_leg_curl(s):
    # Prone on bench, curling heels toward glutes.
    y_b = 0.56
    pose = {
        "pelvis": v3(0.0, y_b, 0.05),
        "mid_spine": v3(0.0, y_b + 0.02, -0.18),
        "chest": v3(0.0, y_b + 0.04, -0.40),
        "neck": v3(0.0, y_b + 0.08, -0.52),
        "head": v3(0.0, y_b + 0.15, -0.62),
        "l_sh": v3(-0.19, y_b + 0.03, -0.40),
        "r_sh": v3(0.19, y_b + 0.03, -0.40),
        "l_hip": v3(-0.10, y_b - 0.01, 0.08),
        "r_hip": v3(0.10, y_b - 0.01, 0.08),
        "l_knee": v3(-0.11, y_b - 0.02, 0.48),
        "r_knee": v3(0.11, y_b - 0.02, 0.48),
    }
    apply_arms_ik(pose, v3(-0.22, y_b - 0.12, -0.55), v3(0.22, y_b - 0.12, -0.55))
    curl = math.radians(lerp(5.0, 108.0, s))
    pose["l_ankle"] = pose["l_knee"] + v3(0.0, 0.42 * math.sin(curl), 0.42 * math.cos(curl))
    pose["r_ankle"] = pose["r_knee"] + v3(0.0, 0.42 * math.sin(curl), 0.42 * math.cos(curl))

    def extra(img, zbuf, cam, p):
        draw_bench(img, zbuf, cam, y_top=y_b - 0.06, incline_deg=0.0, z_center=-0.1)
        draw_capsule(img, zbuf, cam, p["l_ankle"] + v3(-0.08, 0.0, 0.03), p["r_ankle"] + v3(0.08, 0.0, 0.03), 0.035, PLATE_COLOR)

    return make_camera(45, 18, 3.8, v3(0.0, 0.65, 0.05)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_hip_thrust(s):
    hip_y = lerp(0.22, 0.50, s)
    chest_p = v3(0.0, 0.48, -0.35)
    pelvis = v3(0.0, hip_y, 0.08)
    pose = {
        "pelvis": pelvis,
        "mid_spine": lerp(pelvis, chest_p, 0.5),
        "chest": chest_p,
        "neck": chest_p + v3(0.0, 0.05, -0.11),
        "head": chest_p + v3(0.0, 0.12, -0.21),
        "l_sh": chest_p + v3(-0.19, 0.0, 0.0),
        "r_sh": chest_p + v3(0.19, 0.0, 0.0),
        "l_hip": pelvis + v3(-0.10, 0.0, 0.02),
        "r_hip": pelvis + v3(0.10, 0.0, 0.02),
    }
    apply_legs_ik(pose, v3(-0.15, 0.05, 0.48), v3(0.15, 0.05, 0.48), v3(-0.04, 0.8, 0.2), v3(0.04, 0.8, 0.2))
    apply_arms_ik(pose, pelvis + v3(-0.22, 0.08, 0.02), pelvis + v3(0.22, 0.08, 0.02), v3(-0.4, 0.1, -0.8), v3(0.4, 0.1, -0.8))

    def extra(img, zbuf, cam, p):
        draw_bench(img, zbuf, cam, y_top=0.40, incline_deg=0.0, z_center=-0.55)
        draw_barbell(img, zbuf, cam, p["l_wrist"], p["r_wrist"], plate_r=0.16)

    return make_camera(45, 20, 3.8, v3(0.0, 0.55, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_walking_lunge(s):
    hip_y = lerp(0.92, 0.56, s)
    pose = default_standing_pose(hip_y=hip_y, torso_lean_deg=6.0)
    z_split = lerp(0.08, 0.36, s)
    apply_legs_ik(pose, v3(-0.13, 0.05, z_split), v3(0.13, 0.05, -z_split), v3(-0.04, 0.2, 1.0), v3(0.04, -0.1, 1.0))
    apply_arms_ik(pose, pose["l_sh"] + v3(-0.06, -0.48, 0.02), pose["r_sh"] + v3(0.06, -0.48, 0.02))

    def extra(img, zbuf, cam, p):
        draw_dumbbell(img, zbuf, cam, p["l_wrist"])
        draw_dumbbell(img, zbuf, cam, p["r_wrist"])

    return make_camera(45, 16, 4.0, v3(0.0, 0.80, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_calf_raise(s):
    lift = lerp(0.0, 0.10, s)
    pose = default_standing_pose(hip_y=0.94 + lift)
    apply_legs_ik(pose, v3(-0.12, 0.07 + lift, 0.0), v3(0.12, 0.07 + lift, 0.0))
    apply_arms_ik(pose, pose["l_sh"] + v3(-0.06, -0.48, 0.03), pose["r_sh"] + v3(0.06, -0.48, 0.03))

    def extra(img, zbuf, cam, p):
        draw_capsule(img, zbuf, cam, v3(-0.24, 0.04, 0.06), v3(0.24, 0.04, 0.06), 0.04, BENCH_COLOR)
        draw_dumbbell(img, zbuf, cam, p["l_wrist"])
        draw_dumbbell(img, zbuf, cam, p["r_wrist"])

    return make_camera(35, 16, 3.8, v3(0.0, 0.88, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_overhead_press(s):
    pose = default_standing_pose(hip_y=0.92, torso_lean_deg=lerp(4.0, 0.0, s))
    bar_y = lerp(1.42, 1.96, s)
    apply_arms_ik(pose, v3(-0.28, bar_y, 0.10), v3(0.28, bar_y, 0.10), v3(-0.4, -0.3, 0.7), v3(0.4, -0.3, 0.7))

    def extra(img, zbuf, cam, p):
        draw_barbell(img, zbuf, cam, p["l_wrist"], p["r_wrist"], plate_r=0.14)

    return make_camera(32, 14, 4.3, v3(0.0, 1.15, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_db_shoulder_press(s):
    pose = default_standing_pose(hip_y=0.52, torso_lean_deg=-5.0)
    apply_legs_ik(pose, v3(-0.16, 0.05, 0.36), v3(0.16, 0.05, 0.36), v3(-0.05, 0.4, 1.0), v3(0.05, 0.4, 1.0))
    y_w = lerp(1.06, 1.54, s)
    x_w = lerp(0.32, 0.14, s)
    apply_arms_ik(pose, v3(-x_w, y_w, 0.04), v3(x_w, y_w, 0.04), v3(-0.8, -0.3, 0.1), v3(0.8, -0.3, 0.1))

    def extra(img, zbuf, cam, p):
        draw_bench(img, zbuf, cam, y_top=0.45, incline_deg=78.0, z_center=0.06)
        draw_dumbbell(img, zbuf, cam, p["l_wrist"], v3(1.0, 0.0, 0.0))
        draw_dumbbell(img, zbuf, cam, p["r_wrist"], v3(1.0, 0.0, 0.0))

    return make_camera(30, 15, 4.0, v3(0.0, 0.98, 0.05)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_lateral_raise(s):
    pose = default_standing_pose(hip_y=0.92, torso_lean_deg=5.0)
    ang = math.radians(lerp(12.0, 88.0, s))
    dx = 0.52 * math.sin(ang)
    dy = -0.52 * math.cos(ang)
    apply_arms_ik(
        pose,
        pose["l_sh"] + v3(-dx, dy, 0.08),
        pose["r_sh"] + v3(dx, dy, 0.08),
        v3(-0.4, 0.2, -0.6),
        v3(0.4, 0.2, -0.6),
    )

    def extra(img, zbuf, cam, p):
        draw_dumbbell(img, zbuf, cam, p["l_wrist"], v3(0.0, 0.0, 1.0))
        draw_dumbbell(img, zbuf, cam, p["r_wrist"], v3(0.0, 0.0, 1.0))

    return make_camera(22, 15, 4.0, v3(0.0, 0.98, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_cable_lateral_raise(s):
    # Standing beside low cable tower on the left, sweeping right arm out to shoulder height.
    pose = default_standing_pose(hip_y=0.92, torso_lean_deg=4.0)
    ang = math.radians(lerp(-18.0, 86.0, s))
    dx = 0.52 * math.sin(ang)
    dy = -0.52 * math.cos(ang)
    l_hip_support = pose["l_hip"] + v3(-0.12, 0.04, 0.06)
    r_target = pose["r_sh"] + v3(dx, dy, 0.12)
    apply_arms_ik(
        pose,
        l_hip_support,
        r_target,
        v3(-0.5, 0.0, -0.4),
        v3(0.4, 0.2, -0.6),
    )

    def extra(img, zbuf, cam, p):
        pulley = v3(-0.72, 0.28, 0.04)
        draw_cable_tower(img, zbuf, cam, pulley, [p["r_wrist"]], tower_z=0.04, tower_x=-0.76)
        draw_capsule(
            img,
            zbuf,
            cam,
            p["r_wrist"] + v3(0.0, -0.04, -0.04),
            p["r_wrist"] + v3(0.0, 0.04, 0.04),
            0.018,
            BAR_COLOR,
        )

    return make_camera(14, 16, 4.2, v3(-0.14, 0.98, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_face_pull(s):
    pose = default_standing_pose(hip_y=0.90, torso_lean_deg=-6.0)
    apply_legs_ik(pose, v3(-0.14, 0.05, -0.14), v3(0.14, 0.05, 0.16))
    z_w = lerp(0.55, 0.10, s)
    x_w = lerp(0.06, 0.26, s)
    apply_arms_ik(pose, v3(-x_w, 1.48, z_w), v3(x_w, 1.48, z_w), v3(-0.9, 0.2, 0.0), v3(0.9, 0.2, 0.0))

    def extra(img, zbuf, cam, p):
        pulley = v3(0.0, 1.50, 0.92)
        draw_cable_tower(img, zbuf, cam, pulley, [p["l_wrist"], p["r_wrist"]], 0.96, 0.0)

    return make_camera(40, 17, 4.1, v3(0.0, 1.02, 0.2)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_bicep_curl(s, hammer=False, barbell=False):
    pose = default_standing_pose(hip_y=0.92)
    ang = math.radians(lerp(15.0, 132.0, s))
    el_l = pose["l_sh"] + v3(-0.02, -0.28, 0.03)
    el_r = pose["r_sh"] + v3(0.02, -0.28, 0.03)
    pose["l_elbow"] = el_l
    pose["r_elbow"] = el_r
    pose["l_wrist"] = el_l + v3(0.0, -0.27 * math.cos(ang), 0.27 * math.sin(ang))
    pose["r_wrist"] = el_r + v3(0.0, -0.27 * math.cos(ang), 0.27 * math.sin(ang))

    def extra(img, zbuf, cam, p):
        if barbell:
            draw_barbell(img, zbuf, cam, p["l_wrist"], p["r_wrist"], bar_ext=0.28, plate_r=0.11)
        else:
            axis = v3(0.0, 0.0, 1.0) if hammer else v3(1.0, 0.0, 0.0)
            draw_dumbbell(img, zbuf, cam, p["l_wrist"], axis)
            draw_dumbbell(img, zbuf, cam, p["r_wrist"], axis)

    return make_camera(36, 16, 3.8, v3(0.0, 0.96, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_tricep_pushdown(s):
    pose = default_standing_pose(hip_y=0.92, torso_lean_deg=10.0)
    el_l = pose["l_sh"] + v3(-0.01, -0.27, 0.08)
    el_r = pose["r_sh"] + v3(0.01, -0.27, 0.08)
    pose["l_elbow"] = el_l
    pose["r_elbow"] = el_r
    ang = math.radians(lerp(125.0, 12.0, s))
    pose["l_wrist"] = el_l + v3(0.05, -0.27 * math.cos(ang), 0.27 * math.sin(ang))
    pose["r_wrist"] = el_r + v3(-0.05, -0.27 * math.cos(ang), 0.27 * math.sin(ang))

    def extra(img, zbuf, cam, p):
        pulley = v3(0.0, 2.0, 0.72)
        draw_cable_tower(img, zbuf, cam, pulley, [0.5 * (p["l_wrist"] + p["r_wrist"])], 0.76, 0.0)
        draw_capsule(img, zbuf, cam, p["l_wrist"] + v3(-0.06, 0.0, 0.0), p["r_wrist"] + v3(0.06, 0.0, 0.0), 0.018, BAR_COLOR)

    return make_camera(42, 16, 4.0, v3(0.0, 1.02, 0.15)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_skullcrusher(s):
    y_b = 0.56
    pose = {
        "pelvis": v3(0.0, y_b, 0.05),
        "mid_spine": v3(0.0, y_b + 0.02, -0.18),
        "chest": v3(0.0, y_b + 0.04, -0.40),
        "neck": v3(0.0, y_b + 0.02, -0.52),
        "head": v3(0.0, y_b + 0.03, -0.66),
        "l_sh": v3(-0.18, y_b + 0.05, -0.40),
        "r_sh": v3(0.18, y_b + 0.05, -0.40),
        "l_hip": v3(-0.10, y_b - 0.01, 0.08),
        "r_hip": v3(0.10, y_b - 0.01, 0.08),
        "l_knee": v3(-0.18, y_b - 0.05, 0.48),
        "r_knee": v3(0.18, y_b - 0.05, 0.48),
        "l_ankle": v3(-0.18, 0.05, 0.54),
        "r_ankle": v3(0.18, 0.05, 0.54),
    }
    el_l = pose["l_sh"] + v3(0.0, 0.28, -0.04)
    el_r = pose["r_sh"] + v3(0.0, 0.28, -0.04)
    pose["l_elbow"] = el_l
    pose["r_elbow"] = el_r
    ang = math.radians(lerp(110.0, 8.0, s))
    pose["l_wrist"] = el_l + v3(0.0, 0.27 * math.cos(ang), -0.27 * math.sin(ang))
    pose["r_wrist"] = el_r + v3(0.0, 0.27 * math.cos(ang), -0.27 * math.sin(ang))

    def extra(img, zbuf, cam, p):
        draw_bench(img, zbuf, cam, y_top=y_b - 0.06, incline_deg=0.0, z_center=-0.2)
        draw_barbell(img, zbuf, cam, p["l_wrist"], p["r_wrist"], bar_ext=0.24, plate_r=0.10)

    return make_camera(44, 22, 3.6, v3(0.0, 0.65, -0.15)), pose, extra, v3(0.0, 0.0, -0.1)


def pose_plank(s):
    # Subtle breathing / bracing micro-oscillation so the 3D loop reads alive.
    breathe = 0.025 * s
    chest = v3(0.0, 0.34 + breathe, 0.34)
    pelvis = v3(0.0, 0.30 + breathe * 0.6, -0.14)
    pose = {
        "pelvis": pelvis,
        "mid_spine": lerp(pelvis, chest, 0.5),
        "chest": chest,
        "neck": chest + v3(0.0, 0.02, 0.11),
        "head": chest + v3(0.0, 0.04, 0.24),
        "l_sh": chest + v3(-0.18, -0.02, 0.0),
        "r_sh": chest + v3(0.18, -0.02, 0.0),
        "l_elbow": v3(-0.18, 0.07, 0.34),
        "r_elbow": v3(0.18, 0.07, 0.34),
        "l_wrist": v3(-0.15, 0.06, 0.56),
        "r_wrist": v3(0.15, 0.06, 0.56),
        "l_hip": pelvis + v3(-0.09, -0.01, 0.0),
        "r_hip": pelvis + v3(0.09, -0.01, 0.0),
        "l_knee": v3(-0.10, 0.18, -0.44),
        "r_knee": v3(0.10, 0.18, -0.44),
        "l_ankle": v3(-0.10, 0.08, -0.74),
        "r_ankle": v3(0.10, 0.08, -0.74),
    }
    return make_camera(42, 20, 3.5, v3(0.0, 0.25, -0.1)), pose, None, v3(0.0, 0.0, -0.1)


def pose_hanging_leg_raise(s):
    pose = default_standing_pose(hip_y=1.12, torso_lean_deg=lerp(0.0, -10.0, s))
    apply_arms_ik(pose, v3(-0.26, 2.04, 0.0), v3(0.26, 2.04, 0.0), v3(-0.3, 0.0, 0.5), v3(0.3, 0.0, 0.5))
    ang = math.radians(lerp(-85.0, 5.0, s))
    l_kn = pose["l_hip"] + v3(0.0, 0.44 * math.sin(ang), 0.44 * math.cos(ang))
    r_kn = pose["r_hip"] + v3(0.0, 0.44 * math.sin(ang), 0.44 * math.cos(ang))
    pose["l_knee"] = l_kn
    pose["r_knee"] = r_kn
    pose["l_ankle"] = l_kn + v3(0.0, 0.42 * math.sin(ang - 0.15), 0.42 * math.cos(ang - 0.15))
    pose["r_ankle"] = r_kn + v3(0.0, 0.42 * math.sin(ang - 0.15), 0.42 * math.cos(ang - 0.15))

    def extra(img, zbuf, cam, p):
        draw_pullup_rack(img, zbuf, cam, bar_y=2.06, bar_z=0.0)

    return make_camera(42, 16, 4.3, v3(0.0, 1.12, 0.05)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_cable_crunch(s):
    # Kneeling cable crunch facing away from pulley.
    pose = default_standing_pose(hip_y=0.52, torso_lean_deg=lerp(10.0, 62.0, s))
    pose["l_knee"] = v3(-0.12, 0.08, 0.0)
    pose["r_knee"] = v3(0.12, 0.08, 0.0)
    pose["l_ankle"] = v3(-0.12, 0.06, -0.36)
    pose["r_ankle"] = v3(0.12, 0.06, -0.36)
    apply_arms_ik(
        pose,
        pose["head"] + v3(-0.12, -0.05, 0.04),
        pose["head"] + v3(0.12, -0.05, 0.04),
        v3(-0.4, -0.2, 0.6),
        v3(0.4, -0.2, 0.6),
    )

    def extra(img, zbuf, cam, p):
        pulley = v3(0.0, 1.92, -0.58)
        draw_cable_tower(img, zbuf, cam, pulley, [0.5 * (p["l_wrist"] + p["r_wrist"])], -0.62, 0.0)

    return make_camera(45, 18, 3.8, v3(0.0, 0.72, -0.1)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_incline_barbell_press(s):
    cam, pose, _, shadow_c = pose_incline_db_press(s)
    l_t = pose["l_sh"] + v3(-0.08, lerp(0.14, 0.48, s), lerp(0.12, 0.14, s))
    r_t = pose["r_sh"] + v3(0.08, lerp(0.14, 0.48, s), lerp(0.12, 0.14, s))
    apply_arms_ik(pose, l_t, r_t, v3(-0.7, -0.3, -0.3), v3(0.7, -0.3, -0.3))

    def extra(img, zbuf, cam_in, p):
        draw_bench(img, zbuf, cam_in, y_top=0.45, incline_deg=38.0, z_center=0.1)
        draw_barbell(img, zbuf, cam_in, p["l_wrist"], p["r_wrist"], plate_r=0.14)

    return cam, pose, extra, shadow_c


def pose_t_bar_row(s):
    pose = default_standing_pose(hip_y=0.82, torso_lean_deg=50.0)
    apply_legs_ik(pose, v3(-0.15, 0.05, 0.04), v3(0.15, 0.05, 0.04))
    bar_y = lerp(0.54, 0.86, s)
    bar_z = lerp(0.32, 0.14, s)
    apply_arms_ik(pose, v3(-0.18, bar_y, bar_z), v3(0.18, bar_y, bar_z), v3(-0.2, 0.4, -0.8), v3(0.2, 0.4, -0.8))

    def extra(img, zbuf, cam, p):
        mid_h = 0.5 * (p["l_wrist"] + p["r_wrist"])
        pivot = v3(0.0, 0.06, 1.05)
        draw_capsule(img, zbuf, cam, pivot, mid_h, 0.018, BAR_COLOR, 0.5)
        draw_capsule(img, zbuf, cam, p["l_wrist"], p["r_wrist"], 0.018, BAR_COLOR, 0.5)
        draw_capsule(img, zbuf, cam, mid_h + v3(-0.08, 0.0, 0.12), mid_h + v3(0.08, 0.0, 0.12), 0.12, PLATE_COLOR, 0.4)

    return make_camera(38, 17, 3.9, v3(0.0, 0.82, 0.10)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_chest_supported_db_row(s):
    y_b = 0.50
    ang = math.radians(38.0)
    up = v3(0.0, math.sin(ang), math.cos(ang))
    pelvis = v3(0.0, y_b, -0.08)
    pose = {
        "pelvis": pelvis,
        "mid_spine": pelvis + up * 0.23,
        "chest": pelvis + up * 0.46,
        "neck": pelvis + up * 0.57,
        "head": pelvis + up * 0.71,
        "l_hip": pelvis + v3(-0.10, -0.02, -0.03),
        "r_hip": pelvis + v3(0.10, -0.02, -0.03),
        "l_knee": v3(-0.16, 0.30, -0.34),
        "r_knee": v3(0.16, 0.30, -0.34),
        "l_ankle": v3(-0.16, 0.05, -0.52),
        "r_ankle": v3(0.16, 0.05, -0.52),
    }
    pose["l_sh"] = pose["chest"] + v3(-0.20, 0.02, -0.02)
    pose["r_sh"] = pose["chest"] + v3(0.20, 0.02, -0.02)
    l_t = pose["l_sh"] + v3(-0.03, lerp(-0.52, -0.18, s), lerp(0.08, -0.10, s))
    r_t = pose["r_sh"] + v3(0.03, lerp(-0.52, -0.18, s), lerp(0.08, -0.10, s))
    apply_arms_ik(pose, l_t, r_t, v3(-0.4, 0.4, -0.8), v3(0.4, 0.4, -0.8))

    def extra(img, zbuf, cam, p):
        draw_bench(img, zbuf, cam, y_top=y_b - 0.05, incline_deg=-38.0, z_center=-0.05)
        draw_dumbbell(img, zbuf, cam, p["l_wrist"], v3(0.2, 0.0, 1.0))
        draw_dumbbell(img, zbuf, cam, p["r_wrist"], v3(-0.2, 0.0, 1.0))

    return make_camera(38, 18, 3.6, v3(0.0, 0.72, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_cable_pullover(s):
    pose = default_standing_pose(hip_y=0.90, torso_lean_deg=26.0)
    apply_legs_ik(pose, v3(-0.14, 0.05, -0.04), v3(0.14, 0.05, -0.04))
    hand_y = lerp(1.52, 0.84, s)
    hand_z = lerp(0.56, 0.24, s)
    apply_arms_ik(pose, v3(-0.20, hand_y, hand_z), v3(0.20, hand_y, hand_z), v3(-0.2, -0.5, 0.4), v3(0.2, -0.5, 0.4))

    def extra(img, zbuf, cam, p):
        pulley = v3(0.0, 1.95, 0.78)
        draw_cable_tower(img, zbuf, cam, pulley, [0.5 * (p["l_wrist"] + p["r_wrist"])], 0.84, 0.0)
        draw_capsule(img, zbuf, cam, p["l_wrist"] - v3(0.08, 0.0, 0.0), p["r_wrist"] + v3(0.08, 0.0, 0.0), 0.018, BAR_COLOR, 0.5)

    return make_camera(42, 16, 4.0, v3(0.0, 1.02, 0.15)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_ab_wheel_rollout(s):
    chest_z = lerp(0.18, 0.56, s)
    chest_y = lerp(0.54, 0.24, s)
    pelvis = v3(0.0, lerp(0.46, 0.22, s), lerp(-0.18, -0.02, s))
    chest = v3(0.0, chest_y, chest_z)
    pose = {
        "pelvis": pelvis,
        "mid_spine": lerp(pelvis, chest, 0.5),
        "chest": chest,
        "neck": chest + v3(0.0, 0.05, 0.10),
        "head": chest + v3(0.0, 0.10, 0.22),
        "l_sh": chest + v3(-0.18, -0.02, 0.0),
        "r_sh": chest + v3(0.18, -0.02, 0.0),
        "l_hip": pelvis + v3(-0.10, -0.01, 0.0),
        "r_hip": pelvis + v3(0.10, -0.01, 0.0),
        "l_knee": v3(-0.12, 0.08, -0.32),
        "r_knee": v3(0.12, 0.08, -0.32),
        "l_ankle": v3(-0.12, 0.06, -0.66),
        "r_ankle": v3(0.12, 0.06, -0.66),
    }
    wheel_z = lerp(0.32, 0.88, s)
    apply_arms_ik(pose, v3(-0.14, 0.14, wheel_z), v3(0.14, 0.14, wheel_z), v3(-0.3, 0.4, -0.3), v3(0.3, 0.4, -0.3))

    def extra(img, zbuf, cam, p):
        draw_capsule(img, zbuf, cam, p["l_wrist"], p["r_wrist"], 0.018, BAR_COLOR, 0.5)
        draw_capsule(img, zbuf, cam, v3(-0.02, 0.14, wheel_z), v3(0.02, 0.14, wheel_z), 0.11, PLATE_COLOR, 0.4)

    return make_camera(42, 18, 3.6, v3(0.0, 0.30, 0.05)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_pec_deck(s):
    pose = default_standing_pose(hip_y=0.50, torso_lean_deg=0.0)
    pose["l_ankle"] = v3(-0.14, 0.05, 0.28)
    pose["r_ankle"] = v3(0.14, 0.05, 0.28)
    apply_legs_ik(pose, pose["l_ankle"], pose["r_ankle"])
    spread = lerp(0.50, 0.09, s)
    fwd = lerp(0.10, 0.44, s)
    l_t = pose["chest"] + v3(-spread, 0.02, fwd)
    r_t = pose["chest"] + v3(spread, 0.02, fwd)
    apply_arms_ik(pose, l_t, r_t, v3(-0.6, 0.0, -0.3), v3(0.6, 0.0, -0.3))

    def extra(img, zbuf, cam, p):
        # Machine seat + vertical backrest + plate-loaded lever arms
        draw_capsule(img, zbuf, cam, v3(0.0, 0.46, -0.08), v3(0.0, 0.46, 0.22), 0.14, BENCH_COLOR)
        draw_capsule(img, zbuf, cam, v3(0.0, 0.48, -0.14), v3(0.0, 1.05, -0.14), 0.11, BENCH_COLOR)
        draw_capsule(img, zbuf, cam, v3(0.0, 0.05, -0.22), v3(0.0, 1.35, -0.22), 0.04, FRAME_COLOR)
        # Overhead pivot arms + vertical pads + weight plates on rear post
        draw_capsule(img, zbuf, cam, v3(-0.22, 1.30, -0.18), p["l_wrist"] + v3(0.0, 0.20, 0.0), 0.025, FRAME_COLOR)
        draw_capsule(img, zbuf, cam, v3(0.22, 1.30, -0.18), p["r_wrist"] + v3(0.0, 0.20, 0.0), 0.025, FRAME_COLOR)
        draw_capsule(img, zbuf, cam, p["l_wrist"] + v3(0.0, -0.10, 0.0), p["l_wrist"] + v3(0.0, 0.22, 0.0), 0.032, HIGHLIGHT_COLOR)
        draw_capsule(img, zbuf, cam, p["r_wrist"] + v3(0.0, -0.10, 0.0), p["r_wrist"] + v3(0.0, 0.22, 0.0), 0.032, HIGHLIGHT_COLOR)
        draw_capsule(img, zbuf, cam, v3(-0.16, 0.55, -0.28), v3(-0.16, 0.55, -0.36), 0.14, PLATE_COLOR)
        draw_capsule(img, zbuf, cam, v3(0.16, 0.55, -0.28), v3(0.16, 0.55, -0.36), 0.14, PLATE_COLOR)

    return make_camera(36, 18, 3.8, v3(0.0, 0.78, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


def pose_overhead_rope_triceps(s):
    pose = default_standing_pose(hip_y=0.92, torso_lean_deg=18.0)
    el_l = pose["l_sh"] + v3(-0.02, 0.22, 0.10)
    el_r = pose["r_sh"] + v3(0.02, 0.22, 0.10)
    pose["l_elbow"] = el_l
    pose["r_elbow"] = el_r
    ang = math.radians(lerp(145.0, 20.0, s))
    pose["l_wrist"] = el_l + v3(-0.03, 0.26 * math.cos(ang), 0.26 * math.sin(ang))
    pose["r_wrist"] = el_r + v3(0.03, 0.26 * math.cos(ang), 0.26 * math.sin(ang))

    def extra(img, zbuf, cam, p):
        pulley = v3(0.0, 1.55, -0.68)
        mid = 0.5 * (p["l_wrist"] + p["r_wrist"])
        draw_cable_tower(img, zbuf, cam, pulley, [mid], -0.72, 0.0)
        draw_capsule(img, zbuf, cam, mid, p["l_wrist"], 0.020, HIGHLIGHT_COLOR)
        draw_capsule(img, zbuf, cam, mid, p["r_wrist"], 0.020, HIGHLIGHT_COLOR)

    return make_camera(52, 16, 4.0, v3(0.0, 1.15, 0.0)), pose, extra, v3(0.0, 0.0, 0.0)


EXERCISES = [
    ("pec_deck", "Chest", pose_pec_deck),
    ("overhead_rope_triceps", "Triceps", pose_overhead_rope_triceps),
    ("bench_press", "Chest", pose_bench_press),
    ("incline_db_press", "Chest", pose_incline_db_press),
    ("cable_fly", "Chest", pose_cable_fly),
    ("push_up", "Chest", pose_push_up),
    ("chest_dips", "Chest", pose_chest_dips),
    ("deadlift", "Back", pose_deadlift),
    ("barbell_row", "Back", pose_barbell_row),
    ("lat_pulldown", "Back", pose_lat_pulldown),
    ("pull_up", "Back", pose_pull_up),
    ("seated_cable_row", "Back", pose_seated_cable_row),
    ("db_row", "Back", pose_db_row),
    ("back_squat", "Legs", pose_back_squat),
    ("romanian_deadlift", "Legs", pose_romanian_deadlift),
    ("leg_press", "Legs", pose_leg_press),
    ("bulgarian_split_squat", "Legs", pose_bulgarian_split_squat),
    ("leg_extension", "Legs", pose_leg_extension),
    ("leg_curl", "Legs", pose_leg_curl),
    ("hip_thrust", "Glutes", pose_hip_thrust),
    ("walking_lunge", "Glutes", pose_walking_lunge),
    ("calf_raise", "Legs", pose_calf_raise),
    ("overhead_press", "Shoulders", pose_overhead_press),
    ("db_shoulder_press", "Shoulders", pose_db_shoulder_press),
    ("lateral_raise", "Shoulders", pose_lateral_raise),
    ("cable_lateral_raise", "Shoulders", pose_cable_lateral_raise),
    ("face_pull", "Shoulders", pose_face_pull),
    ("db_bicep_curl", "Arms", lambda s: pose_bicep_curl(s, hammer=False, barbell=False)),
    ("barbell_curl", "Arms", lambda s: pose_bicep_curl(s, hammer=False, barbell=True)),
    ("hammer_curl", "Arms", lambda s: pose_bicep_curl(s, hammer=True, barbell=False)),
    ("tricep_pushdown", "Arms", pose_tricep_pushdown),
    ("skullcrusher", "Arms", pose_skullcrusher),
    ("plank", "Core", pose_plank),
    ("hanging_leg_raise", "Core", pose_hanging_leg_raise),
    ("cable_crunch", "Core", pose_cable_crunch),
    ("incline_barbell_press", "Chest", pose_incline_barbell_press),
    ("t_bar_row", "Back", pose_t_bar_row),
    ("chest_supported_db_row", "Back", pose_chest_supported_db_row),
    ("cable_pullover", "Back", pose_cable_pullover),
    ("ab_wheel_rollout", "Core", pose_ab_wheel_rollout),
]


def build_gif(slug, muscle_group, pose_fn, save_contact=False):
    frames = []
    contact_frames = []
    for i in range(N_FRAMES):
        phase = 0.5 * (1.0 - math.cos(2.0 * math.pi * i / N_FRAMES))
        cam, pose, extra_fn, shadow_c = pose_fn(phase)
        arr = render_pose(cam, pose, muscle_group, extra_fn, shadow_c)
        pil_hi = Image.fromarray(arr, mode="RGB")
        if save_contact and i in (0, 4, 8, 12):
            contact_frames.append(pil_hi.resize(FINAL_SIZE, Image.Resampling.LANCZOS))
        pil_lo = pil_hi.resize(FINAL_SIZE, Image.Resampling.LANCZOS)
        q = pil_lo.quantize(colors=48, method=Image.Quantize.MEDIANCUT, dither=Image.Dither.NONE)
        frames.append(q)

    out_path = OUT_DIR / f"{slug}.gif"
    frames[0].save(
        out_path,
        save_all=True,
        append_images=frames[1:],
        duration=FRAME_MS,
        loop=0,
        optimize=True,
    )
    if save_contact and contact_frames:
        PREVIEW_DIR.mkdir(parents=True, exist_ok=True)
        strip = Image.new("RGB", (FINAL_SIZE[0] * len(contact_frames), FINAL_SIZE[1]))
        for idx, cf in enumerate(contact_frames):
            strip.paste(cf, (idx * FINAL_SIZE[0], 0))
        strip.save(PREVIEW_DIR / f"gif_check_{slug}.png")
    return out_path.stat().st_size


def main():
    import sys
    only = set(sys.argv[1:])
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    contact_slugs = {"bench_press", "back_squat", "pull_up", "db_bicep_curl"}
    total_bytes = 0
    sizes = []
    for slug, muscle, fn in EXERCISES:
        if only and slug not in only:
            continue
        sz = build_gif(slug, muscle, fn, save_contact=(slug in contact_slugs))
        total_bytes += sz
        sizes.append((slug, sz))
    min_sz = min(sizes, key=lambda x: x[1])
    max_sz = max(sizes, key=lambda x: x[1])
    print(f"Generated {len(sizes)} 3D GIFs in {OUT_DIR}")
    print(f"Total size: {total_bytes / 1024:.1f} KB ({total_bytes / (1024 * 1024):.2f} MB)")
    print(f"Min: {min_sz[0]} = {min_sz[1] / 1024:.1f} KB | Max: {max_sz[0]} = {max_sz[1] / 1024:.1f} KB")


if __name__ == "__main__":
    main()
