"""
JPoE Helper — Merge Mixamo FBX Animations into a Single Game-Ready .GLB
=======================================================================
Usage (run via Blender CLI, no GUI needed):
    blender --background --python tools/merge_mixamo_to_glb.py -- \
        --mesh path/to/Idle.fbx \
        --anims Idle=path/to/Idle.fbx Run=path/to/Run.fbx Attack=path/to/Slash.fbx Jump=path/to/Jump.fbx \
        --out models/marauder.glb

Workflow from Hunyuan3D:
1. Generate character mesh (.glb) in A-Pose or T-Pose using Hunyuan3D.
2. Upload to Mixamo (https://www.mixamo.com), auto-rig, and download:
   - Idle.fbx   (With Skin)
   - Run.fbx    (Without Skin)
   - Slash.fbx  (Without Skin)
   - Jump.fbx   (Without Skin)
3. Run this script -> drops a single multi-animation .glb straight into models/marauder.glb!
"""

import argparse
import os
import sys
import bpy


def parse_args():
    argv = sys.argv
    if "--" in argv:
        argv = argv[argv.index("--") + 1:]
    else:
        argv = []
    parser = argparse.ArgumentParser()
    parser.add_argument("--mesh", required=True, help="Base FBX (With Skin) from Mixamo")
    parser.add_argument("--anims", nargs="+", required=True, help="ClipName=path.fbx pairs (e.g. Idle=Idle.fbx Run=Run.fbx)")
    parser.add_argument("--tex-source", required=False, help="Optional original Hunyuan3D .glb to restore PBR textures/materials from")
    parser.add_argument("--out", required=True, help="Output .glb path (e.g. models/marauder.glb)")
    return parser.parse_args(argv)


def clear_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)


def find_armature(objs):
    for o in objs:
        if o.type == "ARMATURE":
            return o
    return None


def get_action_fcurves(action):
    fcurves = []
    if hasattr(action, "fcurves") and action.fcurves:
        fcurves = list(action.fcurves)
    elif hasattr(action, "layers"):
        for layer in action.layers:
            for strip in layer.strips:
                for bag in getattr(strip, "channelbags", []):
                    fcurves.extend(bag.fcurves)
    return fcurves


def get_hips_y_frame0(action):
    for fc in get_action_fcurves(action):
        dp = fc.data_path.lower()
        if "hips" in dp and dp.endswith(".location") and fc.array_index == 1:
            if fc.keyframe_points:
                return fc.keyframe_points[0].co[1]
    return None


def strip_horizontal_root_motion(action, target_hips_y=None, ground_clamp_y=False):
    """Locks horizontal (X, Z) translation on Hips to frame 1 and aligns vertical Y to Idle baseline."""
    fcurves = get_action_fcurves(action)
    locked = 0
    y_shift = 0.0
    for fc in fcurves:
        dp = fc.data_path.lower()
        if "hips" in dp and dp.endswith(".location"):
            if fc.array_index in (0, 2) and fc.keyframe_points:
                base_val = fc.keyframe_points[0].co[1]
                for kp in fc.keyframe_points:
                    kp.co[1] = base_val
                    kp.handle_left[1] = base_val
                    kp.handle_right[1] = base_val
                fc.update()
                locked += 1
            elif fc.array_index == 1 and target_hips_y is not None and fc.keyframe_points:
                cur_y = fc.keyframe_points[0].co[1]
                delta = target_hips_y - cur_y
                if abs(delta) > 15.0:  # cross-character retarget height mismatch (in cm)
                    for kp in fc.keyframe_points:
                        kp.co[1] += delta
                        kp.handle_left[1] += delta
                        kp.handle_right[1] += delta
                    y_shift = delta
                if ground_clamp_y:
                    # Keep feet planted on the ground during overhead Ground Slam (no airborne jump!)
                    max_y = target_hips_y + 6.0
                    for kp in fc.keyframe_points:
                        if kp.co[1] > max_y:
                            kp.co[1] = max_y
                            kp.handle_left[1] = max_y
                            kp.handle_right[1] = max_y
                fc.update()
    return locked, y_shift


