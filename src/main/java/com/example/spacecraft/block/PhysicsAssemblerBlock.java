package com.example.spacecraft.block;

import com.example.spacecraft.SpaceCraftMod;
import com.example.spacecraft.entity.PhysicsBlockEntity;
import com.example.spacecraft.physics.RapierNative;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Comparator;
import java.util.List;

public class PhysicsAssemblerBlock extends Block {
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    public PhysicsAssemblerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ACTIVE, false));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getClickedFace().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVE);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        try {
            RapierNative.load();
        } catch (RuntimeException | LinkageError exception) {
            player.displayClientMessage(Component.translatable("message.spacecraft.native_unavailable"), true);
            return InteractionResult.CONSUME;
        }

        List<PhysicsBlockEntity> nearby = level.getEntitiesOfClass(
                PhysicsBlockEntity.class,
                new AABB(pos).inflate(96.0D),
                entity -> !entity.isRemoved());
        PhysicsBlockEntity existing = nearby.stream()
                .min(Comparator.comparingDouble(entity -> entity.distanceToSqr(player)))
                .orElse(null);
        if (existing != null) {
            if (disassemble(existing, level, player)) {
                level.setBlock(pos, state.setValue(ACTIVE, false), Block.UPDATE_ALL);
            }
            return InteractionResult.CONSUME;
        }

        BlockPos targetPos = pos.relative(state.getValue(FACING));
        BlockState targetState = level.getBlockState(targetPos);
        if (targetState.isAir() || targetState.is(SpaceCraftMod.PHYSICS_ASSEMBLER.get())) {
            player.displayClientMessage(Component.translatable("message.spacecraft.no_target"), true);
            return InteractionResult.CONSUME;
        }

        CompoundTag blockEntityData = new CompoundTag();
        BlockEntity blockEntity = level.getBlockEntity(targetPos);
        if (blockEntity != null) {
            blockEntityData = blockEntity.saveWithFullMetadata();
        }

        PhysicsBlockEntity movingBlock = new PhysicsBlockEntity(
                SpaceCraftMod.PHYSICS_BLOCK.get(), level);
        movingBlock.setCapturedBlock(targetState, blockEntityData, pos);
        movingBlock.setPos(targetPos.getX() + 0.5D, targetPos.getY(), targetPos.getZ() + 0.5D);

        level.setBlock(targetPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        if (!level.addFreshEntity(movingBlock)) {
            restoreBlock(level, targetPos, targetState, blockEntityData);
            player.displayClientMessage(Component.translatable("message.spacecraft.spawn_failed"), true);
            return InteractionResult.CONSUME;
        }

        level.setBlock(pos, state.setValue(ACTIVE, true), Block.UPDATE_ALL);
        return InteractionResult.CONSUME;
    }

    private static boolean disassemble(PhysicsBlockEntity entity, Level level, Player player) {
        if (entity.level() != level) {
            return false;
        }
        Vec3 velocity = entity.getDeltaMovement();
        if (velocity.lengthSqr() > 0.36D) {
            player.displayClientMessage(Component.translatable("message.spacecraft.too_fast"), true);
            return false;
        }

        BlockPos targetPos = new BlockPos(
                (int) Math.floor(entity.getX()),
                (int) Math.floor(entity.getY() + 0.5D),
                (int) Math.floor(entity.getZ()));
        if (!level.isEmptyBlock(targetPos)) {
            player.displayClientMessage(Component.translatable("message.spacecraft.disassembly_blocked"), true);
            return false;
        }

        BlockState capturedState = entity.getCapturedBlockState();
        CompoundTag blockEntityData = entity.getCapturedBlockEntityData();
        entity.releaseNativeBody();
        restoreBlock(level, targetPos, capturedState, blockEntityData);
        BlockPos sourceAssembler = entity.getAssemblerPos();
        if (level.hasChunkAt(sourceAssembler)) {
            BlockState sourceState = level.getBlockState(sourceAssembler);
            if (sourceState.is(SpaceCraftMod.PHYSICS_ASSEMBLER.get())
                    && sourceState.getValue(ACTIVE)) {
                level.setBlock(sourceAssembler, sourceState.setValue(ACTIVE, false), Block.UPDATE_ALL);
            }
        }
        entity.discard();
        return true;
    }

    private static void restoreBlock(Level level, BlockPos pos, BlockState state, CompoundTag blockEntityData) {
        level.setBlock(pos, state, Block.UPDATE_ALL);
        if (!blockEntityData.isEmpty()) {
            BlockEntity restored = level.getBlockEntity(pos);
            if (restored != null) {
                restored.load(blockEntityData);
                restored.setChanged();
                level.sendBlockUpdated(pos, state, state, Block.UPDATE_ALL);
            }
        }
    }
}
