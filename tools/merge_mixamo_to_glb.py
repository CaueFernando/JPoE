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
    parser.add_argument("--out", required=True, help="Output .glb path (e.g. models/marauder.glb)")
    return parser.parse_args(argv)


def clear_scene():
    bpy.ops.wm.read_factory_settings(use_empty=True)


def find_armature(objs):
    for o in objs:
        if o.type == "ARMATURE":
            return o
    return None


def main():
    args = parse_args()
    clear_scene()

    # 1. Import base skinned mesh + armature
    bpy.ops.import_scene.fbx(filepath=os.path.abspath(args.mesh))
    base_armature = find_armature(bpy.context.scene.objects)
    if not base_armature:
        raise RuntimeError("No Armature found in base mesh FBX: " + args.mesh)

    # Clear initial action on base armature; we'll push named NLA tracks cleanly
    if base_armature.animation_data and base_armature.animation_data.action:
        bpy.data.actions.remove(base_armature.animation_data.action)
    base_armature.animation_data_create()

    # 2. Import each animation FBX and attach as a named NLA track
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
            track = base_armature.animation_data.nla_tracks.new()
            track.name = clip_name
            start_frame = int(action.frame_range[0])
            track.strips.new(clip_name, start_frame, action)
            print(f"[OK] Added clip '{clip_name}' ({int(action.frame_range[0])}..{int(action.frame_range[1])})")

        # Delete temporary imported helper objects
        for o in new_objs:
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
