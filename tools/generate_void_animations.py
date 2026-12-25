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

def arc(yaw, twist, lift, reach, roll, step):
    """The hips turn once. Spine, arms and grip supply only local offsets."""
    return p(Root=(0,0,yaw), Torso=(lift*.22,0,twist*.55),
             Chest=(lift*.16,0,twist*.45), Head=(-lift*.24,0,-twist*.36),
             Shoulder_R=(lift*.18,-reach*.14,-reach*.12),
             Shoulder_L=(-lift*.12,reach*.10,reach*.22),
             Arm_R=(lift,-reach*.20,-reach*.78),
             Arm_L=(lift*.64,reach*.14,reach*.44),
             Elbow_R=(0,0,-reach*.21), Elbow_L=(0,0,reach*.12),
             Hand_R=(lift*.12,0,roll*.48), Hand_L=(lift*.09,0,-roll*.28),
             Tool_R=(lift*.10,reach*.22,roll*.52),
             Thigh_R=(step,0,0), Thigh_L=(-step,0,0),
             Knee_R=(max(0,step*.6),0,0), Knee_L=(max(0,-step*.6),0,0))

def smooth(keys):
    """Nonuniform cubic Hermite interpolation with monotone tangents."""
    times = [t for t,_ in keys]
    poses = [pose for _,pose in keys]
    joints = set().union(*poses)
    def sample(i, u, values):
        def slope(j):
            return (values[j+1]-values[j])/(times[j+1]-times[j])
        def tangent(j):
            if j == 0 or j == len(times)-1:
                return 0
            a,b = slope(j-1),slope(j)
            return 2*a*b/(a+b) if a*b > 0 else 0
        dt = times[i+1]-times[i]
        return (values[i]+(values[i+1]-values[i])*u*u*(3-2*u)
                +dt*u*(1-u)*((1-u)*tangent(i)-u*tangent(i+1)))
    result = []
    curves = {j:list(zip(*(pose.get(j,(0,0,0)) for pose in poses))) for j in joints}
    for i,t in enumerate(times[:-1]):
        dt = times[i+1]-t
        steps = max(1,round(dt*40))
        for k in range(steps):
            u = k/steps
            result.append((round(t+dt*u,5),{j:tuple(sample(i,u,v) for v in curves[j]) for j in joints}))
    return result+[keys[-1]]

# The next wind-up begins at the preceding recovery pose. If the player
# releases attack, the remaining tail eases the blade back into guard.
low = arc(26,26,24,80,28,12)
high = arc(-26,-24,-40,72,-14,-12)
coil = arc(-22,-18,-28,68,6,-8)
scoop = arc(18,16,36,64,-16,16)
def turn(pose):
    return {**pose, "Root":(0,0,360+pose.get("Root",(0,0,0))[2])}

COMBAT_CLIPS = {
    "void_scythe_auto_1": [
        (0,p()),(.13,arc(-24,-28,12,56,-8,-8)),
        (.26,arc(4,8,4,104,16,6)),(.37,arc(34,36,12,106,38,16)),
        (.46,low),(.72,p())],
    "void_scythe_auto_2": [
        (0,low),(.12,arc(34,32,34,94,32,16)),
        (.27,arc(0,4,2,112,12,0)),(.40,arc(-30,-32,-32,90,-10,-14)),
        (.50,high),(.78,p())],
    "void_scythe_auto_3": [
        (0,high),(.14,arc(18,26,-18,86,0,12)),
        (.30,arc(134,22,6,104,24,-12)),(.46,arc(272,14,12,110,36,12)),
        (.56,arc(326,8,-2,92,24,4)),(.62,turn(coil)),(.88,turn(p()))],
    "void_scythe_auto_4": [
        (0,coil),(.19,arc(-30,-24,-62,64,-8,-10)),
        (.32,arc(-14,-14,-40,86,-6,2)),(.46,arc(12,10,26,98,-12,18)),
        (.56,arc(24,22,50,86,-22,22)),(.68,scoop),(1.02,p())],
    "void_scythe_finisher": [
        (0,scoop),(.18,arc(-8,-18,26,84,8,-6)),
        (.38,arc(-36,-30,-44,80,12,-16)),(.49,arc(-26,-16,-52,92,16,-4)),
        (.64,arc(8,10,14,112,32,18)),(.78,arc(36,28,46,94,38,24)),
        (1.02,arc(18,14,20,58,14,10)),(1.36,p())],
    # Agony's rising rhythm feeds a broad Antitheus-style descending return.
    # No guard reset between contacts, even across the 360 degree wrap.
    "void_echo": [
        (0,p()),(.16,arc(-38,-28,26,74,-12,-14)),
        (.30,arc(0,4,32,108,14,12)),(.42,arc(64,24,20,106,36,20)),
        (.58,arc(176,18,16,82,28,-14)),(.74,arc(302,12,8,98,12,6)),
        (.84,arc(358,14,-28,108,-6,16)),(.96,arc(394,24,-56,78,-22,10)),
        (1.10,arc(400,18,-48,66,-16,4)),(1.24,arc(366,-6,4,112,14,-12)),
        (1.36,arc(326,-24,36,100,26,-18)),(1.52,arc(332,-16,22,62,18,-8)),
        (1.80,turn(p()))],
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
    "void_scythe_auto_1": [(.16,.39)], "void_scythe_auto_2": [(.16,.41)],
    "void_scythe_auto_3": [(.24,.60)], "void_scythe_auto_4": [(.31,.58)],
    "void_scythe_finisher": [(.48,.79)], "void_scythe_dash": [(.09,.32)],
    "void_echo": [(.18,.42),(.67,.96),(1.12,1.42)],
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
    rest = load_reference_pose(args.wom_jar)
    for name, frames in COMBAT_CLIPS.items():
        write_clip(name, smooth(frames), COMBAT/(name+".json"), rest)
    for name, frames in LIVING_CLIPS.items():
        write_clip(name, frames, LIVING/(name+".json"), rest)
    for name, windows in TRAILS.items():
        path = COMBAT/"data"/(name+".json")
        path.parent.mkdir(parents=True, exist_ok=True)
        data = {"trail_effects":[{"start_time":start,"end_time":end,"joint":"Tool_R","item_skin_hand":"main_hand"}
                                for start,end in windows]}
        path.write_text(json.dumps(data,indent=2)+"\n",encoding="utf-8")
    print(f"Generated {len(COMBAT_CLIPS)+len(LIVING_CLIPS)} original clips and {len(TRAILS)} trail metadata files.")

if __name__ == "__main__":
    main()