def main():
    args = parse_args()
    clear_scene()

    # 1. Import base skinned mesh + armature
    bpy.ops.import_scene.fbx(filepath=os.path.abspath(args.mesh))
    base_armature = find_armature(bpy.context.scene.objects)
    if not base_armature:
        raise RuntimeError("No Armature found in base mesh FBX: " + args.mesh)

    # 1b. Optional: restore original PBR material/textures from Hunyuan3D .glb
    if args.tex_source:
        before_objs = set(bpy.context.scene.objects)
        bpy.ops.import_scene.gltf(filepath=os.path.abspath(args.tex_source))
        tex_objs = set(bpy.context.scene.objects) - before_objs
        source_mat = None
        for o in tex_objs:
            if o.type == "MESH" and o.data.materials:
                source_mat = o.data.materials[0]
                break
        if source_mat:
            for o in before_objs:
                if o.type == "MESH":
                    o.data.materials.clear()
                    o.data.materials.append(source_mat)
            print(f"[OK] Restored PBR material '{source_mat.name}' from {args.tex_source}")
        for o in tex_objs:
            bpy.data.objects.remove(o, do_unlink=True)

    # Clear initial action on base armature; we'll push named NLA tracks cleanly
    if base_armature.animation_data and base_armature.animation_data.action:
        bpy.data.actions.remove(base_armature.animation_data.action)
    base_armature.animation_data_create()

    # 2. Import each animation FBX and attach as a named NLA track
    base_hips_y = None
    for pair in args.anims:
        clip_name, fbx_path = pair.split("=", 1)
        before_objs = set(bpy.context.scene.objects)
        before_actions = set(bpy.data.actions)

        bpy.ops.import_scene.fbx(filepath=os.path.abspath(fbx_path))
        new_objs = set(bpy.context.scene.objects) - before_objs
        new_actions = set(bpy.data.actions) - before_actions

        if not new_actions:
            print(f"[WARN] No action found in {fbx_path}")
        else:
            action = next(iter(new_actions))
            action.name = clip_name
            action.use_fake_user = True
            if base_hips_y is None:
                base_hips_y = get_hips_y_frame0(action)
            locked, y_shift = strip_horizontal_root_motion(action, base_hips_y, ground_clamp_y=(clip_name == "GroundSlam"))
            track = base_armature.animation_data.nla_tracks.new()
            track.name = clip_name
            start_frame = int(action.frame_range[0])
            track.strips.new(clip_name, start_frame, action)
            print(f"[OK] Added clip '{clip_name}' ({int(action.frame_range[0])}..{int(action.frame_range[1])}, locked_root_axes={locked}, y_shift={y_shift:.1f})")

        # Delete temporary imported helper objects
        for o in new_objs:
            bpy.data.objects.remove(o, do_unlink=True)

    # 2b. Clean up stray un-skinned helper meshes (e.g. Mixamo/Blender Icosphere at origin)
    for o in list(bpy.context.scene.objects):
        if o == base_armature:
            continue
        if o.type == "MESH":
            has_arm_mod = any(m.type == "ARMATURE" for m in o.modifiers)
            if not has_arm_mod and o.parent != base_armature:
                print(f"[CLEAN] Removing stray un-skinned mesh '{o.name}'")
                bpy.data.objects.remove(o, do_unlink=True)

    # 3. Export single GLB with all NLA tracks embedded
    out_path = os.path.abspath(args.out)
    os.makedirs(os.path.dirname(out_path), exist_ok=True)
    bpy.ops.export_scene.gltf(
        filepath=out_path,
        export_format="GLB",
        export_animations=True,
        export_nla_strips=True,
        export_apply=False,
    )
    print(f"[DONE] Exported JPoE 3D model -> {out_path}")


if __name__ == "__main__":
    main()
