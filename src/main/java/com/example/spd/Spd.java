package com.example.spd;

import net.minecraftforge.registries.RegistryObject;

import com.mojang.logging.LogUtils;
import com.example.spd.block.HatefulGrassBlock;
import com.example.spd.block.BlightGritBlock;
import com.example.spd.block.DarkErodedLiquidGoldBlock;
import com.example.spd.block.DarkErodedSeaCrystalBlock;
import com.example.spd.block.DarkGoldSiltBlock;
import com.example.spd.block.DarkErosionReactionVesselBlock;
import com.example.spd.block.GrievetangleKelpBlock;
import com.example.spd.block.GrievetangleKelpPlantBlock;
import com.example.spd.block.GrudgeAbyssalRockBlock;
import com.example.spd.block.GrudgeFleshJawBlock;
import com.example.spd.block.GrudgeEntanglingVineBlock;
import com.example.spd.block.GrudgeFineGrassBlock;
import com.example.spd.block.GrudgeQuicksandBlock;
import com.example.spd.block.GrudgeShortGrassBlock;
import com.example.spd.block.GrudgeShrineBricksBlock;
import com.example.spd.block.GrudgeStigmaBlock;
import com.example.spd.block.GrudgeThornsBlock;
import com.example.spd.block.ResonanceNodeBlock;
import com.example.spd.block.HateveinSeaPickleBlock;
import com.example.spd.block.entity.DarkErosionReactionVesselBlockEntity;
import com.example.spd.effect.BleedEffect;
import com.example.spd.effect.BrainHerniaEffect;
import com.example.spd.effect.DrowningGrudgeEffect;
import com.example.spd.effect.HysteriaEffect;
import com.example.spd.effect.GrudgeEffect;
import com.example.spd.effect.GrudgeGazeEffect;
import com.example.spd.effect.GrudgeInjectionEffect;
import com.example.spd.effect.HatredEffect;
import com.example.spd.effect.MindErosionEffect;
import com.example.spd.effect.PurifiedEffect;
import com.example.spd.effect.ThirstEffect;
import com.example.spd.effect.WorshipEffect;
import com.example.spd.entity.AbyssalDrownedEntity;
import com.example.spd.entity.BloodHandEntity;
import com.example.spd.entity.AbyssalErodedSilverfishEntity;
import com.example.spd.entity.AcidGelSlimeEntity;
import com.example.spd.entity.AwakenedGrievewraithEntity;
import com.example.spd.entity.CrimsonRipperEntity;
import com.example.spd.entity.CrimsonSpitEntity;
import com.example.spd.entity.MoldHuskEntity;
import com.example.spd.entity.GrudgeGuardianEntity;
import com.example.spd.entity.GrudgeFleshChunkEntity;
import com.example.spd.entity.GrudgeRemainsCrawlerEntity;
import com.example.spd.entity.GrudgeSense;
import com.example.spd.entity.GrievewraithEntity;
import com.example.spd.entity.MoldZombieEntity;
import com.example.spd.entity.ai.SpdPrey;
import com.example.spd.item.GrudgeBoneHandleItem;
import com.example.spd.item.GrudgeForgedSwordItem;
import com.example.spd.item.GrudgeToolTier;
import com.example.spd.item.PurifyingWaterItem;
import com.example.spd.item.ResonanceProbeItem;
import com.example.spd.item.ResonanceValveItem;
import com.example.spd.item.SpdGuidebookItem;
import com.example.spd.infection.EntityInfectionState;
import com.example.spd.infection.InfectionEvidence;
import com.example.spd.infection.WorldInfectionData;
import com.example.spd.weather.BloodRainGameplay;
import com.example.spd.worldgen.SpdOverworldRegion;
import com.example.spd.worldgen.SpdSurfaceRules;
import com.example.spd.worldgen.DarkGoldSiltLayerFeature;
import com.example.spd.worldgen.GrievetangleKelpFeature;
import com.example.spd.worldgen.GrievewraithNestFeature;
import com.example.spd.worldgen.HateveinSeaPickleFeature;
import com.example.spd.sound.SpdSounds;
import com.example.spd.worldgen.QuicksilverVentFeature;
import com.example.spd.worldgen.SunkenGrievetempleFeature;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.block.BaseCoralFanBlock;
import net.minecraft.world.level.block.BaseCoralPlantBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.RedStoneOreBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.common.MinecraftForge;
import terrablender.api.Regions;
import terrablender.api.SurfaceRuleManager;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import org.slf4j.Logger;

