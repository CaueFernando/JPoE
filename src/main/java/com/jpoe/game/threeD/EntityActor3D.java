package com.jpoe.game.threeD;

import com.badlogic.gdx.graphics.g3d.model.Animation;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Quaternion;
import com.badlogic.gdx.math.Vector3;
import com.jpoe.domain.SkillType;
import lombok.Getter;
import net.mgsx.gltf.scene3d.scene.Scene;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Drives a 3D character or monster Scene:
 * - If backed by an external .glb (e.g. Mixamo / UniRig / Blender), smoothly plays matching skeletal clips.
 * - If backed by our articulated procedural PBR rig, animates limbs, weapon swings, leap tuck, and Hillock's Phase 2 sword pull!
 */
@Getter
public class EntityActor3D {

    private final Scene scene;
    private final ModelRegistry3D.ModelEntry entry;

    private float currentYawDeg = 90f; // 90 deg faces +X (East along beach)
    private String activeClip = "";
    private float actionHoldTimer = 0f;

    // Cached procedural limb nodes (null if external .glb)
    private final Node torso;
    private final Node leftArm;
    private final Node rightArm;
    private final Node leftLeg;
    private final Node rightLeg;
    private final Node chestSword;
    private final Node handSword;

    // Auto-detected external glTF animation IDs & right-hand socket bone
    private String idleAnimId;
    private final List<String> idleVariants = new ArrayList<>();
    private String walkAnimId;
    private String runAnimId;
    private String attackAnimId;
    private final List<String> attackVariants = new ArrayList<>();
    private String cleaveAnimId;
    private String slamAnimId;
    private String leapAnimId;
    private String deathAnimId;
    private boolean playedDeath;
    private Node rightHandBone;
    private Node leftHandBone;
    private Node leftForeArmBone;

    private final Matrix4 tmpHandWorld = new Matrix4();
    private final Vector3 tmpHandPos = new Vector3();
    private final Quaternion tmpHandRot = new Quaternion();

    public EntityActor3D(ModelRegistry3D.ModelEntry entry) {
        this.entry = entry;
        this.scene = entry.createScene();

        this.torso = scene.modelInstance.getNode("torso", true);
        this.leftArm = scene.modelInstance.getNode("leftArm", true);
        this.rightArm = scene.modelInstance.getNode("rightArm", true);
        this.leftLeg = scene.modelInstance.getNode("leftLeg", true);
        this.rightLeg = scene.modelInstance.getNode("rightLeg", true);
        this.chestSword = scene.modelInstance.getNode("chestSword", true);
        this.handSword = scene.modelInstance.getNode("handSword", true);

        if (entry.externalGltf()) {
            detectGltfClips();
            this.rightHandBone = findHandBone(scene.modelInstance.nodes, "righthand");
            this.leftHandBone = findHandBone(scene.modelInstance.nodes, "lefthand");
            this.leftForeArmBone = findHandBone(scene.modelInstance.nodes, "leftforearm");
        } else {
            this.rightHandBone = this.rightArm;
            this.leftHandBone = this.leftArm;
            this.leftForeArmBone = this.leftArm;
        }
    }

    private Node findHandBone(Iterable<Node> nodes, String keyword) {
        for (Node n : nodes) {
            if (n.id != null) {
                String lower = n.id.toLowerCase();
                if (lower.contains(keyword) && !lower.contains("thumb") && !lower.contains("index")
                        && !lower.contains("middle") && !lower.contains("ring") && !lower.contains("pinky")) {
                    return n;
                }
            }
            Node child = findHandBone(n.getChildren(), keyword);
            if (child != null) return child;
        }
        return null;
    }

    public boolean hasRightHandBone() {
        return rightHandBone != null || entry.externalGltf();
    }

    public boolean hasLeftHandBone() {
        return leftHandBone != null || entry.externalGltf();
    }

