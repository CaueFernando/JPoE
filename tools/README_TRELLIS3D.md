# JPoE — Pipeline Automático de Assets 3D PBR via ComfyUI + TRELLIS.2

O JPoE agora possui integração direta com a **API HTTP local do ComfyUI** (`http://127.0.0.1:8188`) rodando a extensão **ComfyUI-TRELLIS2** na sua **RTX 3090 (24 GB VRAM)**.

## Como funciona o fluxo completo (Texto → Conceito 2D → 3D PBR `.glb` no Jogo)
1. **Imagem 2D isolada:** você envia uma imagem (ou eu gero a arte conceitual dark-fantasy com `image-generator`).
2. **`tools/trellis3d.py`:** envia a imagem via `POST /upload/image` para o ComfyUI, monta e dispara automaticamente o workflow completo do **TRELLIS.2**:
   - `Trellis2RemoveBackground` → `LoadTrellis2Models (1024_cascade)` → `Trellis2GetConditioning` → `Trellis2ImageToShape` → `Trellis2ShapeToTexturedMesh` → `Trellis2ProcessMesh` (simplificação + UV unwrap) → `Trellis2RasterizePBR` (projeção BVH com Albedo/Roughness/Metallic) → `Trellis2ExportTrimesh (.glb)`
3. **Normalização automática (opcional `--normalize`):** centraliza X/Z, apoia a base em `Y = 0.0` e ajusta a altura real em metros via **Blender 5.3**, salvando o `.glb` pronto em `models/props/`.

## Comandos

### 1. Testar conexão com o ComfyUI + TRELLIS.2
```powershell
python tools/trellis3d.py --check
```

### 2. Gerar um prop 3D PBR pronto para o JPoE
```powershell
python tools/trellis3d.py `
  --image caminho/para/conceito.png `
  --out models/props/town_forge.glb `
  --faces 25000 `
  --tex-size 1024 `
  --normalize --height 2.2
```

## Parâmetros recomendados para o JPoE (RTX 3090 24 GB)
| Tipo de Asset | `--faces` | `--tex-size` | `--resolution` |
|---|---:|---:|---|
| Props pequenos (fogueira, baú, braseiro, cristal) | `15000` | `1024` | `1024_cascade` |
| Props médios (forja, banca mística, estátua, coluna) | `25000` | `1024` | `1024_cascade` |
| Estruturas grandes (casa medieval, naufrágio, portão) | `35000` | `2048` | `1024_cascade` |
