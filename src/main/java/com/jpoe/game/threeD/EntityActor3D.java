package com.jpoe.game.threeD;

import com.badlogic.gdx.graphics.g3d.model.Animation;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
import com.jpoe.domain.SkillType;
import lombok.Getter;
import net.mgsx.gltf.scene3d.scene.Scene;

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

    // Cached procedural limb nodes (null if external .glb)
    private final Node torso;
    private final Node leftArm;
    private final Node rightArm;
    private final Node leftLeg;
    private final Node rightLeg;
    private final Node chestSword;
    private final Node handSword;

    // Auto-detected external glTF animation IDs
    private String idleAnimId;
    private String walkAnimId;
    private String attackAnimId;
    private String leapAnimId;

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
        }
    }

    private void detectGltfClips() {
        for (Animation anim : scene.modelInstance.animations) {
            String lower = anim.id.toLowerCase();
            if (idleAnimId == null && (lower.contains("idle") || lower.contains("stand"))) {
                idleAnimId = anim.id;
            } else if (walkAnimId == null && (lower.contains("run") || lower.contains("walk") || lower.contains("move"))) {
                walkAnimId = anim.id;
            } else if (attackAnimId == null && (lower.contains("attack") || lower.contains("slash") || lower.contains("swing") || lower.contains("hit"))) {
                attackAnimId = anim.id;
            } else if (leapAnimId == null && (lower.contains("jump") || lower.contains("leap") || lower.contains("slam"))) {
                leapAnimId = anim.id;
            }
        }
        if (idleAnimId == null && scene.modelInstance.animations.size > 0) {
            idleAnimId = scene.modelInstance.animations.first().id;
        }
    }

    public void updateTransformAndPose(float x2d, float y2d, float height2d,
                                       float facingX, float facingY,
                                       boolean moving, float walkCycle,
                                       float attackAnimTimer, float attackAnimDuration,
                                       SkillType skillUsed, boolean leaping,
                                       int bossPhase, boolean windingUpSlam,
                                       boolean alive, float dt) {

        float x3 = x2d * ModelRegistry3D.WORLD_SCALE;
        float y3 = height2d * ModelRegistry3D.WORLD_SCALE;
        float z3 = -y2d * ModelRegistry3D.WORLD_SCALE;

        // Smooth 360-degree yaw rotation (model forward is +Z -> yaw = atan2(dx, dz))
        if (Math.abs(facingX) > 0.01f || Math.abs(facingY) > 0.01f) {
            float targetYaw = MathUtils.atan2(facingX, -facingY) * MathUtils.radiansToDegrees;
            float diff = normalizeDeg(targetYaw - currentYawDeg);
            currentYawDeg += diff * Math.min(1f, dt * 16f);
        }

        // Compose world transform with automatic normalization for external .glb assets
        scene.modelInstance.transform.idt()
                .translate(x3, y3 + entry.normOffsetY(), z3)
                .rotate(Vector3.Y, currentYawDeg);
        if (!alive) {
            scene.modelInstance.transform.rotate(Vector3.X, -86f);
        }
        scene.modelInstance.transform
                .scale(entry.normScale(), entry.normScale(), entry.normScale())
                .translate(entry.normOffsetX() / entry.normScale(), 0f, entry.normOffsetZ() / entry.normScale());

        if (entry.externalGltf()) {
            driveExternalGltfAnimation(moving, attackAnimTimer > 0f, leaping);
        } else {
            driveProceduralLimbs(moving, walkCycle, attackAnimTimer, attackAnimDuration, skillUsed, leaping, bossPhase, windingUpSlam);
            scene.modelInstance.calculateTransforms();
        }
    }

    private void driveExternalGltfAnimation(boolean moving, boolean attacking, boolean leaping) {
        if (scene.animationController == null) return;
        String desired = idleAnimId;
        if (leaping && leapAnimId != null) desired = leapAnimId;
        else if (attacking && attackAnimId != null) desired = attackAnimId;
        else if (moving && walkAnimId != null) desired = walkAnimId;

        if (desired != null && !desired.equals(activeClip)) {
            activeClip = desired;
            scene.animationController.animate(desired, -1, 1f, null, 0.14f);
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
