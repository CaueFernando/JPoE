#!/usr/bin/env python3
"""
JPoE <-> ComfyUI TRELLIS.2 3D PBR Asset Pipeline CLI
====================================================
Generates game-ready textured PBR .glb assets directly from any 2D concept image
using a local ComfyUI server with the ComfyUI-TRELLIS2 extension (default http://127.0.0.1:8188).

Usage:
  python tools/trellis3d.py --check
  python tools/trellis3d.py --image concept.png --out models/props/town_forge.glb
  python tools/trellis3d.py --image concept.png --out models/props/town_house.glb --faces 30000 --tex-size 1024 --normalize
"""

import argparse
import json
import mimetypes
import os
import shutil
import subprocess
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import uuid
from pathlib import Path

DEFAULT_URL = "http://127.0.0.1:8188"
DEFAULT_BLENDER = r"C:\Program Files\Blender Foundation\Blender 5.3\blender.exe"
DEFAULT_COMFY_OUTPUT = r"C:\AI\ComfyUI\output"


def http_json(url: str, data: bytes | None = None, headers: dict | None = None, timeout: int = 30) -> dict:
    req = urllib.request.Request(url, data=data, headers=headers or {})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def check_server(base_url: str) -> bool:
    try:
        stats = http_json(f"{base_url}/system_stats", timeout=5)
        info = http_json(f"{base_url}/object_info/LoadTrellis2Models", timeout=5)
    except Exception as e:
        print(f"[ERROR] ComfyUI not reachable at {base_url}: {e}", file=sys.stderr)
        return False

    sys_info = stats.get("system", {})
    devices = stats.get("devices", [])
    gpu_desc = devices[0]["name"] if devices else "Unknown GPU"
    vram_gb = (devices[0].get("vram_total", 0) / (1024**3)) if devices else 0.0
    has_trellis = "LoadTrellis2Models" in info

    print(f"[OK] ComfyUI {sys_info.get('comfyui_version', '?')} LIVE at {base_url}")
    print(f"     GPU: {gpu_desc} ({vram_gb:.1f} GB VRAM)")
    print(f"     TRELLIS.2 Extension: {'READY' if has_trellis else 'MISSING'}")
    return has_trellis


def upload_image(base_url: str, image_path: Path) -> str:
    boundary = f"----JPoETrellis{uuid.uuid4().hex}"
    mime = mimetypes.guess_type(str(image_path))[0] or "image/png"
    filename = image_path.name
    raw = image_path.read_bytes()

    parts = [
        f"--{boundary}\r\n".encode(),
        f'Content-Disposition: form-data; name="image"; filename="{filename}"\r\n'.encode(),
        f"Content-Type: {mime}\r\n\r\n".encode(),
        raw,
        b"\r\n",
        f"--{boundary}\r\n".encode(),
        b'Content-Disposition: form-data; name="overwrite"\r\n\r\ntrue\r\n',
        f"--{boundary}--\r\n".encode(),
    ]
    body = b"".join(parts)
    headers = {"Content-Type": f"multipart/form-data; boundary={boundary}"}
    resp = http_json(f"{base_url}/upload/image", data=body, headers=headers, timeout=30)
    uploaded_name = resp.get("name", filename)
    subfolder = resp.get("subfolder", "")
    return f"{subfolder}/{uploaded_name}" if subfolder else uploaded_name


