#!/usr/bin/env python3
"""Generate original VoidReaper clips for Epic Fight 20.15.5.

Only the Antitheus idle bind/hold pose is sampled as a rig reference.
All motion curves, timings, identifiers and trail windows below are authored
for VoidReaper. No WOM mesh, armature resource or animation curve is copied.
"""
import argparse
import json
import math
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
COMBAT = ROOT / "src/main/resources/assets/voidscythe/animmodels/animations/biped/combat"
LIVING = ROOT / "src/main/resources/assets/voidscythe/animmodels/animations/biped/living"
JOINTS = [
    "Root", "Thigh_R", "Leg_R", "Knee_R", "Thigh_L", "Leg_L", "Knee_L",
    "Torso", "Chest", "Head", "Shoulder_R", "Arm_R", "Hand_R", "Tool_R",
    "Elbow_R", "Shoulder_L", "Arm_L", "Hand_L", "Tool_L", "Elbow_L",
]
SOURCE = "assets/wom/animmodels/animations/biped/living/antitheus_idle.json"

def matmul(a, b):
    return [[sum(a[r][k] * b[k][c] for k in range(4)) for c in range(4)] for r in range(4)]

def rotation(axis, degrees):
    a = math.radians(degrees)
    c, s = math.cos(a), math.sin(a)
    if axis == "x":
        return [[1,0,0,0],[0,c,-s,0],[0,s,c,0],[0,0,0,1]]
    if axis == "y":
        return [[c,0,s,0],[0,1,0,0],[-s,0,c,0],[0,0,0,1]]
    return [[c,-s,0,0],[s,c,0,0],[0,0,1,0],[0,0,0,1]]

def load_reference_pose(jar_path):
    with zipfile.ZipFile(jar_path) as archive:
        source = json.loads(archive.read(SOURCE))
    pose = {track["name"]: track["transform"][0] for track in source["animation"]}
    missing = set(JOINTS) - set(pose)
    if missing:
        raise ValueError(f"Antitheus reference pose is missing BIPED joints: {sorted(missing)}")
    return pose

def matrix_for(joint, pose, rest):
    m = [rest[joint][i:i+4] for i in range(0, 16, 4)]
    rx, ry, rz = pose.get(joint, (0.0, 0.0, 0.0))
    # BIPED local Y is the vertical axis, so body yaw values authored in the
    # third pose slot are remapped to local Y before composing the matrices.
    if joint in ("Root", "Torso", "Chest", "Head"):
        rx, ry, rz = rx, ry + rz, 0.0
    # Small inverse-kinematics correction: bring the left hand onto the shaft
    # while keeping the main-hand grip at the rear carry point.
    if joint == "Shoulder_L":
        rx, ry, rz = rx - 0.7, ry + 4.9, rz + 60.0
    if joint == "Arm_L":
        rx, ry, rz = rx - 9.7, ry + 7.5, rz + 44.9
    # The Void Scythe OBJ blade occupies the negative local-Z end. Flip the
    # Tool_R attachment around local Y so that end points upward in the rear guard.
    if joint == "Tool_R":
        ry += 180.0
    m = matmul(matmul(matmul(m, rotation("z", rz)), rotation("y", ry)), rotation("x", rx))
    if joint == "Root":
        dx, dy, dz = pose.get("@root", (0.0, 0.0, 0.0))
        m[0][3] += dx
        m[1][3] += dy
        m[2][3] += dz
    return [round(value, 6) for row in m for value in row]

HOLD = {
    "Torso": (0, 0, -3), "Chest": (0, 0, 2),
    "Shoulder_R": (0, 0, 0), "Arm_R": (0, 0, 0), "Elbow_R": (0, 0, 0),
    "Hand_R": (0, 0, 0), "Tool_R": (0, 0, 0),
    "Shoulder_L": (0, 0, 0), "Arm_L": (0, 0, 0), "Elbow_L": (0, 0, 0),
    "Hand_L": (0, 0, 0), "Tool_L": (0, 0, 0),
}

