package com.example.spacecraft;

import com.example.spacecraft.block.PhysicsAssemblerBlock;
import com.example.spacecraft.entity.PhysicsBlockEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(SpaceCraftMod.MOD_ID)
public class SpaceCraftMod {
    public static final String MOD_ID = "spacecraft";

    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MOD_ID);

    public static final RegistryObject<Block> PHYSICS_ASSEMBLER = BLOCKS.register(
            "physics_assembler",
            () -> new PhysicsAssemblerBlock(Block.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.5F)
                    .sound(SoundType.METAL)
                    .noOcclusion()));
    public static final RegistryObject<Item> PHYSICS_ASSEMBLER_ITEM = ITEMS.register(
            "physics_assembler",
            () -> new BlockItem(PHYSICS_ASSEMBLER.get(), new Item.Properties()));
    public static final RegistryObject<EntityType<PhysicsBlockEntity>> PHYSICS_BLOCK = ENTITY_TYPES.register(
            "physics_block",
            () -> EntityType.Builder.<PhysicsBlockEntity>of(PhysicsBlockEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .clientTrackingRange(96)
                    .updateInterval(1)
                    .build(MOD_ID + ":physics_block"));

    public SpaceCraftMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITY_TYPES.register(modBus);
        modBus.addListener(this::addCreativeTabContents);
    }

    private void addCreativeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreativeModeTabs.REDSTONE_BLOCKS)) {
            event.accept(PHYSICS_ASSEMBLER_ITEM.get());
        }
    }
}