def build_trellis2_workflow(
    uploaded_image: str,
    prefix: str,
    resolution: str = "1024_cascade",
    precision: str = "auto",
    faces: int = 25000,
    tex_size: int = 1024,
    seed: int = 42,
    steps: int = 12,
    max_tokens: int = 49152,
    bg_color: str = "black",
) -> dict:
    """
    Constructs the modular ComfyUI-TRELLIS2 PBR GLB workflow:
      LoadImage -> RemoveBackground -> LoadTrellis2Models -> GetConditioning
        -> ImageToShape -> ShapeToTexturedMesh -> ProcessMesh (Simplify+UV)
        -> RasterizePBR (BVH projection) -> ExportTrimesh (.glb)
    """
    return {
        "1": {
            "class_type": "LoadImage",
            "inputs": {"image": uploaded_image},
        },
        "2": {
            "class_type": "Trellis2RemoveBackground",
            "inputs": {
                "image": ["1", 0],
                "low_vram": True,
            },
        },
        "3": {
            "class_type": "LoadTrellis2Models",
            "inputs": {
                "resolution": resolution,
                "precision": precision,
                "attn_backend": "auto",
            },
        },
        "4": {
            "class_type": "Trellis2GetConditioning",
            "inputs": {
                "model_config": ["3", 0],
                "image": ["2", 0],
                "mask": ["2", 1],
                "background_color": bg_color,
            },
        },
        "5": {
            "class_type": "Trellis2ImageToShape",
            "inputs": {
                "model_config": ["3", 0],
                "conditioning": ["4", 0],
                "seed": seed,
                "ss_guidance_strength": 6.5,
                "ss_guidance_rescale": 0.05,
                "ss_sampling_steps": steps,
                "shape_guidance_strength": 6.5,
                "shape_guidance_rescale": 0.05,
                "shape_sampling_steps": steps,
                "max_tokens": max_tokens,
            },
        },
        "6": {
            "class_type": "Trellis2ShapeToTexturedMesh",
            "inputs": {
                "model_config": ["3", 0],
                "conditioning": ["4", 0],
                "shape_slat": ["5", 1],
                "subs": ["5", 2],
                "seed": seed,
                "tex_guidance_strength": 3.0,
                "tex_guidance_rescale": 0.2,
                "tex_sampling_steps": steps,
            },
        },
        "7": {
            "class_type": "Trellis2ProcessMesh",
            "inputs": {
                "trimesh": ["5", 0],
                "remesh": "off",
                "target_face_count": faces,
                "floater_threshold": 0.001,
                "weld_vertices": True,
                "weld_digits": 4,
                "chart_cone_angle": 90.0,
                "chart_refine_iterations": 0,
                "chart_global_iterations": 1,
                "chart_smooth_strength": 1,
                "remesh.fill_holes": True,
                "remesh.fill_holes_perimeter": 0.03,
            },
        },
        "8": {
            "class_type": "Trellis2RasterizePBR",
            "inputs": {
                "trimesh": ["7", 0],
                "voxelgrid": ["6", 0],
                "texture_size": tex_size,
                "original_mesh": ["5", 0],
            },
        },
        "9": {
            "class_type": "Trellis2ExportTrimesh",
            "inputs": {
                "trimesh": ["8", 0],
                "filename_prefix": prefix,
                "file_format": "glb",
            },
        },
    }


def submit_and_wait(base_url: str, workflow: dict, timeout_sec: int = 900) -> dict:
    client_id = uuid.uuid4().hex
    payload = json.dumps({"prompt": workflow, "client_id": client_id}).encode("utf-8")
    resp = http_json(
        f"{base_url}/prompt",
        data=payload,
        headers={"Content-Type": "application/json"},
        timeout=30,
    )
    if "error" in resp and resp["error"]:
        raise RuntimeError(f"ComfyUI rejected workflow: {json.dumps(resp, indent=2)}")

    prompt_id = resp["prompt_id"]
    print(f"[QUEUED] prompt_id={prompt_id} (waiting up to {timeout_sec}s...)")

    start = time.time()
    last_log = 0.0
    while True:
        elapsed = time.time() - start
        if elapsed > timeout_sec:
            raise TimeoutError(f"Timed out after {timeout_sec}s waiting for prompt {prompt_id}")

        hist = http_json(f"{base_url}/history/{prompt_id}", timeout=15)
        if prompt_id in hist:
            entry = hist[prompt_id]
            status = entry.get("status", {})
            if status.get("status_str") == "error":
                raise RuntimeError(f"ComfyUI execution error:\n{json.dumps(status, indent=2)}")
            if status.get("completed", False) or entry.get("outputs"):
                print(f"[DONE] Completed in {elapsed:.1f}s")
                return entry

        if elapsed - last_log >= 10.0:
            print(f"  ... generating 3D PBR mesh ({elapsed:.0f}s elapsed)")
            last_log = elapsed
        time.sleep(2.5)


