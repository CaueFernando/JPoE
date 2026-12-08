# JPoE — The Twilight Strand

Um *vertical slice* jogável inspirado no Ato 1 de **Path of Exile** (**The Twilight Strand**), com **dois modos visuais** selecionáveis na tela inicial:
- **Modo 3D Isométrico PBR (`gdx-gltf`):** câmera isométrica estilo *Mu Online / Torchlight / PoE*, sombras direcionais em tempo real, IBL, luzes pontuais nos braseiros, rotação suave 360°, bonecos 3D articulados e **suporte automático a modelos `.glb`/`.gltf` do Hugging Face / Mixamo / Blender**.
- **Modo 2.5D Sprites:** sprites dark fantasy 2D ordenados por profundidade + efeitos climáticos.

Construído com **JDK 25 + Maven + Spring Boot 4 (headless) + Lombok + libGDX 1.14.2 + gdx-gltf 2.3.0**.

## Como rodar

No PowerShell, dentro de `c:\Apps\JPoE`:

```powershell
.\run.ps1
```

## Controles

- **Botão Esquerdo (Segurar/Clicar):** Mover / *Heavy Strike* / Coletar Loot / Abrir Baú e Portão
- **Botão Direito (`RMB`):** **Cleave** *(desbloqueado ao matar o primeiro Hungry Corpse e pegar a Gema Vermelha!)*
- **`Q` ou `Espaço`:** **Leap Slam** *(desbloqueado ao abrir o Shipwreck Cache na metade da praia!)*
- **Scroll do Mouse (no modo 3D):** Zoom In / Zoom Out da câmera isométrica
- **`1` / `2`:** Life Flask & Mana Flask *(recarregam ao matar inimigos!)*
- **`I`:** **Inventário em Matriz `10×5` estilo Diablo/PoE** (itens ocupam blocos `1×1`, `1×3`, `2×3`; *LMB* pega/solta/troca/joga no chão; *RMB* equipa rápido ou usa Orbs de Crafting!)
- **`P`:** **Árvore de Passivas** *(19 nós, 3 ramos, Keystones **Resolute Technique**, **Blood Magic** e **Vaal Pact**, + botão de Respec)*
- **`ESC`:** Pausa / Voltar ao menu

## Plugando seus próprios modelos 3D (Hugging Face / Mixamo / Blender)

Basta soltar arquivos `.glb` ou `.gltf` na pasta `c:\Apps\JPoE\models\` — **nem precisa recompilar!**
O `ModelRegistry3D` detecta, normaliza a escala e encaixa os pés no chão (`Y=0`) automaticamente:
- `marauder.glb`, `zombie.glb`, `spitter.glb`, `hillock.glb` *(detecta clipes `idle`, `run`/`walk`, `attack`/`slash`, `jump`/`leap` automaticamente)*
- `shipwreck.glb`, `iron_gate.glb`, `chest.glb`, `brazier.glb`, `rock.glb`

Também há um script pronto em `tools/merge_mixamo_to_glb.py` para juntar os clipes `.fbx` do Mixamo em um único `.glb` via Blender CLI. Veja `models/README.txt`.

## Balanceamento & Sprites 2D

- **Balanceamento completo:** `src/main/resources/application.yml` (vida, dano, cooldowns, flasks, Hillock fase 1 e 2)
- **Sprites 2D:** `src/main/resources/assets/textures/` (`marauder.png`, `zombie.png`, `spitter.png`, `hillock.png`, `sand_tile.png`, `shipwreck.png`, `iron_gate.png`)
