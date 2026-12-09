# JPoE — Estudo de Game Design: Evolução de Skills, Supports e Sockets de Equipamento

> **Objetivo do estudo:** Avaliar criticamente a mecânica atual de Skills/Supports herdada de *Path of Exile 1* dentro da realidade do **JPoE** (onde Skills e Supports **não possuem level/XP individual**), comparar abordagens dos principais ARPGs do mercado e propor caminhos concretos — incluindo interface, regras e impacto na arquitetura atual — para dar ao JPoE uma **identidade própria, profunda e sem atritos desnecessários**.

---

## 1. Diagnóstico do Sistema Atual do JPoE

### Premissas Já Consolidadas do JPoE
1. **Skills não têm level/XP individual** — o poder cresce via atributos (`STR/DEX/INT`), equipamentos, árvore de 649 passivas, suportes, auras e interações mecânicas.
2. **Supports não têm level/XP individual** — são modificadores orientados a `SkillTag` (`ATTACK`, `SPELL`, `MELEE`, `PROJECTILE`, `AREA`, `FIRE`, `COLD`, `LIGHTNING`, `PHYSICAL`, `CHAOS`, `DURATION`, `MOVEMENT`, `AURA`, `CHANNELING`) definidos em `data/supports.yml` e avaliados pelo `ModifierEngine`.
3. **Auras usam reserva FIXA de mana** (`data/auras.yml`, sem reserva percentual e sem eficiência de reserva).
4. **Equipamentos possuem sockets com limites claros:** até **4 sockets** em *Helmet / Gloves / Boots*, até **6 sockets** em *Body Armour / Armas 2H*, e até **3 sockets** em *Armas 1H / Escudos*, com cores R/G/B e links dourados.

### Por que "Gemas Físicas de Skill nos Equipamentos" (PoE 1) gera atrito sem retorno no JPoE?

No *Path of Exile 1*, obrigar o jogador a encaixar pedras físicas de skill e suporte dentro de armaduras faz sentido por dois motivos que **não existem no JPoE**:
- Lá, a gema upa do nível 1 ao 20/21 e acumula 20% Quality (ou seja, a própria gema é um ativo de progressão e comércio).
- Lá, a economia inteira gira em torno de conseguir um `6-Link` no peitoral para liberar a skill principal.

Sem evolução individual das gemas, manter Skills e Supports como pedras físicas encaixadas na armadura traz **4 problemas práticos**:
1. **Fricção na troca de equipamento:** Você dropa um peitoral raro incrível (ou uma nova espada para Dual Wield), mas se equipá-lo imediatamente, **perde suas skills da hotbar** até desencaixar gemas, rolar cores com *Chromatic Orb*, ligar com *Fusing* e reencaixar tudo.
2. **Poluição do inventário (`clutter`):** Como não há level nem variação de qualidade na pedra de *Cleave* ou *Added Fire*, dropar uma segunda cópia da mesma gema é completamente inútil — só ocupa espaço na mochila.
3. **Limitação artificial de experimentação:** O jogador deixa de testar *Ground Slam* ou *Frost Bolt* no meio da fase porque não tem um socket azul ou verde livre no equipamento atual.
4. **Desperdício do potencial dos sockets de equipamento:** Os 4/6 sockets das armaduras ficam "reféns" das skills, em vez de servirem como uma camada própria de customização do equipamento (como no *Diablo*).

### O que JÁ temos e vale ouro (100% reaproveitável!)
- `SkillTag` (14 tags) + `skills.yml` + `supports.yml` + `SkillAndAuraRegistry`: o motor de compatibilidade por tags já é **totalmente desacoplado dos itens**.
- `ModifierEngine`: já aceita modificadores de qualquer fonte (`equipment`, `socket_gem`, `resonance`, `support`, `aura`, `passive`) sem duplicar fórmulas.
- `InventoryOverlay`: já renderiza sockets **1..6 em zig-zag** com cores R/G/B e links dourados, além de *Jeweller's*, *Chromatic* e *Fusing Orbs*.