def p(**values):
    result = dict(HOLD)
    for key, value in values.items():
        result["@root" if key == "root" else key] = value
    return result

COMBAT_CLIPS = {
    "void_scythe_auto_1": [
        (0.00,p()),
        (0.10,p(Root=(0,0,-8),Torso=(0,0,-18),Chest=(0,0,-24),Arm_R=(18,-24,-82),Hand_R=(10,0,24),Tool_R=(0,26,18))),
        (0.22,p(Root=(0,0,12),Torso=(0,0,34),Chest=(0,0,48),Shoulder_R=(18,-18,-8),Arm_R=(12,-30,-112),Elbow_R=(0,0,-42),Hand_R=(0,0,42),Tool_R=(0,40,26),Shoulder_L=(-12,8,34),Arm_L=(-8,10,60))),
        (0.36,p(Root=(0,0,20),Torso=(0,0,48),Chest=(0,0,62),Arm_R=(6,-12,-132),Hand_R=(0,0,56),Tool_R=(0,52,34),Thigh_R=(8,0,0),Thigh_L=(-8,0,0))),
        (0.52,p(Root=(0,0,4),Torso=(0,0,14),Chest=(0,0,18),Arm_R=(8,-18,-74),Elbow_R=(0,0,-18),Hand_R=(4,0,12),Tool_R=(0,20,8))),
        (0.72,p()),
    ],
    "void_scythe_auto_2": [
        (0.00,p()),
        (0.12,p(Root=(0,0,-10),Torso=(22,0,-20),Chest=(18,0,-18),Arm_R=(34,-24,-104),Elbow_R=(0,0,-48),Hand_R=(18,0,24),Tool_R=(0,28,12),Thigh_R=(10,0,0),Thigh_L=(-12,0,0))),
        (0.25,p(Root=(0,0,-4),Torso=(16,0,-8),Chest=(12,0,-4),Arm_R=(24,-18,-118),Elbow_R=(0,0,-56),Tool_R=(0,40,18))),
        (0.40,p(Root=(0,0,12),Torso=(-8,0,24),Chest=(-18,0,28),Shoulder_R=(-4,-16,10),Arm_R=(-20,-12,-54),Elbow_R=(0,0,-18),Hand_R=(-8,0,6),Tool_R=(0,66,34),Shoulder_L=(-4,8,34),Arm_L=(-12,8,58))),
        (0.58,p(Root=(0,0,8),Torso=(-4,0,14),Chest=(-6,0,18),Arm_R=(-8,-14,-44),Hand_R=(-4,0,0),Tool_R=(0,44,20))),
        (0.78,p()),
    ],
    "void_scythe_auto_3": [
        (0.00,p()),
        (0.10,p(Root=(0,0,48),Torso=(0,0,38),Chest=(0,0,32),Arm_R=(14,-26,-92),Arm_L=(-8,12,56),Tool_R=(0,32,20))),
        (0.22,p(Root=(0,0,132),Torso=(0,0,118),Chest=(0,0,106),Arm_R=(10,-34,-116),Elbow_R=(0,0,-34),Arm_L=(-12,14,68),Tool_R=(0,52,26),Thigh_R=(8,0,0),Thigh_L=(-8,0,0))),
        (0.36,p(Root=(0,0,230),Torso=(0,0,214),Chest=(0,0,198),Arm_R=(6,-30,-128),Elbow_R=(0,0,-42),Arm_L=(-10,10,62),Tool_R=(0,68,34),Thigh_R=(-10,0,0),Thigh_L=(10,0,0))),
        (0.52,p(Root=(0,0,310),Torso=(0,0,296),Chest=(0,0,282),Arm_R=(12,-22,-100),Arm_L=(-8,8,50),Tool_R=(0,44,24))),
        (0.72,p(Root=(0,0,360),Torso=(0,0,360),Chest=(0,0,360),Tool_R=(0,18,8))),
        (0.88,p()),
    ],
    "void_scythe_auto_4": [
        (0.00,p()),
        (0.16,p(Root=(0,0,-6),Torso=(-12,0,-8),Chest=(-18,0,-8),Shoulder_R=(-34,-18,-42),Arm_R=(-58,-12,-38),Elbow_R=(0,0,-18),Hand_R=(-18,0,10),Tool_R=(0,12,8),Shoulder_L=(22,8,34),Arm_L=(-32,10,50))),
        (0.34,p(Root=(0,0,-4),Torso=(-20,0,-6),Chest=(-26,0,-4),Shoulder_R=(-58,-12,-38),Arm_R=(-82,-8,-32),Elbow_R=(0,0,-12),Hand_R=(-22,0,8),Tool_R=(0,8,4),Shoulder_L=(36,8,44),Arm_L=(-54,8,62))),
        (0.48,p(Root=(0,0,8),Torso=(24,0,8),Chest=(32,0,8),Shoulder_R=(28,-18,-18),Arm_R=(72,-10,-20),Elbow_R=(0,0,-8),Hand_R=(12,0,-6),Tool_R=(0,-8,-4),Thigh_R=(18,0,0),Thigh_L=(-20,0,0))),
        (0.64,p(Root=(0,0,14),Torso=(30,0,12),Chest=(22,0,8),Arm_R=(42,-12,-28),Tool_R=(0,-16,-8),Thigh_R=(24,0,0),Thigh_L=(-24,0,0),Knee_R=(12,0,0),Knee_L=(12,0,0))),
        (0.84,p(Root=(0,0,4),Torso=(8,0,4),Chest=(6,0,4),Arm_R=(18,-16,-52),Tool_R=(0,12,4))),
        (1.02,p()),
    ],
    "void_scythe_finisher": [
        (0.00,p(Root=(0,0,-4),Torso=(-4,0,-8),Chest=(-6,0,-8),Arm_R=(24,-20,-78),Tool_R=(0,30,18))),
        (0.20,p(Root=(0,0,-8),Torso=(-24,0,-12),Chest=(-30,0,-14),Shoulder_R=(-52,-14,-44),Arm_R=(-90,-12,-28),Elbow_R=(0,0,-24),Hand_R=(-24,0,12),Tool_R=(0,12,8),Shoulder_L=(42,10,48),Arm_L=(-64,8,70),Thigh_R=(12,0,0),Thigh_L=(-12,0,0))),
        (0.42,p(Root=(0,0,-6),Torso=(-32,0,-10),Chest=(-38,0,-10),Shoulder_R=(-64,-14,-50),Arm_R=(-104,-10,-34),Elbow_R=(0,0,-20),Tool_R=(0,8,6),Shoulder_L=(52,12,58),Arm_L=(-76,10,82))),
        (0.62,p(root=(0,-0.12,0.08),Torso=(42,0,14),Chest=(36,0,18),Shoulder_R=(44,-24,-14),Arm_R=(88,-16,-18),Elbow_R=(0,0,-8),Hand_R=(18,0,-8),Tool_R=(0,-18,-12),Shoulder_L=(-22,8,24),Arm_L=(18,10,36),Thigh_R=(26,0,0),Thigh_L=(-26,0,0),Knee_R=(22,0,0),Knee_L=(18,0,0))),
        (0.82,p(root=(0,-0.18,0.02),Torso=(36,0,8),Chest=(26,0,8),Arm_R=(54,-16,-34),Elbow_R=(0,0,-12),Tool_R=(0,-28,-14),Thigh_R=(18,0,0),Thigh_L=(-18,0,0))),
        (1.08,p(Root=(0,0,0),Torso=(12,0,2),Chest=(8,0,2),Arm_R=(22,-16,-52),Tool_R=(0,18,8))),
        (1.36,p()),
    ],
    "void_scythe_dash": [
        (0.00,p(Torso=(8,0,-8),Chest=(6,0,-8),Arm_R=(12,-20,-72),Tool_R=(0,28,14),Thigh_R=(20,0,0),Thigh_L=(-18,0,0))),
        (0.10,p(root=(0,-0.12,0.02),Torso=(14,0,-4),Chest=(10,0,-4),Arm_R=(14,-20,-78),Tool_R=(0,28,14),Thigh_R=(38,0,0),Thigh_L=(-30,0,0),Knee_R=(18,0,0),Knee_L=(26,0,0))),
        (0.22,p(root=(0,-0.30,0.04),Torso=(18,0,0),Chest=(12,0,0),Arm_R=(18,-18,-84),Tool_R=(0,30,16),Thigh_R=(48,0,0),Thigh_L=(-42,0,0),Knee_R=(28,0,0),Knee_L=(42,0,0))),
        (0.36,p(root=(0,-0.22,0.02),Torso=(8,0,4),Chest=(4,0,4),Arm_R=(16,-18,-78),Tool_R=(0,28,14),Thigh_R=(28,0,0),Thigh_L=(-22,0,0),Knee_R=(18,0,0),Knee_L=(12,0,0))),
        (0.52,p()),
    ],
}

