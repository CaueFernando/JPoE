package com.jpoe.game.threeD;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.VertexAttributes;
import com.badlogic.gdx.graphics.g3d.Material;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder;
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.BoxShapeBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.ConeShapeBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.CylinderShapeBuilder;
import com.badlogic.gdx.graphics.g3d.utils.shapebuilders.SphereShapeBuilder;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.BoundingBox;
import com.badlogic.gdx.utils.Disposable;
import com.jpoe.game.world.TwilightStrandMap;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import net.mgsx.gltf.loaders.glb.GLBLoader;
import net.mgsx.gltf.loaders.gltf.GLTFLoader;
import net.mgsx.gltf.scene3d.attributes.PBRColorAttribute;
import net.mgsx.gltf.scene3d.attributes.PBRFloatAttribute;
import net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute;
import net.mgsx.gltf.scene3d.scene.Scene;
import net.mgsx.gltf.scene3d.scene.SceneAsset;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads drop-in .glb/.gltf models (e.g. generated via Hugging Face Hunyuan3D/TRELLIS + Mixamo/UniRig)
 * from ./models/ or classpath assets/models/, automatically normalizing scale and foot pivot.
 * Falls back cleanly to stylized articulated PBR procedural 3D rigs so the game looks great immediately.
 */
@Slf4j
@Getter
public class ModelRegistry3D implements Disposable {

    public static final float WORLD_SCALE = 1f / 42f;
    private static final long ATTRS_PN = VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal;
    private static final long ATTRS_PNT = VertexAttributes.Usage.Position | VertexAttributes.Usage.Normal | VertexAttributes.Usage.TextureCoordinates;

    public record ModelEntry(
            String key,
            SceneAsset gltfAsset,
            Model proceduralModel,
            float normScale,
            float normOffsetY,
            float normOffsetX,
            float normOffsetZ,
            boolean externalGltf
    ) {
        public Scene createScene() {
            if (externalGltf && gltfAsset != null) {
                return new Scene(gltfAsset.scene);
            }
            return new Scene(proceduralModel);
        }
    }

    private final Map<String, ModelEntry> entries = new HashMap<>();
    private final List<Model> proceduralModels = new ArrayList<>();
    private final List<SceneAsset> loadedAssets = new ArrayList<>();
    private final List<Texture> externalTextures = new ArrayList<>();
    private final List<String> externalLoadedNames = new ArrayList<>();

    private Model terrainModel;
    private Model townTerrainModel;
    private Model coastTerrainModel;
    private Model cavernTerrainModel;
    private Model cathedralTerrainModel;
    private Model oceanModel;
    private Model foamModel;
    private Model townHouseModel;
    private Model townCampfireModel;
    private Model townForgeModel;
    private Model townArcaneStandModel;
    private Model townLecternModel;
    private Model townPalisadeModel;
    private Model crystalClusterModel;
    private Model cathedralColumnModel;
    private Model cathedralCarpetModel;
    private Model gemModel;
    private Model orbModel;
    private Model fireOrbModel;
    private Model frostOrbModel;
    private Model lightningOrbModel;
    private Model chaosOrbModel;
    private Model lightningBeamModel;
    private Model ringModel;
    private Model ringGoldModel;
    private Model ringBlueModel;
    private Model ringEmeraldModel;
    private Model ringVioletModel;
    private Model slashArcModel;
    private Model slashCrimsonModel;
    private Model slashEmeraldModel;
    private Model beamModel;
    private Model bloodDropModel;
    private Model venomDropModel;
    private Model frostShardModel;
    private Model lightningShardModel;
    private Model critSparkModel;
    private Model debrisRockModel;
    private Model craterModel;
    private Model acidPuddleModel;

    public void loadAll(Texture sandTileTex, TwilightStrandMap map) {
        loadOrBuild("pedreiro", 2.15f, this::buildMarauderModel);
        if (entries.containsKey("pedreiro")) {
            entries.put("marauder", entries.get("pedreiro"));
        }
        loadOrBuild("secreto", 2.02f, this::buildMarauderModel);
        loadOrBuild("macumbeira", 1.98f, this::buildMarauderModel);
        tryRecycleMixamoAnimations("secreto", "pedreiro");
        tryRecycleMixamoAnimations("macumbeira", "pedreiro");
        loadOrBuild("zombie", 1.88f, this::buildZombieModel);
        loadOrBuild("zombie2", 1.94f, this::buildZombieModel);
        loadOrBuild("spitter", 1.58f, this::buildSpitterModel);
        loadOrBuild("hillock", 3.60f, this::buildHillockModel);
        loadOrBuild("shipwreck", 5.80f, this::buildShipwreckModel);
        loadOrBuild("iron_gate", 5.60f, this::buildIronGateModel);
        loadOrBuild("brazier", 2.10f, this::buildBrazierModel);
        loadOrBuild("chest", 1.25f, this::buildChestModel);
        loadOrBuild("stash", 1.35f, this::buildChestModel);
        loadOrBuild("town_shelter", 4.20f, this::buildTownHouseModel);
        loadOrBuild("town_campfire", 1.85f, this::buildTownCampfireModel);
        loadOrBuild("town_forge", 2.35f, this::buildTownForgeModel);
        loadOrBuild("town_noticeboard", 2.40f, this::buildTownLecternModel);
        loadOrBuild("town_stone_arch", 4.55f, this::buildIronGateModel);
        loadOrBuild("town_palisade_wall", 3.45f, this::buildTownPalisadeModel);
        loadOrBuild("town_ruined_wall", 2.35f, this::buildTownPalisadeModel);
        loadOrBuild("town_waypoint_pad", 0.65f, this::buildRockModel);
        loadOrBuild("town_wood_bridge", 1.35f, this::buildTownPalisadeModel);
        loadOrBuild("town_watchtower", 6.80f, this::buildCathedralColumnModel);
        loadOrBuild("npc_jose", 2.08f, this::buildMarauderModel);
        loadOrBuild("npc_amanda", 1.96f, this::buildMarauderModel);
        loadOrBuild("npc_cleide", 1.92f, this::buildMarauderModel);
        loadOrBuild("rock", 2.10f, this::buildRockModel);
        loadOrBuild("dying_exile", 0.65f, this::buildDyingExileModel);

        // 3D Equippable Weapons & Shields (attach directly to Marauder's RightHand & LeftHand bones!)
        loadOrBuild("weapon_club", 1.05f, this::buildClubWeaponModel);
        loadOrBuild("weapon_axe", 1.15f, this::buildAxeWeaponModel);
        loadOrBuild("weapon_cleaver", 1.22f, this::buildCleaverWeaponModel);
        loadOrBuild("weapon_sword", 1.38f, this::buildSwordWeaponModel);
        loadOrBuild("weapon_greatsword", 1.78f, this::buildGreatswordWeaponModel);
        loadOrBuild("weapon_dagger", 0.78f, this::buildDaggerWeaponModel);
        loadOrBuild("weapon_wand", 0.85f, this::buildWandWeaponModel);
        loadOrBuild("weapon_staff", 1.85f, this::buildStaffWeaponModel);
        loadOrBuild("weapon_bow", 1.55f, this::buildBowWeaponModel);
        loadOrBuild("weapon_shield", 0.72f, this::buildShieldModel);

        terrainModel = track(buildTerrainModel(sandTileTex, map));
        townTerrainModel = track(buildTerrainModelWithTex(createTownCobbleTexture(), new Color(0.76f, 0.78f, 0.82f, 1f), 0.72f, map));
        coastTerrainModel = track(buildTerrainModelWithTex(createCoastMossTexture(), new Color(0.56f, 0.62f, 0.56f, 1f), 0.72f, map));
        cavernTerrainModel = track(buildFlatBiomeTerrain(createCavernBasaltTexture(), new Color(0.54f, 0.52f, 0.60f, 1f), 0.62f, map));
        cathedralTerrainModel = track(buildFlatBiomeTerrain(createCathedralMarbleTexture(), new Color(0.74f, 0.70f, 0.74f, 1f), 0.42f, map));
        oceanModel = track(buildOceanModel());
        foamModel = track(buildFoamModel(map));
        townHouseModel = track(buildTownHouseModel());
        townCampfireModel = track(buildTownCampfireModel());
        townForgeModel = track(buildTownForgeModel());
        townArcaneStandModel = track(buildTownArcaneStandModel());
        townLecternModel = track(buildTownLecternModel());
        townPalisadeModel = track(buildTownPalisadeModel());
        crystalClusterModel = track(buildCrystalClusterModel());
        cathedralColumnModel = track(buildCathedralColumnModel());
        cathedralCarpetModel = track(buildCathedralCarpetModel());
        gemModel = track(buildGemModel());
        orbModel = track(buildOrbModel());
        fireOrbModel = track(buildFireOrbModel());
        frostOrbModel = track(buildFrostOrbModel());
        lightningOrbModel = track(buildLightningOrbModel());
        chaosOrbModel = track(buildChaosOrbModel());
        lightningBeamModel = track(buildLightningBeamModel());
        ringModel = track(buildRingModel(1f, 0.28f, 0.10f, 0.80f));
        ringGoldModel = track(buildRingModel(1f, 0.84f, 0.28f, 0.82f));
        ringBlueModel = track(buildRingModel(0.28f, 0.72f, 1.0f, 0.84f));
        ringEmeraldModel = track(buildRingModel(0.20f, 0.96f, 0.48f, 0.86f));
        ringVioletModel = track(buildRingModel(0.74f, 0.26f, 1.0f, 0.86f));
        slashArcModel = track(buildSlashArcModel(1.0f, 0.72f, 0.26f, 1.0f, 0.30f, 0.08f));
        slashCrimsonModel = track(buildSlashArcModel(1.0f, 0.24f, 0.14f, 0.78f, 0.06f, 0.04f));
        slashEmeraldModel = track(buildSlashArcModel(0.28f, 1.0f, 0.56f, 0.08f, 0.64f, 0.30f));
        beamModel = track(buildLootBeamModel());
        bloodDropModel = track(buildBloodDropModel());
        venomDropModel = track(buildVenomDropModel());
        frostShardModel = track(buildFrostShardModel());
        lightningShardModel = track(buildLightningShardModel());
        critSparkModel = track(buildCritSparkModel());
        debrisRockModel = track(buildDebrisRockModel());
        craterModel = track(buildCraterModel());
        acidPuddleModel = track(buildAcidPuddleModel());
    }

    /**
     * Lightweight fast-load subset for the Character Selection / Creation 3D Idle showcase stage!
     * Loads ONLY the 3 playable character rigs and their starter weapons so TitleScreen opens instantaneously.
     */
    public void loadCharacterShowcaseOnly() {
        loadOrBuild("pedreiro", 2.15f, this::buildMarauderModel);
        if (entries.containsKey("pedreiro")) {
            entries.put("marauder", entries.get("pedreiro"));
        }
        loadOrBuild("secreto", 2.02f, this::buildMarauderModel);
        loadOrBuild("macumbeira", 1.98f, this::buildMarauderModel);
        tryRecycleMixamoAnimations("secreto", "pedreiro");
        tryRecycleMixamoAnimations("macumbeira", "pedreiro");
        loadOrBuild("weapon_club", 1.05f, this::buildClubWeaponModel);
        loadOrBuild("weapon_dagger", 0.78f, this::buildDaggerWeaponModel);
        loadOrBuild("weapon_wand", 0.85f, this::buildWandWeaponModel);
    }

    public ModelEntry get(String key) {
        return entries.get(key);
    }

    /**
     * Automatically recycles Mixamo skeletal animations (Idle, Run, Attack, Cleave, GroundSlam, Jump, Hit, Death)
     * from a rigged source model (e.g. Pedreiro/marauder.glb) onto any other Mixamo-rigged character .glb
     * (e.g. secreto.glb or macumbeira.glb) that has matching bone names but 0 embedded clips!
     */
    private void tryRecycleMixamoAnimations(String targetKey, String sourceKey) {
        ModelEntry target = entries.get(targetKey);
        ModelEntry source = entries.get(sourceKey);
        if (target == null || source == null || !target.externalGltf() || !source.externalGltf()
                || target.gltfAsset() == null || source.gltfAsset() == null) {
            return;
        }
        com.badlogic.gdx.graphics.g3d.Model targetModel = target.gltfAsset().scene.model;
        com.badlogic.gdx.graphics.g3d.Model sourceModel = source.gltfAsset().scene.model;
        if (targetModel.animations.size > 0 || sourceModel.animations.size == 0) {
            return;
        }
        Map<String, Node> targetNodesByName = new HashMap<>();
        indexNodesRecursive(targetModel.nodes, targetNodesByName);
        if (targetNodesByName.size() < 10) {
            log.info("Model '{}' is currently an unrigged static mesh ({} nodes); using stylized procedural motion + weapon grip until Mixamo Auto-Rig is applied.",
                    targetKey, targetNodesByName.size());
            return;
        }

        int recycledClips = 0;
        for (com.badlogic.gdx.graphics.g3d.model.Animation srcAnim : sourceModel.animations) {
            com.badlogic.gdx.graphics.g3d.model.Animation cloned = new com.badlogic.gdx.graphics.g3d.model.Animation();
            cloned.id = srcAnim.id;
            cloned.duration = srcAnim.duration;
            for (com.badlogic.gdx.graphics.g3d.model.NodeAnimation srcNa : srcAnim.nodeAnimations) {
                if (srcNa.node == null || srcNa.node.id == null) continue;
                Node matched = matchMixamoBone(srcNa.node.id, targetNodesByName);
                if (matched == null) continue;
                com.badlogic.gdx.graphics.g3d.model.NodeAnimation dstNa = new com.badlogic.gdx.graphics.g3d.model.NodeAnimation();
                dstNa.node = matched;
                dstNa.translation = srcNa.translation;
                dstNa.rotation = srcNa.rotation;
                dstNa.scaling = srcNa.scaling;
                cloned.nodeAnimations.add(dstNa);
            }
            if (cloned.nodeAnimations.size > 0) {
                targetModel.animations.add(cloned);
                recycledClips++;
            }
        }
        if (recycledClips > 0) {
            log.info("Recycled {} Mixamo animation clips from '{}' onto '{}' automatically!", recycledClips, sourceKey, targetKey);
        }
    }

    private void indexNodesRecursive(Iterable<Node> nodes, Map<String, Node> map) {
        for (Node n : nodes) {
            if (n.id != null && !n.id.isBlank()) {
                map.put(n.id.toLowerCase(), n);
                String stripped = stripMixamoPrefix(n.id);
                map.putIfAbsent(stripped, n);
            }
            indexNodesRecursive(n.getChildren(), map);
        }
    }