---

## 2. Benchmark de ARPGs Populares

| Jogo | Onde ficam Skills & Supports? | Como controla quantos Supports você usa? | Papel dos Sockets no Equipamento | Pontos Fortes | Pontos Fracos / Riscos |
|---|---|---|---|---|---|
| **Path of Exile 1** | Gemas físicas nos sockets do equipamento | Quantidade de sockets linkados + cores no item | 100% ocupados por Skill/Support Gems | Sensação épica do 6-Link; alta profundidade | Grande atrito ao trocar de equipamento; gemas repetidas poluem inventário |
| **Torchlight: Infinite** | **Tela própria de Skills** (sem gemas na armadura) | **Orçamento de Energia (`Energy`)** fornecido pelos equipamentos | Equipamentos não carregam skills (focam em stats + Energy) | Troca de gear sem dor; fácil testar builds; gear ainda importa para o teto de suportes | "Energy Squeeze" (trocar um item de alta energia pode desligar suportes se não ficar claro na UI) |
| **Path of Exile 2** | **Painel de Skills dedicado**; suportes encaixam direto na skill | Cada skill expande de 2 → 5 slots com *Jeweller's Orb*; limite de 1 cópia de cada suporte por personagem | **Runas & Soul Cores** (atributos, resistências, conversão, efeitos fixos) | Zero atrito ao trocar armadura; sockets viram customização limpa de gear | Sem gemas upáveis, rolar slots em cada skill individual pode virar repetitivo se mal balanceado |
| **Last Epoch** | **5 Skills Especializadas** (cada uma com mini-árvore própria) | Pontos de XP da própria skill | Sem sockets (crafting focado em afixos/forja) | Zero RNG; transformações mecânicas radicais | Exige desenhar uma mini-árvore exclusiva por skill (escala caro em conteúdo) |
| **Undecember** | **Tabuleiro Hexagonal de Runas** (fora do equipamento) | Links direcionais no grid + cores R/G/B | Equipamentos focam em afixos/crafting | Puzzle espacial muito viciante; suportes podem conectar em 2 skills | Alto RNG para rolar direções/cores; curva inicial complexa |
| **Diablo II / IV & Grim Dawn** | Árvore/Livro de Skills do personagem | Pontos de skill + limites de barra | **Gemas, Runas, Runewords (D2) e Components (GD)** para atributos e mecânicas especiais | Trocar gear é imediato; Runewords e Components dão identidade absurda aos sockets | Sem suportes por tags, a combinatória de skills costuma ser bem menor que PoE/TLI |

---

## 3. Evolução de Skills & Supports (Eliminando Gemas Físicas de Skill)

Abaixo estão **4 propostas concretas** para desacoplar totalmente Skills & Supports dos sockets de equipamento, mantendo 100% da nossa profundidade de `SkillTag` e `supports.yml`.

---

### Proposta A — "Grimório + Orçamento de Foco" *(Inspirado em Torchlight: Infinite)*

#### Como funciona
- Uma tela dedicada **`[K] Codex of Skills`** substitui completamente as pedras físicas de skills/supports.
- **Desbloqueio:** Skills e Supports são aprendidos permanentemente no personagem (via progressão de level, recompensas de Boss/Baú ou drop de *Tomo de Habilidade* — aprendeu uma vez, fica disponível para sempre na biblioteca do personagem).
- **Estrutura:** Você configura até **6 Skills Ativas** (mapeadas para `LMB, RMB, Q, W, E, R`) + **Auras**. Cada Skill Ativa possui **até 5 Slots de Suporte**.
- **O limitador estratégico — Orçamento de Foco (`Focus / Resonance`):**
  - Seu personagem tem um teto de **Focus** que cresce com: **Level do Personagem + Equipamentos** (peitorais, elmos, amuletos e passivas podem conceder `+Focus`).
  - Cada slot de suporte habilitado consome Focus em curva crescente:
    - Slot 1: `0 Focus` (grátis)
    - Slot 2: `10 Focus`
    - Slot 3: `25 Focus`
    - Slot 4: `45 Focus`
    - Slot 5: `70 Focus`
  - **Dilema tático de build:** Com `150 Focus`, você pode montar **1 Skill Principal com 5 Suportes (150 Focus)** + utilitárias puras (`Dash`, `Leap Slam`), **OU** dividir em **2 Skills fortes com 3 Suportes cada**!