    /**
     * Attaches a 3D weapon Scene directly to this character's right-hand bone
     * (or stylized procedural right-hand position if the .glb is an unrigged mesh!).
     */
    public void attachWeaponToRightHand(Scene weaponScene, ModelRegistry3D.ModelEntry weaponEntry) {
        if (weaponScene == null) return;
        float sc = weaponEntry != null ? weaponEntry.normScale() : 1f;
        if (rightHandBone == null) {
            weaponScene.modelInstance.transform.set(scene.modelInstance.transform)
                    .scale(1f / entry.normScale(), 1f / entry.normScale(), 1f / entry.normScale())
                    .translate(-0.44f, 1.02f, 0.28f)
                    .rotate(Vector3.X, 42f)
                    .rotate(Vector3.Z, -18f)
                    .scale(sc, sc, sc);
            return;
        }
        tmpHandWorld.set(scene.modelInstance.transform).mul(rightHandBone.globalTransform);
        tmpHandWorld.getTranslation(tmpHandPos);
        tmpHandWorld.getRotation(tmpHandRot, true);

        boolean isMacumbeira = "macumbeira".equals(entry.key());
        boolean isSecreto = "secreto".equals(entry.key());
        if (isMacumbeira) {
            // In Macumbeira's Magic animations her right wrist rolls inward so bone +X points across her face,
            // while bone +Y points cleanly outward (-X), up (+Y), and forward (+Z) — ideal for Wands/Staves/Blades!
            weaponScene.modelInstance.transform.idt()
                    .translate(tmpHandPos)
                    .rotate(tmpHandRot)
                    .translate(0.0f, 0.08f, 0.02f)
                    .rotate(Vector3.X, 16f)
                    .scale(sc, sc, sc);
        } else if (isSecreto) {
            // In Secreto's Sword & Shield rig, RightHand +X points up toward the hood while +Y/+Z point forward-outward.
            // Orient weapon shaft (+Y) cleanly forward & slightly outward along the attack line, with blade facing outward-down!
            weaponScene.modelInstance.transform.idt()
                    .translate(tmpHandPos)
                    .rotate(tmpHandRot)
                    .translate(0.01f, 0.07f, 0.02f)
                    .rotate(Vector3.Z, -20f)
                    .rotate(Vector3.X, 24f)
                    .rotate(Vector3.Y, 165f)
                    .scale(sc, sc, sc);
        } else {
            weaponScene.modelInstance.transform.idt()
                    .translate(tmpHandPos)
                    .rotate(tmpHandRot)
                    .translate(0.02f, 0.09f, 0.02f) // center grip inside closed palm along finger axis (+Y)
                    .rotate(Vector3.Z, -90f)        // point weapon shaft (+Y) forward out of thumb (+X)
                    .rotate(Vector3.Y, -90f)        // align axe/cleaver cutting edge (+Z) along strike plane
                    .scale(sc, sc, sc);
        }
    }

    /**
     * Attaches a 3D off-hand weapon Scene directly to this character's left-hand bone (Dual Wield!),
     * mirrored cleanly so the blade projects forward out of the left thumb.
     */
    public void attachWeaponToLeftHand(Scene weaponScene, ModelRegistry3D.ModelEntry weaponEntry) {
        if (weaponScene == null) return;
        float sc = weaponEntry != null ? weaponEntry.normScale() : 1f;
        if (leftHandBone == null) {
            weaponScene.modelInstance.transform.set(scene.modelInstance.transform)
                    .scale(1f / entry.normScale(), 1f / entry.normScale(), 1f / entry.normScale())
                    .translate(0.44f, 1.02f, 0.28f)
                    .rotate(Vector3.X, 42f)
                    .rotate(Vector3.Z, 18f)
                    .scale(sc, sc, sc);
            return;
        }
        tmpHandWorld.set(scene.modelInstance.transform).mul(leftHandBone.globalTransform);
        tmpHandWorld.getTranslation(tmpHandPos);
        tmpHandWorld.getRotation(tmpHandRot, true);

        weaponScene.modelInstance.transform.idt()
                .translate(tmpHandPos)
                .rotate(tmpHandRot)
                .translate(-0.02f, 0.09f, 0.02f) // center grip inside closed left palm
                .rotate(Vector3.Z, 90f)          // point weapon shaft (+Y) forward out of left thumb (-X)
                .rotate(Vector3.Y, 90f)          // align cutting edge along left strike plane
                .scale(sc, sc, sc);
    }