    private Node matchMixamoBone(String srcNodeId, Map<String, Node> targetMap) {
        Node exact = targetMap.get(srcNodeId.toLowerCase());
        if (exact != null) return exact;
        return targetMap.get(stripMixamoPrefix(srcNodeId));
    }

    private String stripMixamoPrefix(String id) {
        String lower = id.toLowerCase();
        int idx = lower.indexOf(':');
        return idx >= 0 ? lower.substring(idx + 1) : lower;
    }

    private void loadOrBuild(String key, float targetHeightMeters, java.util.function.Supplier<Model> fallback) {
        FileHandle fh = findExternalModel(key);
        if (fh != null) {
            try {
                SceneAsset asset = fh.extension().equalsIgnoreCase("glb")
                        ? new GLBLoader().load(fh)
                        : new GLTFLoader().load(fh);
                loadedAssets.add(asset);

                // Defensive guard: lock horizontal root motion on Mixamo Hips bones so animations never teleport on loop!
                if (asset.scene.model.animations.size > 0) {
                    stripHorizontalRootMotion(asset.scene.model, key);
                }
                // If an external .glb lost its texture (e.g. Mixamo FBX export), bind a companion PNG/JPG if present,
                // or apply a rich dark-fantasy PBR fallback material instead of flat plain white.
                applyExternalTextureOrPbrFallback(asset.scene.model, key);

                BoundingBox bb = new BoundingBox();
                asset.scene.model.calculateBoundingBox(bb);
                // Mixamo/Blender skinned meshes can store vertices rotated (Y/Z swapped) before skinning;
                // use the largest axis extent for skinned rigs so scale stays ~1.0-1.3x in real meters!
                boolean hasAnimations = asset.scene.model.animations.size > 0;
                float rawH = hasAnimations
                        ? Math.max(bb.getHeight(), Math.max(bb.getWidth(), bb.getDepth()))
                        : bb.getHeight();
                if (rawH > 50f) {
                    // Centimeter-scale bind vertices (e.g. ~195cm -> 1.95m because Armature already scales 0.01)
                    rawH *= 0.01f;
                }
                rawH = Math.max(0.1f, rawH);
                float scale = targetHeightMeters / rawH;
                Vector3 center = new Vector3();
                bb.getCenter(center);

                // Skinned Mixamo/Blender glTF characters already ground feet at Y=0;
                // external weapon_*.glb models already have their grip pivot normalized at (0,0,0)!
                boolean isWeapon = key.startsWith("weapon_");
                float offsetY = (hasAnimations || isWeapon) ? 0f : (-bb.min.y * scale);

                entries.put(key, new ModelEntry(
                        key, asset, null,
                        scale,
                        offsetY,
                        (hasAnimations || isWeapon) ? 0f : (-center.x * scale),
                        (hasAnimations || isWeapon) ? 0f : (-center.z * scale),
                        true
                ));
                externalLoadedNames.add(fh.name());
                log.info("Loaded external 3D glTF model '{}' -> {} (rawH={}, minY={}, scale={}, offsetY={})",
                        key, fh.path(),
                        String.format("%.3f", rawH), String.format("%.3f", bb.min.y),
                        String.format("%.3f", scale), String.format("%.3f", offsetY));
                return;
            } catch (Exception e) {
                log.warn("Failed to load external 3D model {}: {}, using procedural rig", fh.path(), e.getMessage());
            }
        }
        Model m = track(fallback.get());
        entries.put(key, new ModelEntry(key, null, m, 1f, 0f, 0f, 0f, false));
    }

    private FileHandle findExternalModel(String key) {
        String[] candidates = {
                "models/characters/" + key + ".glb",
                "models/npcs/" + key + ".glb",
                "models/props/" + key + ".glb",
                "models/enemies/" + key + ".glb",
                "models/weapons/" + key + ".glb",
                "models/" + key + ".glb",
                "models/characters/" + key + ".gltf",
                "models/npcs/" + key + ".gltf",
                "models/props/" + key + ".gltf",
                "models/enemies/" + key + ".gltf",
                "models/weapons/" + key + ".gltf",
                "models/" + key + ".gltf",
                "assets/models/" + key + ".glb",
                "assets/models/" + key + ".gltf"
        };
        for (String path : candidates) {
            FileHandle local = Gdx.files.local(path);
            if (local.exists()) return local;
            FileHandle internal = Gdx.files.internal(path);
            if (internal.exists()) return internal;
        }
        return null;
    }

    /**
     * Prevents Mixamo animations exported without "In Place" from sliding the character away from its
     * logical world position and snapping/teleporting back on loop! Preserves vertical bounce/jump/death.
     */
    private void stripHorizontalRootMotion(Model model, String key) {
        int lockedClips = 0;
        for (com.badlogic.gdx.graphics.g3d.model.Animation anim : model.animations) {
            for (com.badlogic.gdx.graphics.g3d.model.NodeAnimation na : anim.nodeAnimations) {
                if (na.node == null || na.node.id == null || na.translation == null || na.translation.size < 2) {
                    continue;
                }
                if (!na.node.id.toLowerCase().contains("hips")) {
                    continue;
                }
                Vector3 first = na.translation.first().value;
                float minX = first.x, maxX = first.x;
                float minY = first.y, maxY = first.y;
                float minZ = first.z, maxZ = first.z;
                for (int i = 0; i < na.translation.size; i++) {
                    Vector3 v = na.translation.get(i).value;
                    if (v.x < minX) minX = v.x;
                    if (v.x > maxX) maxX = v.x;
                    if (v.y < minY) minY = v.y;
                    if (v.y > maxY) maxY = v.y;
                    if (v.z < minZ) minZ = v.z;
                    if (v.z > maxZ) maxZ = v.z;
                }
                // Mixamo Armatures rotate -90 deg X so local Z is vertical (~95cm) and X/Y are horizontal.
                // Y-up rigs keep vertical in Y (~0.95m or ~95cm) and X/Z horizontal.
                boolean zIsVertical = Math.abs(first.z) > Math.abs(first.y) * 2.5f && Math.abs(first.z) > 10f;
                float horizSpanA = maxX - minX;
                float horizSpanB = zIsVertical ? (maxY - minY) : (maxZ - minZ);
                float threshold = zIsVertical ? 15f : 0.15f;
                if (horizSpanA > threshold || horizSpanB > threshold) {
                    for (int i = 0; i < na.translation.size; i++) {
                        Vector3 v = na.translation.get(i).value;
                        v.x = first.x;
                        if (zIsVertical) {
                            v.y = first.y;
                        } else {
                            v.z = first.z;
                        }
                    }
                    lockedClips++;
                }
            }
        }
        if (lockedClips > 0) {
            log.info("Locked horizontal root motion in-place for {} animation clip(s) on '{}'.", lockedClips, key);
        }
    }

    /**
     * Checks if an external .glb is missing baseColor textures (common when Mixamo strips textures from FBX).
     * Automatically loads companion texture files (e.g. models/characters/<key>.png) if dropped in,
     * otherwise applies a stylized dark-fantasy PBR fallback finish so untextured rigs never render stark white.
     */
    private void applyExternalTextureOrPbrFallback(Model model, String key) {
        if (model.materials == null || model.materials.size == 0) return;
        boolean hasAnyTexture = false;
        for (Material mat : model.materials) {
            if (mat.has(PBRTextureAttribute.BaseColorTexture)
                    || mat.has(com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute.Diffuse)) {
                hasAnyTexture = true;
                break;
            }
        }
        if (hasAnyTexture) {
            return;
        }

        FileHandle extTex = findExternalTexture(key);
        if (extTex != null) {
            try {
                Texture tex = new Texture(extTex, true);
                tex.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
                externalTextures.add(tex);
                for (Material mat : model.materials) {
                    mat.set(PBRTextureAttribute.createBaseColorTexture(tex));
                    mat.set(PBRColorAttribute.createBaseColorFactor(Color.WHITE));
                }
                log.info("Bound external companion texture '{}' onto untextured glTF model '{}'.", extTex.path(), key);
                return;
            } catch (Exception e) {
                log.warn("Failed loading companion texture {} for '{}': {}", extTex.path(), key, e.getMessage());
            }
        }

        // Rich dark-fantasy PBR fallback finish until an albedo texture is embedded or dropped in
        Color fallbackColor;
        float metallic;
        float roughness;
        switch (key) {
            case "secreto" -> {
                fallbackColor = new Color(0.24f, 0.27f, 0.31f, 1f); // Shadow-leather & blackened iron
                metallic = 0.22f;
                roughness = 0.68f;
            }
            case "macumbeira" -> {
                fallbackColor = new Color(0.36f, 0.22f, 0.44f, 1f); // Mystic amethyst & dark occult cloth
                metallic = 0.14f;
                roughness = 0.74f;
            }
            case "weapon_sword", "weapon_axe", "weapon_dagger" -> {
                fallbackColor = new Color(0.56f, 0.59f, 0.64f, 1f); // Forged dark steel
                metallic = 0.78f;
                roughness = 0.34f;
            }
            case "weapon_club", "weapon_shield" -> {
                fallbackColor = new Color(0.42f, 0.31f, 0.22f, 1f); // Ironbound weathered oak
                metallic = 0.28f;
                roughness = 0.74f;
            }
            case "weapon_wand" -> {
                fallbackColor = new Color(0.46f, 0.32f, 0.54f, 1f); // Arcane carved wood & bronze
                metallic = 0.35f;
                roughness = 0.56f;
            }
            default -> {
                return;
            }
        }
        for (Material mat : model.materials) {
            mat.set(PBRColorAttribute.createBaseColorFactor(fallbackColor));
            mat.set(PBRFloatAttribute.createMetallic(metallic));
            mat.set(PBRFloatAttribute.createRoughness(roughness));
        }
        log.info("External glTF '{}' has no embedded texture; applied dark-fantasy PBR fallback (drop models/characters/{}.png or re-bake with texture to restore full albedo).", key, key);
    }

    private FileHandle findExternalTexture(String key) {
        String[] candidates = {
                "models/characters/" + key + ".png",
                "models/characters/" + key + "_albedo.png",
                "models/characters/" + key + "_texture.png",
                "models/characters/" + key + ".jpg",
                "models/weapons/" + key + ".png",
                "models/weapons/" + key + ".jpg",
                "models/" + key + ".png",
                "models/" + key + ".jpg"
        };
        for (String path : candidates) {
            FileHandle local = Gdx.files.local(path);
            if (local.exists()) return local;
            FileHandle internal = Gdx.files.internal(path);
            if (internal.exists()) return internal;
        }
        return null;
    }

    private Material pbr(float r, float g, float b, float metallic, float roughness) {
        return new Material(
                PBRColorAttribute.createBaseColorFactor(new Color(r, g, b, 1f)),
                PBRFloatAttribute.createMetallic(metallic),
                PBRFloatAttribute.createRoughness(roughness)
        );
    }

    private Material pbrEmissive(float r, float g, float b, float er, float eg, float eb, float roughness) {
        return new Material(
                PBRColorAttribute.createBaseColorFactor(new Color(r, g, b, 1f)),
                ColorAttribute.createEmissive(er, eg, eb, 1f),
                PBRFloatAttribute.createMetallic(0.05f),
                PBRFloatAttribute.createRoughness(roughness)
        );
    }

    private Material pbrTransparent(float r, float g, float b, float a, float er, float eg, float eb) {
        Material m = new Material(
                PBRColorAttribute.createBaseColorFactor(new Color(r, g, b, a)),
                ColorAttribute.createEmissive(er, eg, eb, 1f),
                PBRFloatAttribute.createMetallic(0f),
                PBRFloatAttribute.createRoughness(0.4f),
                new BlendingAttribute(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA, a),
                IntAttribute.createCullFace(GL20.GL_NONE)
        );
        return m;
    }

    // ==================== ARTICULATED 3D CHARACTERS ====================

    private Model buildMarauderModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();

        Material skin = pbr(0.68f, 0.46f, 0.34f, 0.0f, 0.72f);
        Material hair = pbr(0.11f, 0.09f, 0.08f, 0.0f, 0.85f);
        Material leather = pbr(0.24f, 0.16f, 0.11f, 0.05f, 0.82f);
        Material darkSteel = pbr(0.48f, 0.50f, 0.54f, 0.85f, 0.38f);
        Material rustBlade = pbr(0.58f, 0.48f, 0.42f, 0.80f, 0.45f);
        Material wood = pbr(0.28f, 0.18f, 0.10f, 0.0f, 0.88f);
        Material crimson = pbr(0.62f, 0.12f, 0.10f, 0.05f, 0.70f);

        // Torso & loincloth (pivot at waist)
        Node torso = mb.node();
        torso.id = "torso";
        torso.translation.set(0f, 0.88f, 0f);
        MeshPartBuilder chest = mb.part("chest", GL20.GL_TRIANGLES, ATTRS_PN, skin);
        BoxShapeBuilder.build(chest, 0f, 0.36f, 0f, 0.62f, 0.64f, 0.34f);
        MeshPartBuilder belt = mb.part("belt", GL20.GL_TRIANGLES, ATTRS_PN, leather);
        BoxShapeBuilder.build(belt, 0f, 0.02f, 0f, 0.66f, 0.22f, 0.38f);
        BoxShapeBuilder.build(belt, 0f, -0.18f, 0.04f, 0.46f, 0.36f, 0.34f);
        MeshPartBuilder sash = mb.part("sash", GL20.GL_TRIANGLES, ATTRS_PN, crimson);
        BoxShapeBuilder.build(sash, 0f, 0.06f, 0.20f, 0.22f, 0.42f, 0.05f);
        MeshPartBuilder pauldron = mb.part("pauldron", GL20.GL_TRIANGLES, ATTRS_PN, darkSteel);
        BoxShapeBuilder.build(pauldron, -0.38f, 0.62f, 0f, 0.26f, 0.22f, 0.34f);
        BoxShapeBuilder.build(pauldron, 0.38f, 0.62f, 0f, 0.26f, 0.22f, 0.34f);