#### Esboço de Interface (`[K] CODEX OF SKILLS`)
```text
+------------------------------------------------------------------------------+
|  CODEX OF SKILLS   |   FOCUS BUDGET: [==============------] 115 / 150       |
+------------------------------------------------------------------------------+
|  ACTIVE SKILLS (6)        |  SELECTED: CLEAVE [ATTACK, MELEE, AREA, PHYS]    |
|  > [1] Cleave      (4/5)  |  Mana: 18   |   DPS: 412.5   |   AoE: 140%       |
|    [2] Leap Slam   (2/5)  |                                                  |
|    [3] Heavy Strike(1/5)  |  LINKED SUPPORTS (Click slot to pick compatible):|
|    [4] Dash        (1/5)  |  [M] Melee Phys  [F] Added Fire  [E] Inc. AoE    |
|    [5] Ground Slam (0/5)  |  [L] Life Leech  [ LOCKED: Need 70 Focus ]       |
|    [6] Empty Slot         |                                                  |
|                           |  COMPATIBLE SUPPORTS LIBRARY (Auto-Filtered):    |
|  [AURAS -> Flat Mana Tab] |  (R) Melee Phys   (R) Added Fire   (R) Leech     |
|                           |  (G) Faster Atk   (B) Inc. AoE     (B) Inc. Crit |
+------------------------------------------------------------------------------+
```

- **Prós:** Zero atrito ao trocar de gear; mantém uma ligação genial entre progressão de equipamento/level e poder de suportes; UI intuitiva e limpa; reaproveita 100% do `SkillTag` e `supports.yml`.
- **Contras:** Exige adicionar `FOCUS` como atributo/stat no `ModifierEngine` (super simples) e tratar o caso de desativar o último suporte se o jogador tirar um item que dava Focus.

---

### Proposta B — "Grimório + Afinidade de Atributos (STR / DEX / INT)" *(Identidade Original JPoE)*

#### Como funciona
- Skills e Supports também vivem na tela dedicada **`[K] Codex of Skills`** (aprendidos permanentemente, sem pedras no inventário).
- Cada Skill Ativa possui **5 slots de Suporte**, desbloqueados conforme o **Level do Personagem** (ex.: Lv 1 → 2 slots, Lv 12 → 3 slots, Lv 28 → 4 slots, Lv 48 → 5 slots) — progressão limpa e determinística!
- **O grande diferencial estratégico (Sinergia Total com Atributos + Pedras de Equipamento!):**
  - Todo Suporte possui uma **cor e um peso de afinidade** (`STR` Vermelho, `DEX` Verde, `INT` Azul) e **um multiplicador de mana**.
  - A soma de suportes de uma cor em toda a sua build (ou em cada skill) exige **pontos reais de `STR / DEX / INT`**:
    - Exemplo: cada suporte Vermelho exige `+25 STR` acumulados; cada suporte Verde `+25 DEX`; cada suporte Azul `+25 INT`!
  - **Regra de Unicidade (estilo PoE 2):** cada tipo de Suporte pode ser equipado em **apenas 1 skill ativa** por vez (evita colocar os mesmos 4 suportes idênticos em todas as 6 skills e força escolhas inteligentes de build!).