    /**
     * Straps a 3D Shield Scene cleanly & vertically to the outer side of the character's left forearm!
     * In Mixamo's LeftForeArm bone space, +Y runs along the arm toward the wrist, +X points downward,
     * and +Z points outward away from the torso — matching weapon_shield.glb's XY disc & +Z front boss!
     */
    public void attachShieldToLeftHand(Scene shieldScene, ModelRegistry3D.ModelEntry shieldEntry) {
        if (shieldScene == null) return;
        float sc = shieldEntry != null ? shieldEntry.normScale() : 0.72f;
        Node anchor = leftForeArmBone != null ? leftForeArmBone : leftHandBone;
        if (anchor == null) {
            shieldScene.modelInstance.transform.set(scene.modelInstance.transform)
                    .scale(1f / entry.normScale(), 1f / entry.normScale(), 1f / entry.normScale())
                    .translate(0.46f, 1.05f, 0.20f)
                    .rotate(Vector3.Y, 65f)
                    .scale(sc, sc, sc);
            return;
        }
        tmpHandWorld.set(scene.modelInstance.transform).mul(anchor.globalTransform);
        tmpHandWorld.getTranslation(tmpHandPos);
        tmpHandWorld.getRotation(tmpHandRot, true);

        float alongArm = (anchor == leftForeArmBone) ? 0.18f : 0.04f;
        // In Mixamo's LeftForeArm bone space across Pedreiro, Secreto & Macumbeira, -Z points OUTWARD away from the torso!
        // Keep snug (-0.11m) against the forearm bracer and rotate 180° Y so weapon_shield.glb's +Z front boss faces OUTWARD!
        shieldScene.modelInstance.transform.idt()
                .translate(tmpHandPos)
                .rotate(tmpHandRot)
                .translate(0.0f, alongArm, -0.11f)
                .rotate(Vector3.Y, 180f)
                .rotate(Vector3.X, 10f)
                .scale(sc, sc, sc);
    }

    private void detectGltfClips() {
        for (Animation anim : scene.modelInstance.animations) {
            String lower = anim.id.toLowerCase();
            if (lower.contains("idle") || lower.contains("stand") && !lower.contains("standup")) {
                idleVariants.add(anim.id);
                if (idleAnimId == null) idleAnimId = anim.id;
            } else if (walkAnimId == null && lower.contains("walk")) {
                walkAnimId = anim.id;
            } else if (runAnimId == null && (lower.contains("run") || lower.contains("sprint"))) {
                runAnimId = anim.id;
            } else if (cleaveAnimId == null && (lower.contains("cleave") || lower.contains("360") || lower.contains("spin"))) {
                cleaveAnimId = anim.id;
            } else if (slamAnimId == null && lower.contains("slam")) {
                slamAnimId = anim.id;
            } else if (lower.contains("attack") || lower.contains("slash") || lower.contains("swipe") || lower.contains("swing")) {
                attackVariants.add(anim.id);
                if (attackAnimId == null) attackAnimId = anim.id;
            } else if (leapAnimId == null && (lower.contains("jump") || lower.contains("leap"))) {
                leapAnimId = anim.id;
            } else if (deathAnimId == null && (lower.contains("death") || lower.contains("dying") || lower.contains("die"))) {
                deathAnimId = anim.id;
            }
        }
        // For Secreto, Attack2 is the fast grounded horizontal slash while Attack is a big leaping lunge;
        // prefer Attack2 for regular attacks and reserve Attack for Leap Slam if present!
        if ("secreto".equals(entry.key())) {
            for (String v : attackVariants) {
                if (v.equalsIgnoreCase("Attack2")) {
                    attackAnimId = v;
                    break;
                }
            }
        }
        if (walkAnimId == null) walkAnimId = runAnimId;
        if (runAnimId == null) runAnimId = walkAnimId;
        if (!idleVariants.isEmpty()) {
            // Pick a random idle variant per spawned instance so packs don't sway identically!
            idleAnimId = idleVariants.get(ThreadLocalRandom.current().nextInt(idleVariants.size()));
        } else if (scene.modelInstance.animations.size > 0) {
            idleAnimId = scene.modelInstance.animations.first().id;
        }
    }

    public void triggerMeleeEnemyAttack() {
        if (!entry.externalGltf() || scene.animationController == null || attackVariants.isEmpty()) return;
        String clip = attackVariants.get(ThreadLocalRandom.current().nextInt(attackVariants.size()));
        float speed = 2.35f;
        float windowDur = 1.55f;
        activeClip = clip;
        actionHoldTimer = windowDur / speed;
        scene.animationController.animate(clip, 0.25f, windowDur, 1, speed, null, 0.08f);
    }