        // Head
        Node head = mb.node();
        head.id = "head";
        head.translation.set(0f, 1.66f, 0.02f);
        MeshPartBuilder headPart = mb.part("head_m", GL20.GL_TRIANGLES, ATTRS_PN, skin);
        SphereShapeBuilder.build(headPart, 0.36f, 0.40f, 0.36f, 12, 10);
        MeshPartBuilder hairPart = mb.part("hair_m", GL20.GL_TRIANGLES, ATTRS_PN, hair);
        BoxShapeBuilder.build(hairPart, 0f, 0.10f, -0.06f, 0.40f, 0.28f, 0.38f);
        BoxShapeBuilder.build(hairPart, 0f, -0.04f, -0.18f, 0.36f, 0.30f, 0.14f);

        // Left Arm (pivot at shoulder)
        Node leftArm = mb.node();
        leftArm.id = "leftArm";
        leftArm.translation.set(-0.44f, 1.46f, 0f);
        MeshPartBuilder la = mb.part("la_skin", GL20.GL_TRIANGLES, ATTRS_PN, skin);
        BoxShapeBuilder.build(la, 0f, -0.32f, 0f, 0.22f, 0.64f, 0.22f);
        MeshPartBuilder laBracer = mb.part("la_bracer", GL20.GL_TRIANGLES, ATTRS_PN, darkSteel);
        BoxShapeBuilder.build(laBracer, 0f, -0.46f, 0f, 0.25f, 0.24f, 0.25f);

        // Right Arm + Heavy Iron Cleaver Axe (pivot at shoulder)
        Node rightArm = mb.node();
        rightArm.id = "rightArm";
        rightArm.translation.set(0.44f, 1.46f, 0f);
        MeshPartBuilder ra = mb.part("ra_skin", GL20.GL_TRIANGLES, ATTRS_PN, skin);
        BoxShapeBuilder.build(ra, 0f, -0.30f, 0.06f, 0.22f, 0.62f, 0.22f);
        MeshPartBuilder raBracer = mb.part("ra_bracer", GL20.GL_TRIANGLES, ATTRS_PN, darkSteel);
        BoxShapeBuilder.build(raBracer, 0f, -0.44f, 0.06f, 0.25f, 0.24f, 0.25f);
        // Weapon handle extending forward (+Z)
        MeshPartBuilder handle = mb.part("axe_handle", GL20.GL_TRIANGLES, ATTRS_PN, wood);
        BoxShapeBuilder.build(handle, 0.02f, -0.56f, 0.56f, 0.08f, 0.08f, 1.15f);
        // Heavy Cleaver Blade
        MeshPartBuilder blade = mb.part("axe_blade", GL20.GL_TRIANGLES, ATTRS_PN, rustBlade);
        BoxShapeBuilder.build(blade, 0.02f, -0.58f, 0.98f, 0.06f, 0.48f, 0.44f);
        MeshPartBuilder edge = mb.part("axe_edge", GL20.GL_TRIANGLES, ATTRS_PN, darkSteel);
        BoxShapeBuilder.build(edge, 0.02f, -0.82f, 1.00f, 0.04f, 0.08f, 0.42f);

        // Left Leg (pivot at hip)
        Node leftLeg = mb.node();
        leftLeg.id = "leftLeg";
        leftLeg.translation.set(-0.18f, 0.84f, 0f);
        MeshPartBuilder ll = mb.part("ll_skin", GL20.GL_TRIANGLES, ATTRS_PN, skin);
        BoxShapeBuilder.build(ll, 0f, -0.26f, 0f, 0.22f, 0.48f, 0.24f);
        MeshPartBuilder lBoot = mb.part("ll_boot", GL20.GL_TRIANGLES, ATTRS_PN, leather);
        BoxShapeBuilder.build(lBoot, 0f, -0.64f, 0.04f, 0.25f, 0.40f, 0.32f);

        // Right Leg (pivot at hip)
        Node rightLeg = mb.node();
        rightLeg.id = "rightLeg";
        rightLeg.translation.set(0.18f, 0.84f, 0f);
        MeshPartBuilder rl = mb.part("rl_skin", GL20.GL_TRIANGLES, ATTRS_PN, skin);
        BoxShapeBuilder.build(rl, 0f, -0.26f, 0f, 0.22f, 0.48f, 0.24f);
        MeshPartBuilder rBoot = mb.part("rl_boot", GL20.GL_TRIANGLES, ATTRS_PN, leather);
        BoxShapeBuilder.build(rBoot, 0f, -0.64f, 0.04f, 0.25f, 0.40f, 0.32f);