LIVING_CLIPS = {
    "void_scythe_idle": [
        (0.00,p()), (1.20,p(Torso=(0,0,-3),Chest=(2,0,4),Head=(0,0,2),Arm_R=(10,-18,-8),Tool_R=(0,22,10))),
        (2.40,p(Torso=(0,0,3),Chest=(-2,0,-3),Head=(0,0,-2),Arm_R=(8,-18,-4),Tool_R=(0,18,8))),
        (3.60,p()),
    ],
    "void_scythe_walk": [
        (0.00,p(Root=(0,0,0),Thigh_R=(16,0,0),Thigh_L=(-16,0,0),Leg_R=(-8,0,0),Leg_L=(8,0,0),Arm_R=(10,-18,-8),Tool_R=(0,22,10))),
        (0.20,p(root=(0,0,0.015),Thigh_R=(0,0,0),Thigh_L=(0,0,0),Leg_R=(4,0,0),Leg_L=(-4,0,0),Torso=(0,0,2),Arm_R=(10,-18,-8),Tool_R=(0,22,10))),
        (0.40,p(Root=(0,0,0),Thigh_R=(-16,0,0),Thigh_L=(16,0,0),Leg_R=(8,0,0),Leg_L=(-8,0,0),Arm_R=(10,-18,-8),Tool_R=(0,22,10))),
        (0.60,p(root=(0,0,0.015),Thigh_R=(0,0,0),Thigh_L=(0,0,0),Leg_R=(-4,0,0),Leg_L=(4,0,0),Torso=(0,0,-2),Arm_R=(10,-18,-8),Tool_R=(0,22,10))),
        (0.80,p(Root=(0,0,0),Thigh_R=(16,0,0),Thigh_L=(-16,0,0),Leg_R=(-8,0,0),Leg_L=(8,0,0),Arm_R=(10,-18,-8),Tool_R=(0,22,10))),
    ],
    "void_scythe_run": [
        (0.00,p(root=(0,0,0.025),Torso=(8,0,0),Chest=(4,0,0),Thigh_R=(32,0,0),Thigh_L=(-32,0,0),Leg_R=(-18,0,0),Leg_L=(18,0,0),Arm_R=(16,-18,-12),Tool_R=(0,28,12))),
        (0.14,p(Root=(0,0,0),Torso=(10,0,2),Chest=(4,0,2),Thigh_R=(0,0,0),Thigh_L=(0,0,0),Leg_R=(14,0,0),Leg_L=(-14,0,0),Arm_R=(16,-18,-12),Tool_R=(0,28,12))),
        (0.28,p(root=(0,0,0.025),Torso=(8,0,0),Chest=(4,0,0),Thigh_R=(-32,0,0),Thigh_L=(32,0,0),Leg_R=(18,0,0),Leg_L=(-18,0,0),Arm_R=(16,-18,-12),Tool_R=(0,28,12))),
        (0.42,p(Root=(0,0,0),Torso=(6,0,-2),Chest=(4,0,-2),Thigh_R=(0,0,0),Thigh_L=(0,0,0),Leg_R=(-14,0,0),Leg_L=(14,0,0),Arm_R=(16,-18,-12),Tool_R=(0,28,12))),
        (0.56,p(root=(0,0,0.025),Torso=(8,0,0),Chest=(4,0,0),Thigh_R=(32,0,0),Thigh_L=(-32,0,0),Leg_R=(-18,0,0),Leg_L=(18,0,0),Arm_R=(16,-18,-12),Tool_R=(0,28,12))),
    ],
}

