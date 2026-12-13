package com.example.spacecraft.client;

import com.example.spacecraft.entity.PhysicsBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;

public class PhysicsBlockRenderer extends EntityRenderer<PhysicsBlockEntity> {
    private final BlockRenderDispatcher blockRenderer;

    public PhysicsBlockRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
        this.shadowRadius = 0.35F;
    }

    @Override
    public void render(PhysicsBlockEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        poseStack.pushPose();
        // Rotate around the block center, then render the state's normal baked model.
        poseStack.translate(0.0D, 0.5D, 0.0D);
        poseStack.mulPose(new Quaternionf(
                entity.quaternionX(), entity.quaternionY(), entity.quaternionZ(), entity.quaternionW()));
        poseStack.translate(0.0D, -0.5D, 0.0D);
        poseStack.translate(-0.5D, 0.0D, -0.5D);
        blockRenderer.renderSingleBlock(entity.getCapturedBlockState(), poseStack, bufferSource,
                packedLight, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(PhysicsBlockEntity entity) {
        return new ResourceLocation("minecraft", "textures/atlas/blocks.png");
    }
}
