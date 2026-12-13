package com.example.spacecraft.entity;

import com.example.spacecraft.physics.RapierNative;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;

public class PhysicsBlockEntity extends Entity {
    private static final Logger LOGGER = Logger.getLogger("SpaceCraft/PhysicsBlock");
    private static final EntityDataAccessor<CompoundTag> DATA_BLOCK_STATE =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Float> DATA_QX =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_QY =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_QZ =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_QW =
            SynchedEntityData.defineId(PhysicsBlockEntity.class, EntityDataSerializers.FLOAT);

    private CompoundTag capturedBlockEntityData = new CompoundTag();
    private BlockPos assemblerPos = BlockPos.ZERO;
    private long nativeBodyId;
    private boolean nativeErrorLogged;

    public PhysicsBlockEntity(EntityType<? extends PhysicsBlockEntity> entityType, Level level) {
        super(entityType, level);
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData() {
        entityData.define(DATA_BLOCK_STATE, NbtUtils.writeBlockState(Blocks.AIR.defaultBlockState()));
        entityData.define(DATA_QX, 0.0F);
        entityData.define(DATA_QY, 0.0F);
        entityData.define(DATA_QZ, 0.0F);
        entityData.define(DATA_QW, 1.0F);
    }

    public void setCapturedBlock(BlockState state, CompoundTag blockEntityData, BlockPos assemblerPos) {
        entityData.set(DATA_BLOCK_STATE, NbtUtils.writeBlockState(state));
        this.capturedBlockEntityData = blockEntityData.copy();
        this.assemblerPos = assemblerPos.immutable();
    }

    public BlockState getCapturedBlockState() {
        CompoundTag tag = entityData.get(DATA_BLOCK_STATE);
        if (tag.isEmpty()) {
            return Blocks.AIR.defaultBlockState();
        }
        return NbtUtils.readBlockState(level().holderLookup(Registries.BLOCK), tag);
    }

    public CompoundTag getCapturedBlockEntityData() {
        return capturedBlockEntityData.copy();
    }

    public BlockPos getAssemblerPos() {
        return assemblerPos;
    }

    public float quaternionX() {
        return entityData.get(DATA_QX);
    }

    public float quaternionY() {
        return entityData.get(DATA_QY);
    }

    public float quaternionZ() {
        return entityData.get(DATA_QZ);
    }

    public float quaternionW() {
        return entityData.get(DATA_QW);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || !(level() instanceof ServerLevel serverLevel)) {
            return;
        }

        try {
            RapierNative.load();
            if (!ensureNativeBody(serverLevel)) {
                discard();
                return;
            }
            if (tickCount % 4 == 0) {
                updateEnvironment(serverLevel);
            }

            float[] pose = RapierNative.getPose(nativeBodyId);
            if (pose != null && pose.length >= 10) {
                setPos(pose[0], pose[1] - 0.5D, pose[2]);
                entityData.set(DATA_QX, pose[3]);
                entityData.set(DATA_QY, pose[4]);
                entityData.set(DATA_QZ, pose[5]);
                entityData.set(DATA_QW, pose[6]);
                setDeltaMovement(pose[7], pose[8], pose[9]);
                setRot((float) Math.toDegrees(Math.atan2(
                        2.0D * (pose[6] * pose[4] + pose[3] * pose[5]),
                        1.0D - 2.0D * (pose[4] * pose[4] + pose[5] * pose[5]))), 0.0F);
            }
        } catch (RuntimeException | LinkageError exception) {
            // Avoid taking down the server if a native backend fails after an entity was created.
            releaseNativeBody();
            setDeltaMovement(Vec3.ZERO);
            if (!nativeErrorLogged) {
                LOGGER.log(java.util.logging.Level.SEVERE,
                        "Rapier failed while simulating a physicalized block; leaving it frozen in place.", exception);
                nativeErrorLogged = true;
            }
        }
    }

    private boolean ensureNativeBody(ServerLevel level) {
        if (nativeBodyId == 0L) {
            // The entity origin is at the block's bottom center; Rapier bodies are centered.
            nativeBodyId = RapierNative.createBody(
                    (float) getX(), (float) (getY() + 0.5D), (float) getZ(),
                    buildLocalColliderBoxes(level), 1.0F);
        }
        return nativeBodyId != 0L;
    }