#### Por que essa proposta conversa perfeitamente com o resto do JPoE?
- **Atributos (`STR/DEX/INT`) deixam de ser só requisito mínimo:** um Marauder que queira combinar *Cleave* com suportes Azuis (*Increased Crit*, *Increased AoE*) e Verdes (*Faster Attacks*) vai **caçar equipamentos, passivas e Pedras de Atributo nos sockets** que elevem `INT` e `DEX`!
- **Equilíbrio natural com Reserva Fixa de Mana:** como suportes multiplicam o custo de mana da skill, entupir 5 suportes numa skill enquanto mantém 3 Auras ativas cria um trade-off super real entre **Mana Máxima**, **Regeneração/Leech** e **Poder dos Suportes**.

---

### Proposta C — "Grimório + Matriz de Ressonância (Híbrido A + B)" *(A Mais Completa!)*

Combina o melhor das duas anteriores:
1. **Desbloqueio de Skills e Supports no Grimório `[K]`:** aprendidos de forma definitiva (sem gemas físicas de skill na mochila).
2. **Slots de Suporte governados por Orçamento de Foco (`Focus`)** (estilo Torchlight: Infinite — cresce por Level + Passivas + certos Equipamentos/Pedras!).
3. **Regra de Unicidade de Suporte + Afinidade de Atributos (`STR/DEX/INT`):**
   - Não precisa gastar currency aleatória na skill, mas **você ainda precisa planejar sua build** (quanto de Focus alocar em cada skill, quais suportes únicos vão na Main Skill vs Utility Skill, e como fechar `STR/DEX/INT` + Mana não-reservada).

---

### Proposta D — "Tabuleiro de Sinergia Espacial" *(Inspirado em Undecember)*

- Uma grade `5×5` na tela `[K]` onde você posiciona **Skills** e **Supports** adjacentes. Um Suporte colocado entre duas Skills compatíveis buffa **ambas simultaneamente**.
- **Prós:** Puzzle extremamente único e recompensador.
- **Contras:** UI muito mais trabalhosa para explicar ao jogador, maior risco de balanceamento quebrado (um suporte buffando 4 skills de graça) e UX menos fluida no combate rápido.

---

## 4. O Novo Propósito dos Sockets & Links nos Equipamentos (4 em Elmo/Luva/Bota, 6 em Peitoral/2H)