def extract_and_copy_glb(
    base_url: str,
    history_entry: dict,
    out_path: Path,
    prefix: str,
    comfy_output_dir: Path,
    started_ts: float,
) -> Path:
    outputs = history_entry.get("outputs", {})
    out_path.parent.mkdir(parents=True, exist_ok=True)

    # 1. Inspect ComfyUI history outputs if populated
    candidates: list[str] = []
    file_entries: list[dict] = []

    def walk(obj):
        if isinstance(obj, str) and obj.lower().endswith(".glb"):
            candidates.append(obj)
        elif isinstance(obj, dict):
            if "filename" in obj and str(obj["filename"]).lower().endswith(".glb"):
                file_entries.append(obj)
            for v in obj.values():
                walk(v)
        elif isinstance(obj, list):
            for v in obj:
                walk(v)

    walk(outputs)

    for p_str in candidates:
        p = Path(p_str)
        if p.exists():
            shutil.copy2(p, out_path)
            print(f"[SAVED] Copied local GLB {p} -> {out_path} ({out_path.stat().st_size / 1024 / 1024:.2f} MB)")
            return out_path

    for fe in file_entries:
        qs = urllib.parse.urlencode({
            "filename": fe["filename"],
            "subfolder": fe.get("subfolder", ""),
            "type": fe.get("type", "output"),
        })
        with urllib.request.urlopen(f"{base_url}/view?{qs}", timeout=60) as r:
            out_path.write_bytes(r.read())
        print(f"[SAVED] Downloaded GLB via /view -> {out_path} ({out_path.stat().st_size / 1024 / 1024:.2f} MB)")
        return out_path

    # 2. Scan ComfyUI output directory for Trellis2ExportTrimesh output (<prefix>_YYYYMMDD_HHMMSS.glb)
    if comfy_output_dir.exists():
        prefix_path = Path(prefix)
        search_dir = comfy_output_dir / prefix_path.parent if str(prefix_path.parent) not in ("", ".") else comfy_output_dir
        stem = prefix_path.name
        if search_dir.exists():
            matches = sorted(
                (p for p in search_dir.glob(f"{stem}*.glb") if p.stat().st_mtime >= started_ts - 5.0),
                key=lambda p: p.stat().st_mtime,
                reverse=True,
            )
            if matches:
                chosen = matches[0]
                shutil.copy2(chosen, out_path)
                print(f"[SAVED] Copied ComfyUI GLB {chosen} -> {out_path} ({out_path.stat().st_size / 1024 / 1024:.2f} MB)")
                return out_path

    raise FileNotFoundError(f"Could not locate exported .glb for prefix '{prefix}' in {comfy_output_dir} or outputs:\n{json.dumps(outputs, indent=2)}")


def normalize_glb_with_blender(glb_path: Path, target_height: float, blender_exe: str) -> None:
    if not Path(blender_exe).exists():
        print(f"[WARN] Blender not found at {blender_exe}; skipping normalization.")
        return

    py_expr = f"""
import bpy, mathutils
bpy.ops.wm.read_factory_settings(use_empty=True)
bpy.ops.import_scene.gltf(filepath=r"{glb_path}")
meshes = [o for o in bpy.data.objects if o.type == 'MESH']
if not meshes:
    raise RuntimeError("No mesh objects in GLB")
bpy.ops.object.select_all(action='DESELECT')
for m in meshes:
    m.select_set(True)
bpy.context.view_layer.objects.active = meshes[0]
if len(meshes) > 1:
    bpy.ops.object.join()
obj = bpy.context.view_layer.objects.active
bpy.ops.object.transform_apply(location=True, rotation=True, scale=True)
bbox = [obj.matrix_world @ mathutils.Vector(c) for c in obj.bound_box]
min_x = min(v.x for v in bbox); max_x = max(v.x for v in bbox)
min_y = min(v.y for v in bbox); max_y = max(v.y for v in bbox)
min_z = min(v.z for v in bbox); max_z = max(v.z for v in bbox)
cx = (min_x + max_x) * 0.5
cy = (min_y + max_y) * 0.5
h = max(0.001, max_z - min_z)
scale = {target_height} / h if {target_height} > 0 else 1.0
for v in obj.data.vertices:
    v.co.x = (v.co.x - cx) * scale
    v.co.y = (v.co.y - cy) * scale
    v.co.z = (v.co.z - min_z) * scale
obj.data.update()
bpy.ops.export_scene.gltf(
    filepath=r"{glb_path}",
    export_format='GLB',
    export_texcoords=True,
    export_normals=True,
    export_materials='EXPORT',
    export_image_format='AUTO'
)
print("NORMALIZED_OK", round(h * scale, 3))
"""
    res = subprocess.run([blender_exe, "--background", "--python-expr", py_expr], capture_output=True, text=True)
    if res.returncode != 0 or "NORMALIZED_OK" not in res.stdout:
        print(f"[WARN] Blender normalization warning:\n{res.stderr[-600:]}")
    else:
        print(f"[NORMALIZED] Centered XZ & grounded Y=0 (height={target_height}m) -> {glb_path}")