    private float[] buildLocalColliderBoxes(ServerLevel level) {
        BlockPos blockPos = BlockPos.containing(getX(), getY(), getZ());
        List<Float> values = new ArrayList<>();
        for (AABB shape : getCapturedBlockState().getCollisionShape(level, blockPos).toAabbs()) {
            values.add((float) ((shape.minX + shape.maxX) * 0.5D - 0.5D));
            values.add((float) ((shape.minY + shape.maxY) * 0.5D - 0.5D));
            values.add((float) ((shape.minZ + shape.maxZ) * 0.5D - 0.5D));
            values.add((float) ((shape.maxX - shape.minX) * 0.5D));
            values.add((float) ((shape.maxY - shape.minY) * 0.5D));
            values.add((float) ((shape.maxZ - shape.minZ) * 0.5D));
        }
        float[] result = new float[values.size()];
        for (int i = 0; i < values.size(); i++) {
            result[i] = values.get(i);
        }
        return result;
    }

    private void updateEnvironment(ServerLevel level) {
        int centerX = (int) Math.floor(getX());
        int centerY = (int) Math.floor(getY());
        int centerZ = (int) Math.floor(getZ());
        List<Float> boxes = new ArrayList<>();

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = centerX - 3; x <= centerX + 3; x++) {
            for (int y = centerY - 2; y <= centerY + 2; y++) {
                for (int z = centerZ - 3; z <= centerZ + 3; z++) {
                    cursor.set(x, y, z);
                    BlockState state = level.getBlockState(cursor);
                    if (state.isAir()) {
                        continue;
                    }
                    for (AABB shape : state.getCollisionShape(level, cursor).toAabbs()) {
                        double minX = x + shape.minX;
                        double minY = y + shape.minY;
                        double minZ = z + shape.minZ;
                        double maxX = x + shape.maxX;
                        double maxY = y + shape.maxY;
                        double maxZ = z + shape.maxZ;
                        boxes.add((float) ((minX + maxX) * 0.5D));
                        boxes.add((float) ((minY + maxY) * 0.5D));
                        boxes.add((float) ((minZ + maxZ) * 0.5D));
                        boxes.add((float) ((maxX - minX) * 0.5D));
                        boxes.add((float) ((maxY - minY) * 0.5D));
                        boxes.add((float) ((maxZ - minZ) * 0.5D));
                    }
                }
            }
        }
        float[] values = new float[boxes.size()];
        for (int i = 0; i < boxes.size(); i++) {
            values[i] = boxes.get(i);
        }
        RapierNative.setEnvironment(nativeBodyId, values);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !(source.getEntity() instanceof Player player)
                || !(level() instanceof ServerLevel serverLevel)) {
            return false;
        }

        try {
            RapierNative.load();
            if (!ensureNativeBody(serverLevel)) {
                return false;
            }
            Vec3 direction = position().subtract(player.position()).normalize().scale(3.5D);
            RapierNative.applyImpulse(nativeBodyId,
                    (float) direction.x, (float) Math.max(0.8D, direction.y + 0.8D), (float) direction.z);
            return true;
        } catch (RuntimeException | LinkageError exception) {
            if (!nativeErrorLogged) {
                LOGGER.log(java.util.logging.Level.SEVERE,
                        "Rapier failed while applying a hit impulse to a physicalized block.", exception);
                nativeErrorLogged = true;
            }
            return false;
        }
    }

    public void releaseNativeBody() {
        if (nativeBodyId != 0L && RapierNative.isLoaded()) {
            RapierNative.destroyBody(nativeBodyId);
            nativeBodyId = 0L;
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        releaseNativeBody();
        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.put("CapturedBlock", entityData.get(DATA_BLOCK_STATE).copy());
        tag.put("CapturedBlockEntity", capturedBlockEntityData.copy());
        tag.putLong("AssemblerPos", assemblerPos.asLong());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.contains("CapturedBlock", CompoundTag.TAG_COMPOUND)) {
            entityData.set(DATA_BLOCK_STATE, tag.getCompound("CapturedBlock"));
        }
        capturedBlockEntityData = tag.getCompound("CapturedBlockEntity").copy();
        assemblerPos = BlockPos.of(tag.getLong("AssemblerPos"));
    }

}