    /** Plays a full non-trimmed ranged/monster Attack clip (e.g., our 6-legged Scarab rear-up & venom spit!). */
    public void triggerRangedEnemyAttack() {
        if (!entry.externalGltf() || scene.animationController == null || attackAnimId == null) return;
        Animation anim = scene.modelInstance.getAnimation(attackAnimId);
        float dur = (anim != null && anim.duration > 0.1f) ? anim.duration : 1.0f;
        float speed = 1.45f;
        activeClip = attackAnimId;
        actionHoldTimer = dur / speed;
        scene.animationController.animate(attackAnimId, 0f, dur, 1, speed, null, 0.07f);
    }

    public boolean hasDeathAnimation() {
        return entry.externalGltf() && deathAnimId != null;
    }

    public void triggerBossAttack() {
        if (!entry.externalGltf() || scene.animationController == null || attackAnimId == null) return;
        float speed = 2.15f;
        float windowDur = 1.65f;
        activeClip = attackAnimId;
        actionHoldTimer = windowDur / speed;
        scene.animationController.animate(attackAnimId, 0.40f, windowDur, 1, speed, null, 0.08f);
    }

    public void triggerBossSlam(float windupSeconds) {
        if (!entry.externalGltf() || scene.animationController == null) return;
        String clip = slamAnimId != null ? slamAnimId : leapAnimId;
        if (clip == null) return;
        // Scale Jump Attack so the leap + slam impact matches the telegraphed windup duration cleanly!
        float windowDur = 2.45f;
        float speed = Math.max(1.8f, 1.85f / Math.max(0.55f, windupSeconds));
        activeClip = clip;
        actionHoldTimer = windowDur / speed;
        scene.animationController.animate(clip, 0.18f, windowDur, 1, speed, null, 0.08f);
    }

    public void triggerDeathAnimation() {
        if (!entry.externalGltf() || scene.animationController == null || deathAnimId == null || playedDeath) return;
        playedDeath = true;
        activeClip = deathAnimId;
        actionHoldTimer = 999f;
        scene.animationController.animate(deathAnimId, 1, 1.35f, null, 0.12f);
    }

    /** Freezes this character in the final collapsed frame of its Death clip (ideal for the Dying Exile!). */
    public void poseAsFallenCorpse(float x2d, float y2d, float yawDeg) {
        float x3 = x2d * ModelRegistry3D.WORLD_SCALE;
        float z3 = -y2d * ModelRegistry3D.WORLD_SCALE;
        scene.modelInstance.transform.idt()
                .translate(x3, entry.normOffsetY(), z3)
                .rotate(Vector3.Y, yawDeg)
                .scale(entry.normScale(), entry.normScale(), entry.normScale())
                .translate(entry.normOffsetX() / entry.normScale(), 0f, entry.normOffsetZ() / entry.normScale());
        if (entry.externalGltf() && scene.animationController != null && deathAnimId != null) {
            Animation deathAnim = scene.modelInstance.getAnimation(deathAnimId);
            float endOffset = deathAnim != null ? Math.max(0f, deathAnim.duration - 0.05f) : 2.0f;
            scene.animationController.animate(deathAnimId, endOffset, 0.05f, 1, 0.01f, null, 0f);
            scene.animationController.update(0.05f);
            playedDeath = true;
        }
    }