@Mod(Spd.MOD_ID)
public final class Spd {
    public static final String MOD_ID = "spd";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MOD_ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MOD_ID);
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister<Feature<?>> FEATURES =
            DeferredRegister.create(Registries.FEATURE, MOD_ID);

    public static final RegistryObject<DropExperienceBlock> HATEFUL_EMERALD_ORE = BLOCKS.register(
            "hateful_emerald_ore",
            () -> new DropExperienceBlock(BlockBehaviour.Properties.copy(Blocks.EMERALD_ORE), UniformInt.of(3, 7)));
    public static final RegistryObject<BlockItem> HATEFUL_EMERALD_ORE_ITEM =
            ITEMS.register("hateful_emerald_ore", () -> new BlockItem(HATEFUL_EMERALD_ORE.get(), new Item.Properties()));
    public static final RegistryObject<RedStoneOreBlock> HATEFUL_REDSTONE_ORE = BLOCKS.register(
            "hateful_redstone_ore",
            () -> new RedStoneOreBlock(BlockBehaviour.Properties.copy(Blocks.REDSTONE_ORE)));
    public static final RegistryObject<BlockItem> HATEFUL_REDSTONE_ORE_ITEM =
            ITEMS.register("hateful_redstone_ore", () -> new BlockItem(HATEFUL_REDSTONE_ORE.get(), new Item.Properties()));
    public static final RegistryObject<DropExperienceBlock> HATEFUL_DIAMOND_ORE = BLOCKS.register(
            "hateful_diamond_ore",
            () -> new DropExperienceBlock(BlockBehaviour.Properties.copy(Blocks.DIAMOND_ORE), UniformInt.of(3, 7)));
    public static final RegistryObject<BlockItem> HATEFUL_DIAMOND_ORE_ITEM =
            ITEMS.register("hateful_diamond_ore", () -> new BlockItem(HATEFUL_DIAMOND_ORE.get(), new Item.Properties()));
    public static final RegistryObject<Block> HATEFUL_IRON_ORE = BLOCKS.register(
            "hateful_iron_ore",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.IRON_ORE)));
    public static final RegistryObject<BlockItem> HATEFUL_IRON_ORE_ITEM =
            ITEMS.register("hateful_iron_ore", () -> new BlockItem(HATEFUL_IRON_ORE.get(), new Item.Properties()));
    public static final RegistryObject<DropExperienceBlock> HATEFUL_LAPIS_ORE = BLOCKS.register(
            "hateful_lapis_ore",
            () -> new DropExperienceBlock(BlockBehaviour.Properties.copy(Blocks.LAPIS_ORE), UniformInt.of(2, 5)));
    public static final RegistryObject<BlockItem> HATEFUL_LAPIS_ORE_ITEM =
            ITEMS.register("hateful_lapis_ore", () -> new BlockItem(HATEFUL_LAPIS_ORE.get(), new Item.Properties()));
    public static final RegistryObject<Block> HATEFUL_GOLD_ORE = BLOCKS.register(
            "hateful_gold_ore",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.GOLD_ORE)));
    public static final RegistryObject<BlockItem> HATEFUL_GOLD_ORE_ITEM =
            ITEMS.register("hateful_gold_ore", () -> new BlockItem(HATEFUL_GOLD_ORE.get(), new Item.Properties()));
    public static final RegistryObject<Block> LINGERING_REGRET = BLOCKS.register(
            "lingering_regret",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.STONE)));
    public static final RegistryObject<BlockItem> LINGERING_REGRET_ITEM =
            ITEMS.register("lingering_regret", () -> new BlockItem(LINGERING_REGRET.get(), new Item.Properties()));
    public static final RegistryObject<Block> HATEFUL_DIRT = BLOCKS.register(
            "hateful_dirt",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.DIRT)));
    public static final RegistryObject<BlockItem> HATEFUL_DIRT_ITEM =
            ITEMS.register("hateful_dirt", () -> new BlockItem(HATEFUL_DIRT.get(), new Item.Properties()));
    public static final RegistryObject<HatefulGrassBlock> HATEFUL_GRASS_BLOCK = BLOCKS.register(
            "hateful_grass_block",
            () -> new HatefulGrassBlock(BlockBehaviour.Properties.copy(Blocks.GRASS_BLOCK)));
    public static final RegistryObject<BlockItem> HATEFUL_GRASS_BLOCK_ITEM =
            ITEMS.register("hateful_grass_block", () -> new BlockItem(HATEFUL_GRASS_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<Item> LINGERING_TRACE =
            ITEMS.register("lingering_trace", () -> new Item(new Item.Properties()));
    public static final RegistryObject<ResonanceProbeItem> RESONANCE_PROBE =
            ITEMS.register("resonance_probe", () -> new ResonanceProbeItem(new Item.Properties()));
    public static final RegistryObject<ResonanceValveItem> RESONANCE_VALVE = ITEMS.register(
            "resonance_valve", () -> new ResonanceValveItem(new Item.Properties()));
    public static final RegistryObject<GrudgeFleshJawBlock> GRUDGE_FLESH_JAW = BLOCKS.register(
            "grudge_flesh_jaw",
            () -> new GrudgeFleshJawBlock(BlockBehaviour.Properties.copy(Blocks.STONE)));
    public static final RegistryObject<BlockItem> GRUDGE_FLESH_JAW_ITEM =
            ITEMS.register("grudge_flesh_jaw", () -> new BlockItem(GRUDGE_FLESH_JAW.get(), new Item.Properties()));
    public static final RegistryObject<RotatedPillarBlock> GRUDGE_MARROW_LOG = BLOCKS.register(
            "grudge_marrow_log",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.copy(Blocks.OAK_LOG)));
    public static final RegistryObject<BlockItem> GRUDGE_MARROW_LOG_ITEM =
            ITEMS.register("grudge_marrow_log", () -> new BlockItem(GRUDGE_MARROW_LOG.get(), new Item.Properties()));
    // 怨髓木板与木质衍生方块：统一复用怨髓木板贴图，按木制建材映射到各面。
    public static final RegistryObject<Block> GRUDGE_MARROW_PLANKS = BLOCKS.register(
            "grudge_marrow_planks",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.OAK_PLANKS)));
    public static final RegistryObject<BlockItem> GRUDGE_MARROW_PLANKS_ITEM =
            ITEMS.register("grudge_marrow_planks", () -> new BlockItem(GRUDGE_MARROW_PLANKS.get(), new Item.Properties()));
    public static final RegistryObject<StairBlock> GRUDGE_MARROW_PLANKS_STAIRS = BLOCKS.register(
            "grudge_marrow_planks_stairs",
            () -> new StairBlock(
                    Blocks.OAK_PLANKS.defaultBlockState(),
                    BlockBehaviour.Properties.copy(Blocks.OAK_STAIRS)));
    public static final RegistryObject<BlockItem> GRUDGE_MARROW_PLANKS_STAIRS_ITEM =
            ITEMS.register("grudge_marrow_planks_stairs", () -> new BlockItem(GRUDGE_MARROW_PLANKS_STAIRS.get(), new Item.Properties()));
    public static final RegistryObject<SlabBlock> GRUDGE_MARROW_PLANKS_SLAB = BLOCKS.register(
            "grudge_marrow_planks_slab",
            () -> new SlabBlock(BlockBehaviour.Properties.copy(Blocks.OAK_SLAB)));
    public static final RegistryObject<BlockItem> GRUDGE_MARROW_PLANKS_SLAB_ITEM =
            ITEMS.register("grudge_marrow_planks_slab", () -> new BlockItem(GRUDGE_MARROW_PLANKS_SLAB.get(), new Item.Properties()));
    public static final RegistryObject<WallBlock> GRUDGE_MARROW_PLANKS_WALL = BLOCKS.register(
            "grudge_marrow_planks_wall",
            () -> new WallBlock(BlockBehaviour.Properties.copy(Blocks.COBBLESTONE_WALL)
                    .sound(SoundType.WOOD)));
    public static final RegistryObject<BlockItem> GRUDGE_MARROW_PLANKS_WALL_ITEM =
            ITEMS.register("grudge_marrow_planks_wall", () -> new BlockItem(GRUDGE_MARROW_PLANKS_WALL.get(), new Item.Properties()));
    public static final RegistryObject<FenceBlock> GRUDGE_MARROW_PLANKS_FENCE = BLOCKS.register(
            "grudge_marrow_planks_fence",
            () -> new FenceBlock(BlockBehaviour.Properties.copy(Blocks.OAK_FENCE)));
    public static final RegistryObject<BlockItem> GRUDGE_MARROW_PLANKS_FENCE_ITEM =
            ITEMS.register("grudge_marrow_planks_fence", () -> new BlockItem(GRUDGE_MARROW_PLANKS_FENCE.get(), new Item.Properties()));
    public static final RegistryObject<FenceGateBlock> GRUDGE_MARROW_PLANKS_FENCE_GATE = BLOCKS.register(
            "grudge_marrow_planks_fence_gate",
            () -> new FenceGateBlock(
                    BlockBehaviour.Properties.copy(Blocks.OAK_FENCE_GATE),
                    SoundEvents.FENCE_GATE_OPEN,
                    SoundEvents.FENCE_GATE_CLOSE));
    public static final RegistryObject<BlockItem> GRUDGE_MARROW_PLANKS_FENCE_GATE_ITEM =
            ITEMS.register("grudge_marrow_planks_fence_gate", () -> new BlockItem(GRUDGE_MARROW_PLANKS_FENCE_GATE.get(), new Item.Properties()));
    public static final RegistryObject<DoorBlock> GRUDGE_MARROW_PLANKS_DOOR = BLOCKS.register(
            "grudge_marrow_planks_door",
            () -> new DoorBlock(BlockBehaviour.Properties.copy(Blocks.OAK_DOOR), BlockSetType.OAK));
    public static final RegistryObject<BlockItem> GRUDGE_MARROW_PLANKS_DOOR_ITEM =
            ITEMS.register("grudge_marrow_planks_door", () -> new BlockItem(GRUDGE_MARROW_PLANKS_DOOR.get(), new Item.Properties()));
    public static final RegistryObject<TrapDoorBlock> GRUDGE_MARROW_PLANKS_TRAPDOOR = BLOCKS.register(
            "grudge_marrow_planks_trapdoor",
            () -> new TrapDoorBlock(BlockBehaviour.Properties.copy(Blocks.OAK_TRAPDOOR), BlockSetType.OAK));
    public static final RegistryObject<BlockItem> GRUDGE_MARROW_PLANKS_TRAPDOOR_ITEM =
            ITEMS.register("grudge_marrow_planks_trapdoor", () -> new BlockItem(GRUDGE_MARROW_PLANKS_TRAPDOOR.get(), new Item.Properties()));
    public static final RegistryObject<ButtonBlock> GRUDGE_MARROW_PLANKS_BUTTON = BLOCKS.register(
            "grudge_marrow_planks_button",
            () -> new ButtonBlock(BlockBehaviour.Properties.copy(Blocks.OAK_BUTTON), BlockSetType.OAK, 30, true));
    public static final RegistryObject<BlockItem> GRUDGE_MARROW_PLANKS_BUTTON_ITEM =
            ITEMS.register("grudge_marrow_planks_button", () -> new BlockItem(GRUDGE_MARROW_PLANKS_BUTTON.get(), new Item.Properties()));
    public static final RegistryObject<PressurePlateBlock> GRUDGE_MARROW_PLANKS_PRESSURE_PLATE =
            BLOCKS.register(
                    "grudge_marrow_planks_pressure_plate",
                    () -> new PressurePlateBlock(PressurePlateBlock.Sensitivity.EVERYTHING, BlockBehaviour.Properties.copy(Blocks.OAK_PRESSURE_PLATE), BlockSetType.OAK));
    public static final RegistryObject<BlockItem> GRUDGE_MARROW_PLANKS_PRESSURE_PLATE_ITEM =
            ITEMS.register("grudge_marrow_planks_pressure_plate", () -> new BlockItem(GRUDGE_MARROW_PLANKS_PRESSURE_PLATE.get(), new Item.Properties()));
    public static final RegistryObject<LeavesBlock> GRUDGE_LEAVES = BLOCKS.register(
            "grudge_leaves",
            () -> new LeavesBlock(BlockBehaviour.Properties.copy(Blocks.OAK_LEAVES)));
    public static final RegistryObject<BlockItem> GRUDGE_LEAVES_ITEM =
            ITEMS.register("grudge_leaves", () -> new BlockItem(GRUDGE_LEAVES.get(), new Item.Properties()));
    public static final RegistryObject<GrudgeQuicksandBlock> GRUDGE_QUICKSAND = BLOCKS.register(
            "grudge_quicksand",
            () -> new GrudgeQuicksandBlock(BlockBehaviour.Properties.copy(Blocks.SAND)));
    public static final RegistryObject<BlockItem> GRUDGE_QUICKSAND_ITEM =
            ITEMS.register("grudge_quicksand", () -> new BlockItem(GRUDGE_QUICKSAND.get(), new Item.Properties()));
    public static final RegistryObject<Block> CYST = BLOCKS.register(
            "cyst",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.STONE)));
    public static final RegistryObject<BlockItem> CYST_ITEM =
            ITEMS.register("cyst", () -> new BlockItem(CYST.get(), new Item.Properties()));
    public static final RegistryObject<Block> GRUDGE_ERODED_ROCK = BLOCKS.register(
            "grudge_eroded_rock",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.STONE)));
    public static final RegistryObject<BlockItem> GRUDGE_ERODED_ROCK_ITEM =
            ITEMS.register("grudge_eroded_rock", () -> new BlockItem(GRUDGE_ERODED_ROCK.get(), new Item.Properties()));
    // 怨蚀石衍生方块：与木质衍生方块一样共用怨蚀岩基础贴图，由资源文件映射到各面。
    public static final RegistryObject<StairBlock> GRUDGE_ERODED_ROCK_STAIRS = BLOCKS.register(
            "grudge_eroded_rock_stairs",
            () -> new StairBlock(
                    Blocks.STONE.defaultBlockState(),
                    BlockBehaviour.Properties.copy(Blocks.STONE_STAIRS)));
    public static final RegistryObject<BlockItem> GRUDGE_ERODED_ROCK_STAIRS_ITEM =
            ITEMS.register("grudge_eroded_rock_stairs", () -> new BlockItem(GRUDGE_ERODED_ROCK_STAIRS.get(), new Item.Properties()));
    public static final RegistryObject<SlabBlock> GRUDGE_ERODED_ROCK_SLAB = BLOCKS.register(
            "grudge_eroded_rock_slab",
            () -> new SlabBlock(BlockBehaviour.Properties.copy(Blocks.STONE_SLAB)));
    public static final RegistryObject<BlockItem> GRUDGE_ERODED_ROCK_SLAB_ITEM =
            ITEMS.register("grudge_eroded_rock_slab", () -> new BlockItem(GRUDGE_ERODED_ROCK_SLAB.get(), new Item.Properties()));
    public static final RegistryObject<WallBlock> GRUDGE_ERODED_ROCK_WALL = BLOCKS.register(
            "grudge_eroded_rock_wall",
            () -> new WallBlock(BlockBehaviour.Properties.copy(Blocks.COBBLESTONE_WALL)));
    public static final RegistryObject<BlockItem> GRUDGE_ERODED_ROCK_WALL_ITEM =
            ITEMS.register("grudge_eroded_rock_wall", () -> new BlockItem(GRUDGE_ERODED_ROCK_WALL.get(), new Item.Properties()));
    public static final RegistryObject<FenceBlock> GRUDGE_ERODED_ROCK_FENCE = BLOCKS.register(
            "grudge_eroded_rock_fence",
            () -> new FenceBlock(BlockBehaviour.Properties.copy(Blocks.STONE).noOcclusion()));
    public static final RegistryObject<BlockItem> GRUDGE_ERODED_ROCK_FENCE_ITEM =
            ITEMS.register("grudge_eroded_rock_fence", () -> new BlockItem(GRUDGE_ERODED_ROCK_FENCE.get(), new Item.Properties()));
    public static final RegistryObject<FenceGateBlock> GRUDGE_ERODED_ROCK_FENCE_GATE = BLOCKS.register(
            "grudge_eroded_rock_fence_gate",
            () -> new FenceGateBlock(
                    BlockBehaviour.Properties.copy(Blocks.STONE).noOcclusion(),
                    SoundEvents.FENCE_GATE_OPEN,
                    SoundEvents.FENCE_GATE_CLOSE));
    public static final RegistryObject<BlockItem> GRUDGE_ERODED_ROCK_FENCE_GATE_ITEM =
            ITEMS.register("grudge_eroded_rock_fence_gate", () -> new BlockItem(GRUDGE_ERODED_ROCK_FENCE_GATE.get(), new Item.Properties()));
    public static final RegistryObject<DoorBlock> GRUDGE_ERODED_ROCK_DOOR = BLOCKS.register(
            "grudge_eroded_rock_door",
            () -> new DoorBlock(BlockBehaviour.Properties.copy(Blocks.STONE).noOcclusion(), BlockSetType.STONE));
    public static final RegistryObject<BlockItem> GRUDGE_ERODED_ROCK_DOOR_ITEM =
            ITEMS.register("grudge_eroded_rock_door", () -> new BlockItem(GRUDGE_ERODED_ROCK_DOOR.get(), new Item.Properties()));
    public static final RegistryObject<TrapDoorBlock> GRUDGE_ERODED_ROCK_TRAPDOOR = BLOCKS.register(
            "grudge_eroded_rock_trapdoor",
            () -> new TrapDoorBlock(BlockBehaviour.Properties.copy(Blocks.STONE).noOcclusion(), BlockSetType.STONE));
    public static final RegistryObject<BlockItem> GRUDGE_ERODED_ROCK_TRAPDOOR_ITEM =
            ITEMS.register("grudge_eroded_rock_trapdoor", () -> new BlockItem(GRUDGE_ERODED_ROCK_TRAPDOOR.get(), new Item.Properties()));
    public static final RegistryObject<ButtonBlock> GRUDGE_ERODED_ROCK_BUTTON = BLOCKS.register(
            "grudge_eroded_rock_button",
            () -> new ButtonBlock(BlockBehaviour.Properties.copy(Blocks.STONE_BUTTON), BlockSetType.STONE, 20, false));
    public static final RegistryObject<BlockItem> GRUDGE_ERODED_ROCK_BUTTON_ITEM =
            ITEMS.register("grudge_eroded_rock_button", () -> new BlockItem(GRUDGE_ERODED_ROCK_BUTTON.get(), new Item.Properties()));
    public static final RegistryObject<PressurePlateBlock> GRUDGE_ERODED_ROCK_PRESSURE_PLATE = BLOCKS.register(
            "grudge_eroded_rock_pressure_plate",
            () -> new PressurePlateBlock(PressurePlateBlock.Sensitivity.MOBS, BlockBehaviour.Properties.copy(Blocks.STONE_PRESSURE_PLATE), BlockSetType.STONE));
    public static final RegistryObject<BlockItem> GRUDGE_ERODED_ROCK_PRESSURE_PLATE_ITEM =
            ITEMS.register("grudge_eroded_rock_pressure_plate", () -> new BlockItem(GRUDGE_ERODED_ROCK_PRESSURE_PLATE.get(), new Item.Properties()));
    public static final RegistryObject<Block> GRUDGE_ABYSSAL_DEEPSLATE = BLOCKS.register(
            "grudge_abyssal_deepslate",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.DEEPSLATE)));
    public static final RegistryObject<BlockItem> GRUDGE_ABYSSAL_DEEPSLATE_ITEM =
            ITEMS.register("grudge_abyssal_deepslate", () -> new BlockItem(GRUDGE_ABYSSAL_DEEPSLATE.get(), new Item.Properties()));
    public static final RegistryObject<Block> GRUDGE_SOIL = BLOCKS.register(
            "grudge_soil",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.DIRT)));
    public static final RegistryObject<BlockItem> GRUDGE_SOIL_ITEM =
            ITEMS.register("grudge_soil", () -> new BlockItem(GRUDGE_SOIL.get(), new Item.Properties()));
    public static final RegistryObject<GrudgeStigmaBlock> GRUDGE_STIGMA = BLOCKS.register(
            "grudge_stigma",
            () -> new GrudgeStigmaBlock(BlockBehaviour.Properties.copy(Blocks.DEEPSLATE)));
    public static final RegistryObject<BlockItem> GRUDGE_STIGMA_ITEM =
            ITEMS.register("grudge_stigma", () -> new BlockItem(GRUDGE_STIGMA.get(), new Item.Properties()));
    public static final RegistryObject<ResonanceNodeBlock> RESONANCE_NODE = BLOCKS.register(
            "resonance_node",
            () -> new ResonanceNodeBlock(BlockBehaviour.Properties.copy(Blocks.SCULK_CATALYST)
                    .strength(3.0F, 6.0F)
                    .lightLevel(state -> state.getValue(ResonanceNodeBlock.ACTIVE) ? 6 : 1)));
    public static final RegistryObject<BlockItem> RESONANCE_NODE_ITEM = ITEMS.register(
            "resonance_node", () -> new BlockItem(RESONANCE_NODE.get(), new Item.Properties()));
    public static final RegistryObject<DropExperienceBlock> SCARLET_GRUDGE_ORE = BLOCKS.register(
            "scarlet_grudge_ore",
            () -> new DropExperienceBlock(BlockBehaviour.Properties.copy(Blocks.DEEPSLATE_DIAMOND_ORE), UniformInt.of(3, 7)));
    public static final RegistryObject<BlockItem> SCARLET_GRUDGE_ORE_ITEM =
            ITEMS.register("scarlet_grudge_ore", () -> new BlockItem(SCARLET_GRUDGE_ORE.get(), new Item.Properties()));
    public static final RegistryObject<Item> DARK_ERODED_LIQUID_GOLD_RAW =
            ITEMS.register("dark_eroded_liquid_gold_raw", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> DARK_ERODED_LIQUID_GOLD =
            ITEMS.register("dark_eroded_liquid_gold", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GRUDGE_CONDENSATE =
            ITEMS.register("grudge_condensate", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GRUDGE_FORGED_POWDER =
            ITEMS.register("grudge_forged_powder", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GRUDGE_FORGED_INGOT =
            ITEMS.register("grudge_forged_ingot", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> GRUDGE_FLEECE =
            ITEMS.register("grudge_fleece", () -> new Item(new Item.Properties()));
    // 怨骸末影的专属掉落（设计稿第五节）。
    public static final RegistryObject<Item> GRUDGE_BONE_SHARD =
            ITEMS.register("grudge_bone_shard", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SCYTHE_BLADE_REMAINS =
            ITEMS.register("scythe_blade_remains", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> SHRIVELLED_WING_MEMBRANE =
            ITEMS.register("shrivelled_wing_membrane", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> HATEFIRE_CORE =
            ITEMS.register("hatefire_core", () -> new Item(new Item.Properties()));
    public static final RegistryObject<AxeItem> GRUDGE_FORGED_AXE = ITEMS.register(
            "grudge_forged_axe",
            () -> new AxeItem(
                    GrudgeToolTier.INSTANCE,
                    6.0F, -3.1F, new Item.Properties()));
    public static final RegistryObject<HoeItem> GRUDGE_FORGED_HOE = ITEMS.register(
            "grudge_forged_hoe",
            () -> new HoeItem(
                    GrudgeToolTier.INSTANCE,
                    -2, -1.0F, new Item.Properties()));
    public static final RegistryObject<PickaxeItem> GRUDGE_FORGED_PICKAXE = ITEMS.register(
            "grudge_forged_pickaxe",
            () -> new PickaxeItem(
                    GrudgeToolTier.INSTANCE,
                    1, -2.8F, new Item.Properties()));
    public static final RegistryObject<ShovelItem> GRUDGE_FORGED_SHOVEL = ITEMS.register(
            "grudge_forged_shovel",
            () -> new ShovelItem(
                    GrudgeToolTier.INSTANCE,
                    1.5F, -3.0F, new Item.Properties()));
    public static final RegistryObject<GrudgeForgedSwordItem> GRUDGE_FORGED_SWORD = ITEMS.register(
            "grudge_forged_sword",
            () -> new GrudgeForgedSwordItem(
                    GrudgeToolTier.INSTANCE,
                    3, -2.4F, new Item.Properties()));
    public static final RegistryObject<GrudgeBoneHandleItem> GRUDGE_BONE_HANDLE =
            ITEMS.register("grudge_bone_handle", () -> new GrudgeBoneHandleItem(new Item.Properties()));
    public static final RegistryObject<HysteriaEffect> HYSTERIA = MOB_EFFECTS.register(
            "hysteria",
            HysteriaEffect::new);
    public static final RegistryObject<GrudgeEffect> GRUDGE = MOB_EFFECTS.register(
            "grudge",
            GrudgeEffect::new);
    public static final RegistryObject<HatredEffect> HATRED = MOB_EFFECTS.register(
            "hatred",
            HatredEffect::new);
    public static final RegistryObject<ThirstEffect> THIRST = MOB_EFFECTS.register(
            "thirst",
            ThirstEffect::new);
    public static final RegistryObject<DrowningGrudgeEffect> DROWNING_GRUDGE = MOB_EFFECTS.register(
            "drowning_grudge",
            DrowningGrudgeEffect::new);
    public static final RegistryObject<PurifiedEffect> PURIFIED = MOB_EFFECTS.register(
            "purified",
            PurifiedEffect::new);
    public static final RegistryObject<GrudgeInjectionEffect> GRUDGE_INJECTION = MOB_EFFECTS.register(
            "grudge_injection",
            GrudgeInjectionEffect::new);
    public static final RegistryObject<GrudgeGazeEffect> GRUDGE_GAZE = MOB_EFFECTS.register(
            "grudge_gaze",
            GrudgeGazeEffect::new);
    public static final RegistryObject<MindErosionEffect> MIND_EROSION = MOB_EFFECTS.register(
            "mind_erosion",
            MindErosionEffect::new);
    public static final RegistryObject<BleedEffect> BLEED = MOB_EFFECTS.register(
            "bleed",
            BleedEffect::new);
    /**
     * 脑疝：只剩两成血的感染生物打出的攻击，会把受害者的脑子打穿 —— 它接下来只会打自己人，
     * 打不到就把自己耗死。施加点见 {@code onLivingIncomingDamage}，规则见 {@link BrainHerniaEffect}。
     */
    public static final RegistryObject<BrainHerniaEffect> BRAIN_HERNIA = MOB_EFFECTS.register(
            "brain_hernia",
            BrainHerniaEffect::new);
    public static final RegistryObject<WorshipEffect> WORSHIP = MOB_EFFECTS.register(
            "worship", WorshipEffect::new);
    public static final RegistryObject<PurifyingWaterItem> PURIFYING_WATER = ITEMS.register("purifying_water", () -> new PurifyingWaterItem(new Item.Properties().stacksTo(1)));
    /**
     * 《怨念纪要》：SPD 的游戏内介绍书。内容在 assets/spd/ageratum/<lang>/，由可选的 Ageratum 手册框架渲染；
     * 没装 Ageratum 时物品照常存在，只是打不开（见 SpdGuidebookItem）。
     */
    public static final RegistryObject<Item> GUIDEBOOK = ITEMS.register("guidebook", () -> new SpdGuidebookItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<EntityType<MoldZombieEntity>> MOLD_ZOMBIE = ENTITY_TYPES.register(
            "mold_zombie",
            () -> EntityType.Builder.of(MoldZombieEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(8)
                    .build("mold_zombie"));
    public static final RegistryObject<ForgeSpawnEggItem> MOLD_ZOMBIE_SPAWN_EGG = ITEMS.register(
            "mold_zombie_spawn_egg",
            () -> new ForgeSpawnEggItem(MOLD_ZOMBIE, 0x3C4438, 0x8F7354, new Item.Properties()));
    public static final RegistryObject<EntityType<MoldHuskEntity>> MOLD_HUSK = ENTITY_TYPES.register(
            "mold_husk",
            () -> EntityType.Builder.of(MoldHuskEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)

                    .clientTrackingRange(8)
                    .build("mold_husk"));
    public static final RegistryObject<ForgeSpawnEggItem> MOLD_HUSK_SPAWN_EGG = ITEMS.register(
            "mold_husk_spawn_egg",
            () -> new ForgeSpawnEggItem(MOLD_HUSK, 0x3A271E, 0x5EC9C7, new Item.Properties()));
    public static final RegistryObject<EntityType<AbyssalDrownedEntity>> ABYSSAL_DROWNED =
            ENTITY_TYPES.register(
                    "abyssal_drowned",
                    () -> EntityType.Builder.of(AbyssalDrownedEntity::new, MobCategory.MONSTER)
                            // Match the custom model's approximately 16x35 pixel footprint.
                            .sized(1.0F, 2.2F)

                            .clientTrackingRange(8)
                            .build("abyssal_drowned"));
    public static final RegistryObject<ForgeSpawnEggItem> ABYSSAL_DROWNED_SPAWN_EGG = ITEMS.register(
            "abyssal_drowned_spawn_egg",
            () -> new ForgeSpawnEggItem(ABYSSAL_DROWNED, 0x263C48, 0x6D8F92, new Item.Properties()));
    /**
     * 污海守卫：怨渊海边缘的小史莱姆，会跳着靠近、每秒啃一下，半血以上每 10 秒吼一次并召唤一只半血同类。
     *
     * <p>碰撞箱按用户提供的模型量得（模型包围盒约 1.81 × 1.47 × 1.49 格，见
     * {@code AcidGelSlimeEntity} 的注释），这里取 1.5 × 1.3 让它比体型看起来略小一点，
     * 跳起来更"团"。</p>
     */
    public static final RegistryObject<EntityType<AcidGelSlimeEntity>> ACID_GEL_SLIME =
            ENTITY_TYPES.register(
                    "acid_gel_slime",
                    () -> EntityType.Builder.of(AcidGelSlimeEntity::new, MobCategory.MONSTER)
                            .sized(1.5F, 1.3F)
                            .clientTrackingRange(10)
                            .updateInterval(3)
                            .build("acid_gel_slime"));
    public static final RegistryObject<ForgeSpawnEggItem> ACID_GEL_SLIME_SPAWN_EGG = ITEMS.register(
            "acid_gel_slime_spawn_egg",
            () -> new ForgeSpawnEggItem(ACID_GEL_SLIME, 0x2E5B52, 0x9FE8C8, new Item.Properties()));
    public static final RegistryObject<EntityType<GrudgeGuardianEntity>> GRUDGE_GUARDIAN =
            ENTITY_TYPES.register(
                    "grudge_guardian",
                    () -> EntityType.Builder.of(GrudgeGuardianEntity::new, MobCategory.MONSTER)
                            .sized(1.0F, 2.2F)

                            .clientTrackingRange(8)
                            .build("grudge_guardian"));
    public static final RegistryObject<EntityType<AbyssalErodedSilverfishEntity>>
            ABYSSAL_ERODED_SILVERFISH = ENTITY_TYPES.register(
                    "abyssal_eroded_silverfish",
                    () -> EntityType.Builder.of(AbyssalErodedSilverfishEntity::new, MobCategory.MONSTER)
                            .sized(0.4F, 0.3F)
                            .clientTrackingRange(8)
                            .updateInterval(3)
                            .build("abyssal_eroded_silverfish"));
    public static final RegistryObject<ForgeSpawnEggItem> ABYSSAL_ERODED_SILVERFISH_SPAWN_EGG = ITEMS.register(
            "abyssal_eroded_silverfish_spawn_egg",
            () -> new ForgeSpawnEggItem(
                    ABYSSAL_ERODED_SILVERFISH,
                    0x241D32,
                    0x6E385E,
                    new Item.Properties()));
    public static final RegistryObject<EntityType<GrudgeRemainsCrawlerEntity>>
            GRUDGE_REMAINS_CRAWLER = ENTITY_TYPES.register(
                    "grudge_remains_crawler",
                    () -> EntityType.Builder.of(GrudgeRemainsCrawlerEntity::new, MobCategory.MONSTER)
                            // Match the custom model's approximately 24x13 pixel footprint.
                            .sized(1.5F, 0.8F)
                            .clientTrackingRange(8)
                            .updateInterval(3)
                            .build("grudge_remains_crawler"));
    public static final RegistryObject<ForgeSpawnEggItem> GRUDGE_REMAINS_CRAWLER_SPAWN_EGG = ITEMS.register(
            "grudge_remains_crawler_spawn_egg",
            () -> new ForgeSpawnEggItem(GRUDGE_REMAINS_CRAWLER, 0x6B0F1A, 0xC24A2E, new Item.Properties()));
    public static final RegistryObject<EntityType<GrudgeFleshChunkEntity>> GRUDGE_FLESH_CHUNK =
            ENTITY_TYPES.register(
                    "grudge_flesh_chunk",
                    () -> EntityType.Builder.of(GrudgeFleshChunkEntity::new, MobCategory.MISC)
                            .sized(0.35F, 0.35F)
                            .clientTrackingRange(6)
                            .updateInterval(4)
                            .build("grudge_flesh_chunk"));
    public static final RegistryObject<EntityType<GrievewraithEntity>> GRIEVEWRAITH =
            ENTITY_TYPES.register(
                    "grievewraith",
                    () -> EntityType.Builder.of(GrievewraithEntity::new, MobCategory.MONSTER)
                            .sized(0.6F, 2.7F)

                            .clientTrackingRange(10)
                            .build("grievewraith"));
    public static final RegistryObject<ForgeSpawnEggItem> GRIEVEWRAITH_SPAWN_EGG = ITEMS.register(
            "grievewraith_spawn_egg",
            () -> new ForgeSpawnEggItem(GRIEVEWRAITH, 0x3A0A0C, 0x8E1F17, new Item.Properties()));
    public static final RegistryObject<EntityType<AwakenedGrievewraithEntity>>
            AWAKENED_GRIEVEWRAITH = ENTITY_TYPES.register(
                    "awakened_grievewraith",
                    () -> EntityType.Builder.of(AwakenedGrievewraithEntity::new, MobCategory.MONSTER)
                            .sized(0.9F, 4.05F)

                            .clientTrackingRange(10)
                            .build("awakened_grievewraith"));
    public static final RegistryObject<ForgeSpawnEggItem> AWAKENED_GRIEVEWRAITH_SPAWN_EGG = ITEMS.register(
            "awakened_grievewraith_spawn_egg",
            () -> new ForgeSpawnEggItem(AWAKENED_GRIEVEWRAITH, 0x1A0507, 0xC0281F, new Item.Properties()));
    public static final RegistryObject<EntityType<CrimsonRipperEntity>> CRIMSON_RIPPER =
            ENTITY_TYPES.register(
                    "crimson_ripper",
                    () -> EntityType.Builder.of(CrimsonRipperEntity::new, MobCategory.MONSTER)
                            // 用户提供的长臂模型约 4.4 格高，碰撞箱与视高按此匹配。
                            .sized(1.1F, 4.2F)

                            .clientTrackingRange(10)
                            .build("crimson_ripper"));
    public static final RegistryObject<ForgeSpawnEggItem> CRIMSON_RIPPER_SPAWN_EGG = ITEMS.register(
            "crimson_ripper_spawn_egg",
            () -> new ForgeSpawnEggItem(CRIMSON_RIPPER, 0x3A0A0C, 0xC24A2E, new Item.Properties()));
    public static final RegistryObject<EntityType<CrimsonSpitEntity>> CRIMSON_SPIT =
            ENTITY_TYPES.register(
                    "crimson_spit",
                    () -> EntityType.Builder.<CrimsonSpitEntity>of(CrimsonSpitEntity::new, MobCategory.MISC)
                            .sized(0.25F, 0.25F)
                            .clientTrackingRange(4)
                            .updateInterval(10)
                            .build("crimson_spit"));
    public static final RegistryObject<EntityType<BloodHandEntity>> BLOOD_HAND = ENTITY_TYPES.register(
            "blood_hand", () -> EntityType.Builder.<BloodHandEntity>of(BloodHandEntity::new, MobCategory.MISC)
                    .sized(0.8F, 1.2F).clientTrackingRange(8).updateInterval(1).build("blood_hand"));
    public static final RegistryObject<GrudgeEntanglingVineBlock> GRUDGE_ENTANGLING_VINE = BLOCKS.register(
            "grudge_entangling_vine",
            () -> new GrudgeEntanglingVineBlock(BlockBehaviour.Properties.copy(Blocks.VINE)));
    public static final RegistryObject<BlockItem> GRUDGE_ENTANGLING_VINE_ITEM =
            ITEMS.register("grudge_entangling_vine", () -> new BlockItem(GRUDGE_ENTANGLING_VINE.get(), new Item.Properties()));
    public static final RegistryObject<GrudgeFineGrassBlock> GRUDGE_FINE_GRASS = BLOCKS.register(
            "grudge_fine_grass",
            () -> new GrudgeFineGrassBlock(BlockBehaviour.Properties.copy(Blocks.GRASS)));
    public static final RegistryObject<BlockItem> GRUDGE_FINE_GRASS_ITEM =
            ITEMS.register("grudge_fine_grass", () -> new BlockItem(GRUDGE_FINE_GRASS.get(), new Item.Properties()));
    public static final RegistryObject<GrudgeShortGrassBlock> GRUDGE_SHORT_GRASS = BLOCKS.register(
            "grudge_short_grass",
            () -> new GrudgeShortGrassBlock(BlockBehaviour.Properties.copy(Blocks.GRASS)));
    public static final RegistryObject<BlockItem> GRUDGE_SHORT_GRASS_ITEM =
            ITEMS.register("grudge_short_grass", () -> new BlockItem(GRUDGE_SHORT_GRASS.get(), new Item.Properties()));
    public static final RegistryObject<GrudgeThornsBlock> GRUDGE_THORNS = BLOCKS.register(
            "grudge_thorns",
            () -> new GrudgeThornsBlock(BlockBehaviour.Properties.copy(Blocks.DEAD_BUSH)));
    public static final RegistryObject<BlockItem> GRUDGE_THORNS_ITEM =
            ITEMS.register("grudge_thorns", () -> new BlockItem(GRUDGE_THORNS.get(), new Item.Properties()));
    public static final RegistryObject<GrudgeShrineBricksBlock> GRUDGE_SHRINE_BRICKS = BLOCKS.register(
            "grudge_shrine_bricks",
            () -> new GrudgeShrineBricksBlock(BlockBehaviour.Properties.copy(Blocks.SANDSTONE)));
    public static final RegistryObject<BlockItem> GRUDGE_SHRINE_BRICKS_ITEM =
            ITEMS.register("grudge_shrine_bricks", () -> new BlockItem(GRUDGE_SHRINE_BRICKS.get(), new Item.Properties()));
    public static final RegistryObject<DarkErosionReactionVesselBlock> DARK_EROSION_REACTION_VESSEL = BLOCKS.register(
            "dark_erosion_reaction_vessel",
            () -> new DarkErosionReactionVesselBlock(
                    BlockBehaviour.Properties.copy(Blocks.BLAST_FURNACE)
                            .lightLevel(state -> 0)));
    public static final RegistryObject<BlockItem> DARK_EROSION_REACTION_VESSEL_ITEM =
            ITEMS.register("dark_erosion_reaction_vessel", () -> new BlockItem(DARK_EROSION_REACTION_VESSEL.get(), new Item.Properties()));

    // ------------------------------------------------------------------
    // 怨渊海（abyssal grudge sea）相关方块
    // ------------------------------------------------------------------
    public static final RegistryObject<BlightGritBlock> BLIGHTGRIT = BLOCKS.register(
            "blightgrit",
            () -> new BlightGritBlock(BlockBehaviour.Properties.copy(Blocks.SAND)
                    .mapColor(MapColor.COLOR_BLACK)
                    .speedFactor(0.6F)));
    public static final RegistryObject<BlockItem> BLIGHTGRIT_ITEM =
            ITEMS.register("blightgrit", () -> new BlockItem(BLIGHTGRIT.get(), new Item.Properties()));
    public static final RegistryObject<GrievetangleKelpBlock> GRIEVETANGLE_KELP = BLOCKS.register(
            "grievetangle_kelp",
            () -> new GrievetangleKelpBlock(BlockBehaviour.Properties.copy(Blocks.KELP)));
    public static final RegistryObject<BlockItem> GRIEVETANGLE_KELP_ITEM =
            ITEMS.register("grievetangle_kelp", () -> new BlockItem(GRIEVETANGLE_KELP.get(), new Item.Properties()));
    public static final RegistryObject<GrievetangleKelpPlantBlock> GRIEVETANGLE_KELP_PLANT = BLOCKS.register(
            "grievetangle_kelp_plant",
            () -> new GrievetangleKelpPlantBlock(BlockBehaviour.Properties.copy(Blocks.KELP_PLANT)));
    public static final RegistryObject<BlockItem> GRIEVETANGLE_KELP_PLANT_ITEM =
            ITEMS.register("grievetangle_kelp_plant", () -> new BlockItem(GRIEVETANGLE_KELP_PLANT.get(), new Item.Properties()));
    public static final RegistryObject<Block> BLOODMARROW_CORAL_BLOCK = BLOCKS.register(
            "bloodmarrow_coral_block",
            () -> new Block(BlockBehaviour.Properties.copy(Blocks.TUBE_CORAL_BLOCK)
                    .lightLevel(state -> 4)));
    public static final RegistryObject<BlockItem> BLOODMARROW_CORAL_BLOCK_ITEM =
            ITEMS.register("bloodmarrow_coral_block", () -> new BlockItem(BLOODMARROW_CORAL_BLOCK.get(), new Item.Properties()));
    public static final RegistryObject<BaseCoralPlantBlock> BLOODMARROW_CORAL = BLOCKS.register(
            "bloodmarrow_coral",
            () -> new BaseCoralPlantBlock(BlockBehaviour.Properties.copy(Blocks.TUBE_CORAL)
                    .lightLevel(state -> 5)));
    public static final RegistryObject<BlockItem> BLOODMARROW_CORAL_ITEM =
            ITEMS.register("bloodmarrow_coral", () -> new BlockItem(BLOODMARROW_CORAL.get(), new Item.Properties()));
    public static final RegistryObject<BaseCoralFanBlock> BLOODMARROW_CORAL_FAN = BLOCKS.register(
            "bloodmarrow_coral_fan",
            () -> new BaseCoralFanBlock(BlockBehaviour.Properties.copy(Blocks.TUBE_CORAL_FAN)
                    .lightLevel(state -> 5)));
    public static final RegistryObject<BlockItem> BLOODMARROW_CORAL_FAN_ITEM =
            ITEMS.register("bloodmarrow_coral_fan", () -> new BlockItem(BLOODMARROW_CORAL_FAN.get(), new Item.Properties()));
    public static final RegistryObject<DarkErodedLiquidGoldBlock> DARK_ERODED_LIQUID_GOLD_BLOCK = BLOCKS.register(
            "dark_eroded_liquid_gold_block",
            () -> new DarkErodedLiquidGoldBlock(BlockBehaviour.Properties.copy(Blocks.MAGMA_BLOCK)
                    .lightLevel(state -> 12)));
    public static final RegistryObject<BlockItem> DARK_ERODED_LIQUID_GOLD_BLOCK_ITEM =
            ITEMS.register("dark_eroded_liquid_gold_block", () -> new BlockItem(DARK_ERODED_LIQUID_GOLD_BLOCK.get(), new Item.Properties()));

    // ------------------------------------------------------------------
    // 怨渊海新方块（abyssal grudge sea building blocks）
    // ------------------------------------------------------------------
    public static final RegistryObject<GrudgeAbyssalRockBlock> GRUDGE_ABYSSAL_ROCK = BLOCKS.register(
            "grudge_abyssal_rock",
            () -> new GrudgeAbyssalRockBlock(BlockBehaviour.Properties.copy(Blocks.SAND)
                    .mapColor(MapColor.COLOR_BLACK)
                    .sound(SoundType.GRAVEL)
                    .strength(0.6F, 0.6F)));
    public static final RegistryObject<BlockItem> GRUDGE_ABYSSAL_ROCK_ITEM =
            ITEMS.register("grudge_abyssal_rock", () -> new BlockItem(GRUDGE_ABYSSAL_ROCK.get(), new Item.Properties()));

    public static final RegistryObject<DarkErodedSeaCrystalBlock> DARK_ERODED_SEA_CRYSTAL = BLOCKS.register(
            "dark_eroded_sea_crystal",
            () -> new DarkErodedSeaCrystalBlock(BlockBehaviour.Properties.copy(Blocks.STONE)
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(1.5F, 6.0F)
                    .requiresCorrectToolForDrops()));
    public static final RegistryObject<BlockItem> DARK_ERODED_SEA_CRYSTAL_ITEM =
            ITEMS.register("dark_eroded_sea_crystal", () -> new BlockItem(DARK_ERODED_SEA_CRYSTAL.get(), new Item.Properties()));

    public static final RegistryObject<DarkGoldSiltBlock> DARK_GOLD_SILT = BLOCKS.register(
            "dark_gold_silt",
            () -> new DarkGoldSiltBlock(BlockBehaviour.Properties.copy(Blocks.SAND)
                    .mapColor(MapColor.COLOR_BROWN)
                    .sound(SoundType.SAND)
                    .speedFactor(0.85F)));
    public static final RegistryObject<BlockItem> DARK_GOLD_SILT_ITEM =
            ITEMS.register("dark_gold_silt", () -> new BlockItem(DARK_GOLD_SILT.get(), new Item.Properties()));

    public static final RegistryObject<HateveinSeaPickleBlock> HATEVEIN_SEA_PICKLE = BLOCKS.register(
            "hatevein_sea_pickle",
            () -> new HateveinSeaPickleBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .lightLevel(state -> HateveinSeaPickleBlock.isDead(state)
                            ? 0
                            : 3 + 3 * state.getValue(HateveinSeaPickleBlock.PICKLES))
                    .sound(SoundType.SLIME_BLOCK)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY)));
    public static final RegistryObject<BlockItem> HATEVEIN_SEA_PICKLE_ITEM =
            ITEMS.register("hatevein_sea_pickle", () -> new BlockItem(HATEVEIN_SEA_PICKLE.get(), new Item.Properties()));

    public static final RegistryObject<HateveinSeaPickleFeature> HATEVEIN_SEA_PICKLE_FEATURE =
            FEATURES.register("hatevein_sea_pickle",
                    () -> new HateveinSeaPickleFeature(NoneFeatureConfiguration.CODEC));
    public static final RegistryObject<GrievewraithNestFeature> GRIEVEWRAITH_NEST_FEATURE =
            FEATURES.register("grievewraith_nest",
                    () -> new GrievewraithNestFeature(NoneFeatureConfiguration.CODEC));
    public static final RegistryObject<DarkGoldSiltLayerFeature> DARK_GOLD_SILT_LAYER_FEATURE =
            FEATURES.register("dark_gold_silt_layer",
                    () -> new DarkGoldSiltLayerFeature(NoneFeatureConfiguration.CODEC));

    public static final RegistryObject<GrievetangleKelpFeature> GRIEVETANGLE_KELP_FEATURE =
            FEATURES.register("grievetangle_kelp", () -> new GrievetangleKelpFeature(NoneFeatureConfiguration.CODEC));
    public static final RegistryObject<QuicksilverVentFeature> QUICKSILVER_VENT_FEATURE =
            FEATURES.register("quicksilver_vent", () -> new QuicksilverVentFeature(NoneFeatureConfiguration.CODEC));
    public static final RegistryObject<SunkenGrievetempleFeature> SUNKEN_GRIEVETEMPLE_FEATURE =
            FEATURES.register("sunken_grievetemple", () -> new SunkenGrievetempleFeature(NoneFeatureConfiguration.CODEC));
    public static final RegistryObject<BlockEntityType<DarkErosionReactionVesselBlockEntity>>
            DARK_EROSION_REACTION_VESSEL_BE = BLOCK_ENTITY_TYPES.register(
                    "dark_erosion_reaction_vessel",
                    () -> BlockEntityType.Builder.of(
                                    DarkErosionReactionVesselBlockEntity::new,
                                    DARK_EROSION_REACTION_VESSEL.get())
                            .build(null));
    public static final RegistryObject<CreativeModeTab> SPD_TAB = CREATIVE_MODE_TABS.register(
            "spd_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.spd"))
                    .icon(() -> HATEFUL_GRASS_BLOCK_ITEM.get().getDefaultInstance())
                    .withTabsBefore(CreativeModeTabs.NATURAL_BLOCKS)
                    .displayItems((parameters, output) -> {
                        output.accept(HATEFUL_EMERALD_ORE_ITEM.get());
                        output.accept(HATEFUL_REDSTONE_ORE_ITEM.get());
                        output.accept(HATEFUL_DIAMOND_ORE_ITEM.get());
                        output.accept(HATEFUL_IRON_ORE_ITEM.get());
                        output.accept(HATEFUL_LAPIS_ORE_ITEM.get());
                        output.accept(HATEFUL_GOLD_ORE_ITEM.get());
                        output.accept(LINGERING_REGRET_ITEM.get());
                        output.accept(HATEFUL_DIRT_ITEM.get());
                        output.accept(HATEFUL_GRASS_BLOCK_ITEM.get());
                        output.accept(LINGERING_TRACE.get());
                        output.accept(RESONANCE_PROBE.get());
                        output.accept(RESONANCE_VALVE.get());
                        output.accept(GRUDGE_FLESH_JAW_ITEM.get());
                        output.accept(GRUDGE_MARROW_LOG_ITEM.get());
                        output.accept(GRUDGE_MARROW_PLANKS_ITEM.get());
                        output.accept(GRUDGE_MARROW_PLANKS_STAIRS_ITEM.get());
                        output.accept(GRUDGE_MARROW_PLANKS_SLAB_ITEM.get());
                        output.accept(GRUDGE_MARROW_PLANKS_WALL_ITEM.get());
                        output.accept(GRUDGE_MARROW_PLANKS_FENCE_ITEM.get());
                        output.accept(GRUDGE_MARROW_PLANKS_FENCE_GATE_ITEM.get());
                        output.accept(GRUDGE_MARROW_PLANKS_DOOR_ITEM.get());
                        output.accept(GRUDGE_MARROW_PLANKS_TRAPDOOR_ITEM.get());
                        output.accept(GRUDGE_MARROW_PLANKS_BUTTON_ITEM.get());
                        output.accept(GRUDGE_MARROW_PLANKS_PRESSURE_PLATE_ITEM.get());
                        output.accept(GRUDGE_LEAVES_ITEM.get());
                        output.accept(GRUDGE_QUICKSAND_ITEM.get());
                        output.accept(CYST_ITEM.get());
                        output.accept(GRUDGE_ERODED_ROCK_ITEM.get());
                        output.accept(GRUDGE_ERODED_ROCK_STAIRS_ITEM.get());
                        output.accept(GRUDGE_ERODED_ROCK_SLAB_ITEM.get());
                        output.accept(GRUDGE_ERODED_ROCK_WALL_ITEM.get());
                        output.accept(GRUDGE_ERODED_ROCK_FENCE_ITEM.get());
                        output.accept(GRUDGE_ERODED_ROCK_FENCE_GATE_ITEM.get());
                        output.accept(GRUDGE_ERODED_ROCK_DOOR_ITEM.get());
                        output.accept(GRUDGE_ERODED_ROCK_TRAPDOOR_ITEM.get());
                        output.accept(GRUDGE_ERODED_ROCK_BUTTON_ITEM.get());
                        output.accept(GRUDGE_ERODED_ROCK_PRESSURE_PLATE_ITEM.get());
                        output.accept(GRUDGE_ABYSSAL_DEEPSLATE_ITEM.get());
                        output.accept(GRUDGE_SOIL_ITEM.get());
                        output.accept(GRUDGE_STIGMA_ITEM.get());
                        output.accept(RESONANCE_NODE_ITEM.get());
                        output.accept(SCARLET_GRUDGE_ORE_ITEM.get());
                        output.accept(DARK_ERODED_LIQUID_GOLD_RAW.get());
                        output.accept(DARK_ERODED_LIQUID_GOLD.get());
                        output.accept(GRUDGE_CONDENSATE.get());
                        output.accept(GRUDGE_FORGED_POWDER.get());
                        output.accept(GRUDGE_FORGED_INGOT.get());
                        output.accept(GRUDGE_FLEECE.get());
                        output.accept(GRUDGE_BONE_SHARD.get());
                        output.accept(SCYTHE_BLADE_REMAINS.get());
                        output.accept(SHRIVELLED_WING_MEMBRANE.get());
                        output.accept(HATEFIRE_CORE.get());
                        output.accept(GRUDGE_FORGED_AXE.get());
                        output.accept(GRUDGE_FORGED_HOE.get());
                        output.accept(GRUDGE_FORGED_PICKAXE.get());
                        output.accept(GRUDGE_FORGED_SHOVEL.get());
                        output.accept(GRUDGE_FORGED_SWORD.get());
                        output.accept(GRUDGE_BONE_HANDLE.get());
                        output.accept(MOLD_ZOMBIE_SPAWN_EGG.get());
                        output.accept(MOLD_HUSK_SPAWN_EGG.get());
                        output.accept(ABYSSAL_DROWNED_SPAWN_EGG.get());
        output.accept(ACID_GEL_SLIME_SPAWN_EGG.get());
                        output.accept(ABYSSAL_ERODED_SILVERFISH_SPAWN_EGG.get());
                        output.accept(GRUDGE_REMAINS_CRAWLER_SPAWN_EGG.get());
                        output.accept(GRIEVEWRAITH_SPAWN_EGG.get());
                        output.accept(AWAKENED_GRIEVEWRAITH_SPAWN_EGG.get());
                        output.accept(CRIMSON_RIPPER_SPAWN_EGG.get());
                        output.accept(GRUDGE_ENTANGLING_VINE_ITEM.get());
                        output.accept(GRUDGE_FINE_GRASS_ITEM.get());
                        output.accept(GRUDGE_SHORT_GRASS_ITEM.get());
                        output.accept(GRUDGE_THORNS_ITEM.get());
                        output.accept(GRUDGE_SHRINE_BRICKS_ITEM.get());
                        output.accept(DARK_EROSION_REACTION_VESSEL_ITEM.get());
                        output.accept(BLIGHTGRIT_ITEM.get());
                        output.accept(GRIEVETANGLE_KELP_ITEM.get());
                        output.accept(GRIEVETANGLE_KELP_PLANT_ITEM.get());
                        output.accept(BLOODMARROW_CORAL_BLOCK_ITEM.get());
                        output.accept(BLOODMARROW_CORAL_ITEM.get());
                        output.accept(BLOODMARROW_CORAL_FAN_ITEM.get());
                        output.accept(DARK_ERODED_LIQUID_GOLD_BLOCK_ITEM.get());
                        output.accept(GRUDGE_ABYSSAL_ROCK_ITEM.get());
                        output.accept(DARK_ERODED_SEA_CRYSTAL_ITEM.get());
                        output.accept(DARK_GOLD_SILT_ITEM.get());
                        output.accept(HATEVEIN_SEA_PICKLE_ITEM.get());
                        output.accept(PURIFYING_WATER.get());
                        output.accept(GUIDEBOOK.get());
                    })
                    .build());

    public static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, MOD_ID);
    public static final RegistryObject<net.minecraft.world.inventory.MenuType<com.example.spd.menu.ReactionVesselMenu>> REACTION_VESSEL_MENU =
            MENUS.register("reaction_vessel", () -> net.minecraftforge.common.extensions.IForgeMenuType.create(com.example.spd.menu.ReactionVesselMenu::new));

    public Spd() {
        IEventBus modEventBus = net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();
        MENUS.register(modEventBus);
        BLOCKS.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);
        MOB_EFFECTS.register(modEventBus);
        ITEMS.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
        FEATURES.register(modEventBus);
        SpdSounds.register(modEventBus);
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::registerEntityAttributes);
        modEventBus.addListener(this::registerSpawnPlacements);
        MinecraftForge.EVENT_BUS.addListener(this::onLivingIncomingDamage);
        MinecraftForge.EVENT_BUS.addListener(this::onInfectionConversion);

        com.example.spd.network.BloodRainPayloads.register();
        LOGGER.info("SPD initialized");
    }

    /**
     * TerraBlender 的群系区域与地表规则需要在本模组的方块都已注册完成后再登记，因此放在 common setup 阶段执行。
     */
    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            Regions.register(new SpdOverworldRegion());
            SurfaceRuleManager.addSurfaceRules(
                    SurfaceRuleManager.RuleCategory.OVERWORLD,
                    MOD_ID,
                    SpdSurfaceRules.overworldRules());
        });
    }

    private void registerEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(MOLD_ZOMBIE.get(), MoldZombieEntity.createAttributes().build());
        event.put(MOLD_HUSK.get(), MoldHuskEntity.createAttributes().build());
        event.put(GRUDGE_GUARDIAN.get(), GrudgeGuardianEntity.createAttributes().build());
        event.put(ABYSSAL_DROWNED.get(), AbyssalDrownedEntity.createAttributes().build());
        event.put(ACID_GEL_SLIME.get(), AcidGelSlimeEntity.createAttributes().build());
        event.put(
                ABYSSAL_ERODED_SILVERFISH.get(),
                AbyssalErodedSilverfishEntity.createAttributes().build());
        event.put(GRUDGE_REMAINS_CRAWLER.get(), GrudgeRemainsCrawlerEntity.createAttributes().build());
        event.put(GRIEVEWRAITH.get(), GrievewraithEntity.createAttributes().build());
        event.put(AWAKENED_GRIEVEWRAITH.get(), AwakenedGrievewraithEntity.createAttributes().build());
        event.put(CRIMSON_RIPPER.get(), CrimsonRipperEntity.createAttributes().build());
    }

    private void registerSpawnPlacements(SpawnPlacementRegisterEvent event) {
        event.register(
                MOLD_ZOMBIE.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                MoldZombieEntity::checkSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(
                MOLD_HUSK.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                MoldHuskEntity::checkSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(
                ABYSSAL_DROWNED.get(),
                SpawnPlacements.Type.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                AbyssalDrownedEntity::checkSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // 污海守卫：刷在怨渊海边缘的浅水里（IN_WATER + 自己的岸线判据，见 AcidGelSlimeEntity#checkSpawnRules）。
        event.register(
                ACID_GEL_SLIME.get(),
                SpawnPlacements.Type.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                AcidGelSlimeEntity::checkSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(
                GRUDGE_GUARDIAN.get(),
                SpawnPlacements.Type.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                GrudgeGuardianEntity::checkSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(
                ABYSSAL_ERODED_SILVERFISH.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                AbyssalErodedSilverfishEntity::checkSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        event.register(
                GRUDGE_REMAINS_CRAWLER.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                GrudgeRemainsCrawlerEntity::checkSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // 怨骸末影：感染群系、亮度 ≤ 7、Y ≤ 40（设计稿 §4.1）。
        event.register(
                GRIEVEWRAITH.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                GrievewraithEntity::checkSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
        // 赤臂裂口者：感染群系的地面怪，沿用原版怪物的亮度生成规则。
        event.register(
                CRIMSON_RIPPER.get(),
                SpawnPlacements.Type.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                CrimsonRipperEntity::checkSpawnRules,
                SpawnPlacementRegisterEvent.Operation.REPLACE);
    }

    private void onLivingIncomingDamage(LivingHurtEvent event) {
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0.0F) {
            return;
        }

        Entity attackerEntity = event.getSource().getEntity();
        if (!(attackerEntity instanceof LivingEntity)) {
            attackerEntity = event.getSource().getDirectEntity();
        }

        if (attackerEntity instanceof LivingEntity attacker
                && attacker != event.getEntity()
                && attacker.hasEffect(GRUDGE.get())) {
            event.getEntity().addEffect(new MobEffectInstance(HATRED.get(), HatredEffect.DURATION_TICKS));
        }

        // 「脑疝」：命悬一线的感染生物（生命 < 20%）打出的攻击，把受害者打成只会打自己人的疯子
        // （打不到就打自己，见 BrainHerniaEffect）。玩家免疫：既不施加，也就谈不上被它搞死。
        if (attackerEntity instanceof LivingEntity attacker
                && attacker != event.getEntity()
                && SpdPrey.isSpdEntity(attacker)
                && attacker.getHealth() < attacker.getMaxHealth() * BrainHerniaEffect.APPLY_HEALTH_THRESHOLD
                && !(event.getEntity() instanceof Player)) {
            event.getEntity()
                    .addEffect(new MobEffectInstance(
                            BRAIN_HERNIA.get(), BrainHerniaEffect.DURATION_TICKS, 0, false, true, true));
        }

        // 玩家攻击感染生物 → 累积“怨恨值”（GrudgeSense）。怨骸爬噬者已按需求改成"不主动攻击、
        // 见到模组外活体就逃"，因此当前没有 AI 消费这个值，但数值照旧累积，供后续内容读取。
        if (attackerEntity instanceof Player player
                && attackerEntity != event.getEntity()
                && GrudgeSense.isInfectedMob(event.getEntity())) {
            GrudgeSense.addGrudge(player, GrudgeSense.GRUDGE_PER_HIT);
            LivingEntity infected = event.getEntity();
            EntityInfectionState.remember(infected, player, infected.level().getGameTime(), 5);
            if (infected.level() instanceof net.minecraft.server.level.ServerLevel server
                    && SpdPrey.isSpdEntity(infected)) {
                WorldInfectionData.get(server).record(server, infected.blockPosition(), InfectionEvidence.CONFLICT_WITNESSED);
            }
        }

        if (attackerEntity instanceof LivingEntity attacker
                && attacker != event.getEntity()
                && SpdPrey.isSpdEntity(attacker)
                && !(event.getEntity() instanceof Player player && player.hasEffect(PURIFIED.get()))) {
            LivingEntity victim = event.getEntity();
            EntityInfectionState.addExposure(victim, Math.max(1, (int) Math.ceil(event.getAmount())),
                    victim.level().getGameTime());
        }

        if (attackerEntity instanceof LivingEntity attacker
                && attacker != event.getEntity()) {
            BloodRainGameplay.reflectPlayerAttack(event.getEntity(), attacker, event.getAmount());
        }
    }

    private void onInfectionConversion(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || !(victim instanceof net.minecraft.world.entity.Mob)
                || SpdPrey.isSpdEntity(victim)) return;
        Entity killer = event.getSource().getEntity();
        if (!SpdPrey.isSpdEntity(killer)) return;
        WorldInfectionData infection = WorldInfectionData.get((net.minecraft.server.level.ServerLevel) victim.level());
        infection.record((net.minecraft.server.level.ServerLevel) victim.level(), victim.blockPosition(),
                InfectionEvidence.FIRST_CONVERSION);
        infection.changePressure((net.minecraft.server.level.ServerLevel) victim.level(), victim.blockPosition(), 5);
    }
}
