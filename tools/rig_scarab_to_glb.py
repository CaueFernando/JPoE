"""
Auto-rigs and animates a static Hunyuan3D / Sketchfab scarab beetle .glb into a
fully animated 6-legged glTF/GLB monster (Idle, Run, Attack, Death) for JPoE!

Usage:
  blender --background --python tools/rig_scarab_to_glb.py -- ^
      --input models/scarab.glb ^
      --output models/spitter.glb
"""
import argparse
import math
import sys
import bpy
import mathutils


def parse_args():
    argv = sys.argv
    if "--" in argv:
        argv = argv[argv.index("--") + 1:]
    else:
        argv = []
    p = argparse.ArgumentParser()
    p.add_argument("--input", required=True)
    p.add_argument("--output", required=True)
    return p.parse_args(argv)


def clear_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)


def point_to_segment(p, a, b):
    ab = b - a
    ab_len_sq = ab.length_squared
    if ab_len_sq < 1e-8:
        return (p - a).length, 0.0
    t = (p - a).dot(ab) / ab_len_sq
    t_clamped = max(0.0, min(1.0, t))
    closest = a + ab * t_clamped
    return (p - closest).length, t_clamped


def smoothstep(edge0, edge1, x):
    t = max(0.0, min(1.0, (x - edge0) / (edge1 - edge0)))
    return t * t * (3.0 - 2.0 * t)


def create_action_and_nla(arm_obj, name, keyframe_fn):
    action = bpy.data.actions.new(name=name)
    if not arm_obj.animation_data:
        arm_obj.animation_data_create()
    arm_obj.animation_data.action = action
    if hasattr(arm_obj.animation_data, "action_slot") and action.slots:
        arm_obj.animation_data.action_slot = action.slots[0]

    # Reset all pose bones before keying
    for pb in arm_obj.pose.bones:
        pb.rotation_mode = 'XYZ'
        pb.location = (0.0, 0.0, 0.0)
        pb.rotation_euler = (0.0, 0.0, 0.0)
        pb.scale = (1.0, 1.0, 1.0)

    keyframe_fn(arm_obj)

    # Push to NLA track so glTF exports all clips cleanly
    track = arm_obj.animation_data.nla_tracks.new()
    track.name = name
    start = int(action.frame_range[0])
    strip = track.strips.new(name, start, action)
    strip.name = name
    arm_obj.animation_data.action = None
    print(f"[OK] Baked scarab clip '{name}' ({int(action.frame_range[0])}..{int(action.frame_range[1])})")


def key_pose(pb, frame, loc=None, rot_deg=None):
    if loc is not None:
        pb.location = loc
        pb.keyframe_insert(data_path="location", frame=frame)
    if rot_deg is not None:
        pb.rotation_euler = tuple(math.radians(a) for a in rot_deg)
        pb.keyframe_insert(data_path="rotation_euler", frame=frame)


