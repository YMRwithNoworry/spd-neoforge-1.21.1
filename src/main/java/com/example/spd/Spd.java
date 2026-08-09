package com.example.spd;

import com.mojang.logging.LogUtils;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.RedStoneOreBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(Spd.MOD_ID)
public final class Spd {
    public static final String MOD_ID = "spd";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);

    public static final DeferredBlock<DropExperienceBlock> HATEFUL_EMERALD_ORE = BLOCKS.register(
            "hateful_emerald_ore",
            () -> new DropExperienceBlock(
                    UniformInt.of(3, 7),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.EMERALD_ORE)));
    public static final DeferredItem<BlockItem> HATEFUL_EMERALD_ORE_ITEM =
            ITEMS.registerSimpleBlockItem("hateful_emerald_ore", HATEFUL_EMERALD_ORE);
    public static final DeferredBlock<RedStoneOreBlock> HATEFUL_REDSTONE_ORE = BLOCKS.register(
            "hateful_redstone_ore",
            () -> new RedStoneOreBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.REDSTONE_ORE)));
    public static final DeferredItem<BlockItem> HATEFUL_REDSTONE_ORE_ITEM =
            ITEMS.registerSimpleBlockItem("hateful_redstone_ore", HATEFUL_REDSTONE_ORE);

    public Spd(IEventBus modEventBus, ModContainer modContainer) {
        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        modEventBus.addListener(Spd::addCreativeTabContents);

        LOGGER.info("SPD initialized");
    }

    private static void addCreativeTabContents(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(HATEFUL_EMERALD_ORE_ITEM);
            event.accept(HATEFUL_REDSTONE_ORE_ITEM);
        }
    }
}