    public void updateTransformAndPose(float x2d, float y2d, float height2d,
                                       float facingX, float facingY,
                                       boolean moving, float walkCycle,
                                       float attackAnimTimer, float attackAnimDuration,
                                       SkillType skillUsed, float attackSpeedMult,
                                       boolean leaping,
                                       int bossPhase, boolean windingUpSlam,
                                       boolean alive, float dt) {

        float x3 = x2d * ModelRegistry3D.WORLD_SCALE;
        float y3 = height2d * ModelRegistry3D.WORLD_SCALE;
        float z3 = -y2d * ModelRegistry3D.WORLD_SCALE;

        // Smooth 360-degree yaw rotation ONLY while alive (fallen corpses stay still!)
        if (alive && (Math.abs(facingX) > 0.01f || Math.abs(facingY) > 0.01f)) {
            float targetYaw = MathUtils.atan2(facingX, -facingY) * MathUtils.radiansToDegrees;
            float diff = normalizeDeg(targetYaw - currentYawDeg);
            currentYawDeg += diff * Math.min(1f, dt * 16f);
        }

        // Compose world transform with automatic normalization + procedural motion fallback for unrigged .glb meshes
        boolean unriggedStaticGltf = entry.externalGltf() && scene.modelInstance.animations.size == 0;
        float procBobY = 0f;
        float procPitchDeg = 0f;
        float procRollDeg = 0f;
        float procAttackYawDeg = 0f;
        if (alive && unriggedStaticGltf) {
            if (moving && !leaping) {
                procBobY = Math.abs(MathUtils.sin(walkCycle * 1.15f)) * 0.11f;
                procPitchDeg = 8.5f;
                procRollDeg = MathUtils.sin(walkCycle * 1.15f) * 4.5f;
            }
            if (attackAnimTimer > 0f && attackAnimDuration > 0.01f) {
                float p = 1f - (attackAnimTimer / attackAnimDuration);
                float strike = MathUtils.sin(p * MathUtils.PI);
                procPitchDeg += strike * 16f;
                procAttackYawDeg = (skillUsed == SkillType.CLEAVE ? 120f : 36f) * MathUtils.sin(p * MathUtils.PI * 2f);
            }
        }

        scene.modelInstance.transform.idt()
                .translate(x3, y3 + entry.normOffsetY() + procBobY, z3)
                .rotate(Vector3.Y, currentYawDeg + procAttackYawDeg);
        if (!alive && !hasDeathAnimation()) {
            scene.modelInstance.transform.rotate(Vector3.X, -86f);
        } else if (unriggedStaticGltf && (Math.abs(procPitchDeg) > 0.1f || Math.abs(procRollDeg) > 0.1f)) {
            scene.modelInstance.transform.rotate(Vector3.X, procPitchDeg).rotate(Vector3.Z, procRollDeg);
        }
        scene.modelInstance.transform
                .scale(entry.normScale(), entry.normScale(), entry.normScale())
                .translate(entry.normOffsetX() / entry.normScale(), 0f, entry.normOffsetZ() / entry.normScale());

        if (entry.externalGltf()) {
            if (!alive) {
                triggerDeathAnimation();
            } else {
                driveExternalGltfAnimation(moving, attackAnimTimer > 0f, skillUsed, attackSpeedMult, leaping, bossPhase, dt);
            }
        } else {
            driveProceduralLimbs(moving, walkCycle, attackAnimTimer, attackAnimDuration, skillUsed, leaping, bossPhase, windingUpSlam);
            scene.modelInstance.calculateTransforms();
        }
    }

    /**
     * Plays trimmed active windows of Mixamo clips (skipping slow dead windup/recovery frames)
     * scaled by player Attack Speed so animation duration and impact peak match combat feel!
     * Automatically clamps offset/duration against each character's real clip length so shorter clips
     * (like Secreto's 1.00s GroundSlam or 1.33s Attack2) never overshoot or snap!
     */
    public void triggerSkillAnimation(SkillType skill, float attackSpeedMult) {
        if (!entry.externalGltf() || scene.animationController == null) return;
        float ias = Math.max(0.75f, attackSpeedMult);
        boolean isPedreiro = "pedreiro".equals(entry.key()) || "marauder".equals(entry.key());

        if ((skill == SkillType.CLEAVE || skill == SkillType.SWEEP || skill == SkillType.REAVE || skill == SkillType.CYCLONE) && cleaveAnimId != null) {
            if (isPedreiro) {
                playClipWindow(cleaveAnimId, 0.25f, 1.32f, (skill == SkillType.CYCLONE ? 3.20f : 2.45f) * ias, 0.07f);
            } else {
                playClipWindow(cleaveAnimId, 0.12f, 1.50f, (skill == SkillType.CYCLONE ? 3.10f : 2.35f) * ias, 0.07f);
            }
        } else if ((skill == SkillType.GROUND_SLAM || skill == SkillType.BONESHATTER) && slamAnimId != null) {
            if (isPedreiro) {
                // Dedicated grounded overhead GroundSlam: raise weapon high (0.64s) -> SMASH into sand (0.91s) -> recover (1.58s)!
                playClipWindow(slamAnimId, 0.64f, 0.94f, 1.65f * ias, 0.06f);
            } else {
                playClipWindow(slamAnimId, 0.08f, 1.40f, 2.00f * ias, 0.06f);
            }
        } else if ((skill == SkillType.HEAVY_STRIKE || skill == SkillType.BASIC_ATTACK || skill == SkillType.GROUND_SLAM
                || skill == SkillType.DOUBLE_STRIKE || skill == SkillType.WILD_STRIKE
                || skill == SkillType.POISON_STRIKE || skill == SkillType.FLICKER_STRIKE
                || skill == SkillType.BONESHATTER || skill == SkillType.SWEEP || skill == SkillType.REAVE) && attackAnimId != null) {
            float extraSpd = (skill == SkillType.DOUBLE_STRIKE || skill == SkillType.FLICKER_STRIKE) ? 1.35f : 1.0f;
            if (isPedreiro) {
                playClipWindow(attackAnimId, 0.44f, 1.22f, 2.55f * extraSpd * ias, 0.07f);
            } else {
                playClipWindow(attackAnimId, 0.10f, 1.25f, 2.40f * extraSpd * ias, 0.07f);
            }
        } else if (skill.isSpell()) {
            // Area Nova spells use 2H area cast (cleaveAnimId) when available; projectile spells use 1H cast (attackAnimId)
            boolean isNova = (skill == SkillType.ICE_NOVA || skill == SkillType.SHOCK_NOVA);
            String castClip = (isNova && cleaveAnimId != null) ? cleaveAnimId : attackAnimId;
            if (castClip != null) {
                if (isPedreiro) {
                    playClipWindow(castClip, 0.55f, 0.85f, 3.40f * ias, 0.05f);
                } else {
                    playClipWindow(castClip, 0.15f, 1.40f, (isNova ? 2.60f : 3.10f) * ias, 0.05f);
                }
            }
        } else if (skill == SkillType.LEAP_SLAM && slamAnimId != null && isPedreiro) {
            // Airborne overhead smash! Starts high in mid-air (0.36s) and slams straight into the earth on landing (~0.91s)!
            playClipWindow(slamAnimId, 0.36f, 1.20f, 1.55f, 0.06f);
        } else if ((skill == SkillType.LEAP_SLAM || skill == SkillType.DASH || skill == SkillType.CHARGE) && leapAnimId != null) {
            float speed = (skill == SkillType.DASH || skill == SkillType.CHARGE) ? 4.20f : 3.10f;
            float windowDur = (skill == SkillType.DASH || skill == SkillType.CHARGE) ? 0.65f : 1.15f;
            playClipWindow(leapAnimId, 0.25f, windowDur, speed, 0.05f);
        }
    }