def main():
    args = parse_args()
    clear_scene()
    bpy.context.scene.render.fps = 30

    bpy.ops.import_scene.gltf(filepath=args.input)
    meshes = [o for o in bpy.data.objects if o.type == 'MESH']
    if not meshes:
        raise RuntimeError(f"No mesh found in {args.input}")

    # Join if multiple meshes
    bpy.ops.object.select_all(action='DESELECT')
    for m in meshes:
        m.select_set(True)
    bpy.context.view_layer.objects.active = meshes[0]
    if len(meshes) > 1:
        bpy.ops.object.join()
    mesh_obj = bpy.context.view_layer.objects.active
    mesh_obj.name = "ScarabMesh"

    # Unparent from any empty wrapper while preserving world transform, then apply
    bpy.ops.object.parent_clear(type='CLEAR_KEEP_TRANSFORM')
    for o in list(bpy.data.objects):
        if o != mesh_obj:
            bpy.data.objects.remove(o, do_unlink=True)

    bpy.ops.object.select_all(action='DESELECT')
    mesh_obj.select_set(True)
    bpy.context.view_layer.objects.active = mesh_obj
    bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)

    # Center horizontally and ground feet at Z = 0.000
    verts_co = [v.co.copy() for v in mesh_obj.data.vertices]
    min_x = min(v.x for v in verts_co)
    max_x = max(v.x for v in verts_co)
    min_y = min(v.y for v in verts_co)
    max_y = max(v.y for v in verts_co)
    min_z = min(v.z for v in verts_co)
    max_z = max(v.z for v in verts_co)

    cx = 0.5 * (min_x + max_x)
    cy = 0.5 * (min_y + max_y)
    shift = mathutils.Vector((-cx, -cy, -min_z))
    for v in mesh_obj.data.vertices:
        v.co += shift
    mesh_obj.data.update()

    height = max_z - min_z
    width = max_x - min_x
    length = max_y - min_y
    print(f"[INFO] Grounded scarab mesh: W={width:.3f}, L={length:.3f}, H={height:.3f} (feet at Z=0.000)")

    # Build 9-bone insect armature aligned to grounded mesh (horn faces -Y -> glTF +Z)
    arm_data = bpy.data.armatures.new("ScarabArmature")
    arm_obj = bpy.data.objects.new("ScarabArmature", arm_data)
    bpy.context.collection.objects.link(arm_obj)
    bpy.context.view_layer.objects.active = arm_obj
    bpy.ops.object.mode_set(mode='EDIT')

    def add_bone(name, head, tail, parent_name=None):
        b = arm_data.edit_bones.new(name)
        b.head = mathutils.Vector(head)
        b.tail = mathutils.Vector(tail)
        if parent_name:
            b.parent = arm_data.edit_bones[parent_name]
        return b

    # Bone coordinates in grounded space (Z in 0..1.09, Y in -0.98..+0.98, horn at -Y)
    add_bone("Root", (0.0, 0.0, 0.48), (0.0, 0.0, 0.72), None)
    add_bone("Body", (0.0, 0.05, 0.48), (0.0, -0.35, 0.50), "Root")
    add_bone("Head", (0.0, -0.44, 0.46), (0.0, -0.92, 0.62), "Body")

    leg_defs = {
        "Leg_L1": (mathutils.Vector((-0.34, -0.42, 0.42)), mathutils.Vector((-0.48, -0.78, 0.02))),
        "Leg_R1": (mathutils.Vector((+0.34, -0.42, 0.42)), mathutils.Vector((+0.48, -0.78, 0.02))),
        "Leg_L2": (mathutils.Vector((-0.52,  0.02, 0.40)), mathutils.Vector((-0.80,  0.04, 0.02))),
        "Leg_R2": (mathutils.Vector((+0.52,  0.02, 0.40)), mathutils.Vector((+0.80,  0.04, 0.02))),
        "Leg_L3": (mathutils.Vector((-0.42,  0.46, 0.40)), mathutils.Vector((-0.52,  0.78, 0.02))),
        "Leg_R3": (mathutils.Vector((+0.42,  0.46, 0.40)), mathutils.Vector((+0.52,  0.78, 0.02))),
    }
    for lname, (h, t) in leg_defs.items():
        add_bone(lname, h, t, "Body")

    bpy.ops.object.mode_set(mode='OBJECT')

    # Parent mesh to armature with Armature modifier
    mesh_obj.parent = arm_obj
    mod = mesh_obj.modifiers.new(name="Armature", type='ARMATURE')
    mod.object = arm_obj

    # Create vertex groups
    vg_names = ["Root", "Body", "Head"] + list(leg_defs.keys())
    vgs = {n: mesh_obj.vertex_groups.new(name=n) for n in vg_names}

    # Assign clean smooth anatomical weights
    for v in mesh_obj.data.vertices:
        p = v.co
        # Check whether vertex belongs to a leg: below carapace rim or outside central shell
        shell_r = math.sqrt((p.x / 0.56) ** 2 + ((p.y - 0.04) / 0.68) ** 2)
        is_low_or_outer = (p.z < 0.46) and (shell_r > 0.72 or p.z < 0.24)

        best_leg = None
        best_dist = 999.0
        best_t = 0.0
        if is_low_or_outer:
            for lname, (a, b) in leg_defs.items():
                # Keep left legs strictly on -X side and right legs strictly on +X side
                if ("_L" in lname and p.x > 0.05) or ("_R" in lname and p.x < -0.05):
                    continue
                d, t = point_to_segment(p, a, b)
                if d < best_dist:
                    best_dist = d
                    best_leg = lname
                    best_t = t

        leg_weight = 0.0
        if best_leg is not None and best_dist < 0.34:
            # Smooth transition from body near hip -> 1.0 along leg shaft & foot
            t_w = smoothstep(0.04, 0.30, best_t)
            z_w = 1.0 - smoothstep(0.32, 0.50, p.z)
            d_w = 1.0 - smoothstep(0.20, 0.34, best_dist)
            leg_weight = max(t_w * d_w, z_w * d_w)
            if p.z < 0.20:
                leg_weight = max(leg_weight, 0.96)

        # Head + horn region (front center, Y < -0.42)
        head_weight = 0.0
        if p.y < -0.40 and abs(p.x) < 0.42 and leg_weight < 0.7:
            y_w = smoothstep(-0.40, -0.60, p.y)
            x_w = 1.0 - smoothstep(0.24, 0.42, abs(p.x))
            head_weight = y_w * x_w * (1.0 - leg_weight)

        body_weight = max(0.0, 1.0 - leg_weight - head_weight)
        total = leg_weight + head_weight + body_weight
        if total < 1e-6:
            body_weight = 1.0
            total = 1.0

        if leg_weight > 0.001 and best_leg:
            vgs[best_leg].add([v.index], leg_weight / total, 'REPLACE')
        if head_weight > 0.001:
            vgs["Head"].add([v.index], head_weight / total, 'REPLACE')
        if body_weight > 0.001:
            vgs["Body"].add([v.index], body_weight / total, 'REPLACE')

    print("[OK] Assigned smooth anatomical vertex weights to 9 bones")

    # ==================== ANIMATIONS ====================
    bpy.context.view_layer.objects.active = arm_obj
    bpy.ops.object.mode_set(mode='POSE')

    # 1. IDLE (0..60, looping breathing + subtle predatory horn scan)
    def anim_idle(arm):
        pb = arm.pose.bones
        for f in range(0, 61, 5):
            phase = (f / 60.0) * math.tau
            bob = math.sin(phase) * 0.025
            key_pose(pb["Body"], f, loc=(0.0, bob, 0.0), rot_deg=(math.sin(phase) * 2.2, 0.0, math.sin(phase * 0.5) * 1.5))
            key_pose(pb["Head"], f, rot_deg=(math.sin(phase) * 4.5, math.sin(phase) * 5.0, 0.0))
            for lname in leg_defs:
                sign = 1.0 if "_L" in lname else -1.0
                key_pose(pb[lname], f, rot_deg=(math.sin(phase) * 2.5, 0.0, sign * math.sin(phase) * 1.8))

    # 2. RUN (0..24, fast alternating tripod insect gait!)
    def anim_run(arm):
        pb = arm.pose.bones
        tripod_a = {"Leg_L1", "Leg_R2", "Leg_L3"}
        for f in range(0, 25, 2):
            phase = (f / 24.0) * math.tau
            # Subtle body bounce (2x frequency) + roll
            bob = abs(math.sin(phase)) * 0.032
            roll = math.sin(phase) * 4.8
            pitch = math.cos(phase * 2.0) * 2.2
            key_pose(pb["Body"], f, loc=(0.0, bob, 0.0), rot_deg=(pitch, 0.0, roll))
            key_pose(pb["Head"], f, rot_deg=(-3.0 + math.cos(phase * 2.0) * 3.0, math.sin(phase) * 4.0, 0.0))

            for lname in leg_defs:
                p_leg = phase if lname in tripod_a else (phase + math.pi)
                side = -1.0 if "_L" in lname else 1.0
                # Swing forward/back + lift during forward recovery
                swing = math.sin(p_leg) * 16.0
                lift = max(0.0, math.cos(p_leg)) * 18.0
                key_pose(pb[lname], f, rot_deg=(lift * 0.65, side * swing, -side * lift))

    # 3. ATTACK (0..30, rear up -> snap head/horn forward to spit acid -> settle)
    def anim_attack(arm):
        pb = arm.pose.bones
        # Frame 0: neutral
        key_pose(pb["Body"], 0, loc=(0, 0, 0), rot_deg=(0, 0, 0))
        key_pose(pb["Head"], 0, rot_deg=(0, 0, 0))
        for lname in leg_defs:
            key_pose(pb[lname], 0, rot_deg=(0, 0, 0))

        # Frame 9: dramatic rear-up telegraph
        key_pose(pb["Body"], 9, loc=(0, 0.06, 0.05), rot_deg=(16, 0, 0))
        key_pose(pb["Head"], 9, rot_deg=(20, 0, 0))
        key_pose(pb["Leg_L1"], 9, rot_deg=(24, -14, 18))
        key_pose(pb["Leg_R1"], 9, rot_deg=(24, 14, -18))
        for lname in ("Leg_L2", "Leg_R2", "Leg_L3", "Leg_R3"):
            key_pose(pb[lname], 9, rot_deg=(-8, 0, 0))

        # Frame 14: violent snap forward (spit launch!)
        key_pose(pb["Body"], 14, loc=(0, -0.04, -0.08), rot_deg=(-14, 0, 0))
        key_pose(pb["Head"], 14, rot_deg=(-22, 0, 0))
        key_pose(pb["Leg_L1"], 14, rot_deg=(-14, 10, -10))
        key_pose(pb["Leg_R1"], 14, rot_deg=(-14, -10, 10))
        for lname in ("Leg_L2", "Leg_R2", "Leg_L3", "Leg_R3"):
            key_pose(pb[lname], 14, rot_deg=(6, 0, 0))

        # Frame 21: slight recovery bounce
        key_pose(pb["Body"], 21, loc=(0, 0.01, 0), rot_deg=(3, 0, 0))
        key_pose(pb["Head"], 21, rot_deg=(4, 0, 0))
        for lname in leg_defs:
            key_pose(pb[lname], 21, rot_deg=(0, 0, 0))

        # Frame 30: neutral
        key_pose(pb["Body"], 30, loc=(0, 0, 0), rot_deg=(0, 0, 0))
        key_pose(pb["Head"], 30, rot_deg=(0, 0, 0))
        for lname in leg_defs:
            key_pose(pb[lname], 30, rot_deg=(0, 0, 0))

    # 4. DEATH (0..42, jolts up, flips upside-down onto armored back, legs curl & twitch!)
    def anim_death(arm):
        pb = arm.pose.bones
        # Root bone local axes: head=(0,0,0.48), tail=(0,0,0.72) -> +Y is world +Z (up), +Z is world -Y (forward)!
        # Flipping 180 deg around Root's Z axis rolls the scarab onto its back!
        # Since carapace top is at z=0.96..1.08 and Root is at z=0.48, when flipped 180 deg
        # carapace top moves to 0.48 - 0.50 = -0.02 -> so loc.y = +0.04 puts back right on Z = 0.02!
        key_pose(pb["Root"], 0, loc=(0.0, 0.0, 0.0), rot_deg=(0, 0, 0))
        key_pose(pb["Root"], 8, loc=(0.0, 0.22, -0.08), rot_deg=(-14, 0, 75))
        key_pose(pb["Root"], 18, loc=(0.0, 0.14, -0.12), rot_deg=(-8, 0, 165))
        key_pose(pb["Root"], 25, loc=(0.0, 0.08, -0.12), rot_deg=(0, 0, 182))
        key_pose(pb["Root"], 32, loc=(0.0, 0.07, -0.12), rot_deg=(0, 0, 178))
        key_pose(pb["Root"], 42, loc=(0.0, 0.07, -0.12), rot_deg=(0, 0, 180))

        key_pose(pb["Head"], 0, rot_deg=(0, 0, 0))
        key_pose(pb["Head"], 16, rot_deg=(18, 0, 0))
        key_pose(pb["Head"], 42, rot_deg=(-12, 0, 0))

        # Legs curl inward over belly and do two creepy insect death twitches
        for lname in leg_defs:
            side = -1.0 if "_L" in lname else 1.0
            key_pose(pb[lname], 0, rot_deg=(0, 0, 0))
            key_pose(pb[lname], 12, rot_deg=(15, 0, side * 22))
            key_pose(pb[lname], 24, rot_deg=(-25, 0, -side * 38))
            key_pose(pb[lname], 29, rot_deg=(-10, 0, -side * 22))  # twitch 1
            key_pose(pb[lname], 34, rot_deg=(-30, 0, -side * 42))
            key_pose(pb[lname], 38, rot_deg=(-22, 0, -side * 32))  # twitch 2
            key_pose(pb[lname], 42, rot_deg=(-32, 0, -side * 44))  # curled dead

    create_action_and_nla(arm_obj, "Idle", anim_idle)
    create_action_and_nla(arm_obj, "Run", anim_run)
    create_action_and_nla(arm_obj, "Attack", anim_attack)
    create_action_and_nla(arm_obj, "Death", anim_death)

    bpy.ops.object.mode_set(mode='OBJECT')

    # Export to GLB (preserving 2048x2048 PBR textures + all 4 skeletal clips!)
    bpy.ops.export_scene.gltf(
        filepath=args.output,
        export_format='GLB',
        export_texcoords=True,
        export_normals=True,
        export_materials='EXPORT',
        export_animations=True,
        export_nla_strips=True,
        export_skins=True,
        export_yup=True,
    )
    print(f"\n[DONE] Exported animated 6-legged Scarab -> {args.output}")


if __name__ == "__main__":
    main()