        return mb.end();
    }

    private Model buildZombieModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();

        Material corpseSkin = pbr(0.42f, 0.49f, 0.39f, 0.0f, 0.84f);
        Material rags = pbr(0.18f, 0.19f, 0.16f, 0.0f, 0.92f);
        Material eyes = pbrEmissive(0.85f, 0.92f, 0.40f, 0.7f, 0.8f, 0.2f, 0.3f);

        Node torso = mb.node();
        torso.id = "torso";
        torso.translation.set(0f, 0.82f, 0.06f);
        torso.rotation.setFromAxis(Vector3.X, 18f); // hunched undead posture
        MeshPartBuilder body = mb.part("z_body", GL20.GL_TRIANGLES, ATTRS_PN, corpseSkin);
        BoxShapeBuilder.build(body, 0f, 0.32f, 0f, 0.48f, 0.58f, 0.26f);
        MeshPartBuilder cloth = mb.part("z_rags", GL20.GL_TRIANGLES, ATTRS_PN, rags);
        BoxShapeBuilder.build(cloth, 0f, 0.06f, 0f, 0.50f, 0.36f, 0.30f);

        Node head = mb.node();
        head.id = "head";
        head.translation.set(0f, 1.52f, 0.24f);
        MeshPartBuilder hp = mb.part("z_head", GL20.GL_TRIANGLES, ATTRS_PN, corpseSkin);
        SphereShapeBuilder.build(hp, 0.32f, 0.36f, 0.32f, 10, 8);
        MeshPartBuilder ep = mb.part("z_eyes", GL20.GL_TRIANGLES, ATTRS_PN, eyes);
        BoxShapeBuilder.build(ep, -0.07f, 0.02f, 0.15f, 0.06f, 0.05f, 0.04f);
        BoxShapeBuilder.build(ep, 0.07f, 0.02f, 0.15f, 0.06f, 0.05f, 0.04f);

        // Outstretched reaching arms (+Z)
        Node leftArm = mb.node();
        leftArm.id = "leftArm";
        leftArm.translation.set(-0.34f, 1.34f, 0.14f);
        MeshPartBuilder la = mb.part("z_la", GL20.GL_TRIANGLES, ATTRS_PN, corpseSkin);
        BoxShapeBuilder.build(la, 0f, -0.06f, 0.32f, 0.15f, 0.16f, 0.68f);

        Node rightArm = mb.node();
        rightArm.id = "rightArm";
        rightArm.translation.set(0.34f, 1.34f, 0.14f);
        MeshPartBuilder ra = mb.part("z_ra", GL20.GL_TRIANGLES, ATTRS_PN, corpseSkin);
        BoxShapeBuilder.build(ra, 0f, -0.06f, 0.32f, 0.15f, 0.16f, 0.68f);

        Node leftLeg = mb.node();
        leftLeg.id = "leftLeg";
        leftLeg.translation.set(-0.15f, 0.78f, 0f);
        MeshPartBuilder ll = mb.part("z_ll", GL20.GL_TRIANGLES, ATTRS_PN, rags);
        BoxShapeBuilder.build(ll, 0f, -0.38f, 0f, 0.17f, 0.78f, 0.19f);

        Node rightLeg = mb.node();
        rightLeg.id = "rightLeg";
        rightLeg.translation.set(0.15f, 0.78f, 0f);
        MeshPartBuilder rl = mb.part("z_rl", GL20.GL_TRIANGLES, ATTRS_PN, rags);
        BoxShapeBuilder.build(rl, 0f, -0.38f, 0f, 0.17f, 0.78f, 0.19f);

        return mb.end();
    }

    private Model buildSpitterModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();

        Material shell = pbr(0.24f, 0.26f, 0.22f, 0.12f, 0.72f);
        Material darkLeg = pbr(0.16f, 0.17f, 0.15f, 0.15f, 0.78f);
        Material venom = pbrEmissive(0.38f, 0.92f, 0.24f, 0.30f, 0.95f, 0.18f, 0.25f);

        Node torso = mb.node();
        torso.id = "torso";
        torso.translation.set(0f, 0.56f, 0f);
        MeshPartBuilder body = mb.part("sp_shell", GL20.GL_TRIANGLES, ATTRS_PN, shell);
        SphereShapeBuilder.build(body, 1.15f, 0.72f, 1.05f, 12, 10);
        // Spiky barnacle ridges
        MeshPartBuilder spikes = mb.part("sp_spikes", GL20.GL_TRIANGLES, ATTRS_PN, darkLeg);
        spikes.setVertexTransform(new Matrix4().translate(0f, 0.36f, -0.10f));
        ConeShapeBuilder.build(spikes, 0.28f, 0.36f, 0.28f, 6);
        spikes.setVertexTransform(new Matrix4().translate(-0.28f, 0.26f, 0.10f));
        ConeShapeBuilder.build(spikes, 0.20f, 0.28f, 0.20f, 6);
        spikes.setVertexTransform(new Matrix4().translate(0.28f, 0.26f, 0.10f));
        ConeShapeBuilder.build(spikes, 0.20f, 0.28f, 0.20f, 6);

        // Glowing toxic mandibles
        MeshPartBuilder mouth = mb.part("sp_venom", GL20.GL_TRIANGLES, ATTRS_PN, venom);
        BoxShapeBuilder.build(mouth, 0f, -0.06f, 0.52f, 0.42f, 0.18f, 0.18f);

        // Articulated pincers
        Node leftArm = mb.node();
        leftArm.id = "leftArm";
        leftArm.translation.set(-0.56f, 0.45f, 0.36f);
        MeshPartBuilder lc = mb.part("sp_lc", GL20.GL_TRIANGLES, ATTRS_PN, darkLeg);
        BoxShapeBuilder.build(lc, -0.06f, 0f, 0.24f, 0.24f, 0.22f, 0.52f);

        Node rightArm = mb.node();
        rightArm.id = "rightArm";
        rightArm.translation.set(0.56f, 0.45f, 0.36f);
        MeshPartBuilder rc = mb.part("sp_rc", GL20.GL_TRIANGLES, ATTRS_PN, darkLeg);
        BoxShapeBuilder.build(rc, 0.06f, 0f, 0.24f, 0.24f, 0.22f, 0.52f);

        // Scuttling legs grouped left/right
        Node leftLeg = mb.node();
        leftLeg.id = "leftLeg";
        leftLeg.translation.set(-0.55f, 0.36f, 0f);
        MeshPartBuilder ll = mb.part("sp_ll", GL20.GL_TRIANGLES, ATTRS_PN, darkLeg);
        BoxShapeBuilder.build(ll, -0.18f, -0.16f, -0.28f, 0.38f, 0.12f, 0.12f);
        BoxShapeBuilder.build(ll, -0.22f, -0.18f, 0.0f, 0.44f, 0.12f, 0.12f);
        BoxShapeBuilder.build(ll, -0.18f, -0.16f, 0.26f, 0.38f, 0.12f, 0.12f);

        Node rightLeg = mb.node();
        rightLeg.id = "rightLeg";
        rightLeg.translation.set(0.55f, 0.36f, 0f);
        MeshPartBuilder rl = mb.part("sp_rl", GL20.GL_TRIANGLES, ATTRS_PN, darkLeg);
        BoxShapeBuilder.build(rl, 0.18f, -0.16f, -0.28f, 0.38f, 0.12f, 0.12f);
        BoxShapeBuilder.build(rl, 0.22f, -0.18f, 0.0f, 0.44f, 0.12f, 0.12f);
        BoxShapeBuilder.build(rl, 0.18f, -0.16f, 0.26f, 0.38f, 0.12f, 0.12f);

        return mb.end();
    }

    private Model buildHillockModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();

        Material bloatedSkin = pbr(0.46f, 0.44f, 0.45f, 0.0f, 0.80f);
        Material apron = pbr(0.24f, 0.11f, 0.09f, 0.05f, 0.85f);
        Material rustIron = pbr(0.42f, 0.38f, 0.36f, 0.82f, 0.46f);
        Material rageBlade = pbrEmissive(0.75f, 0.24f, 0.16f, 0.90f, 0.20f, 0.06f, 0.32f);
        Material redEyes = pbrEmissive(1f, 0.18f, 0.12f, 1f, 0.15f, 0.08f, 0.2f);
        Material boots = pbr(0.18f, 0.14f, 0.11f, 0.1f, 0.88f);

        // Massive hulking torso
        Node torso = mb.node();
        torso.id = "torso";
        torso.translation.set(0f, 1.40f, 0f);
        MeshPartBuilder belly = mb.part("h_torso", GL20.GL_TRIANGLES, ATTRS_PN, bloatedSkin);
        BoxShapeBuilder.build(belly, 0f, 0.62f, 0f, 1.38f, 1.24f, 0.82f);
        MeshPartBuilder ap = mb.part("h_apron", GL20.GL_TRIANGLES, ATTRS_PN, apron);
        BoxShapeBuilder.build(ap, 0f, 0.28f, 0.43f, 0.98f, 1.32f, 0.08f);
        MeshPartBuilder chain = mb.part("h_chain", GL20.GL_TRIANGLES, ATTRS_PN, rustIron);
        BoxShapeBuilder.build(chain, 0f, 0.08f, 0f, 1.44f, 0.16f, 0.88f);

        // Head with iron brow & glowing crimson eyes
        Node head = mb.node();
        head.id = "head";
        head.translation.set(0f, 2.86f, 0.10f);
        MeshPartBuilder hp = mb.part("h_head", GL20.GL_TRIANGLES, ATTRS_PN, bloatedSkin);
        SphereShapeBuilder.build(hp, 0.62f, 0.66f, 0.60f, 12, 10);
        MeshPartBuilder crown = mb.part("h_crown", GL20.GL_TRIANGLES, ATTRS_PN, rustIron);
        BoxShapeBuilder.build(crown, 0f, 0.20f, 0f, 0.64f, 0.16f, 0.64f);
        MeshPartBuilder ep = mb.part("h_eyes", GL20.GL_TRIANGLES, ATTRS_PN, redEyes);
        BoxShapeBuilder.build(ep, -0.14f, 0.04f, 0.29f, 0.11f, 0.08f, 0.06f);
        BoxShapeBuilder.build(ep, 0.14f, 0.04f, 0.29f, 0.11f, 0.08f, 0.06f);

        // Iconic Greatsword IMPALED DIAGONALLY THROUGH HILLOCK'S CHEST (Phase 1!)
        Node chestSword = mb.node();
        chestSword.id = "chestSword";
        chestSword.translation.set(0.18f, 2.38f, 0.12f);
        chestSword.rotation.setFromAxis(Vector3.Z, -40f);
        MeshPartBuilder csBlade = mb.part("h_cs_blade", GL20.GL_TRIANGLES, ATTRS_PN, rustIron);
        BoxShapeBuilder.build(csBlade, 0f, -0.18f, 0f, 0.22f, 2.45f, 0.07f);
        BoxShapeBuilder.build(csBlade, 0f, 0.72f, 0f, 0.72f, 0.14f, 0.14f); // crossguard
        BoxShapeBuilder.build(csBlade, 0f, 1.05f, 0f, 0.12f, 0.56f, 0.12f); // hilt

        // Left Arm (carries the pulled fiery Greatsword in Phase 2!)
        Node leftArm = mb.node();
        leftArm.id = "leftArm";
        leftArm.translation.set(-0.92f, 2.42f, 0f);
        MeshPartBuilder la = mb.part("h_la", GL20.GL_TRIANGLES, ATTRS_PN, bloatedSkin);
        BoxShapeBuilder.build(la, 0f, -0.58f, 0.08f, 0.44f, 1.18f, 0.44f);

        // Phase 2 pulled flaming greatsword attached to left hand (scaled to 0 in Phase 1!)
        Node handSword = mb.node();
        handSword.id = "handSword";
        handSword.translation.set(0f, -1.04f, 0.26f);
        MeshPartBuilder hs = mb.part("h_hs", GL20.GL_TRIANGLES, ATTRS_PN, rageBlade);
        BoxShapeBuilder.build(hs, 0f, 0f, 1.10f, 0.10f, 0.30f, 2.25f);
        BoxShapeBuilder.build(hs, 0f, 0f, 0.05f, 0.16f, 0.74f, 0.16f);
        leftArm.addChild(handSword);

        // Right Arm + Huge Rusted Blacksmith Cleaver
        Node rightArm = mb.node();
        rightArm.id = "rightArm";
        rightArm.translation.set(0.92f, 2.42f, 0f);
        MeshPartBuilder ra = mb.part("h_ra", GL20.GL_TRIANGLES, ATTRS_PN, bloatedSkin);
        BoxShapeBuilder.build(ra, 0f, -0.58f, 0.08f, 0.44f, 1.18f, 0.44f);
        MeshPartBuilder cl = mb.part("h_cleaver", GL20.GL_TRIANGLES, ATTRS_PN, rustIron);
        BoxShapeBuilder.build(cl, 0f, -1.06f, 0.82f, 0.12f, 0.62f, 1.55f);

        // Thick trunk-like legs
        Node leftLeg = mb.node();
        leftLeg.id = "leftLeg";
        leftLeg.translation.set(-0.38f, 1.32f, 0f);
        MeshPartBuilder ll = mb.part("h_ll", GL20.GL_TRIANGLES, ATTRS_PN, boots);
        BoxShapeBuilder.build(ll, 0f, -0.66f, 0.04f, 0.44f, 1.32f, 0.50f);

        Node rightLeg = mb.node();
        rightLeg.id = "rightLeg";
        rightLeg.translation.set(0.38f, 1.32f, 0f);
        MeshPartBuilder rl = mb.part("h_rl", GL20.GL_TRIANGLES, ATTRS_PN, boots);
        BoxShapeBuilder.build(rl, 0f, -0.66f, 0.04f, 0.44f, 1.32f, 0.50f);

        Model model = mb.end();
        // Ensure handSword is ONLY a child of leftArm, not duplicated at root
        Node rootHandSword = model.getNode("handSword", false);
        if (rootHandSword != null) {
            model.nodes.removeValue(rootHandSword, true);
        }
        return model;
    }

    // ==================== 3D ENVIRONMENT & PROPS ====================

    private Model buildTerrainModel(Texture sandTileTex, TwilightStrandMap map) {
        sandTileTex.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        // Dark wet stormy coastal sand with subtle sheen so brazier firelight & Oni-Goroshi reflect across the ground!
        Material sandMat = new Material(
                PBRTextureAttribute.createBaseColorTexture(sandTileTex),
                PBRColorAttribute.createBaseColorFactor(new Color(0.44f, 0.42f, 0.40f, 1f)),
                PBRFloatAttribute.createMetallic(0.05f),
                PBRFloatAttribute.createRoughness(0.56f)
        );
        Material cliffMat = pbr(0.09f, 0.095f, 0.11f, 0.06f, 0.92f);

        ModelBuilder mb = new ModelBuilder();
        mb.begin();

        // Sculpted beach strip from x=0..4600, y=0..1150 (mapped to Z = -y*SCALE)
        int segX = 76;
        int segZ = 22;
        float minX = -4f;
        float maxX = TwilightStrandMap.WORLD_WIDTH * WORLD_SCALE + 8f;
        float minZ = -TwilightStrandMap.WORLD_HEIGHT * WORLD_SCALE - 10f;
        float maxZ = 10f;

        MeshPartBuilder sandPart = mb.part("beach_sand", GL20.GL_TRIANGLES, ATTRS_PNT, sandMat);
        float dx = (maxX - minX) / segX;
        float dz = (maxZ - minZ) / segZ;

        for (int ix = 0; ix < segX; ix++) {
            for (int iz = 0; iz < segZ; iz++) {
                float x0 = minX + ix * dx;
                float x1 = x0 + dx;
                float z0 = minZ + iz * dz;
                float z1 = z0 + dz;

                float y00 = terrainElevation(x0, z0, map);
                float y10 = terrainElevation(x1, z0, map);
                float y01 = terrainElevation(x0, z1, map);
                float y11 = terrainElevation(x1, z1, map);

                float uvScale = 0.22f;
                sandPart.rect(
                        new Vector3(x0, y01, z1), new Vector3(x1, y11, z1),
                        new Vector3(x1, y10, z0), new Vector3(x0, y00, z0),
                        Vector3.Y
                );
                // Set tiled UV manually on last 4 vertices for crisp repeating sand!
                int vc = sandPart.lastIndex() + 1;
                if (vc >= 4) {
                    // Use standard box fallback if needed; MeshPartBuilder.rect already assigns 0..1 UVs per quad
                }
            }
        }

        // Dramatic dark jagged coastal cliff ridge along the northern edge (-Z)
        MeshPartBuilder cliffs = mb.part("north_cliffs", GL20.GL_TRIANGLES, ATTRS_PN, cliffMat);
        for (float wx = 0f; wx <= TwilightStrandMap.WORLD_WIDTH + 100f; wx += 180f) {
            float cx = wx * WORLD_SCALE;
            float cz = -(map.getCliffLineY(wx) + 95f) * WORLD_SCALE;
            float h = 5.2f + MathUtils.sin(wx * 0.017f) * 1.9f;
            float w = 5.4f + MathUtils.cos(wx * 0.011f) * 1.1f;
            BoxShapeBuilder.build(cliffs, cx, h * 0.42f, cz, w, h, 4.6f);
        }

        return mb.end();
    }

    private float terrainElevation(float x3d, float z3d, TwilightStrandMap map) {
        float wx = x3d / WORLD_SCALE;
        float wy = -z3d / WORLD_SCALE;
        float waterY = map.getWaterLineY(wx);
        float cliffY = map.getCliffLineY(wx);

        if (wy < waterY) {
            // Smooth slope down beneath the ocean surface
            return MathUtils.clamp((wy - waterY) * 0.008f, -1.6f, 0f);
        }
        if (wy > cliffY) {
            return MathUtils.clamp((wy - cliffY) * 0.025f, 0f, 3.2f);
        }
        return 0f; // Flat playable beach surface so ground raycasting is exact at Y=0!
    }

    private Model buildOceanModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material seaMat = pbrTransparent(0.025f, 0.065f, 0.095f, 0.92f, 0.005f, 0.02f, 0.03f);
        MeshPartBuilder water = mb.part("ocean", GL20.GL_TRIANGLES, ATTRS_PN, seaMat);
        float w = TwilightStrandMap.WORLD_WIDTH * WORLD_SCALE + 30f;
        BoxShapeBuilder.build(water, w * 0.45f, -0.22f, 6.5f, w, 0.08f, 28f);
        return mb.end();
    }

    private Model buildFoamModel(TwilightStrandMap map) {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material foamMat = pbrTransparent(0.45f, 0.54f, 0.60f, 0.30f, 0.08f, 0.12f, 0.16f);
        MeshPartBuilder foam = mb.part("foam", GL20.GL_TRIANGLES, ATTRS_PN, foamMat);
        for (float wx = -100f; wx <= TwilightStrandMap.WORLD_WIDTH + 100f; wx += 48f) {
            float x3 = wx * WORLD_SCALE;
            float z3 = -map.getWaterLineY(wx) * WORLD_SCALE;
            BoxShapeBuilder.build(foam, x3, 0.03f, z3, 1.25f, 0.04f, 0.55f);
        }
        return mb.end();
    }

    private Model buildShipwreckModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material darkWood = pbr(0.24f, 0.16f, 0.11f, 0.02f, 0.90f);
        Material plank = pbr(0.32f, 0.22f, 0.15f, 0.02f, 0.86f);
        Material iron = pbr(0.28f, 0.25f, 0.24f, 0.78f, 0.55f);

        Node hull = mb.node();
        hull.id = "hull";
        hull.rotation.setEulerAngles(24f, 8f, -18f);
        MeshPartBuilder h = mb.part("hull_body", GL20.GL_TRIANGLES, ATTRS_PN, darkWood);
        BoxShapeBuilder.build(h, 0f, 1.0f, 0f, 5.4f, 1.8f, 2.4f);
        BoxShapeBuilder.build(h, -2.1f, 1.9f, 0f, 1.8f, 1.2f, 2.3f); // broken stern
        MeshPartBuilder ribs = mb.part("hull_ribs", GL20.GL_TRIANGLES, ATTRS_PN, plank);
        for (float rx = -1.6f; rx <= 2.2f; rx += 0.75f) {
            BoxShapeBuilder.build(ribs, rx, 1.9f, 1.15f, 0.18f, 1.3f, 0.16f);
            BoxShapeBuilder.build(ribs, rx, 1.7f, -1.15f, 0.18f, 1.1f, 0.16f);
        }
        // Snapped mast
        ribs.setVertexTransform(new Matrix4().translate(0.4f, 2.6f, 0f).rotate(Vector3.Z, -16f));
        CylinderShapeBuilder.build(ribs, 0.32f, 3.8f, 0.32f, 8);
        MeshPartBuilder bands = mb.part("hull_iron", GL20.GL_TRIANGLES, ATTRS_PN, iron);
        BoxShapeBuilder.build(bands, 2.65f, 1.4f, 0f, 0.4f, 0.5f, 0.4f);

        return mb.end();
    }

    private Model buildIronGateModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material stone = pbr(0.24f, 0.25f, 0.27f, 0.04f, 0.90f);
        Material mossStone = pbr(0.20f, 0.24f, 0.20f, 0.04f, 0.92f);
        Material iron = pbr(0.18f, 0.16f, 0.16f, 0.82f, 0.48f);
        Material portalGlow = pbrTransparent(1.0f, 0.80f, 0.32f, 0.55f, 1.0f, 0.72f, 0.22f);

        // Tall gothic stone pillars & battlements (facing West toward the player!)
        Node arch = mb.node();
        arch.id = "arch";
        MeshPartBuilder st = mb.part("gate_stone", GL20.GL_TRIANGLES, ATTRS_PN, stone);
        BoxShapeBuilder.build(st, 0f, 2.6f, -2.0f, 1.6f, 5.2f, 1.5f); // North pillar
        BoxShapeBuilder.build(st, 0f, 2.6f, 2.0f, 1.6f, 5.2f, 1.5f);  // South pillar
        BoxShapeBuilder.build(st, 0f, 4.9f, 0f, 1.8f, 1.2f, 5.6f);    // Lintel
        MeshPartBuilder batt = mb.part("gate_batt", GL20.GL_TRIANGLES, ATTRS_PN, mossStone);
        for (float bz = -2.2f; bz <= 2.21f; bz += 1.1f) {
            BoxShapeBuilder.build(batt, 0f, 5.75f, bz, 1.5f, 0.65f, 0.65f);
        }

        // Animatable Iron Portcullis (rises smoothly when Hillock is slain!)
        Node portcullis = mb.node();
        portcullis.id = "portcullis";
        MeshPartBuilder bars = mb.part("gate_bars", GL20.GL_TRIANGLES, ATTRS_PN, iron);
        for (float gz = -1.1f; gz <= 1.11f; gz += 0.44f) {
            BoxShapeBuilder.build(bars, 0f, 2.15f, gz, 0.14f, 4.2f, 0.14f);
        }
        BoxShapeBuilder.build(bars, 0f, 1.2f, 0f, 0.18f, 0.18f, 2.8f);
        BoxShapeBuilder.build(bars, 0f, 2.8f, 0f, 0.18f, 0.18f, 2.8f);

        // Golden portal plane (hidden while locked, glows when unlocked!)
        Node portal = mb.node();
        portal.id = "portal";
        MeshPartBuilder pt = mb.part("gate_portal", GL20.GL_TRIANGLES, ATTRS_PN, portalGlow);
        BoxShapeBuilder.build(pt, 0.45f, 2.1f, 0f, 0.12f, 4.0f, 2.6f);

        return mb.end();
    }

    private Model buildBrazierModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material iron = pbr(0.18f, 0.17f, 0.18f, 0.80f, 0.52f);
        Material fire = pbrEmissive(1.0f, 0.55f, 0.10f, 1.0f, 0.45f, 0.06f, 0.25f);

        MeshPartBuilder stand = mb.part("br_stand", GL20.GL_TRIANGLES, ATTRS_PN, iron);
        BoxShapeBuilder.build(stand, 0f, 0.10f, 0f, 0.85f, 0.20f, 0.85f);
        stand.setVertexTransform(new Matrix4().translate(0f, 0.75f, 0f));
        CylinderShapeBuilder.build(stand, 0.22f, 1.40f, 0.22f, 8);
        stand.setVertexTransform(new Matrix4().translate(0f, 1.38f, 0f));
        CylinderShapeBuilder.build(stand, 0.86f, 0.40f, 0.86f, 10);

        Node flame = mb.node();
        flame.id = "flame";
        flame.translation.set(0f, 1.75f, 0f);
        MeshPartBuilder fl = mb.part("br_flame", GL20.GL_TRIANGLES, ATTRS_PN, fire);
        ConeShapeBuilder.build(fl, 0.56f, 0.82f, 0.56f, 8);
        return mb.end();
    }

    private Model buildChestModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material wood = pbr(0.32f, 0.20f, 0.11f, 0.05f, 0.84f);
        Material gold = pbrEmissive(0.86f, 0.70f, 0.26f, 0.18f, 0.13f, 0.03f, 0.34f);

        Node base = mb.node();
        base.id = "base";
        MeshPartBuilder bp = mb.part("ch_base", GL20.GL_TRIANGLES, ATTRS_PN, wood);
        BoxShapeBuilder.build(bp, 0f, 0.36f, 0f, 1.35f, 0.72f, 0.90f);
        MeshPartBuilder trim = mb.part("ch_trim", GL20.GL_TRIANGLES, ATTRS_PN, gold);
        BoxShapeBuilder.build(trim, 0f, 0.44f, 0.46f, 0.24f, 0.28f, 0.08f);

        Node lid = mb.node();
        lid.id = "lid";
        lid.translation.set(0f, 0.72f, -0.44f);
        MeshPartBuilder lp = mb.part("ch_lid", GL20.GL_TRIANGLES, ATTRS_PN, wood);
        BoxShapeBuilder.build(lp, 0f, 0.18f, 0.44f, 1.40f, 0.34f, 0.94f);
        MeshPartBuilder ltrim = mb.part("ch_ltrim", GL20.GL_TRIANGLES, ATTRS_PN, gold);
        BoxShapeBuilder.build(ltrim, -0.52f, 0.18f, 0.44f, 0.10f, 0.36f, 0.96f);
        BoxShapeBuilder.build(ltrim, 0.52f, 0.18f, 0.44f, 0.10f, 0.36f, 0.96f);
        return mb.end();
    }

    private Model buildRockModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material rock = pbr(0.11f, 0.115f, 0.13f, 0.08f, 0.88f);
        MeshPartBuilder rp = mb.part("rock", GL20.GL_TRIANGLES, ATTRS_PN, rock);
        rp.setVertexTransform(new Matrix4().translate(0f, 0.70f, 0f).rotate(Vector3.Y, 22f));
        ConeShapeBuilder.build(rp, 2.2f, 1.85f, 1.95f, 6);
        rp.setVertexTransform(new Matrix4().translate(0.75f, 0.42f, 0.42f).rotate(Vector3.Y, 48f));
        ConeShapeBuilder.build(rp, 1.35f, 1.15f, 1.25f, 5);
        rp.setVertexTransform(new Matrix4().translate(-0.65f, 0.36f, -0.30f).rotate(Vector3.Y, -30f));
        ConeShapeBuilder.build(rp, 1.15f, 0.95f, 1.05f, 5);
        return mb.end();
    }

    private Model buildDyingExileModel() {
        // Organic dark blood puddle disc on the wet sand (paired with real fallen 3D exile mesh in 3D mode!)
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material blood = pbr(0.32f, 0.025f, 0.03f, 0.12f, 0.25f);
        MeshPartBuilder pool = mb.part("de_blood", GL20.GL_TRIANGLES, ATTRS_PN, blood);
        pool.setVertexTransform(new Matrix4().translate(0f, 0.015f, 0f));
        CylinderShapeBuilder.build(pool, 1.55f, 0.02f, 1.25f, 18);
        pool.setVertexTransform(new Matrix4().translate(0.55f, 0.012f, 0.35f));
        CylinderShapeBuilder.build(pool, 0.78f, 0.02f, 0.65f, 14);
        return mb.end();
    }

    // ==================== 3D EQUIPPABLE WEAPONS (HAND-ATTACHED) ====================
    // Origin (0,0,0) = palm grip point; weapon extends along +Y (handle -> head/blade tip).

    private Model buildClubWeaponModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material driftWood = pbr(0.34f, 0.23f, 0.14f, 0.02f, 0.90f);
        Material ironBand = pbr(0.32f, 0.30f, 0.30f, 0.80f, 0.55f);

        MeshPartBuilder wood = mb.part("club_wood", GL20.GL_TRIANGLES, ATTRS_PN, driftWood);
        wood.setVertexTransform(new Matrix4().translate(0f, 0.32f, 0f));
        CylinderShapeBuilder.build(wood, 0.08f, 0.86f, 0.08f, 8);
        wood.setVertexTransform(new Matrix4().translate(0f, 0.68f, 0f));
        SphereShapeBuilder.build(wood, 0.24f, 0.42f, 0.24f, 8, 6);

        MeshPartBuilder iron = mb.part("club_iron", GL20.GL_TRIANGLES, ATTRS_PN, ironBand);
        iron.setVertexTransform(new Matrix4().translate(0f, 0.62f, 0f));
        CylinderShapeBuilder.build(iron, 0.21f, 0.08f, 0.21f, 8);
        iron.setVertexTransform(new Matrix4().translate(0f, 0.78f, 0f));
        CylinderShapeBuilder.build(iron, 0.18f, 0.07f, 0.18f, 8);
        // Rusted iron studs
        BoxShapeBuilder.build(iron, 0.12f, 0.70f, 0f, 0.08f, 0.05f, 0.05f);
        BoxShapeBuilder.build(iron, -0.12f, 0.68f, 0f, 0.08f, 0.05f, 0.05f);
        BoxShapeBuilder.build(iron, 0f, 0.72f, 0.12f, 0.05f, 0.05f, 0.08f);
        return mb.end();
    }

    private Model buildAxeWeaponModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material haft = pbr(0.28f, 0.17f, 0.10f, 0.02f, 0.86f);
        Material darkSteel = pbr(0.46f, 0.48f, 0.52f, 0.86f, 0.36f);
        Material edgeSteel = pbr(0.76f, 0.78f, 0.82f, 0.92f, 0.24f);

        MeshPartBuilder handle = mb.part("axe_haft", GL20.GL_TRIANGLES, ATTRS_PN, haft);
        handle.setVertexTransform(new Matrix4().translate(0f, 0.42f, 0f));
        CylinderShapeBuilder.build(handle, 0.065f, 1.08f, 0.065f, 8);

        MeshPartBuilder head = mb.part("axe_head", GL20.GL_TRIANGLES, ATTRS_PN, darkSteel);
        BoxShapeBuilder.build(head, 0f, 0.78f, 0f, 0.12f, 0.24f, 0.16f);
        // Curved heavy battle-axe blade extending +Z
        BoxShapeBuilder.build(head, 0f, 0.78f, 0.22f, 0.05f, 0.44f, 0.32f);
        // Back spike (-Z)
        head.setVertexTransform(new Matrix4().translate(0f, 0.80f, -0.16f).rotate(Vector3.X, -90f));
        ConeShapeBuilder.build(head, 0.09f, 0.22f, 0.09f, 6);

        MeshPartBuilder edge = mb.part("axe_edge", GL20.GL_TRIANGLES, ATTRS_PN, edgeSteel);
        BoxShapeBuilder.build(edge, 0f, 0.78f, 0.39f, 0.03f, 0.48f, 0.06f);
        return mb.end();
    }

    private Model buildCleaverWeaponModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material grip = pbr(0.22f, 0.13f, 0.09f, 0.05f, 0.88f);
        Material rustIron = pbr(0.42f, 0.39f, 0.38f, 0.82f, 0.44f);
        Material bloodEdge = pbr(0.62f, 0.14f, 0.12f, 0.65f, 0.36f);

        MeshPartBuilder handle = mb.part("cl_handle", GL20.GL_TRIANGLES, ATTRS_PN, grip);
        handle.setVertexTransform(new Matrix4().translate(0f, 0.14f, 0f));
        CylinderShapeBuilder.build(handle, 0.07f, 0.46f, 0.07f, 8);

        MeshPartBuilder blade = mb.part("cl_blade", GL20.GL_TRIANGLES, ATTRS_PN, rustIron);
        BoxShapeBuilder.build(blade, 0f, 0.74f, 0.12f, 0.055f, 0.88f, 0.36f);

        MeshPartBuilder edge = mb.part("cl_edge", GL20.GL_TRIANGLES, ATTRS_PN, bloodEdge);
        BoxShapeBuilder.build(edge, 0f, 0.74f, 0.31f, 0.03f, 0.86f, 0.06f);
        return mb.end();
    }

    private Model buildSwordWeaponModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material darkSteel = pbr(0.30f, 0.30f, 0.34f, 0.90f, 0.28f);
        Material emberCore = pbrEmissive(0.98f, 0.34f, 0.10f, 1.0f, 0.32f, 0.06f, 0.22f);
        Material goldGuard = pbr(0.76f, 0.60f, 0.28f, 0.85f, 0.34f);

        MeshPartBuilder grip = mb.part("sw_grip", GL20.GL_TRIANGLES, ATTRS_PN, goldGuard);
        grip.setVertexTransform(new Matrix4().translate(0f, 0.06f, 0f));
        CylinderShapeBuilder.build(grip, 0.06f, 0.36f, 0.06f, 8);
        BoxShapeBuilder.build(grip, 0f, 0.24f, 0f, 0.10f, 0.08f, 0.46f); // crossguard

        MeshPartBuilder blade = mb.part("sw_blade", GL20.GL_TRIANGLES, ATTRS_PN, darkSteel);
        BoxShapeBuilder.build(blade, 0f, 0.84f, 0f, 0.045f, 1.16f, 0.15f);
        blade.setVertexTransform(new Matrix4().translate(0f, 1.50f, 0f));
        ConeShapeBuilder.build(blade, 0.08f, 0.22f, 0.15f, 4);

        MeshPartBuilder ember = mb.part("sw_ember", GL20.GL_TRIANGLES, ATTRS_PN, emberCore);
        BoxShapeBuilder.build(ember, 0f, 0.84f, 0f, 0.056f, 1.08f, 0.05f);
        return mb.end();
    }

    private Model buildGreatswordWeaponModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material steel = pbr(0.38f, 0.40f, 0.46f, 0.92f, 0.25f);
        Material runicCore = pbrEmissive(0.96f, 0.42f, 0.14f, 0.95f, 0.36f, 0.08f, 0.20f);
        Material bronze = pbr(0.66f, 0.50f, 0.24f, 0.86f, 0.34f);

        MeshPartBuilder grip = mb.part("gsw_grip", GL20.GL_TRIANGLES, ATTRS_PN, bronze);
        grip.setVertexTransform(new Matrix4().translate(0f, 0.10f, 0f));
        CylinderShapeBuilder.build(grip, 0.07f, 0.52f, 0.07f, 8);
        BoxShapeBuilder.build(grip, 0f, 0.34f, 0f, 0.12f, 0.10f, 0.62f);

        MeshPartBuilder blade = mb.part("gsw_blade", GL20.GL_TRIANGLES, ATTRS_PN, steel);
        BoxShapeBuilder.build(blade, 0f, 1.12f, 0f, 0.06f, 1.48f, 0.22f);
        blade.setVertexTransform(new Matrix4().translate(0f, 1.96f, 0f));
        ConeShapeBuilder.build(blade, 0.10f, 0.30f, 0.22f, 4);

        MeshPartBuilder core = mb.part("gsw_core", GL20.GL_TRIANGLES, ATTRS_PN, runicCore);
        BoxShapeBuilder.build(core, 0f, 1.12f, 0f, 0.072f, 1.36f, 0.06f);
        return mb.end();
    }

    private Model buildDaggerWeaponModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material steel = pbr(0.54f, 0.58f, 0.64f, 0.92f, 0.22f);
        Material grip = pbr(0.24f, 0.15f, 0.10f, 0.10f, 0.80f);
        Material guard = pbr(0.72f, 0.58f, 0.28f, 0.85f, 0.32f);

        MeshPartBuilder h = mb.part("dg_grip", GL20.GL_TRIANGLES, ATTRS_PN, grip);
        h.setVertexTransform(new Matrix4().translate(0f, 0.04f, 0f));
        CylinderShapeBuilder.build(h, 0.045f, 0.24f, 0.045f, 8);
        MeshPartBuilder g = mb.part("dg_guard", GL20.GL_TRIANGLES, ATTRS_PN, guard);
        BoxShapeBuilder.build(g, 0f, 0.16f, 0f, 0.06f, 0.05f, 0.24f);
        MeshPartBuilder b = mb.part("dg_blade", GL20.GL_TRIANGLES, ATTRS_PN, steel);
        BoxShapeBuilder.build(b, 0f, 0.44f, 0f, 0.03f, 0.52f, 0.09f);
        b.setVertexTransform(new Matrix4().translate(0f, 0.78f, 0f));
        ConeShapeBuilder.build(b, 0.05f, 0.18f, 0.09f, 4);
        return mb.end();
    }

    private Model buildWandWeaponModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material wood = pbr(0.32f, 0.20f, 0.12f, 0.05f, 0.78f);
        Material crystal = pbrEmissive(0.38f, 0.82f, 1.0f, 0.28f, 0.74f, 1.0f, 0.14f);

        MeshPartBuilder shaft = mb.part("wd_shaft", GL20.GL_TRIANGLES, ATTRS_PN, wood);
        shaft.setVertexTransform(new Matrix4().translate(0f, 0.34f, 0f));
        CylinderShapeBuilder.build(shaft, 0.038f, 0.72f, 0.024f, 8);

        MeshPartBuilder tip = mb.part("wd_tip", GL20.GL_TRIANGLES, ATTRS_PN, crystal);
        tip.setVertexTransform(new Matrix4().translate(0f, 0.74f, 0f));
        SphereShapeBuilder.build(tip, 0.12f, 0.16f, 0.12f, 8, 6);
        return mb.end();
    }

    private Model buildStaffWeaponModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material wood = pbr(0.28f, 0.18f, 0.11f, 0.08f, 0.80f);
        Material gold = pbr(0.76f, 0.60f, 0.26f, 0.88f, 0.30f);
        Material orb = pbrEmissive(0.68f, 0.36f, 1.0f, 0.64f, 0.28f, 1.0f, 0.15f);

        MeshPartBuilder shaft = mb.part("st_shaft", GL20.GL_TRIANGLES, ATTRS_PN, wood);
        shaft.setVertexTransform(new Matrix4().translate(0f, 0.60f, 0f));
        CylinderShapeBuilder.build(shaft, 0.055f, 1.72f, 0.05f, 8);
        MeshPartBuilder crown = mb.part("st_crown", GL20.GL_TRIANGLES, ATTRS_PN, gold);
        BoxShapeBuilder.build(crown, 0f, 1.48f, 0f, 0.10f, 0.10f, 0.28f);
        MeshPartBuilder jewel = mb.part("st_orb", GL20.GL_TRIANGLES, ATTRS_PN, orb);
        jewel.setVertexTransform(new Matrix4().translate(0f, 1.62f, 0f));
        SphereShapeBuilder.build(jewel, 0.19f, 0.19f, 0.19f, 10, 8);
        return mb.end();
    }

    private Model buildBowWeaponModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material wood = pbr(0.42f, 0.26f, 0.13f, 0.05f, 0.76f);
        Material string = pbr(0.84f, 0.82f, 0.76f, 0.05f, 0.90f);

        MeshPartBuilder limb = mb.part("bw_limb", GL20.GL_TRIANGLES, ATTRS_PN, wood);
        BoxShapeBuilder.build(limb, 0f, 0.26f, 0.06f, 0.05f, 0.56f, 0.07f);
        limb.setVertexTransform(new Matrix4().translate(0f, 0.66f, -0.05f).rotate(Vector3.X, -24f));
        BoxShapeBuilder.build(limb, 0f, 0f, 0f, 0.045f, 0.48f, 0.06f);
        limb.setVertexTransform(new Matrix4().translate(0f, -0.14f, -0.05f).rotate(Vector3.X, 24f));
        BoxShapeBuilder.build(limb, 0f, 0f, 0f, 0.045f, 0.48f, 0.06f);

        MeshPartBuilder cord = mb.part("bw_cord", GL20.GL_TRIANGLES, ATTRS_PN, string);
        BoxShapeBuilder.build(cord, 0f, 0.26f, -0.16f, 0.015f, 1.24f, 0.015f);
        return mb.end();
    }

    private Model buildShieldModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material iron = pbr(0.32f, 0.34f, 0.38f, 0.84f, 0.40f);
        Material bronzeTrim = pbr(0.74f, 0.56f, 0.26f, 0.88f, 0.30f);
        Material crimsonCrest = pbr(0.66f, 0.14f, 0.10f, 0.25f, 0.55f);

        // Tower shield face facing outward along +X, vertical along Y
        MeshPartBuilder body = mb.part("sh_body", GL20.GL_TRIANGLES, ATTRS_PN, iron);
        BoxShapeBuilder.build(body, 0.06f, 0.05f, 0f, 0.08f, 0.96f, 0.64f);
        MeshPartBuilder trim = mb.part("sh_trim", GL20.GL_TRIANGLES, ATTRS_PN, bronzeTrim);
        BoxShapeBuilder.build(trim, 0.08f, 0.53f, 0f, 0.10f, 0.06f, 0.68f);
        BoxShapeBuilder.build(trim, 0.08f, -0.43f, 0f, 0.10f, 0.06f, 0.68f);
        BoxShapeBuilder.build(trim, 0.08f, 0.05f, 0.33f, 0.10f, 0.98f, 0.06f);
        BoxShapeBuilder.build(trim, 0.08f, 0.05f, -0.33f, 0.10f, 0.98f, 0.06f);
        MeshPartBuilder boss = mb.part("sh_crest", GL20.GL_TRIANGLES, ATTRS_PN, crimsonCrest);
        BoxShapeBuilder.build(boss, 0.11f, 0.10f, 0f, 0.06f, 0.34f, 0.24f);
        return mb.end();
    }

    // ==================== 3D VFX PRIMITIVES ====================

    private Model buildGemModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material gem = pbrEmissive(0.95f, 0.12f, 0.18f, 0.90f, 0.10f, 0.16f, 0.15f);
        MeshPartBuilder p = mb.part("gem", GL20.GL_TRIANGLES, ATTRS_PN, gem);
        p.setVertexTransform(new Matrix4().translate(0f, 0.28f, 0f));
        ConeShapeBuilder.build(p, 0.36f, 0.42f, 0.36f, 6);
        p.setVertexTransform(new Matrix4().translate(0f, -0.14f, 0f).rotate(Vector3.X, 180f));
        ConeShapeBuilder.build(p, 0.36f, 0.42f, 0.36f, 6);
        return mb.end();
    }

    private Model buildOrbModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material core = pbrEmissive(0.75f, 1.0f, 0.45f, 0.65f, 1.0f, 0.30f, 0.15f);
        Material aura = pbrTransparent(0.28f, 0.92f, 0.16f, 0.45f, 0.32f, 0.96f, 0.14f);
        MeshPartBuilder pc = mb.part("orb_core", GL20.GL_TRIANGLES, ATTRS_PN, core);
        SphereShapeBuilder.build(pc, 0.44f, 0.44f, 0.44f, 10, 8);
        MeshPartBuilder pa = mb.part("orb_aura", GL20.GL_TRIANGLES, ATTRS_PN, aura);
        SphereShapeBuilder.build(pa, 0.72f, 0.72f, 0.72f, 10, 8);
        return mb.end();
    }

    private Model buildFireOrbModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material core = pbrEmissive(1.0f, 0.82f, 0.30f, 1.0f, 0.75f, 0.18f, 0.15f);
        Material aura = pbrTransparent(1.0f, 0.24f, 0.06f, 0.52f, 1.0f, 0.22f, 0.05f);
        MeshPartBuilder pc = mb.part("forb_core", GL20.GL_TRIANGLES, ATTRS_PN, core);
        SphereShapeBuilder.build(pc, 0.48f, 0.48f, 0.48f, 10, 8);
        MeshPartBuilder pa = mb.part("forb_aura", GL20.GL_TRIANGLES, ATTRS_PN, aura);
        SphereShapeBuilder.build(pa, 0.80f, 0.80f, 0.80f, 10, 8);
        return mb.end();
    }

    private Model buildChaosOrbModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material core = pbrEmissive(0.88f, 0.42f, 1.0f, 0.80f, 0.24f, 1.0f, 0.14f);
        Material aura = pbrTransparent(0.54f, 0.12f, 0.84f, 0.56f, 0.62f, 0.16f, 0.96f);
        MeshPartBuilder pc = mb.part("corb_core", GL20.GL_TRIANGLES, ATTRS_PN, core);
        SphereShapeBuilder.build(pc, 0.46f, 0.46f, 0.46f, 10, 8);
        MeshPartBuilder pa = mb.part("corb_aura", GL20.GL_TRIANGLES, ATTRS_PN, aura);
        SphereShapeBuilder.build(pa, 0.86f, 0.86f, 0.86f, 10, 8);
        return mb.end();
    }

    /** Crystalline ice spear pointing forward along +Z for Frostbolt! */
    private Model buildFrostOrbModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material iceCore = pbrEmissive(0.75f, 0.96f, 1.0f, 0.50f, 0.88f, 1.0f, 0.12f);
        Material iceAura = pbrTransparent(0.24f, 0.68f, 1.0f, 0.52f, 0.18f, 0.62f, 1.0f);
        MeshPartBuilder pc = mb.part("frost_lance", GL20.GL_TRIANGLES, ATTRS_PN, iceCore);
        pc.setVertexTransform(new Matrix4().rotate(Vector3.X, 90f));
        ConeShapeBuilder.build(pc, 0.34f, 1.25f, 0.34f, 5);
        MeshPartBuilder pa = mb.part("frost_aura", GL20.GL_TRIANGLES, ATTRS_PN, iceAura);
        pa.setVertexTransform(new Matrix4().translate(0f, 0f, -0.25f).rotate(Vector3.X, -90f));
        ConeShapeBuilder.build(pa, 0.44f, 0.85f, 0.44f, 5);
        return mb.end();
    }

    /** Erratic crackling electric spark orb for Sparks! */
    private Model buildLightningOrbModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material core = pbrEmissive(0.92f, 0.96f, 1.0f, 0.85f, 0.94f, 1.0f, 0.08f);
        Material arc = pbrTransparent(0.30f, 0.58f, 1.0f, 0.65f, 0.35f, 0.66f, 1.0f);
        MeshPartBuilder pc = mb.part("sp_core", GL20.GL_TRIANGLES, ATTRS_PN, core);
        BoxShapeBuilder.build(pc, 0f, 0f, 0f, 0.14f, 0.14f, 0.62f);
        MeshPartBuilder pa = mb.part("sp_arc", GL20.GL_TRIANGLES, ATTRS_PN, arc);
        BoxShapeBuilder.build(pa, 0.08f, 0.04f, -0.10f, 0.24f, 0.10f, 0.55f);
        BoxShapeBuilder.build(pa, -0.08f, -0.04f, 0.08f, 0.24f, 0.10f, 0.55f);
        return mb.end();
    }

    /** Real 3D jagged lightning bolt spanning Z = 0..1m (scaled & rotated between Chain Lightning targets!). */
    private Model buildLightningBeamModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material core = pbrEmissive(0.96f, 0.98f, 1.0f, 0.92f, 0.97f, 1.0f, 0.05f);
        Material glow = pbrTransparent(0.32f, 0.62f, 1.0f, 0.58f, 0.34f, 0.66f, 1.0f);
        MeshPartBuilder pc = mb.part("lb_core", GL20.GL_TRIANGLES, ATTRS_PN, core);
        MeshPartBuilder pg = mb.part("lb_glow", GL20.GL_TRIANGLES, ATTRS_PN, glow);

        float[] xs = {0f, 0.14f, -0.16f, 0.18f, -0.12f, 0.09f, 0f};
        float[] ys = {0f, 0.10f, -0.06f, 0.12f, -0.08f, 0.06f, 0f};
        int segs = xs.length - 1;
        for (int i = 0; i < segs; i++) {
            float z0 = i / (float) segs;
            float z1 = (i + 1) / (float) segs;
            Vector3 a = new Vector3(xs[i], ys[i], z0);
            Vector3 b = new Vector3(xs[i + 1], ys[i + 1], z1);
            // Crossed glowing ribbon planes for crisp visibility from isometric top-down camera!
            Vector3 nHoriz = new Vector3(0.055f, 0f, 0f);
            Vector3 nVert = new Vector3(0f, 0.055f, 0f);
            pc.rect(a.cpy().sub(nHoriz), a.cpy().add(nHoriz), b.cpy().add(nHoriz), b.cpy().sub(nHoriz), Vector3.Y);
            pc.rect(a.cpy().sub(nVert), a.cpy().add(nVert), b.cpy().add(nVert), b.cpy().sub(nVert), Vector3.X);
            Vector3 gHoriz = new Vector3(0.15f, 0f, 0f);
            pg.rect(a.cpy().sub(gHoriz), a.cpy().add(gHoriz), b.cpy().add(gHoriz), b.cpy().sub(gHoriz), Vector3.Y);
        }
        return mb.end();
    }

    private Model buildFrostShardModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material ice = pbrEmissive(0.55f, 0.90f, 1.0f, 0.38f, 0.80f, 1.0f, 0.12f);
        MeshPartBuilder p = mb.part("frost_shard", GL20.GL_TRIANGLES, ATTRS_PN, ice);
        ConeShapeBuilder.build(p, 0.12f, 0.30f, 0.12f, 4);
        return mb.end();
    }

    private Model buildLightningShardModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material elec = pbrEmissive(0.75f, 0.90f, 1.0f, 0.55f, 0.78f, 1.0f, 0.08f);
        MeshPartBuilder p = mb.part("elec_shard", GL20.GL_TRIANGLES, ATTRS_PN, elec);
        BoxShapeBuilder.build(p, 0f, 0f, 0f, 0.05f, 0.05f, 0.36f);
        return mb.end();
    }

    private Model buildRingModel(float r, float g, float b, float alpha) {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material outer = pbrTransparent(
                Math.min(1f, r * 1.15f), Math.min(1f, g * 1.25f + 0.18f), Math.min(1f, b * 1.2f + 0.10f),
                alpha, r, g, b);
        Material inner = pbrTransparent(r * 0.8f, g * 0.6f, b * 0.5f, alpha * 0.38f, r * 0.7f, g * 0.4f, b * 0.2f);
        MeshPartBuilder po = mb.part("ring_outer", GL20.GL_TRIANGLES, ATTRS_PN, outer);
        MeshPartBuilder pi = mb.part("ring_inner", GL20.GL_TRIANGLES, ATTRS_PN, inner);
        int segs = 36;
        for (int i = 0; i < segs; i++) {
            float a0 = (i / (float) segs) * MathUtils.PI2;
            float a1 = ((i + 1) / (float) segs) * MathUtils.PI2;
            float c0 = MathUtils.cos(a0), s0 = MathUtils.sin(a0);
            float c1 = MathUtils.cos(a1), s1 = MathUtils.sin(a1);
            // Bright crisp shockwave rim
            po.rect(
                    new Vector3(c0 * 0.88f, 0.07f, s0 * 0.88f),
                    new Vector3(c0 * 1.00f, 0.05f, s0 * 1.00f),
                    new Vector3(c1 * 1.00f, 0.05f, s1 * 1.00f),
                    new Vector3(c1 * 0.88f, 0.07f, s1 * 0.88f),
                    Vector3.Y);
            // Softer trailing energy band
            pi.rect(
                    new Vector3(c0 * 0.62f, 0.04f, s0 * 0.62f),
                    new Vector3(c0 * 0.88f, 0.07f, s0 * 0.88f),
                    new Vector3(c1 * 0.88f, 0.07f, s1 * 0.88f),
                    new Vector3(c1 * 0.62f, 0.04f, s1 * 0.62f),
                    Vector3.Y);
        }
        return mb.end();
    }

    /** Multi-layered tapered ARPG blade crescent: hot white-gold leading edge + sweeping trail! */
    private Model buildSlashArcModel(float er, float eg, float eb, float tr, float tg, float tb) {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material hotEdge = pbrTransparent(1.0f, 0.95f, 0.82f, 0.92f, er, eg, eb);
        Material trail = pbrTransparent(tr, tg, tb, 0.56f, tr * 0.9f, tg * 0.8f, tb * 0.7f);
        MeshPartBuilder pe = mb.part("slash_edge", GL20.GL_TRIANGLES, ATTRS_PN, hotEdge);
        MeshPartBuilder pt = mb.part("slash_trail", GL20.GL_TRIANGLES, ATTRS_PN, trail);

        int segs = 22;
        float startRad = -1.42f;
        float endRad = 1.42f;
        for (int i = 0; i < segs; i++) {
            float t0 = i / (float) segs;
            float t1 = (i + 1) / (float) segs;
            float a0 = MathUtils.lerp(startRad, endRad, t0);
            float a1 = MathUtils.lerp(startRad, endRad, t1);
            // Taper smoothly to razor-sharp tips at both ends of the crescent!
            float w0 = MathUtils.sin(t0 * MathUtils.PI);
            float w1 = MathUtils.sin(t1 * MathUtils.PI);
            float rOut0 = 0.88f + 0.14f * w0;
            float rOut1 = 0.88f + 0.14f * w1;
            float rMid0 = rOut0 - 0.13f * w0;
            float rMid1 = rOut1 - 0.13f * w1;
            float rIn0 = rOut0 - 0.52f * w0;
            float rIn1 = rOut1 - 0.52f * w1;

            float y0 = 1.02f + (t0 - 0.5f) * 0.18f;
            float y1 = 1.02f + (t1 - 0.5f) * 0.18f;

            // Razor hot leading edge
            pe.rect(
                    new Vector3(MathUtils.sin(a0) * rMid0, y0, MathUtils.cos(a0) * rMid0),
                    new Vector3(MathUtils.sin(a0) * rOut0, y0 + 0.02f, MathUtils.cos(a0) * rOut0),
                    new Vector3(MathUtils.sin(a1) * rOut1, y1 + 0.02f, MathUtils.cos(a1) * rOut1),
                    new Vector3(MathUtils.sin(a1) * rMid1, y1, MathUtils.cos(a1) * rMid1),
                    Vector3.Y);
            // Sweeping translucent energy wake
            pt.rect(
                    new Vector3(MathUtils.sin(a0) * rIn0, y0 - 0.03f, MathUtils.cos(a0) * rIn0),
                    new Vector3(MathUtils.sin(a0) * rMid0, y0, MathUtils.cos(a0) * rMid0),
                    new Vector3(MathUtils.sin(a1) * rMid1, y1, MathUtils.cos(a1) * rMid1),
                    new Vector3(MathUtils.sin(a1) * rIn1, y1 - 0.03f, MathUtils.cos(a1) * rIn1),
                    Vector3.Y);
        }
        return mb.end();
    }

    private Model buildBloodDropModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material blood = pbrEmissive(0.46f, 0.03f, 0.03f, 0.16f, 0.01f, 0.01f, 0.22f);
        MeshPartBuilder p = mb.part("blood", GL20.GL_TRIANGLES, ATTRS_PN, blood);
        SphereShapeBuilder.build(p, 0.14f, 0.10f, 0.20f, 6, 5);
        return mb.end();
    }

    private Model buildVenomDropModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material venom = pbrEmissive(0.32f, 0.96f, 0.18f, 0.28f, 0.95f, 0.14f, 0.20f);
        MeshPartBuilder p = mb.part("venom_drop", GL20.GL_TRIANGLES, ATTRS_PN, venom);
        SphereShapeBuilder.build(p, 0.15f, 0.11f, 0.22f, 6, 5);
        return mb.end();
    }

    private Model buildCritSparkModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material spark = pbrEmissive(1.0f, 0.94f, 0.55f, 1.0f, 0.85f, 0.28f, 0.10f);
        MeshPartBuilder p = mb.part("spark", GL20.GL_TRIANGLES, ATTRS_PN, spark);
        BoxShapeBuilder.build(p, 0f, 0f, 0f, 0.06f, 0.06f, 0.34f);
        return mb.end();
    }

    private Model buildDebrisRockModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material slate = pbr(0.18f, 0.18f, 0.19f, 0.06f, 0.86f);
        MeshPartBuilder p = mb.part("debris", GL20.GL_TRIANGLES, ATTRS_PN, slate);
        ConeShapeBuilder.build(p, 0.24f, 0.28f, 0.20f, 5);
        return mb.end();
    }

    /** Jagged dark impact fissure & ember cracks decal left on the ground by Leap Slam / Boss Slam! */
    private Model buildCraterModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material scorch = pbrTransparent(0.05f, 0.04f, 0.04f, 0.78f, 0.02f, 0.01f, 0.01f);
        Material crack = pbrTransparent(1.0f, 0.34f, 0.08f, 0.72f, 0.95f, 0.28f, 0.05f);
        MeshPartBuilder ps = mb.part("crater_scorch", GL20.GL_TRIANGLES, ATTRS_PN, scorch);
        MeshPartBuilder pc = mb.part("crater_cracks", GL20.GL_TRIANGLES, ATTRS_PN, crack);

        int segs = 14;
        Vector3 center = new Vector3(0f, 0.032f, 0f);
        for (int i = 0; i < segs; i++) {
            float a0 = (i / (float) segs) * MathUtils.PI2;
            float a1 = ((i + 1) / (float) segs) * MathUtils.PI2;
            float r0 = (i % 2 == 0) ? 0.95f : 0.74f;
            float r1 = ((i + 1) % 2 == 0) ? 0.95f : 0.74f;
            ps.triangle(
                    center,
                    new Vector3(MathUtils.cos(a0) * r0, 0.032f, MathUtils.sin(a0) * r0),
                    new Vector3(MathUtils.cos(a1) * r1, 0.032f, MathUtils.sin(a1) * r1));
        }
        // 7 glowing radial fracture spikes
        for (int i = 0; i < 7; i++) {
            float ang = (i / 7f) * MathUtils.PI2 + 0.18f;
            float c = MathUtils.cos(ang), s = MathUtils.sin(ang);
            float px = -s * 0.06f, pz = c * 0.06f;
            pc.triangle(
                    new Vector3(px, 0.042f, pz),
                    new Vector3(-px, 0.042f, -pz),
                    new Vector3(c * 1.12f, 0.042f, s * 1.12f));
        }
        return mb.end();
    }

    /** Organic glowing toxic green acid puddle left by Scarab venom impacts & kills! */
    private Model buildAcidPuddleModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material acid = pbrTransparent(0.24f, 0.88f, 0.16f, 0.64f, 0.22f, 0.82f, 0.12f);
        MeshPartBuilder p = mb.part("acid_puddle", GL20.GL_TRIANGLES, ATTRS_PN, acid);
        int segs = 16;
        Vector3 center = new Vector3(0f, 0.036f, 0f);
        for (int i = 0; i < segs; i++) {
            float a0 = (i / (float) segs) * MathUtils.PI2;
            float a1 = ((i + 1) / (float) segs) * MathUtils.PI2;
            float r0 = 0.82f + 0.18f * MathUtils.sin(i * 2.3f);
            float r1 = 0.82f + 0.18f * MathUtils.sin((i + 1) * 2.3f);
            p.triangle(
                    center,
                    new Vector3(MathUtils.cos(a0) * r0, 0.036f, MathUtils.sin(a0) * r0),
                    new Vector3(MathUtils.cos(a1) * r1, 0.036f, MathUtils.sin(a1) * r1));
        }
        return mb.end();
    }

    private Model buildLootBeamModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material m = pbrTransparent(1f, 0.85f, 0.35f, 0.32f, 1f, 0.85f, 0.35f);
        MeshPartBuilder p = mb.part("beam", GL20.GL_TRIANGLES, ATTRS_PN, m);
        p.setVertexTransform(new Matrix4().translate(0f, 2.2f, 0f));
        CylinderShapeBuilder.build(p, 0.18f, 4.4f, 0.18f, 8);
        return mb.end();
    }

    // ==================== 5-BIOME PBR TERRAIN TEXTURES & 3D ARCHITECTURE ====================

    private Texture trackTex(Texture t) {
        t.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        externalTextures.add(t);
        return t;
    }

    private Texture createTownCobbleTexture() {
        int s = 256;
        com.badlogic.gdx.graphics.Pixmap pm = new com.badlogic.gdx.graphics.Pixmap(s, s, com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888);
        // Dark wet weathered Lioneye's Watch coastal flagstones (great contrast for blue moonlight + warm firelight!)
        pm.setColor(0.14f, 0.15f, 0.17f, 1f);
        pm.fill();
        int rows = 8, cols = 6;
        int rh = s / rows, cw = s / cols;
        for (int r = 0; r < rows; r++) {
            int off = (r % 2 == 0) ? 0 : cw / 2;
            for (int c = -1; c <= cols; c++) {
                float shade = 0.28f + ((r * 31 + c * 17) & 15) * 0.012f;
                pm.setColor(shade * 0.96f, shade * 0.98f, shade * 1.05f, 1f);
                pm.fillRectangle(c * cw + off + 2, r * rh + 2, cw - 4, rh - 4);
                pm.setColor(shade * 1.15f, shade * 1.14f, shade * 1.18f, 0.48f);
                pm.drawRectangle(c * cw + off + 3, r * rh + 3, cw - 6, rh - 6);
            }
        }
        Texture t = new Texture(pm);
        pm.dispose();
        return trackTex(t);
    }

    private Texture createCoastMossTexture() {
        int s = 256;
        com.badlogic.gdx.graphics.Pixmap pm = new com.badlogic.gdx.graphics.Pixmap(s, s, com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888);
        pm.setColor(0.18f, 0.22f, 0.19f, 1f);
        pm.fill();
        for (int i = 0; i < 420; i++) {
            int x = (i * 73) % s;
            int y = (i * 131) % s;
            int w = 8 + (i % 18);
            int h = 6 + ((i * 3) % 14);
            if (i % 3 == 0) pm.setColor(0.16f, 0.28f, 0.17f, 0.65f);
            else if (i % 3 == 1) pm.setColor(0.24f, 0.25f, 0.27f, 0.70f);
            else pm.setColor(0.13f, 0.17f, 0.15f, 0.55f);
            pm.fillCircle(x, y, Math.min(w, h) / 2);
        }
        Texture t = new Texture(pm);
        pm.dispose();
        return trackTex(t);
    }

    private Texture createCavernBasaltTexture() {
        int s = 256;
        com.badlogic.gdx.graphics.Pixmap pm = new com.badlogic.gdx.graphics.Pixmap(s, s, com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888);
        pm.setColor(0.11f, 0.10f, 0.14f, 1f);
        pm.fill();
        for (int r = 0; r < 6; r++) {
            for (int c = 0; c < 6; c++) {
                float v = 0.16f + ((r * 19 + c * 29) & 7) * 0.014f;
                pm.setColor(v, v * 0.94f, v * 1.12f, 1f);
                pm.fillRectangle(c * 42 + 3, r * 42 + 3, 36, 36);
            }
        }
        // Subtle glowing subterranean ember & arcane veins
        pm.setColor(0.75f, 0.26f, 0.12f, 0.50f);
        pm.drawLine(0, 84, 256, 86);
        pm.setColor(0.24f, 0.66f, 0.92f, 0.42f);
        pm.drawLine(126, 0, 128, 256);
        Texture t = new Texture(pm);
        pm.dispose();
        return trackTex(t);
    }

    private Texture createCathedralMarbleTexture() {
        int s = 256;
        com.badlogic.gdx.graphics.Pixmap pm = new com.badlogic.gdx.graphics.Pixmap(s, s, com.badlogic.gdx.graphics.Pixmap.Format.RGBA8888);
        int cell = 64;
        for (int r = 0; r < 4; r++) {
            for (int c = 0; c < 4; c++) {
                boolean dark = (r + c) % 2 == 0;
                if (dark) pm.setColor(0.15f, 0.13f, 0.17f, 1f);
                else pm.setColor(0.38f, 0.34f, 0.32f, 1f);
                pm.fillRectangle(c * cell, r * cell, cell, cell);
                pm.setColor(0.68f, 0.56f, 0.28f, 0.35f);
                pm.drawRectangle(c * cell + 1, r * cell + 1, cell - 2, cell - 2);
            }
        }
        Texture t = new Texture(pm);
        pm.dispose();
        return trackTex(t);
    }

    private Model buildFlatBiomeTerrain(Texture tileTex, Color tint, float roughness, TwilightStrandMap map) {
        Material mat = new Material(
                PBRTextureAttribute.createBaseColorTexture(tileTex),
                PBRColorAttribute.createBaseColorFactor(tint),
                PBRFloatAttribute.createMetallic(0.06f),
                PBRFloatAttribute.createRoughness(roughness)
        );
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        float minX = -10f;
        float maxX = TwilightStrandMap.WORLD_WIDTH * WORLD_SCALE + 14f;
        float minZ = -TwilightStrandMap.WORLD_HEIGHT * WORLD_SCALE - 14f;
        float maxZ = 14f;
        int segX = 48, segZ = 18;
        float dx = (maxX - minX) / segX;
        float dz = (maxZ - minZ) / segZ;
        MeshPartBuilder p = mb.part("biome_ground", GL20.GL_TRIANGLES, ATTRS_PNT, mat);
        float uvScale = 0.24f;
        for (int ix = 0; ix < segX; ix++) {
            for (int iz = 0; iz < segZ; iz++) {
                float x0 = minX + ix * dx, x1 = x0 + dx;
                float z0 = minZ + iz * dz, z1 = z0 + dz;
                p.rect(
                        new MeshPartBuilder.VertexInfo().setPos(x0, 0f, z1).setNor(0, 1, 0).setUV(x0 * uvScale, z1 * uvScale),
                        new MeshPartBuilder.VertexInfo().setPos(x1, 0f, z1).setNor(0, 1, 0).setUV(x1 * uvScale, z1 * uvScale),
                        new MeshPartBuilder.VertexInfo().setPos(x1, 0f, z0).setNor(0, 1, 0).setUV(x1 * uvScale, z0 * uvScale),
                        new MeshPartBuilder.VertexInfo().setPos(x0, 0f, z0).setNor(0, 1, 0).setUV(x0 * uvScale, z0 * uvScale)
                );
            }
        }
        return mb.end();
    }

    private Model buildTerrainModelWithTex(Texture tileTex, Color tint, float roughness, TwilightStrandMap map) {
        Material mat = new Material(
                PBRTextureAttribute.createBaseColorTexture(tileTex),
                PBRColorAttribute.createBaseColorFactor(tint),
                PBRFloatAttribute.createMetallic(0.05f),
                PBRFloatAttribute.createRoughness(roughness)
        );
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        int segX = 64, segZ = 20;
        float minX = -4f, maxX = TwilightStrandMap.WORLD_WIDTH * WORLD_SCALE + 8f;
        float minZ = -TwilightStrandMap.WORLD_HEIGHT * WORLD_SCALE - 10f, maxZ = 10f;
        float dx = (maxX - minX) / segX, dz = (maxZ - minZ) / segZ;
        MeshPartBuilder p = mb.part("coast_ground", GL20.GL_TRIANGLES, ATTRS_PNT, mat);
        float uvScale = 0.22f;
        for (int ix = 0; ix < segX; ix++) {
            for (int iz = 0; iz < segZ; iz++) {
                float x0 = minX + ix * dx, x1 = x0 + dx;
                float z0 = minZ + iz * dz, z1 = z0 + dz;
                float y00 = terrainElevation(x0, z0, map), y10 = terrainElevation(x1, z0, map);
                float y01 = terrainElevation(x0, z1, map), y11 = terrainElevation(x1, z1, map);
                p.rect(
                        new MeshPartBuilder.VertexInfo().setPos(x0, y01, z1).setNor(0, 1, 0).setUV(x0 * uvScale, z1 * uvScale),
                        new MeshPartBuilder.VertexInfo().setPos(x1, y11, z1).setNor(0, 1, 0).setUV(x1 * uvScale, z1 * uvScale),
                        new MeshPartBuilder.VertexInfo().setPos(x1, y10, z0).setNor(0, 1, 0).setUV(x1 * uvScale, z0 * uvScale),
                        new MeshPartBuilder.VertexInfo().setPos(x0, y00, z0).setNor(0, 1, 0).setUV(x0 * uvScale, z0 * uvScale)
                );
            }
        }
        return mb.end();
    }

    private Model buildTownHouseModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material stone = pbr(0.32f, 0.29f, 0.26f, 0.05f, 0.88f);
        Material timber = pbr(0.24f, 0.15f, 0.09f, 0.04f, 0.84f);
        Material roof = pbr(0.18f, 0.12f, 0.11f, 0.06f, 0.80f);
        Material windowGlow = pbrEmissive(1.0f, 0.72f, 0.26f, 0.95f, 0.58f, 0.14f, 0.20f);

        MeshPartBuilder w = mb.part("th_wall", GL20.GL_TRIANGLES, ATTRS_PN, stone);
        BoxShapeBuilder.build(w, 0f, 1.8f, 0f, 5.4f, 3.6f, 3.8f);
        MeshPartBuilder t = mb.part("th_timber", GL20.GL_TRIANGLES, ATTRS_PN, timber);
        BoxShapeBuilder.build(t, -2.72f, 1.8f, 1.92f, 0.28f, 3.7f, 0.28f);
        BoxShapeBuilder.build(t, 2.72f, 1.8f, 1.92f, 0.28f, 3.7f, 0.28f);
        BoxShapeBuilder.build(t, 0f, 3.5f, 1.92f, 5.6f, 0.28f, 0.26f);
        BoxShapeBuilder.build(t, 0f, 1.15f, 1.94f, 1.25f, 2.3f, 0.16f); // Door
        MeshPartBuilder win = mb.part("th_win", GL20.GL_TRIANGLES, ATTRS_PN, windowGlow);
        BoxShapeBuilder.build(win, -1.55f, 2.15f, 1.94f, 0.92f, 0.92f, 0.12f);
        BoxShapeBuilder.build(win, 1.55f, 2.15f, 1.94f, 0.92f, 0.92f, 0.12f);
        MeshPartBuilder r = mb.part("th_roof", GL20.GL_TRIANGLES, ATTRS_PN, roof);
        r.setVertexTransform(new Matrix4().translate(0f, 4.7f, 0f).rotate(Vector3.Y, 45f));
        ConeShapeBuilder.build(r, 8.2f, 2.4f, 6.2f, 4);
        return mb.end();
    }

    private Model buildTownCampfireModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material stone = pbr(0.28f, 0.27f, 0.26f, 0.05f, 0.90f);
        Material logM = pbr(0.22f, 0.13f, 0.08f, 0.04f, 0.88f);
        Material fire = pbrEmissive(1.0f, 0.56f, 0.12f, 1.0f, 0.48f, 0.08f, 0.18f);
        MeshPartBuilder st = mb.part("cf_stones", GL20.GL_TRIANGLES, ATTRS_PN, stone);
        for (int i = 0; i < 10; i++) {
            float a = (i / 10f) * MathUtils.PI2;
            st.setVertexTransform(new Matrix4().translate(MathUtils.cos(a) * 0.95f, 0.16f, MathUtils.sin(a) * 0.95f));
            SphereShapeBuilder.build(st, 0.42f, 0.30f, 0.42f, 7, 6);
        }
        MeshPartBuilder lg = mb.part("cf_logs", GL20.GL_TRIANGLES, ATTRS_PN, logM);
        lg.setVertexTransform(new Matrix4().translate(0f, 0.22f, 0f).rotate(Vector3.Z, 78f));
        CylinderShapeBuilder.build(lg, 0.18f, 1.35f, 0.18f, 7);
        lg.setVertexTransform(new Matrix4().translate(0f, 0.24f, 0f).rotate(Vector3.Y, 65f).rotate(Vector3.Z, 78f));
        CylinderShapeBuilder.build(lg, 0.18f, 1.35f, 0.18f, 7);
        MeshPartBuilder fl = mb.part("cf_fire", GL20.GL_TRIANGLES, ATTRS_PN, fire);
        fl.setVertexTransform(new Matrix4().translate(0f, 0.72f, 0f));
        ConeShapeBuilder.build(fl, 0.95f, 1.25f, 0.95f, 8);
        return mb.end();
    }

    private Model buildTownForgeModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material stone = pbr(0.24f, 0.22f, 0.22f, 0.08f, 0.88f);
        Material iron = pbr(0.18f, 0.19f, 0.22f, 0.82f, 0.44f);
        Material coal = pbrEmissive(1.0f, 0.32f, 0.06f, 1.0f, 0.28f, 0.04f, 0.22f);
        MeshPartBuilder s = mb.part("fg_stone", GL20.GL_TRIANGLES, ATTRS_PN, stone);
        BoxShapeBuilder.build(s, 0f, 0.75f, 0f, 2.2f, 1.5f, 1.5f);
        BoxShapeBuilder.build(s, -0.4f, 2.2f, -0.45f, 1.1f, 2.2f, 0.7f); // Chimney
        MeshPartBuilder c = mb.part("fg_coal", GL20.GL_TRIANGLES, ATTRS_PN, coal);
        BoxShapeBuilder.build(c, 0.2f, 1.54f, 0.05f, 1.25f, 0.22f, 0.85f);
        MeshPartBuilder a = mb.part("fg_anvil", GL20.GL_TRIANGLES, ATTRS_PN, iron);
        BoxShapeBuilder.build(a, 1.75f, 0.42f, 0.55f, 0.56f, 0.84f, 0.46f);
        BoxShapeBuilder.build(a, 1.75f, 0.92f, 0.55f, 0.95f, 0.26f, 0.44f);
        return mb.end();
    }

    private Model buildTownArcaneStandModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material wood = pbr(0.26f, 0.16f, 0.10f, 0.05f, 0.82f);
        Material cloth = pbr(0.34f, 0.12f, 0.48f, 0.08f, 0.78f);
        Material orb = pbrEmissive(0.42f, 0.82f, 1.0f, 0.36f, 0.76f, 1.0f, 0.14f);
        MeshPartBuilder w = mb.part("as_wood", GL20.GL_TRIANGLES, ATTRS_PN, wood);
        BoxShapeBuilder.build(w, 0f, 0.55f, 0f, 2.1f, 1.1f, 1.0f);
        MeshPartBuilder cl = mb.part("as_cloth", GL20.GL_TRIANGLES, ATTRS_PN, cloth);
        BoxShapeBuilder.build(cl, 0f, 1.12f, 0f, 2.18f, 0.08f, 1.08f);
        MeshPartBuilder ob = mb.part("as_orb", GL20.GL_TRIANGLES, ATTRS_PN, orb);
        ob.setVertexTransform(new Matrix4().translate(0f, 1.48f, 0f));
        SphereShapeBuilder.build(ob, 0.52f, 0.52f, 0.52f, 12, 10);
        return mb.end();
    }

    private Model buildTownLecternModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material stone = pbr(0.30f, 0.29f, 0.32f, 0.08f, 0.82f);
        Material tome = pbrEmissive(0.95f, 0.76f, 0.28f, 0.78f, 0.56f, 0.16f, 0.25f);
        MeshPartBuilder s = mb.part("lc_stone", GL20.GL_TRIANGLES, ATTRS_PN, stone);
        BoxShapeBuilder.build(s, 0f, 0.15f, 0f, 1.1f, 0.30f, 1.1f);
        BoxShapeBuilder.build(s, 0f, 0.75f, 0f, 0.55f, 1.0f, 0.55f);
        BoxShapeBuilder.build(s, 0f, 1.30f, 0f, 0.95f, 0.18f, 0.72f);
        MeshPartBuilder t = mb.part("lc_tome", GL20.GL_TRIANGLES, ATTRS_PN, tome);
        BoxShapeBuilder.build(t, 0f, 1.46f, 0f, 0.68f, 0.14f, 0.48f);
        return mb.end();
    }

    private Model buildTownPalisadeModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material wood = pbr(0.24f, 0.16f, 0.10f, 0.04f, 0.88f);
        MeshPartBuilder w = mb.part("pal_wood", GL20.GL_TRIANGLES, ATTRS_PN, wood);
        for (int i = -3; i <= 3; i++) {
            float x = i * 0.52f;
            w.setVertexTransform(new Matrix4().translate(x, 1.35f, 0f));
            CylinderShapeBuilder.build(w, 0.42f, 2.7f, 0.42f, 7);
            w.setVertexTransform(new Matrix4().translate(x, 2.95f, 0f));
            ConeShapeBuilder.build(w, 0.44f, 0.55f, 0.44f, 7);
        }
        w.setVertexTransform(new Matrix4());
        BoxShapeBuilder.build(w, 0f, 1.0f, 0.22f, 3.8f, 0.24f, 0.16f);
        BoxShapeBuilder.build(w, 0f, 2.0f, 0.22f, 3.8f, 0.24f, 0.16f);
        return mb.end();
    }

    private Model buildCrystalClusterModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material crys = pbrEmissive(0.28f, 0.82f, 1.0f, 0.24f, 0.74f, 0.98f, 0.15f);
        Material baseRock = pbr(0.14f, 0.12f, 0.18f, 0.08f, 0.86f);
        MeshPartBuilder r = mb.part("cr_rock", GL20.GL_TRIANGLES, ATTRS_PN, baseRock);
        r.setVertexTransform(new Matrix4().translate(0f, 0.45f, 0f));
        ConeShapeBuilder.build(r, 2.1f, 0.95f, 2.0f, 7);
        MeshPartBuilder c = mb.part("cr_crys", GL20.GL_TRIANGLES, ATTRS_PN, crys);
        c.setVertexTransform(new Matrix4().translate(0f, 1.55f, 0f));
        ConeShapeBuilder.build(c, 0.65f, 2.6f, 0.65f, 6);
        c.setVertexTransform(new Matrix4().translate(0.55f, 1.15f, 0.30f).rotate(Vector3.Z, -22f));
        ConeShapeBuilder.build(c, 0.48f, 1.9f, 0.48f, 6);
        c.setVertexTransform(new Matrix4().translate(-0.50f, 1.05f, -0.25f).rotate(Vector3.Z, 26f));
        ConeShapeBuilder.build(c, 0.44f, 1.7f, 0.44f, 6);
        return mb.end();
    }

    private Model buildCathedralColumnModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material marble = pbr(0.32f, 0.30f, 0.34f, 0.10f, 0.55f);
        Material gold = pbrEmissive(0.84f, 0.68f, 0.26f, 0.16f, 0.12f, 0.03f, 0.32f);
        Material banner = pbr(0.56f, 0.06f, 0.08f, 0.06f, 0.82f);
        MeshPartBuilder m = mb.part("cc_marble", GL20.GL_TRIANGLES, ATTRS_PN, marble);
        BoxShapeBuilder.build(m, 0f, 0.35f, 0f, 1.65f, 0.70f, 1.65f);
        m.setVertexTransform(new Matrix4().translate(0f, 3.2f, 0f));
        CylinderShapeBuilder.build(m, 1.15f, 5.2f, 1.15f, 10);
        m.setVertexTransform(new Matrix4());
        BoxShapeBuilder.build(m, 0f, 5.8f, 0f, 1.75f, 0.55f, 1.75f);
        MeshPartBuilder g = mb.part("cc_gold", GL20.GL_TRIANGLES, ATTRS_PN, gold);
        BoxShapeBuilder.build(g, 0f, 0.76f, 0f, 1.45f, 0.18f, 1.45f);
        BoxShapeBuilder.build(g, 0f, 5.45f, 0f, 1.50f, 0.20f, 1.50f);
        MeshPartBuilder b = mb.part("cc_banner", GL20.GL_TRIANGLES, ATTRS_PN, banner);
        BoxShapeBuilder.build(b, 0f, 3.2f, 0.65f, 0.65f, 2.8f, 0.08f);
        return mb.end();
    }

    private Model buildCathedralCarpetModel() {
        ModelBuilder mb = new ModelBuilder();
        mb.begin();
        Material red = pbr(0.52f, 0.05f, 0.07f, 0.06f, 0.86f);
        Material gold = pbr(0.82f, 0.66f, 0.24f, 0.55f, 0.42f);
        MeshPartBuilder r = mb.part("cp_red", GL20.GL_TRIANGLES, ATTRS_PN, red);
        BoxShapeBuilder.build(r, 0f, 0.025f, 0f, 92f, 0.04f, 4.2f);
        MeshPartBuilder g = mb.part("cp_gold", GL20.GL_TRIANGLES, ATTRS_PN, gold);
        BoxShapeBuilder.build(g, 0f, 0.030f, 2.02f, 92f, 0.04f, 0.22f);
        BoxShapeBuilder.build(g, 0f, 0.030f, -2.02f, 92f, 0.04f, 0.22f);
        return mb.end();
    }

    private Model track(Model m) {
        proceduralModels.add(m);
        return m;
    }

    @Override
    public void dispose() {
        for (Model m : proceduralModels) {
            m.dispose();
        }
        proceduralModels.clear();
        for (SceneAsset a : loadedAssets) {
            a.dispose();
        }
        loadedAssets.clear();
        for (Texture t : externalTextures) {
            t.dispose();
        }
        externalTextures.clear();
    }
}