    private void playClipWindow(String clipId, float desiredOffset, float desiredWindow, float speed, float transition) {
        Animation anim = scene.modelInstance.getAnimation(clipId);
        float offset = desiredOffset;
        float window = desiredWindow;
        if (anim != null && anim.duration > 0.05f) {
            float total = anim.duration;
            offset = Math.min(desiredOffset, total * 0.35f);
            window = Math.min(desiredWindow, Math.max(0.20f, total - offset - 0.02f));
        }
        activeClip = clipId;
        actionHoldTimer = window / Math.max(0.1f, speed);
        scene.animationController.animate(clipId, offset, window, 1, speed, null, transition);
    }

    /** Exact time in seconds from triggerSkillAnimation() until the weapon reaches peak swing/slam velocity. */
    public float getHitImpactDelay(SkillType skill, float attackSpeedMult) {
        if (!entry.externalGltf()) {
            return 0.06f;
        }
        float ias = Math.max(0.75f, attackSpeedMult);
        return switch (skill) {
            case CLEAVE, SWEEP, REAVE -> (0.96f - 0.25f) / (2.45f * ias);
            case GROUND_SLAM, BONESHATTER -> slamAnimId != null
                    ? ((0.91f - 0.64f) / (1.65f * ias))   // Exact frame weapon smashes into the sand!
                    : ((1.00f - 0.44f) / (2.55f * ias));
            case HEAVY_STRIKE, BASIC_ATTACK, WILD_STRIKE, POISON_STRIKE -> (1.00f - 0.44f) / (2.55f * ias);
            case DOUBLE_STRIKE -> 0.10f / ias;
            case CYCLONE -> 0.05f / ias;
            case FIREBOLT, FROSTBOLT, SPARKS, CHAIN_LIGHTNING, ICE_NOVA, SHOCK_NOVA, CHAOS_BOLT -> 0.08f / ias;
            case LEAP_SLAM, DASH, CHARGE, FLICKER_STRIKE, MOVE_ONLY -> 0f;
        };
    }

