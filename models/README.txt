=== JPoE — Pasta de Modelos 3D (.glb / .gltf) ===

Solte arquivos .glb ou .gltf nesta pasta (c:\Apps\JPoE\models\) para substituir
automaticamente qualquer modelo 3D procedural SEM precisar recompilar!

Nomes reconhecidos automaticamente:
  marauder.glb    -> Jogador (auto-detecta animacoes: idle, run/walk, attack/slash, jump/leap)
  zombie.glb      -> Hungry Corpse
  spitter.glb     -> Sand Spitter
  hillock.glb     -> Boss Hillock
  shipwreck.glb   -> Navio naufragado (prop estatico)
  iron_gate.glb   -> Portao de Lioneye's Watch (prop estatico)
  chest.glb       -> Bau Shipwreck Cache
  brazier.glb     -> Braseiro com fogo
  rock.glb        -> Rochas costeiras

Escala e altura dos pes (Y=0) sao normalizadas automaticamente pelo ModelRegistry3D!

Pipeline sugerido com IA (Hugging Face):
1. Props estaticos (shipwreck, iron_gate, rock):
   - Gere direto no Hunyuan3D-2 ou TRELLIS -> exporte .glb -> solte aqui!
2. Personagens/Mobs animados (marauder, zombie, hillock):
   - Gere o personagem em A-Pose ou T-Pose no Hunyuan3D-2 / TRELLIS.
   - Passe no Mixamo (mixamo.com) ou UniRig para criar o esqueleto + animacoes (Idle, Run, Slash).
   - No Blender, junte as animacoes e exporte como glTF Binary (.glb) -> solte aqui!