TRAILS = {
    "void_scythe_auto_1": (0.18,0.52), "void_scythe_auto_2": (0.22,0.58),
    "void_scythe_auto_3": (0.16,0.72), "void_scythe_auto_4": (0.42,0.78),
    "void_scythe_finisher": (0.58,1.08), "void_scythe_dash": (0.12,0.40),
}

def write_clip(name, frames, target, rest):
    times = [frame[0] for frame in frames]
    tracks = []
    for joint in JOINTS:
        tracks.append({
            "name": joint,
            "time": times,
            "transform": [matrix_for(joint, pose, rest) for _, pose in frames],
        })
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps({"animation":tracks},separators=(",",":"))+"\n",encoding="utf-8")

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--wom-jar", default="work/mods/wom.jar")
    args = parser.parse_args()
    import subprocess
    ef = 'libs/epic-fight-20.15.5-mc1.20.1-forge.jar'
    with zipfile.ZipFile(args.wom_jar) as z:
        for n in z.namelist():
            if ('agony' in n or 'antitheus' in n) and n.endswith('.json') and '/data/' not in n:
                print(n,flush=True)
                if 'capabilities' in n or 'weapon_types' in n: print(z.read(n)[:2500],flush=True)
    with zipfile.ZipFile(ef) as z:
        for n in z.namelist():
            if any(k in n for k in ('SkillBuild','WeaponInnateSkill','WeaponCapabilityPreset','WeaponTypeReload','SimpleWeapon','EpicFightSkills','WeaponInnateAnimation','SkillManager','SkillRegistry')) and n.endswith('.class'):
                print(n,flush=True)
            if 'greatsword' in n and n.endswith('.json') and 'data/' in n: print(n,z.read(n)[:1500],flush=True)
        for cls in ['skill.weaponinnate.WeaponInnateSkill','skill.weaponinnate.SimpleWeaponInnateSkill','api.animation.types.AttackAnimation','skill.SkillManager','api.forgeevent.SkillBuildEvent']:
            subprocess.run(['javap','-classpath',ef,'yesman.epicfight.'+cls])
    rest = load_reference_pose(args.wom_jar)
    for name, frames in COMBAT_CLIPS.items():
        write_clip(name, frames, COMBAT/(name+".json"), rest)
    for name, frames in LIVING_CLIPS.items():
        write_clip(name, frames, LIVING/(name+".json"), rest)
    for name, (start,end) in TRAILS.items():
        path = COMBAT/"data"/(name+".json")
        path.parent.mkdir(parents=True, exist_ok=True)
        data = {"trail_effects":[{"start_time":start,"end_time":end,"joint":"Tool_R","item_skin_hand":"main_hand"}]}
        path.write_text(json.dumps(data,indent=2)+"\n",encoding="utf-8")
    print(f"Generated {len(COMBAT_CLIPS)+len(LIVING_CLIPS)} original clips and {len(TRAILS)} trail metadata files.")

if __name__ == "__main__":
    main()