Eliminando as pedras físicas de Skills e Supports, os **sockets nos equipamentos ficam 100% livres** para se tornarem um pilar próprio e viciante de itemização — **reaproveitando os ícones de gemas Vermelha/Verde/Azul, os limites de 4/6 sockets, os links dourados e as orbs (*Jeweller's*, *Chromatic*, *Fusing*)!**

Abaixo estão **3 modelos possíveis** (do mais clássico ao mais único):

---

### Modelo 1 — Pedras de Atributo & Essência *(Estilo Diablo II / IV — Clássico e Direto)*

As pedras (Vermelha = **Rubi / Fúria**, Verde = **Esmeralda / Vento**, Azul = **Safira / Arcano**) encaixam nos sockets correspondentes (ou universais) e concedem **bônus diferentes conforme o tipo de peça** (exatamente como no *Diablo II*!):

| Pedra (Cor) | Em Arma | Em Peitoral / Elmo / Luva / Bota | Em Escudo |
|---|---|---|---|
| **Rubi (Vermelho / STR)** | `+Flat Physical` ou `+Flat Fire Damage` | `+Max Life`, `+STR`, `+Armour` | `+Fire Resistance`, `+Block` |
| **Esmeralda (Verde / DEX)** | `+Attack Speed`, `+Crit Multi` | `+DEX`, `+Evasion`, `+Move Speed` (Botas) | `+Cold Resistance`, `+Evasion` |
| **Safira (Azul / INT)** | `+Spell Damage`, `+Flat Lightning/Cold` | `+INT`, `+Max Mana`, `+Energy Shield` | `+Lightning Resistance`, `+All Res` |
| **Pedras Especiais (Raras/Únicas)** | `+Life/Mana Leech`, `Conversão de Dano` | `+Aura Effect`, `+Aura Area`, `+Focus` | `+Max Resistance`, `+Reflect/Block` |

- **Prós:** Instantaneamente compreensível por qualquer fã de Diablo/PoE; resolve lacunas de build na hora (falta resistência? Bota Safira no escudo; falta mana pra ligar outra Aura? Bota Safira no elmo!).
- **Contras:** Nesse modelo puro, **os Links Dourados e o *Orb of Fusing* perdem função** (ficariam sobrando).

---

### Modelo 2 — Pedras de Essência + "Ressonância de Links" *(Assinatura Única do JPoE — Estilo Diablo Runewords Dinâmicas!)* 🌟

> **A grande sacada:** Em vez de jogar fora os **Links Dourados** e o ***Orb of Fusing*** que já construímos, transformamos **sockets ligados** em um sistema de **Ressonâncias / Runewords Dinâmicas** 100% data-driven (`data/socket_resonances.yml`)!

#### Como funciona
1. **Cada Pedra individual** (Vermelha, Verde ou Azul — com variantes como *Ruby of Might*, *Ruby of Embers*, *Sapphire of Sovereignty*, *Emerald of Precision*) já concede seu **bônus base estilo Diablo** assim que é encaixada no socket.
2. **A Mágica dos Links (2-Link, 3-Link, 4-Link, 6-Link):**
   - Quando sockets estão **conectados por links dourados** e preenchidos com uma sequência ou combinação de cores válida, eles despertam uma **Ressonância de Equipamento** (um poder mecânico extra que aparece em dourado/turquesa no tooltip do item e entra direto no `ModifierEngine`!):

| Links | Padrão de Cores | Exemplo de Ressonância | Onde cabe? | Efeito Mecânico Desbloqueado |
|---|---|---|---|---|
| **2-Link** | `R - R` | *Ironclad Pulse* | Qualquer peça | `+15% increased Armour & +25 Maximum Life` |
| **2-Link** | `B - B` | *Arcane Reservoir* | Qualquer peça | `+45 Maximum Mana & +15% Mana Regeneration` |
| **3-Link** | `R - G - B` | *Prismatic Convergence* | Armas 1H, Escudo, Armaduras | `+14% to All Elemental Resistances & +8% All Attributes` |
| **3-Link** | `R - R - G` | *Whirlwind Tempo* | Armas 1H/2H, Luvas | `+10% MORE Attack Speed` |
| **4-Link** | `R - R - R - R` | *Titan's Bastion* | **Helmet / Gloves / Boots / Body** | `+10% increased Maximum Life & +15% Melee Physical Damage` |
| **4-Link** | `B - B - B - G` | *Sovereign Chorus* | **Helmet / Gloves / Boots / Body** | `+20% increased Aura Effect & +25% Aura Area` |
| **4-Link** | `G - G - G - B` | *Phantom Stride* | **Boots / Gloves / Helmet** | `+12% Movement Speed & +20% Evasion & +1 Projectile` |
| **6-Link** | `R - R - R - G - G - B` | *Warlord's Apotheosis* | **Body Armour / 2H Weapon** | `15% MORE Physical Damage, +100 Max Life & 20% Phys as Extra Fire` |
| **6-Link** | `B - B - B - B - G - R` | *Astral Archon* | **Body Armour / Staff** | `+150 Max Mana, +30% Aura Effect & +15% Cast Speed` |

#### Por que o Modelo 2 cria uma IDENTIDADE ÚNICA para o JPoE?
- **Une o melhor de dois mundos sem os defeitos de nenhum:**
  - Do **Torchlight / PoE 2**: trocar de equipamento **nunca mais quebra suas skills!**
  - Do **Diablo II**: encaixar pedras dá atributos imediatos e formar combinações cria **Runewords/Ressonâncias épicas**!
  - Do **Path of Exile**: conseguir um **4-Link** em Luva/Elmo/Bota e um **6-Link** no Peitoral continua sendo um **momento lendário de progressão**, mantendo **100% relevantes** *Jeweller's Orb*, *Chromatic Orb* e *Orb of Fusing*!
- **Integração total com a nossa arquitetura:**
  - `data/socket_gems.yml` (catálogo de Pedras de Essência R/G/B com stats por tipo de equipamento).
  - `data/socket_resonances.yml` (catálogo de Ressonâncias de 2, 3, 4 e 6 links — editável sem tocar em Java!).
  - `Item.toModifiers()` simplesmente lê cada grupo conectado de sockets, emite os modificadores das pedras individuais + o bônus da Ressonância ativa direto no `ModifierEngine`!
  - E no tooltip do equipamento (já pronto no `InventoryOverlay`), aparece uma seção dourada lindíssima:
    `[Resonance 4L: Sovereign Chorus] +20% Aura Effect, +25% Aura Area`!

---

### Modelo 3 — Pedras de Essência + Amplificação por Vínculo *(Simplificação do Modelo 2)*

Se preferir algo ainda mais simples que receitas de cores:
- Cada pedra (R/G/B) dá seu atributo/mecânica.
- Cada **link dourado** conectando pedras simplesmente **amplifica em +15% o efeito das pedras ligadas** (um 4-Link dá `+45%` de efeito nas 4 pedras; um 6-Link dá `+75%` nas 6 pedras!), **e** ligar 1 pedra especial (*Catalyst Stone*) compartilha sua propriedade com as pedras vizinhas.
- **Prós:** Muito fácil de entender em 5 segundos (sem decorar receitas).
- **Contras:** Um pouco menos "mágico" e memorável do que descobrir Ressonâncias/Runewords nomeadas.

*(Nota: o Modelo 2 e o Modelo 3 podem até coexistir — se o grupo linkado bate com uma receita de `socket_resonances.yml`, ativa a Ressonância especial; se não bater com nenhuma receita específica, ganha +10% de sinergia por link para nunca desperdiçar um link!)*

---

## 5. Arquitetura Visual da Proposta Combinada

```mermaid
flowchart LR
    subgraph Codex["Tela [K] Codex of Skills (Sem Gemas Físicas!)"]
        S1["Active Skill: Cleave<br/>Tags: ATTACK, MELEE, AREA, PHYS"]
        SUP1["Support 1: Melee Phys (R)"]
        SUP2["Support 2: Added Fire (R)"]
        SUP3["Support 3: Inc. AoE (B)"]
        SUP4["Support 4: Life Leech (R)"]
        FOCUS["Orçamento: Focus / Afinidade STR-DEX-INT"]
        S1 --> SUP1 & SUP2 & SUP3 & SUP4
        FOCUS -. controla capacidade .-> S1
    end

    subgraph Gear["Tela [I] Equipamentos (4L Helm/Glove/Boot | 6L Body/2H)"]
        ITEM["Astral Plate (6-Link: R-R-R-G-G-B)"]
        GEMS["6 Pedras de Essência (Stats Diablo)"]
        RES["Ressonância 6L: Warlord's Apotheosis"]
        ITEM --> GEMS
        ITEM --> RES
    end

    subgraph Engine["ModifierEngine (Unificado)"]
        ME["FLAT / INC / RED / MORE / LESS / OVERRIDE<br/>Conversão + Auras (Mana Fixa) + 649 Passivas"]
    end

    Codex --> ME
    Gear --> ME
```

---

## 6. Matriz Comparativa das Combinações Recomendadas

| Combinação | Identidade Própria | Profundidade de Builds | Atrito ao Trocar Gear | Reaproveitamento do Código Atual | Esforço de Implementação |
|---|---|---|---|---|---|
| **Atual (PoE 1 adaptado)** | Baixa (parece PoE 1 simplificado) | Alta | **Alto** | 100% (já pronto) | Nenhum |
| **Opção 1:** Codex + Focus *(Proposta A)* + Pedras Diablo simples *(Modelo 1)* | Média-Alta | Alta | **Zero** | ~85% (links/Fusing ficariam ociosos) | Médio |
| **Opção 2 (RECOMENDADA 🌟):** Codex + Focus/Afinidade *(Proposta C)* + Pedras de Essência & Ressonância de Links *(Modelo 2)* | **Altíssima (Única no gênero!)** | **Altíssima** | **Zero** | **~95%** (usa TODOS os assets, sockets 1..6, R/G/B, links, Jeweller's/Chromatic/Fusing e `ModifierEngine`!) | Médio (2–3 entregas limpas) |
| **Opção 3:** Codex por Level/Unicidade *(Proposta B)* + Pedras + Amplificação por Link *(Modelo 3)* | Alta | Muito Alta | **Zero** | **~95%** | Baixo-Médio (2 entregas limpas) |

---

## 7. Plano de Migração Incremental (Caso Aprovado)

Se escolhermos a **Opção 2 (Recomendada)** ou **Opção 3**, a migração no JPoE é **limpa, incremental e 100% compatível com o Save/Load e o motor LAN**:

1. **Entrega A — Novo Modelo de Skills & Supports (`SkillLoadout` + `CodexOverlay [K]`):**
   - Adicionar `SkillLoadout` no `Player` (até 6 Skills Ativas + lista de Supports acoplados por skill, validados via `SkillAndAuraRegistry` por `SkillTag`, com orçamento de `Focus` e/ou `STR/DEX/INT` e unicidade).
   - Criar a interface dark fantasy **`SkillCodexOverlay` (`[K]`)** com lista de skills aprendidas, slots de suporte clicáveis, filtro automático de suportes compatíveis por tag e preview de DPS/Mana ao vivo.
   - Persistir `SkillLoadout` + skills/supports desbloqueados em `CharacterSaveService`.
2. **Entrega B — Pedras de Essência (`data/socket_gems.yml`) & Ressonâncias de Links (`data/socket_resonances.yml`):**
   - Criar os dois catálogos YAML (reaproveitando os ícones vermelhos/verdes/azuis existentes!).
   - Estender `Item.toModifiers()` para emitir os atributos de cada pedra encaixada (contextual por Arma/Armadura/Escudo) + a **Ressonância ativa** de cada grupo de sockets linkados (`2L`, `3L`, `4L`, `6L`).
   - Atualizar o tooltip em `InventoryOverlay` para exibir as pedras encaixadas e a Ressonância ativa em destaque!
3. **Entrega C — Drops, Balanceamento & Testes Automatizados:**
   - Substituir drops de pedras físicas de skill/support por **Tomos de Habilidade** (desbloqueio único) e **Pedras de Essência** (empilháveis ou com raridades/variantes para encaixar em gear!).
   - Garantir cobertura completa em JUnit 5 (`SkillCodexAndResonanceTest`) preservando todos os testes existentes.

---

## 8. Decisões para Você Bater o Martelo

1. **Para Skills & Supports na tela `[K]`:** prefere o orçamento de **Focus vindo de Level + Equipamentos** (*estilo Torchlight: Infinite — Proposta A/C*), ou **slots liberados por Level do Personagem + Afinidade STR/DEX/INT + Unicidade de Suporte** (*Proposta B*)?
2. **Para os Sockets nos Equipamentos (4L em Elmo/Luva/Bota e 6L em Peitoral/2H):** curtiu a ideia das **Pedras de Essência estilo Diablo + Ressonância de Links / Runewords dinâmicas** (*Modelo 2*), ou prefere algo mais direto como **Pedras de Essência + +15% de bônus por link** (*Modelo 3*)?
3. **Como prefere desbloquear novas Skills & Supports no Codex `[K]`?**
   - *(a)* Todas desbloqueadas por **Level / marcos de Boss** (estilo Diablo/Last Epoch), ou
   - *(b)* **Drops de Tomos/Pergaminhos** dos monstros e baús (aprendeu uma vez, desbloqueia para sempre no personagem)?