def main():
    ap = argparse.ArgumentParser(description="JPoE ComfyUI TRELLIS.2 PBR 3D Generator")
    ap.add_argument("--url", default=DEFAULT_URL, help=f"ComfyUI server URL (default: {DEFAULT_URL})")
    ap.add_argument("--check", action="store_true", help="Check ComfyUI + TRELLIS.2 API availability and exit")
    ap.add_argument("--image", help="Path to 2D concept image (PNG/JPG)")
    ap.add_argument("--out", help="Destination .glb path (e.g. models/props/town_forge.glb)")
    ap.add_argument("--resolution", default="1024_cascade", choices=["512", "1024", "1024_cascade", "1536_cascade"])
    ap.add_argument("--faces", type=int, default=25000, help="Target triangle count for game-ready mesh (default: 25000)")
    ap.add_argument("--tex-size", type=int, default=1024, choices=[512, 1024, 2048, 4096], help="PBR texture size (default: 1024)")
    ap.add_argument("--seed", type=int, default=42)
    ap.add_argument("--steps", type=int, default=12, help="Sampling steps for structure/shape/texture (default: 12)")
    ap.add_argument("--max-tokens", type=int, default=49152, help="Max cascade tokens (49152 fits easily on RTX 3090 24GB)")
    ap.add_argument("--normalize", action="store_true", help="Center X/Z and ground Y=0 with Blender 5.3")
    ap.add_argument("--height", type=float, default=2.0, help="Target height in meters when --normalize is used (default: 2.0)")
    ap.add_argument("--blender", default=DEFAULT_BLENDER)
    ap.add_argument("--comfy-output", default=DEFAULT_COMFY_OUTPUT, help=f"ComfyUI output dir (default: {DEFAULT_COMFY_OUTPUT})")
    ap.add_argument("--timeout", type=int, default=900)
    args = ap.parse_args()

    if args.check:
        sys.exit(0 if check_server(args.url) else 1)

    if not args.image or not args.out:
        ap.error("--image and --out are required unless --check is passed")

    img_path = Path(args.image).resolve()
    out_path = Path(args.out).resolve()
    if not img_path.exists():
        print(f"[ERROR] Image not found: {img_path}", file=sys.stderr)
        sys.exit(1)

    if not check_server(args.url):
        sys.exit(1)

    print(f"[UPLOAD] Uploading {img_path.name} to ComfyUI...")
    uploaded = upload_image(args.url, img_path)
    prefix = f"jpoe/{out_path.stem}"
    wf = build_trellis2_workflow(
        uploaded_image=uploaded,
        prefix=prefix,
        resolution=args.resolution,
        faces=args.faces,
        tex_size=args.tex_size,
        seed=args.seed,
        steps=args.steps,
        max_tokens=args.max_tokens,
    )

    started_ts = time.time()
    hist = submit_and_wait(args.url, wf, timeout_sec=args.timeout)
    extract_and_copy_glb(args.url, hist, out_path, prefix, Path(args.comfy_output), started_ts)

    if args.normalize:
        normalize_glb_with_blender(out_path, args.height, args.blender)


if __name__ == "__main__":
    main()