    private void driveExternalGltfAnimation(boolean moving, boolean attacking, SkillType skillUsed,
                                            float attackSpeedMult, boolean leaping, int bossPhase, float dt) {
        if (scene.animationController == null) return;
        if (actionHoldTimer > 0f) {
            actionHoldTimer = Math.max(0f, actionHoldTimer - dt);
        }

        // Let active skill swing / spin / slam complete smoothly before blending back to Idle/Walk/Run
        if (actionHoldTimer > 0f) {
            return;
        }

        String desired = idleAnimId;
        float speed = 1.0f;
        if (leaping && leapAnimId != null) {
            desired = leapAnimId;
            speed = 2.4f;
        } else if (moving) {
            // Boss Phase 1 uses menacing Walk; players (bossPhase == 0) and Boss Phase 2 use Run!
            if (bossPhase == 1 && walkAnimId != null) {
                desired = walkAnimId;
                speed = 1.15f;
            } else if (runAnimId != null) {
                desired = runAnimId;
                speed = bossPhase >= 2 ? 1.25f : 1.15f;
            } else if (walkAnimId != null) {
                desired = walkAnimId;
                speed = 1.15f;
            }
        }

        if (desired != null && !desired.equals(activeClip)) {
            activeClip = desired;
            scene.animationController.animate(desired, -1, speed, null, 0.14f);
        }
    }

    private void driveProceduralLimbs(boolean moving, float walkCycle,
                                      float attackAnimTimer, float attackAnimDuration,
                                      SkillType skillUsed, boolean leaping,
                                      int bossPhase, boolean windingUpSlam) {

        float stride = moving ? MathUtils.sin(walkCycle) * 34f : 0f;
        if (leftLeg != null) leftLeg.rotation.setFromAxis(Vector3.X, stride);
        if (rightLeg != null) rightLeg.rotation.setFromAxis(Vector3.X, -stride);

        float attackFrac = attackAnimDuration > 0f ? MathUtils.clamp(attackAnimTimer / attackAnimDuration, 0f, 1f) : 0f;

        if (leaping) {
            if (rightArm != null) rightArm.rotation.setFromAxis(Vector3.X, -145f);
            if (leftArm != null) leftArm.rotation.setFromAxis(Vector3.X, -110f);
            if (leftLeg != null) leftLeg.rotation.setFromAxis(Vector3.X, -42f);
            if (rightLeg != null) rightLeg.rotation.setFromAxis(Vector3.X, 32f);
        } else if (windingUpSlam) {
            // Hillock raises both arms high before Ground Slam!
            if (rightArm != null) rightArm.rotation.setFromAxis(Vector3.X, -140f);
            if (leftArm != null) leftArm.rotation.setFromAxis(Vector3.X, -135f);
        } else if (attackFrac > 0f) {
            float swing = MathUtils.sin(attackFrac * MathUtils.PI);
            if (skillUsed == SkillType.CLEAVE) {
                // Wide horizontal crimson cleave swing!
                if (rightArm != null) rightArm.rotation.setEulerAngles(-65f + attackFrac * 155f, -68f, 0f);
                if (leftArm != null) leftArm.rotation.setFromAxis(Vector3.X, -35f * swing);
                if (torso != null) torso.rotation.setFromAxis(Vector3.Y, -28f + attackFrac * 56f);
            } else {
                // Heavy overhead strike
                if (rightArm != null) rightArm.rotation.setFromAxis(Vector3.X, -115f + (1f - attackFrac) * 145f);
                if (leftArm != null) leftArm.rotation.setFromAxis(Vector3.X, -20f * swing);
                if (torso != null) torso.rotation.setFromAxis(Vector3.X, 12f * swing);
            }
        } else {
            if (rightArm != null) rightArm.rotation.setFromAxis(Vector3.X, -stride * 0.65f - 10f);
            if (leftArm != null) leftArm.rotation.setFromAxis(Vector3.X, stride * 0.65f);
            if (torso != null && !entry.key().equals("zombie")) {
                torso.rotation.idt();
            }
        }

        // Hillock iconic Phase 2 visual: greatsword leaves his chest and glows in his left hand!
        if (chestSword != null && handSword != null) {
            if (bossPhase >= 2) {
                chestSword.scale.set(0.001f, 0.001f, 0.001f);
                handSword.scale.set(1f, 1f, 1f);
            } else {
                chestSword.scale.set(1f, 1f, 1f);
                handSword.scale.set(0.001f, 0.001f, 0.001f);
            }
        }
    }

    private float normalizeDeg(float deg) {
        while (deg > 180f) deg -= 360f;
        while (deg < -180f) deg += 360f;
        return deg;
    }
}
