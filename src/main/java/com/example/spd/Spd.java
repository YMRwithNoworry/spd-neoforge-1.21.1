package com.example.spd;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.example.spd.block.HatefulGrassBlock;
import com.example.spd.block.BlightGritBlock;
import com.example.spd.block.DarkErodedLiquidGoldBlock;
import com.example.spd.block.DarkErodedSeaCrystalBlock;
import com.example.spd.block.DarkGoldSiltBlock;
import com.example.spd.block.DarkErosionReactionVesselBlock;
import com.example.spd.block.GeneratorBlock;
import com.example.spd.block.entity.GeneratorBlockEntity;
import com.example.spd.block.LiquidStorageTankBlock;
import com.example.spd.block.RubyClusterBlock;
import com.example.spd.block.LiquidPipeBlock;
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
import com.example.spd.block.entity.LiquidStorageTankBlockEntity;
import com.example.spd.block.entity.RubyClusterBlockEntity;
import com.example.spd.block.entity.LiquidPipeBlockEntity;
import com.example.spd.effect.BleedEffect;
import com.example.spd.effect.BrainHerniaEffect;
import com.example.spd.effect.DrowningGrudgeEffect;
import com.example.spd.effect.ErosionEffect;
import com.example.spd.effect.HysteriaEffect;
import com.example.spd.effect.GrudgeEffect;
import com.example.spd.effect.GrudgeGazeEffect;
import com.example.spd.effect.GrudgeInjectionEffect;
import com.example.spd.effect.HatredEffect;
import com.example.spd.effect.MindErosionEffect;
import com.example.spd.effect.PurifiedEffect;
import com.example.spd.effect.ThirstEffect;
import com.example.spd.effect.WorshipEffect;
import com.example.spd.effect.CorrosionEffect;
import com.example.spd.difficulty.SpdDifficultyGameRules;
import com.example.spd.entity.AbyssalDrownedEntity;
import com.example.spd.entity.BloodHandEntity;
import com.example.spd.entity.AbyssalErodedSilverfishEntity;
import com.example.spd.entity.AwakenedGrievewraithEntity;
import com.example.spd.entity.NewbornBlackHoleEntity;
import com.example.spd.entity.NewbornCageEntity;
import com.example.spd.entity.NewbornEntity;
import com.example.spd.entity.BranchEntity;
import com.example.spd.item.LaboratoryKeycardItem;
import com.example.spd.item.LightningSaltCrystalItem;
import com.example.spd.entity.OriginEntity;
import com.example.spd.entity.CrimsonRipperEntity;
import com.example.spd.entity.CrimsonSpitEntity;
import com.example.spd.entity.GrudgeFlameTornadoEntity;
import com.example.spd.entity.MoldHuskEntity;
import com.example.spd.entity.GrudgeGuardianEntity;
import com.example.spd.entity.CloningChamber;
import com.example.spd.entity.CloneEnergy;
import com.example.spd.entity.CorpseFragmentEntity;
import com.example.spd.item.CloningChamberItem;
import com.example.spd.entity.GrudgeFleshChunkEntity;
import com.example.spd.entity.SpiritEntity;
import com.example.spd.entity.StrangeMosquitoEntity;
import com.example.spd.entity.SoldierEntity;
import com.example.spd.entity.SaltSkeletonEntity;
import com.example.spd.entity.SoldierBolt;
import com.example.spd.item.PatrolSpawnEggItem;
import com.example.spd.entity.gaze.ForgingGazeEntity;
import com.example.spd.entity.gaze.ForgeSpawnEntity;
import com.example.spd.entity.gaze.GazeResentment;
import com.example.spd.entity.GrudgeRemainsCrawlerEntity;
import com.example.spd.entity.GrudgeRemainsSpearEntity;
import com.example.spd.entity.BloodthirstSickleEntity;
import com.example.spd.entity.GrudgeSense;
import com.example.spd.entity.GrievewraithEntity;
import com.example.spd.entity.MoldZombieEntity;
import com.example.spd.entity.ai.SpdPrey;
import com.example.spd.item.GrudgeBoneHandleItem;
import com.example.spd.item.DawnOrbItem;
import com.example.spd.item.ShadowlessOrbItem;
import com.example.spd.item.GrudgeForgedSwordItem;
import com.example.spd.item.GrudgeRemainsSpearItem;
import com.example.spd.item.PureClusterItem;
import com.example.spd.item.BloodthirstSickleItem;
import com.example.spd.item.SaltCrystalArmorItem;
import com.example.spd.item.SaltNunchakuItem;
import com.example.spd.item.SaltCrystalShield;
import com.example.spd.item.GrudgeToolTier;
import com.example.spd.item.PurifyingWaterItem;
import com.example.spd.item.ResonanceProbeItem;
import com.example.spd.infection.EntityInfectionState;
import com.example.spd.infection.InfectionEvidence;
import com.example.spd.infection.WorldInfectionData;
import com.example.spd.worldgen.SpdOverworldRegion;
import com.example.spd.worldgen.SaltCrystalRegion;
import com.example.spd.worldgen.SpdSurfaceRules;
import com.example.spd.worldgen.CystHighlandsFeature;
import com.example.spd.worldgen.RuinedArenaStructure;
import com.example.spd.bunker.BunkerControlBlock;
import com.example.spd.bunker.BunkerControlEntity;
import com.example.spd.bunker.LiftGateBlock;
import com.example.spd.worldgen.BunkerStructure;
import com.example.spd.worldgen.LaboratoryStructure;
import com.example.spd.block.LaboratoryDoorBlock;
import com.example.spd.block.ServerRackBlock;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import com.example.spd.worldgen.SaltCavernsFeature;
import com.example.spd.worldgen.SaltCaveRockFeature;
import com.example.spd.worldgen.DarkGoldSiltLayerFeature;
import com.example.spd.worldgen.GrievetangleKelpFeature;
import com.example.spd.worldgen.GrievewraithNestFeature;
import com.example.spd.worldgen.HateveinSeaPickleFeature;
import com.example.spd.sound.SpdSounds;
import com.example.spd.worldgen.QuicksilverVentFeature;
import com.example.spd.worldgen.SunkenGrievetempleFeature;
import java.util.List;
import java.util.Map;
import com.example.spd.weather.BallLightning;
import com.example.spd.weather.StormDisaster;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.level.block.BaseCoralFanBlock;
import net.minecraft.world.level.block.BaseCoralPlantBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.GlowLichenBlock;
import net.minecraft.world.level.block.IronBarsBlock;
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
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import terrablender.api.Regions;
import terrablender.api.SurfaceRuleManager;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.slf4j.Logger;

@Mod(Spd.MOD_ID)
public final class Spd {
    public static final String MOD_ID = "spd";
    public static final Logger LOGGER = LogUtils.getLogger();

    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, MOD_ID);
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<java.util.UUID>> CLONE_SOURCE =
            ATTACHMENTS.register("clone_source", () -> AttachmentType.builder(() -> net.minecraft.Util.NIL_UUID)
                    .serialize(net.minecraft.core.UUIDUtil.CODEC).sync(net.minecraft.core.UUIDUtil.STREAM_CODEC).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Vec3>> STORM_CENTER =
            ATTACHMENTS.register("storm_center", () -> AttachmentType.builder(() -> StormDisaster.CLEAR)
                    .sync((holder, player) -> holder == player,
                            StreamCodec.of(FriendlyByteBuf::writeVec3, FriendlyByteBuf::readVec3)).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> ACID_RAIN =
            ATTACHMENTS.register("acid_rain", () -> AttachmentType.builder(() -> false).sync(ByteBufCodecs.BOOL).build());
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> SALT_SHIELD =
            ATTACHMENTS.register("salt_shield", () -> AttachmentType.builder(() -> false).sync(ByteBufCodecs.BOOL).build());
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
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
    private static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, MOD_ID);
    private static final DeferredRegister<StructurePieceType> STRUCTURE_PIECES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, MOD_ID);
    private static final DeferredRegister<StructurePlacementType<?>> STRUCTURE_PLACEMENTS =
            DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, MOD_ID);
    public static final DeferredHolder<StructureType<?>, StructureType<RuinedArenaStructure>> RUINED_ARENA =
            STRUCTURE_TYPES.register("ruined_arena", () -> () -> RuinedArenaStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> RUINED_ARENA_PIECE =
            STRUCTURE_PIECES.register("ruined_arena", () -> RuinedArenaStructure.PIECE_TYPE);
    public static final DeferredHolder<StructureType<?>, StructureType<BunkerStructure>> BUNKER =
            STRUCTURE_TYPES.register("bunker", () -> () -> BunkerStructure.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<LaboratoryStructure>> LABORATORY =
            STRUCTURE_TYPES.register("laboratory", () -> () -> LaboratoryStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> LABORATORY_PIECE =
            STRUCTURE_PIECES.register("laboratory", () -> LaboratoryStructure.PIECE_TYPE);
    public static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<RuinedArenaStructure.Placement>> BASIN_PLACEMENT =
            STRUCTURE_PLACEMENTS.register("basin", () -> () -> RuinedArenaStructure.Placement.CODEC);
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, MOD_ID);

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
    public static final DeferredBlock<DropExperienceBlock> HATEFUL_DIAMOND_ORE = BLOCKS.register(
            "hateful_diamond_ore",
            () -> new DropExperienceBlock(
                    UniformInt.of(3, 7),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.DIAMOND_ORE)));
    public static final DeferredItem<BlockItem> HATEFUL_DIAMOND_ORE_ITEM =
            ITEMS.registerSimpleBlockItem("hateful_diamond_ore", HATEFUL_DIAMOND_ORE);
    public static final DeferredBlock<Block> HATEFUL_IRON_ORE = BLOCKS.register(
            "hateful_iron_ore",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE)));
    public static final DeferredItem<BlockItem> HATEFUL_IRON_ORE_ITEM =
            ITEMS.registerSimpleBlockItem("hateful_iron_ore", HATEFUL_IRON_ORE);
    public static final DeferredBlock<DropExperienceBlock> HATEFUL_LAPIS_ORE = BLOCKS.register(
            "hateful_lapis_ore",
            () -> new DropExperienceBlock(
                    UniformInt.of(2, 5),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.LAPIS_ORE)));
    public static final DeferredItem<BlockItem> HATEFUL_LAPIS_ORE_ITEM =
            ITEMS.registerSimpleBlockItem("hateful_lapis_ore", HATEFUL_LAPIS_ORE);
    public static final DeferredBlock<Block> HATEFUL_GOLD_ORE = BLOCKS.register(
            "hateful_gold_ore",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.GOLD_ORE)));
    public static final DeferredItem<BlockItem> HATEFUL_GOLD_ORE_ITEM =
            ITEMS.registerSimpleBlockItem("hateful_gold_ore", HATEFUL_GOLD_ORE);
    public static final DeferredBlock<Block> LINGERING_REGRET = BLOCKS.register(
            "lingering_regret",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)));
    public static final DeferredItem<BlockItem> LINGERING_REGRET_ITEM =
            ITEMS.registerSimpleBlockItem("lingering_regret", LINGERING_REGRET);
    public static final DeferredBlock<Block> HATEFUL_DIRT = BLOCKS.register(
            "hateful_dirt",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DIRT)));
    public static final DeferredItem<BlockItem> HATEFUL_DIRT_ITEM =
            ITEMS.registerSimpleBlockItem("hateful_dirt", HATEFUL_DIRT);
    public static final DeferredBlock<HatefulGrassBlock> HATEFUL_GRASS_BLOCK = BLOCKS.register(
            "hateful_grass_block",
            () -> new HatefulGrassBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GRASS_BLOCK)));
    public static final DeferredItem<BlockItem> HATEFUL_GRASS_BLOCK_ITEM =
            ITEMS.registerSimpleBlockItem("hateful_grass_block", HATEFUL_GRASS_BLOCK);
    public static final DeferredItem<Item> LINGERING_TRACE =
            ITEMS.registerSimpleItem("lingering_trace", new Item.Properties());
    public static final DeferredItem<ResonanceProbeItem> RESONANCE_PROBE = ITEMS.registerItem(
            "resonance_probe", ResonanceProbeItem::new);
    public static final DeferredBlock<GrudgeFleshJawBlock> GRUDGE_FLESH_JAW = BLOCKS.register(
            "grudge_flesh_jaw",
            () -> new GrudgeFleshJawBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)));
    public static final DeferredItem<BlockItem> GRUDGE_FLESH_JAW_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_flesh_jaw", GRUDGE_FLESH_JAW);
    public static final DeferredBlock<RotatedPillarBlock> GRUDGE_MARROW_LOG = BLOCKS.register(
            "grudge_marrow_log",
            () -> new RotatedPillarBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LOG)));
    public static final DeferredItem<BlockItem> GRUDGE_MARROW_LOG_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_marrow_log", GRUDGE_MARROW_LOG);
    // 怨髓木板与木质衍生方块：统一复用怨髓木板贴图，按木制建材映射到各面。
    public static final DeferredBlock<Block> GRUDGE_MARROW_PLANKS = BLOCKS.register(
            "grudge_marrow_planks",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS)));
    public static final DeferredItem<BlockItem> GRUDGE_MARROW_PLANKS_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_marrow_planks", GRUDGE_MARROW_PLANKS);
    public static final DeferredBlock<StairBlock> GRUDGE_MARROW_PLANKS_STAIRS = BLOCKS.register(
            "grudge_marrow_planks_stairs",
            () -> new StairBlock(
                    Blocks.OAK_PLANKS.defaultBlockState(),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_STAIRS)));
    public static final DeferredItem<BlockItem> GRUDGE_MARROW_PLANKS_STAIRS_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_marrow_planks_stairs", GRUDGE_MARROW_PLANKS_STAIRS);
    public static final DeferredBlock<SlabBlock> GRUDGE_MARROW_PLANKS_SLAB = BLOCKS.register(
            "grudge_marrow_planks_slab",
            () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SLAB)));
    public static final DeferredItem<BlockItem> GRUDGE_MARROW_PLANKS_SLAB_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_marrow_planks_slab", GRUDGE_MARROW_PLANKS_SLAB);
    public static final DeferredBlock<WallBlock> GRUDGE_MARROW_PLANKS_WALL = BLOCKS.register(
            "grudge_marrow_planks_wall",
            () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLESTONE_WALL)
                    .sound(SoundType.WOOD)));
    public static final DeferredItem<BlockItem> GRUDGE_MARROW_PLANKS_WALL_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_marrow_planks_wall", GRUDGE_MARROW_PLANKS_WALL);
    public static final DeferredBlock<FenceBlock> GRUDGE_MARROW_PLANKS_FENCE = BLOCKS.register(
            "grudge_marrow_planks_fence",
            () -> new FenceBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE)));
    public static final DeferredItem<BlockItem> GRUDGE_MARROW_PLANKS_FENCE_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_marrow_planks_fence", GRUDGE_MARROW_PLANKS_FENCE);
    public static final DeferredBlock<FenceGateBlock> GRUDGE_MARROW_PLANKS_FENCE_GATE = BLOCKS.register(
            "grudge_marrow_planks_fence_gate",
            () -> new FenceGateBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_FENCE_GATE),
                    SoundEvents.FENCE_GATE_OPEN,
                    SoundEvents.FENCE_GATE_CLOSE));
    public static final DeferredItem<BlockItem> GRUDGE_MARROW_PLANKS_FENCE_GATE_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_marrow_planks_fence_gate", GRUDGE_MARROW_PLANKS_FENCE_GATE);
    public static final DeferredBlock<DoorBlock> GRUDGE_MARROW_PLANKS_DOOR = BLOCKS.register(
            "grudge_marrow_planks_door",
            () -> new DoorBlock(BlockSetType.OAK, BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_DOOR)));
    public static final DeferredItem<BlockItem> GRUDGE_MARROW_PLANKS_DOOR_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_marrow_planks_door", GRUDGE_MARROW_PLANKS_DOOR);
    public static final DeferredBlock<TrapDoorBlock> GRUDGE_MARROW_PLANKS_TRAPDOOR = BLOCKS.register(
            "grudge_marrow_planks_trapdoor",
            () -> new TrapDoorBlock(
                    BlockSetType.OAK,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_TRAPDOOR)));
    public static final DeferredItem<BlockItem> GRUDGE_MARROW_PLANKS_TRAPDOOR_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_marrow_planks_trapdoor", GRUDGE_MARROW_PLANKS_TRAPDOOR);
    public static final DeferredBlock<ButtonBlock> GRUDGE_MARROW_PLANKS_BUTTON = BLOCKS.register(
            "grudge_marrow_planks_button",
            () -> new ButtonBlock(
                    BlockSetType.OAK,
                    30,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_BUTTON)));
    public static final DeferredItem<BlockItem> GRUDGE_MARROW_PLANKS_BUTTON_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_marrow_planks_button", GRUDGE_MARROW_PLANKS_BUTTON);
    public static final DeferredBlock<PressurePlateBlock> GRUDGE_MARROW_PLANKS_PRESSURE_PLATE =
            BLOCKS.register(
                    "grudge_marrow_planks_pressure_plate",
                    () -> new PressurePlateBlock(
                            BlockSetType.OAK,
                            BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PRESSURE_PLATE)));
    public static final DeferredItem<BlockItem> GRUDGE_MARROW_PLANKS_PRESSURE_PLATE_ITEM =
            ITEMS.registerSimpleBlockItem(
                    "grudge_marrow_planks_pressure_plate", GRUDGE_MARROW_PLANKS_PRESSURE_PLATE);
    public static final DeferredBlock<LeavesBlock> GRUDGE_LEAVES = BLOCKS.register(
            "grudge_leaves",
            () -> new LeavesBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES)));
    public static final DeferredItem<BlockItem> GRUDGE_LEAVES_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_leaves", GRUDGE_LEAVES);
    public static final DeferredBlock<GrudgeQuicksandBlock> GRUDGE_QUICKSAND = BLOCKS.register(
            "grudge_quicksand",
            () -> new GrudgeQuicksandBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)));
    public static final DeferredItem<BlockItem> GRUDGE_QUICKSAND_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_quicksand", GRUDGE_QUICKSAND);
    public static final DeferredBlock<Block> CYST = BLOCKS.register(
            "cyst",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)));
    public static final DeferredItem<BlockItem> CYST_ITEM =
            ITEMS.registerSimpleBlockItem("cyst", CYST);
    public static final DeferredBlock<Block> GRUDGE_ERODED_ROCK = BLOCKS.register(
            "grudge_eroded_rock",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)));
    public static final DeferredItem<BlockItem> GRUDGE_ERODED_ROCK_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_eroded_rock", GRUDGE_ERODED_ROCK);
    // 怨蚀石衍生方块：与木质衍生方块一样共用怨蚀岩基础贴图，由资源文件映射到各面。
    public static final DeferredBlock<StairBlock> GRUDGE_ERODED_ROCK_STAIRS = BLOCKS.register(
            "grudge_eroded_rock_stairs",
            () -> new StairBlock(
                    Blocks.STONE.defaultBlockState(),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_STAIRS)));
    public static final DeferredItem<BlockItem> GRUDGE_ERODED_ROCK_STAIRS_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_eroded_rock_stairs", GRUDGE_ERODED_ROCK_STAIRS);
    public static final DeferredBlock<SlabBlock> GRUDGE_ERODED_ROCK_SLAB = BLOCKS.register(
            "grudge_eroded_rock_slab",
            () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_SLAB)));
    public static final DeferredItem<BlockItem> GRUDGE_ERODED_ROCK_SLAB_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_eroded_rock_slab", GRUDGE_ERODED_ROCK_SLAB);
    public static final DeferredBlock<WallBlock> GRUDGE_ERODED_ROCK_WALL = BLOCKS.register(
            "grudge_eroded_rock_wall",
            () -> new WallBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.COBBLESTONE_WALL)));
    public static final DeferredItem<BlockItem> GRUDGE_ERODED_ROCK_WALL_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_eroded_rock_wall", GRUDGE_ERODED_ROCK_WALL);
    public static final DeferredBlock<FenceBlock> GRUDGE_ERODED_ROCK_FENCE = BLOCKS.register(
            "grudge_eroded_rock_fence",
            () -> new FenceBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE).noOcclusion()));
    public static final DeferredItem<BlockItem> GRUDGE_ERODED_ROCK_FENCE_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_eroded_rock_fence", GRUDGE_ERODED_ROCK_FENCE);
    public static final DeferredBlock<FenceGateBlock> GRUDGE_ERODED_ROCK_FENCE_GATE = BLOCKS.register(
            "grudge_eroded_rock_fence_gate",
            () -> new FenceGateBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.STONE).noOcclusion(),
                    SoundEvents.FENCE_GATE_OPEN,
                    SoundEvents.FENCE_GATE_CLOSE));
    public static final DeferredItem<BlockItem> GRUDGE_ERODED_ROCK_FENCE_GATE_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_eroded_rock_fence_gate", GRUDGE_ERODED_ROCK_FENCE_GATE);
    public static final DeferredBlock<DoorBlock> GRUDGE_ERODED_ROCK_DOOR = BLOCKS.register(
            "grudge_eroded_rock_door",
            () -> new DoorBlock(
                    BlockSetType.STONE,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.STONE).noOcclusion()));
    public static final DeferredItem<BlockItem> GRUDGE_ERODED_ROCK_DOOR_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_eroded_rock_door", GRUDGE_ERODED_ROCK_DOOR);
    public static final DeferredBlock<TrapDoorBlock> GRUDGE_ERODED_ROCK_TRAPDOOR = BLOCKS.register(
            "grudge_eroded_rock_trapdoor",
            () -> new TrapDoorBlock(
                    BlockSetType.STONE,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.STONE).noOcclusion()));
    public static final DeferredItem<BlockItem> GRUDGE_ERODED_ROCK_TRAPDOOR_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_eroded_rock_trapdoor", GRUDGE_ERODED_ROCK_TRAPDOOR);
    public static final DeferredBlock<ButtonBlock> GRUDGE_ERODED_ROCK_BUTTON = BLOCKS.register(
            "grudge_eroded_rock_button",
            () -> new ButtonBlock(
                    BlockSetType.STONE,
                    20,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BUTTON)));
    public static final DeferredItem<BlockItem> GRUDGE_ERODED_ROCK_BUTTON_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_eroded_rock_button", GRUDGE_ERODED_ROCK_BUTTON);
    public static final DeferredBlock<PressurePlateBlock> GRUDGE_ERODED_ROCK_PRESSURE_PLATE = BLOCKS.register(
            "grudge_eroded_rock_pressure_plate",
            () -> new PressurePlateBlock(
                    BlockSetType.STONE,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_PRESSURE_PLATE)));
    public static final DeferredItem<BlockItem> GRUDGE_ERODED_ROCK_PRESSURE_PLATE_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_eroded_rock_pressure_plate", GRUDGE_ERODED_ROCK_PRESSURE_PLATE);
    public static final DeferredBlock<Block> GRUDGE_ABYSSAL_DEEPSLATE = BLOCKS.register(
            "grudge_abyssal_deepslate",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE)));
    public static final DeferredItem<BlockItem> GRUDGE_ABYSSAL_DEEPSLATE_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_abyssal_deepslate", GRUDGE_ABYSSAL_DEEPSLATE);
    public static final DeferredBlock<Block> GRUDGE_SOIL = BLOCKS.register(
            "grudge_soil",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.DIRT)));
    public static final DeferredItem<BlockItem> GRUDGE_SOIL_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_soil", GRUDGE_SOIL);
    public static final DeferredBlock<RubyClusterBlock> RUBY_CLUSTER = BLOCKS.register(
            "ruby_cluster", () -> new RubyClusterBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED).strength(1.5F).sound(SoundType.AMETHYST_CLUSTER)
                    .noOcclusion().requiresCorrectToolForDrops().lightLevel(state -> 6)));
    public static final DeferredItem<BlockItem> RUBY_CLUSTER_ITEM =
            ITEMS.registerSimpleBlockItem("ruby_cluster", RUBY_CLUSTER);
    public static final DeferredBlock<Block> SALT_CRYSTAL_BLOCK = BLOCKS.register(
            "salt_crystal_block",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK)
                    .mapColor(MapColor.SNOW)
                    .strength(0.375F, 6.0F)));
    public static final DeferredBlock<RubyClusterBlock> PURE_CLUSTER_BLOCK = BLOCKS.register(
            "pure_cluster", () -> new RubyClusterBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.TERRACOTTA_WHITE).strength(1.5F).sound(SoundType.AMETHYST_CLUSTER)
                    .noOcclusion(), SALT_CRYSTAL_BLOCK));
    public static final DeferredItem<PureClusterItem> PURE_CLUSTER =
            ITEMS.registerItem("pure_cluster", properties -> new PureClusterItem(PURE_CLUSTER_BLOCK.get(), properties));
    public static final DeferredItem<Item> RED_CRYSTAL = ITEMS.registerSimpleItem("red_crystal");
    public static final DeferredItem<SaltNunchakuItem> SALT_NUNCHAKU =
            ITEMS.registerItem("salt_nunchaku", SaltNunchakuItem::new);
    public static final DeferredItem<Item> SALT_CRYSTAL =
            ITEMS.registerSimpleItem("salt_crystal", new Item.Properties());
    public static final DeferredItem<LightningSaltCrystalItem> LIGHTNING_SALT_CRYSTAL =
            ITEMS.registerItem("lightning_salt_crystal", LightningSaltCrystalItem::new, new Item.Properties());
    public static final DeferredItem<BlockItem> SALT_CRYSTAL_BLOCK_ITEM =
            ITEMS.registerSimpleBlockItem("salt_crystal_block", SALT_CRYSTAL_BLOCK);
    public static final DeferredBlock<CarpetBlock> TORN_DOCUMENT = BLOCKS.register(
            "torn_document", () -> new CarpetBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.MOSS_CARPET)
                    .noCollission()));
    public static final DeferredItem<BlockItem> TORN_DOCUMENT_ITEM =
            ITEMS.registerSimpleBlockItem("torn_document", TORN_DOCUMENT);
    public static final DeferredBlock<GlowLichenBlock> NEWBORN_MOLD = BLOCKS.register(
            "newborn_mold", () -> new GlowLichenBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.GLOW_LICHEN)));
    public static final DeferredItem<BlockItem> NEWBORN_MOLD_ITEM =
            ITEMS.registerSimpleBlockItem("newborn_mold", NEWBORN_MOLD);
    public static final DeferredBlock<Block> RUSTED_WALL = BLOCKS.register(
            "rusted_wall", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.BEDROCK)
                    .noLootTable()));
    public static final DeferredItem<BlockItem> RUSTED_WALL_ITEM =
            ITEMS.registerSimpleBlockItem("rusted_wall", RUSTED_WALL);
    public static final DeferredBlock<BunkerControlBlock> BUNKER_CONTROL = BLOCKS.register("bunker_control",
            () -> new BunkerControlBlock(BlockBehaviour.Properties.ofFullCopy(RUSTED_WALL.get()).lightLevel(state -> 7)));
    public static final DeferredBlock<LiftGateBlock> LIFT_GATE = BLOCKS.register("lift_gate",
            () -> new LiftGateBlock(BlockBehaviour.Properties.ofFullCopy(RUSTED_WALL.get())));
    public static final DeferredBlock<BarrelBlock> SUPPLY_CRATE = BLOCKS.register("supply_crate",
            () -> new BarrelBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.BARREL).noLootTable()));
    public static final DeferredBlock<Block> CONVEYOR = BLOCKS.register("conveyor",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(RUSTED_WALL.get())));
    public static final DeferredItem<Item> FIELD_VOUCHER = ITEMS.registerSimpleItem("field_voucher");
    public static final DeferredItem<Item> TECH_VOUCHER = ITEMS.registerSimpleItem("tech_voucher");
    public static final DeferredItem<Item> RESERVE_VOUCHER = ITEMS.registerSimpleItem("reserve_voucher");
    public static final DeferredBlock<Block> HAZARD_BLOCK = BLOCKS.register(
            "hazard_block", () -> new Block(BlockBehaviour.Properties.ofFullCopy(RUSTED_WALL.get())));
    public static final DeferredItem<BlockItem> HAZARD_BLOCK_ITEM =
            ITEMS.registerSimpleBlockItem("hazard_block", HAZARD_BLOCK);
    public static final DeferredBlock<IronBarsBlock> MILITARY_WIRE = BLOCKS.register(
            "military_wire", () -> new IronBarsBlock(BlockBehaviour.Properties.ofFullCopy(RUSTED_WALL.get())
                    .noOcclusion().sound(SoundType.METAL)));
    public static final DeferredItem<BlockItem> MILITARY_WIRE_ITEM =
            ITEMS.registerSimpleBlockItem("military_wire", MILITARY_WIRE);
    public static final DeferredBlock<Block> LABORATORY_BLOCK = BLOCKS.register(
            "laboratory_block", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)
                    .explosionResistance(Blocks.OBSIDIAN.getExplosionResistance())));
    public static final DeferredItem<BlockItem> LABORATORY_BLOCK_ITEM =
            ITEMS.registerSimpleBlockItem("laboratory_block", LABORATORY_BLOCK);
    public static final DeferredBlock<StairBlock> LAB_STAIRS = BLOCKS.register("laboratory_stairs",
            () -> new StairBlock(LABORATORY_BLOCK.get().defaultBlockState(),
                    BlockBehaviour.Properties.ofFullCopy(LABORATORY_BLOCK.get())));
    public static final DeferredBlock<SlabBlock> LAB_SLAB = BLOCKS.register("laboratory_slab",
            () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(LABORATORY_BLOCK.get())));
    public static final DeferredBlock<LaboratoryDoorBlock> LAB_DOOR =
            BLOCKS.register("laboratory_door", LaboratoryDoorBlock::new);
    public static final DeferredBlock<ServerRackBlock> SERVER_BLOCK =
            BLOCKS.register("server_block", ServerRackBlock::new);
    public static final DeferredItem<BlockItem> LAB_STAIRS_ITEM = ITEMS.registerSimpleBlockItem("laboratory_stairs", LAB_STAIRS);
    public static final DeferredItem<BlockItem> LAB_SLAB_ITEM = ITEMS.registerSimpleBlockItem("laboratory_slab", LAB_SLAB);
    public static final DeferredItem<BlockItem> LAB_DOOR_ITEM = ITEMS.registerSimpleBlockItem("laboratory_door", LAB_DOOR);
    public static final DeferredItem<BlockItem> SERVER_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("server_block", SERVER_BLOCK);
    public static final DeferredItem<LaboratoryKeycardItem> LAB_KEYCARD =
            ITEMS.register("laboratory_keycard", () -> new LaboratoryKeycardItem(LaboratoryKeycardItem.Grade.D));
    public static final DeferredItem<LaboratoryKeycardItem> LAB_KEYCARD_C =
            ITEMS.register("laboratory_keycard_c", () -> new LaboratoryKeycardItem(LaboratoryKeycardItem.Grade.C));
    public static final DeferredItem<LaboratoryKeycardItem> LAB_KEYCARD_B =
            ITEMS.register("laboratory_keycard_b", () -> new LaboratoryKeycardItem(LaboratoryKeycardItem.Grade.B));
    public static final DeferredItem<LaboratoryKeycardItem> LAB_KEYCARD_A =
            ITEMS.register("laboratory_keycard_a", () -> new LaboratoryKeycardItem(LaboratoryKeycardItem.Grade.A));
    public static final DeferredBlock<Block> SOLIDIFIED_GRUDGE_REMAINS = BLOCKS.register(
            "solidified_grudge_remains", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.BEDROCK)
                    .noLootTable()));
    public static final DeferredItem<BlockItem> SOLIDIFIED_GRUDGE_REMAINS_ITEM =
            ITEMS.registerSimpleBlockItem("solidified_grudge_remains", SOLIDIFIED_GRUDGE_REMAINS);
    public static final DeferredBlock<Block> MOSS_ORE = BLOCKS.register(
            "moss_ore", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_ORE)));
    public static final DeferredItem<BlockItem> MOSS_ORE_ITEM =
            ITEMS.registerSimpleBlockItem("moss_ore", MOSS_ORE);
    public static final DeferredBlock<Block> JADE_FRACTURE = BLOCKS.register(
            "jade_fracture", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.MOSSY_STONE_BRICKS)));
    public static final DeferredItem<BlockItem> JADE_FRACTURE_ITEM =
            ITEMS.registerSimpleBlockItem("jade_fracture", JADE_FRACTURE);
    public static final DeferredBlock<Block> OLIVE_FRACTURE = BLOCKS.register(
            "olive_fracture", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.CRACKED_STONE_BRICKS)));
    public static final DeferredItem<BlockItem> OLIVE_FRACTURE_ITEM =
            ITEMS.registerSimpleBlockItem("olive_fracture", OLIVE_FRACTURE);
    public static final DeferredBlock<Block> VERDANT_FRACTURE = BLOCKS.register(
            "verdant_fracture", () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE_BRICKS)));
    public static final DeferredItem<BlockItem> VERDANT_FRACTURE_ITEM =
            ITEMS.registerSimpleBlockItem("verdant_fracture", VERDANT_FRACTURE);
    public static final DeferredBlock<StairBlock> MOSS_ORE_STAIRS = BLOCKS.register(
            "moss_ore_stairs", () -> new StairBlock(MOSS_ORE.get().defaultBlockState(),
                    BlockBehaviour.Properties.ofFullCopy(MOSS_ORE.get())));
    public static final DeferredItem<BlockItem> MOSS_ORE_STAIRS_ITEM =
            ITEMS.registerSimpleBlockItem("moss_ore_stairs", MOSS_ORE_STAIRS);
    public static final DeferredBlock<SlabBlock> MOSS_ORE_SLAB = BLOCKS.register(
            "moss_ore_slab", () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(MOSS_ORE.get())));
    public static final DeferredItem<BlockItem> MOSS_ORE_SLAB_ITEM =
            ITEMS.registerSimpleBlockItem("moss_ore_slab", MOSS_ORE_SLAB);
    public static final DeferredBlock<StairBlock> JADE_FRACTURE_STAIRS = BLOCKS.register(
            "jade_fracture_stairs", () -> new StairBlock(JADE_FRACTURE.get().defaultBlockState(),
                    BlockBehaviour.Properties.ofFullCopy(JADE_FRACTURE.get())));
    public static final DeferredItem<BlockItem> JADE_FRACTURE_STAIRS_ITEM =
            ITEMS.registerSimpleBlockItem("jade_fracture_stairs", JADE_FRACTURE_STAIRS);
    public static final DeferredBlock<SlabBlock> JADE_FRACTURE_SLAB = BLOCKS.register(
            "jade_fracture_slab", () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(JADE_FRACTURE.get())));
    public static final DeferredItem<BlockItem> JADE_FRACTURE_SLAB_ITEM =
            ITEMS.registerSimpleBlockItem("jade_fracture_slab", JADE_FRACTURE_SLAB);
    public static final DeferredBlock<StairBlock> OLIVE_FRACTURE_STAIRS = BLOCKS.register(
            "olive_fracture_stairs", () -> new StairBlock(OLIVE_FRACTURE.get().defaultBlockState(),
                    BlockBehaviour.Properties.ofFullCopy(OLIVE_FRACTURE.get())));
    public static final DeferredItem<BlockItem> OLIVE_FRACTURE_STAIRS_ITEM =
            ITEMS.registerSimpleBlockItem("olive_fracture_stairs", OLIVE_FRACTURE_STAIRS);
    public static final DeferredBlock<SlabBlock> OLIVE_FRACTURE_SLAB = BLOCKS.register(
            "olive_fracture_slab", () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(OLIVE_FRACTURE.get())));
    public static final DeferredItem<BlockItem> OLIVE_FRACTURE_SLAB_ITEM =
            ITEMS.registerSimpleBlockItem("olive_fracture_slab", OLIVE_FRACTURE_SLAB);
    public static final DeferredBlock<StairBlock> VERDANT_FRACTURE_STAIRS = BLOCKS.register(
            "verdant_fracture_stairs", () -> new StairBlock(VERDANT_FRACTURE.get().defaultBlockState(),
                    BlockBehaviour.Properties.ofFullCopy(VERDANT_FRACTURE.get())));
    public static final DeferredItem<BlockItem> VERDANT_FRACTURE_STAIRS_ITEM =
            ITEMS.registerSimpleBlockItem("verdant_fracture_stairs", VERDANT_FRACTURE_STAIRS);
    public static final DeferredBlock<SlabBlock> VERDANT_FRACTURE_SLAB = BLOCKS.register(
            "verdant_fracture_slab", () -> new SlabBlock(BlockBehaviour.Properties.ofFullCopy(VERDANT_FRACTURE.get())));
    public static final DeferredItem<BlockItem> VERDANT_FRACTURE_SLAB_ITEM =
            ITEMS.registerSimpleBlockItem("verdant_fracture_slab", VERDANT_FRACTURE_SLAB);
    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SALT_CRYSTAL_ARMOR_MATERIAL =
            ARMOR_MATERIALS.register(
                    "salt_crystal",
                    () -> new ArmorMaterial(
                            Map.of(
                                    ArmorItem.Type.HELMET, 3,
                                    ArmorItem.Type.CHESTPLATE, 8,
                                    ArmorItem.Type.LEGGINGS, 6,
                                    ArmorItem.Type.BOOTS, 3),
                            12,
                            SoundEvents.ARMOR_EQUIP_DIAMOND,
                            () -> Ingredient.of(SALT_CRYSTAL_BLOCK_ITEM.get()),
                            List.of(new ArmorMaterial.Layer(
                                    ResourceLocation.fromNamespaceAndPath(MOD_ID, "salt_crystal"))),
                            2.0F,
                            0.1F));
    public static final DeferredItem<SaltCrystalArmorItem> SALT_CRYSTAL_HELMET = ITEMS.registerItem(
            "salt_crystal_helmet",
            properties -> new SaltCrystalArmorItem(
                    SALT_CRYSTAL_ARMOR_MATERIAL,
                    ArmorItem.Type.HELMET,
                    properties.durability(ArmorItem.Type.HELMET.getDurability(33))));
    public static final DeferredItem<SaltCrystalArmorItem> SALT_CRYSTAL_CHESTPLATE = ITEMS.registerItem(
            "salt_crystal_chestplate",
            properties -> new SaltCrystalArmorItem(
                    SALT_CRYSTAL_ARMOR_MATERIAL,
                    ArmorItem.Type.CHESTPLATE,
                    properties.durability(ArmorItem.Type.CHESTPLATE.getDurability(33))));
    public static final DeferredItem<SaltCrystalArmorItem> SALT_CRYSTAL_LEGGINGS = ITEMS.registerItem(
            "salt_crystal_leggings",
            properties -> new SaltCrystalArmorItem(
                    SALT_CRYSTAL_ARMOR_MATERIAL,
                    ArmorItem.Type.LEGGINGS,
                    properties.durability(ArmorItem.Type.LEGGINGS.getDurability(33))));
    public static final DeferredItem<SaltCrystalArmorItem> SALT_CRYSTAL_BOOTS = ITEMS.registerItem(
            "salt_crystal_boots",
            properties -> new SaltCrystalArmorItem(
                    SALT_CRYSTAL_ARMOR_MATERIAL,
                    ArmorItem.Type.BOOTS,
                    properties.durability(ArmorItem.Type.BOOTS.getDurability(33))));
    public static final DeferredBlock<GrudgeStigmaBlock> GRUDGE_STIGMA = BLOCKS.register(
            "grudge_stigma",
            () -> new GrudgeStigmaBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE)));
    public static final DeferredItem<BlockItem> GRUDGE_STIGMA_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_stigma", GRUDGE_STIGMA);
    public static final DeferredBlock<ResonanceNodeBlock> RESONANCE_NODE = BLOCKS.register(
            "resonance_node",
            () -> new ResonanceNodeBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SCULK_CATALYST)
                    .strength(3.0F, 6.0F)
                    .lightLevel(state -> state.getValue(ResonanceNodeBlock.ACTIVE) ? 6 : 1)));
    public static final DeferredItem<BlockItem> RESONANCE_NODE_ITEM =
            ITEMS.registerSimpleBlockItem("resonance_node", RESONANCE_NODE);
    public static final DeferredBlock<DropExperienceBlock> SCARLET_GRUDGE_ORE = BLOCKS.register(
            "scarlet_grudge_ore",
            () -> new DropExperienceBlock(
                    UniformInt.of(3, 7),
                    BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE)));
    public static final DeferredItem<BlockItem> SCARLET_GRUDGE_ORE_ITEM =
            ITEMS.registerSimpleBlockItem("scarlet_grudge_ore", SCARLET_GRUDGE_ORE);
    public static final DeferredItem<Item> DARK_ERODED_LIQUID_GOLD_RAW =
            ITEMS.registerSimpleItem("dark_eroded_liquid_gold_raw", new Item.Properties());
    public static final DeferredItem<Item> DARK_ERODED_LIQUID_GOLD =
            ITEMS.registerSimpleItem("dark_eroded_liquid_gold", new Item.Properties());
    public static final DeferredItem<Item> GRUDGE_CONDENSATE =
            ITEMS.registerSimpleItem("grudge_condensate", new Item.Properties());
    public static final DeferredItem<Item> GRUDGE_FORGED_POWDER =
            ITEMS.registerSimpleItem("grudge_forged_powder", new Item.Properties());
    public static final DeferredItem<Item> GRUDGE_FORGED_INGOT =
            ITEMS.registerSimpleItem("grudge_forged_ingot", new Item.Properties());
    public static final DeferredItem<Item> GRUDGE_FLEECE =
            ITEMS.registerSimpleItem("grudge_fleece", new Item.Properties());
    // 怨骸末影的专属掉落（设计稿第五节）。
    public static final DeferredItem<Item> GRUDGE_BONE_SHARD =
            ITEMS.registerSimpleItem("grudge_bone_shard", new Item.Properties());
    public static final DeferredItem<Item> SCYTHE_BLADE_REMAINS =
            ITEMS.registerSimpleItem("scythe_blade_remains", new Item.Properties());
    public static final DeferredItem<Item> SHRIVELLED_WING_MEMBRANE =
            ITEMS.registerSimpleItem("shrivelled_wing_membrane", new Item.Properties());
    public static final DeferredItem<Item> HATEFIRE_CORE =
            ITEMS.registerSimpleItem("hatefire_core", new Item.Properties());
    public static final DeferredItem<AxeItem> GRUDGE_FORGED_AXE = ITEMS.registerItem(
            "grudge_forged_axe",
            properties -> new AxeItem(
                    GrudgeToolTier.INSTANCE,
                    properties.attributes(AxeItem.createAttributes(GrudgeToolTier.INSTANCE, 6.0F, -3.1F))));
    public static final DeferredItem<HoeItem> GRUDGE_FORGED_HOE = ITEMS.registerItem(
            "grudge_forged_hoe",
            properties -> new HoeItem(
                    GrudgeToolTier.INSTANCE,
                    properties.attributes(HoeItem.createAttributes(GrudgeToolTier.INSTANCE, -2.0F, -1.0F))));
    public static final DeferredItem<PickaxeItem> GRUDGE_FORGED_PICKAXE = ITEMS.registerItem(
            "grudge_forged_pickaxe",
            properties -> new PickaxeItem(
                    GrudgeToolTier.INSTANCE,
                    properties.attributes(PickaxeItem.createAttributes(GrudgeToolTier.INSTANCE, 1.0F, -2.8F))));
    public static final DeferredItem<ShovelItem> GRUDGE_FORGED_SHOVEL = ITEMS.registerItem(
            "grudge_forged_shovel",
            properties -> new ShovelItem(
                    GrudgeToolTier.INSTANCE,
                    properties.attributes(ShovelItem.createAttributes(GrudgeToolTier.INSTANCE, 1.5F, -3.0F))));
    public static final DeferredItem<GrudgeForgedSwordItem> GRUDGE_FORGED_SWORD = ITEMS.registerItem(
            "grudge_forged_sword",
            properties -> new GrudgeForgedSwordItem(
                    GrudgeToolTier.INSTANCE,
                    properties.attributes(SwordItem.createAttributes(GrudgeToolTier.INSTANCE, 3, -2.4F))));
    public static final DeferredItem<GrudgeRemainsSpearItem> GRUDGE_REMAINS_SPEAR =
            ITEMS.registerItem("grudge_remains_spear", GrudgeRemainsSpearItem::new);
    public static final DeferredItem<BloodthirstSickleItem> BLOODTHIRST_SICKLE = ITEMS.registerItem(
            "bloodthirst_sickle",
            properties -> new BloodthirstSickleItem(properties.durability(3000)));
    public static final DeferredItem<GrudgeBoneHandleItem> GRUDGE_BONE_HANDLE =
            ITEMS.registerItem("grudge_bone_handle", GrudgeBoneHandleItem::new);
    public static final DeferredItem<DawnOrbItem> DAWN_ORB = ITEMS.registerItem(
            "dawn_orb", DawnOrbItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<ShadowlessOrbItem> SHADOWLESS_ORB = ITEMS.registerItem(
            "shadowless_orb", ShadowlessOrbItem::new);
    public static final DeferredHolder<MobEffect, MobEffect> BEWILDERMENT = MOB_EFFECTS.register(
            "bewilderment", () -> new MobEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0xAF78CE) {});
    public static final DeferredHolder<MobEffect, MobEffect> PARALYSIS = MOB_EFFECTS.register(
            "paralysis", () -> new MobEffect(net.minecraft.world.effect.MobEffectCategory.HARMFUL, 0x70DBFF) {});
    public static final DeferredHolder<MobEffect, GazeResentment> FURNACE_RESENTMENT =
            MOB_EFFECTS.register("furnace_resentment", GazeResentment::new);
    public static final DeferredHolder<MobEffect, MobEffect> FORGE_FRACTURE =
            MOB_EFFECTS.register("forge_fracture", GazeResentment::fracture);
    public static final DeferredHolder<MobEffect, HysteriaEffect> HYSTERIA = MOB_EFFECTS.register(
            "hysteria",
            HysteriaEffect::new);
    public static final DeferredHolder<MobEffect, GrudgeEffect> GRUDGE = MOB_EFFECTS.register(
            "grudge",
            GrudgeEffect::new);
    public static final DeferredHolder<MobEffect, HatredEffect> HATRED = MOB_EFFECTS.register(
            "hatred",
            HatredEffect::new);
    public static final DeferredHolder<MobEffect, ThirstEffect> THIRST = MOB_EFFECTS.register(
            "thirst",
            ThirstEffect::new);
    public static final DeferredHolder<MobEffect, DrowningGrudgeEffect> DROWNING_GRUDGE = MOB_EFFECTS.register(
            "drowning_grudge",
            DrowningGrudgeEffect::new);
    public static final DeferredHolder<MobEffect, PurifiedEffect> PURIFIED = MOB_EFFECTS.register(
            "purified",
            PurifiedEffect::new);
    public static final DeferredHolder<MobEffect, GrudgeInjectionEffect> GRUDGE_INJECTION = MOB_EFFECTS.register(
            "grudge_injection",
            GrudgeInjectionEffect::new);
    public static final DeferredHolder<MobEffect, GrudgeGazeEffect> GRUDGE_GAZE = MOB_EFFECTS.register(
            "grudge_gaze",
            GrudgeGazeEffect::new);
    public static final DeferredHolder<MobEffect, MindErosionEffect> MIND_EROSION = MOB_EFFECTS.register(
            "mind_erosion",
            MindErosionEffect::new);
    public static final DeferredHolder<MobEffect, ErosionEffect> EROSION = MOB_EFFECTS.register(
            "erosion",
            ErosionEffect::new);
    public static final DeferredHolder<MobEffect, BleedEffect> BLEED = MOB_EFFECTS.register(
            "bleed",
            BleedEffect::new);
    /**
     * 脑疝：只剩两成血的感染生物打出的攻击，会把受害者的脑子打穿 —— 它接下来只会打自己人，
     * 打不到就把自己耗死。施加点见 {@code onLivingIncomingDamage}，规则见 {@link BrainHerniaEffect}。
     */
    public static final DeferredHolder<MobEffect, BrainHerniaEffect> BRAIN_HERNIA = MOB_EFFECTS.register(
            "brain_hernia",
            BrainHerniaEffect::new);
    public static final DeferredHolder<MobEffect, CorrosionEffect> CORROSION =
            MOB_EFFECTS.register("corrosion", CorrosionEffect::new);
    public static final DeferredHolder<MobEffect, WorshipEffect> WORSHIP = MOB_EFFECTS.register(
            "worship",
            WorshipEffect::new);
    public static final DeferredItem<PurifyingWaterItem> PURIFYING_WATER = ITEMS.registerItem(
            "purifying_water",
            PurifyingWaterItem::new,
            new Item.Properties().stacksTo(1));
    public static final DeferredHolder<EntityType<?>, EntityType<CloningChamber>> CLONING_CHAMBER =
            ENTITY_TYPES.register("cloning_chamber", () -> EntityType.Builder.of(CloningChamber::new, MobCategory.MISC)
                    .sized(1, 3).eyeHeight(1.5F).clientTrackingRange(8).build("cloning_chamber"));
    public static final DeferredItem<CloningChamberItem> CLONING_CHAMBER_ITEM =
            ITEMS.registerItem("cloning_chamber", CloningChamberItem::new, new Item.Properties().stacksTo(16));
    public static final DeferredHolder<EntityType<?>, EntityType<CloneEnergy>> CLONE_ENERGY =
            ENTITY_TYPES.register("clone_energy", () -> EntityType.Builder.of(CloneEnergy::new, MobCategory.MISC)
                    .sized(.25F, .25F).eyeHeight(0).updateInterval(1).clientTrackingRange(8).build("clone_energy"));
    public static final DeferredHolder<EntityType<?>, EntityType<MoldZombieEntity>> MOLD_ZOMBIE = ENTITY_TYPES.register(
            "mold_zombie",
            () -> EntityType.Builder.of(MoldZombieEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(8)
                    .build("mold_zombie"));
    public static final DeferredItem<DeferredSpawnEggItem> MOLD_ZOMBIE_SPAWN_EGG = ITEMS.register(
            "mold_zombie_spawn_egg",
            () -> new DeferredSpawnEggItem(MOLD_ZOMBIE, 0x3C4438, 0x8F7354, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<MoldHuskEntity>> MOLD_HUSK = ENTITY_TYPES.register(
            "mold_husk",
            () -> EntityType.Builder.of(MoldHuskEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .eyeHeight(1.74F)
                    .clientTrackingRange(8)
                    .build("mold_husk"));
    public static final DeferredItem<DeferredSpawnEggItem> MOLD_HUSK_SPAWN_EGG = ITEMS.register(
            "mold_husk_spawn_egg",
            () -> new DeferredSpawnEggItem(MOLD_HUSK, 0x3A271E, 0x5EC9C7, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<AbyssalDrownedEntity>> ABYSSAL_DROWNED =
            ENTITY_TYPES.register(
                    "abyssal_drowned",
                    () -> EntityType.Builder.of(AbyssalDrownedEntity::new, MobCategory.MONSTER)
                            // Match the custom model's approximately 16x35 pixel footprint.
                            .sized(1.0F, 2.2F)
                            .eyeHeight(1.9F)
                            .clientTrackingRange(8)
                            .build("abyssal_drowned"));
    public static final DeferredItem<DeferredSpawnEggItem> ABYSSAL_DROWNED_SPAWN_EGG = ITEMS.register(
            "abyssal_drowned_spawn_egg",
            () -> new DeferredSpawnEggItem(ABYSSAL_DROWNED, 0x263C48, 0x6D8F92, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<GrudgeGuardianEntity>> GRUDGE_GUARDIAN =
            ENTITY_TYPES.register(
                    "grudge_guardian",
                    () -> EntityType.Builder.of(GrudgeGuardianEntity::new, MobCategory.MONSTER)
                            .sized(1.0F, 2.2F)
                            .eyeHeight(1.9F)
                            .clientTrackingRange(8)
                            .build("grudge_guardian"));
    public static final DeferredHolder<EntityType<?>, EntityType<AbyssalErodedSilverfishEntity>>
            ABYSSAL_ERODED_SILVERFISH = ENTITY_TYPES.register(
                    "abyssal_eroded_silverfish",
                    () -> EntityType.Builder.of(AbyssalErodedSilverfishEntity::new, MobCategory.MONSTER)
                            .sized(0.4F, 0.3F)
                            .clientTrackingRange(8)
                            .updateInterval(3)
                            .build("abyssal_eroded_silverfish"));
    public static final DeferredItem<DeferredSpawnEggItem> ABYSSAL_ERODED_SILVERFISH_SPAWN_EGG = ITEMS.register(
            "abyssal_eroded_silverfish_spawn_egg",
            () -> new DeferredSpawnEggItem(
                    ABYSSAL_ERODED_SILVERFISH,
                    0x241D32,
                    0x6E385E,
                    new Item.Properties()));
    public static final DeferredItem<Item> PLANT_DEW =
            ITEMS.registerSimpleItem("plant_dew", new Item.Properties().stacksTo(16));
    public static final DeferredHolder<EntityType<?>, EntityType<StrangeMosquitoEntity>> STRANGE_MOSQUITO =
            ENTITY_TYPES.register("strange_mosquito", () -> EntityType.Builder.of(StrangeMosquitoEntity::new, MobCategory.CREATURE)
                    .sized(.6F, .65F).eyeHeight(.42F).clientTrackingRange(8).updateInterval(2).build("strange_mosquito"));
    public static final DeferredItem<DeferredSpawnEggItem> STRANGE_MOSQUITO_SPAWN_EGG = ITEMS.register(
            "strange_mosquito_spawn_egg",
            () -> new DeferredSpawnEggItem(STRANGE_MOSQUITO, 0x33243D, 0xBE86FA, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<SpiritEntity>> SPIRIT = ENTITY_TYPES.register(
            "spirit", () -> EntityType.Builder.of(SpiritEntity::new, MobCategory.CREATURE)
                    .sized(0.55F, 0.68F).eyeHeight(0.42F).clientTrackingRange(8).updateInterval(1).build("spirit"));
    public static final DeferredItem<DeferredSpawnEggItem> SPIRIT_SPAWN_EGG = ITEMS.register(
            "spirit_spawn_egg",
            () -> new DeferredSpawnEggItem(SPIRIT, 0x201923, 0x53FF99, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<SaltSkeletonEntity>> SALT_SKELETON = ENTITY_TYPES.register(
            "salt_skeleton", () -> EntityType.Builder.of(SaltSkeletonEntity::new, MobCategory.MONSTER)
                    .sized(.6F, 1.99F).eyeHeight(1.74F).clientTrackingRange(10).build("salt_skeleton"));
    public static final DeferredHolder<EntityType<?>, EntityType<SoldierBolt>> SALT_ARROW = ENTITY_TYPES.register(
            "salt_arrow", () -> EntityType.Builder.<SoldierBolt>of(SoldierBolt::new, MobCategory.MISC)
                    .sized(.5F, .5F).clientTrackingRange(8).updateInterval(1).build("salt_arrow"));
    public static final DeferredItem<DeferredSpawnEggItem> SALT_SKELETON_SPAWN_EGG = ITEMS.register(
            "salt_skeleton_spawn_egg",
            () -> new DeferredSpawnEggItem(SALT_SKELETON, 0xDCE2E3, 0x85BDCE, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<SoldierEntity>> SOLDIER = ENTITY_TYPES.register(
            "soldier", () -> EntityType.Builder.of(SoldierEntity::new, MobCategory.MONSTER)
                    .sized(.72F, 2F).eyeHeight(1.72F).clientTrackingRange(10).updateInterval(2).build("soldier"));
    public static final DeferredHolder<EntityType<?>, EntityType<SoldierBolt>> SOLDIER_BOLT = ENTITY_TYPES.register(
            "soldier_bolt", () -> EntityType.Builder.<SoldierBolt>of(SoldierBolt::new, MobCategory.MISC)
                    .sized(.5F, .5F).clientTrackingRange(8).updateInterval(1).build("soldier_bolt"));
    public static final DeferredItem<PatrolSpawnEggItem> PATROL_SPAWN_EGG = ITEMS.register(
            "patrol_spawn_egg", () -> new PatrolSpawnEggItem(new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> SOLDIER_SPAWN_EGG = ITEMS.register(
            "soldier_spawn_egg",
            () -> new DeferredSpawnEggItem(SOLDIER, 0x181922, 0xAC242C, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<ForgingGazeEntity>> FORGING_GAZE =
            ENTITY_TYPES.register("forging_gaze", () -> EntityType.Builder.of(ForgingGazeEntity::new, MobCategory.MONSTER)
                    .sized(9.6F, 26F).eyeHeight(13.78F).fireImmune().clientTrackingRange(14)
                    .updateInterval(2).build("forging_gaze"));
    public static final DeferredHolder<EntityType<?>, EntityType<ForgeSpawnEntity>> FORGE_SPAWN =
            ENTITY_TYPES.register("forge_spawn", () -> EntityType.Builder.of(ForgeSpawnEntity::new, MobCategory.MONSTER)
                    .sized(.85F, .7F).fireImmune().clientTrackingRange(8).build("forge_spawn"));
    public static final DeferredItem<DeferredSpawnEggItem> FORGING_GAZE_SPAWN_EGG = ITEMS.register(
            "forging_gaze_spawn_egg", () -> new DeferredSpawnEggItem(FORGING_GAZE, 0x18131C, 0xB81832, new Item.Properties()));
    public static final DeferredItem<DeferredSpawnEggItem> FORGE_SPAWN_EGG = ITEMS.register(
            "forge_spawn_spawn_egg", () -> new DeferredSpawnEggItem(FORGE_SPAWN, 0x272031, 0xED672F, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<GrudgeRemainsCrawlerEntity>>
            GRUDGE_REMAINS_CRAWLER = ENTITY_TYPES.register(
                    "grudge_remains_crawler",
                    () -> EntityType.Builder.of(GrudgeRemainsCrawlerEntity::new, MobCategory.MONSTER)
                            // Match the custom model's approximately 24x13 pixel footprint.
                            .sized(1.5F, 0.8F)
                            .clientTrackingRange(8)
                            .updateInterval(3)
                            .build("grudge_remains_crawler"));
    public static final DeferredItem<DeferredSpawnEggItem> GRUDGE_REMAINS_CRAWLER_SPAWN_EGG = ITEMS.register(
            "grudge_remains_crawler_spawn_egg",
            () -> new DeferredSpawnEggItem(GRUDGE_REMAINS_CRAWLER, 0x6B0F1A, 0xC24A2E, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<CorpseFragmentEntity>> CORPSE_FRAGMENT =
            ENTITY_TYPES.register("corpse_fragment",
                    () -> EntityType.Builder.of(CorpseFragmentEntity::new, MobCategory.MISC)
                            .sized(0.48F, 0.38F).clientTrackingRange(8).updateInterval(1)
                            .build("corpse_fragment"));
    public static final DeferredHolder<EntityType<?>, EntityType<GrudgeFleshChunkEntity>> GRUDGE_FLESH_CHUNK =
            ENTITY_TYPES.register(
                    "grudge_flesh_chunk",
                    () -> EntityType.Builder.of(GrudgeFleshChunkEntity::new, MobCategory.MISC)
                            .sized(0.35F, 0.35F)
                            .clientTrackingRange(6)
                            .updateInterval(4)
                            .build("grudge_flesh_chunk"));
    public static final DeferredHolder<EntityType<?>, EntityType<GrievewraithEntity>> GRIEVEWRAITH =
            ENTITY_TYPES.register(
                    "grievewraith",
                    () -> EntityType.Builder.of(GrievewraithEntity::new, MobCategory.MONSTER)
                            .sized(0.6F, 3.6F)
                            .eyeHeight(3.25F)
                            .build("grievewraith"));
    public static final DeferredItem<DeferredSpawnEggItem> GRIEVEWRAITH_SPAWN_EGG = ITEMS.register(
            "grievewraith_spawn_egg",
            () -> new DeferredSpawnEggItem(GRIEVEWRAITH, 0x3A0A0C, 0x8E1F17, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<AwakenedGrievewraithEntity>>
            AWAKENED_GRIEVEWRAITH = ENTITY_TYPES.register(
                    "awakened_grievewraith",
                    () -> EntityType.Builder.of(AwakenedGrievewraithEntity::new, MobCategory.MONSTER)
                            // Shared model dimensions; getScale() applies the awakened 1.5× to box and eye height.
                            .sized(0.6F, 3.6F)
                            .eyeHeight(3.25F)
                            .clientTrackingRange(10)
                            .build("awakened_grievewraith"));
    public static final DeferredItem<DeferredSpawnEggItem> AWAKENED_GRIEVEWRAITH_SPAWN_EGG = ITEMS.register(
            "awakened_grievewraith_spawn_egg",
            () -> new DeferredSpawnEggItem(AWAKENED_GRIEVEWRAITH, 0x1A0507, 0xC0281F, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<CrimsonRipperEntity>> CRIMSON_RIPPER =
            ENTITY_TYPES.register(
                    "crimson_ripper",
                    () -> EntityType.Builder.of(CrimsonRipperEntity::new, MobCategory.MONSTER)
                            // 用户提供的长臂模型约 4.4 格高，碰撞箱与视高按此匹配。
                            .sized(1.1F, 4.2F)
                            .eyeHeight(3.4F)
                            .clientTrackingRange(10)
                            .build("crimson_ripper"));
    public static final DeferredItem<DeferredSpawnEggItem> CRIMSON_RIPPER_SPAWN_EGG = ITEMS.register(
            "crimson_ripper_spawn_egg",
            () -> new DeferredSpawnEggItem(CRIMSON_RIPPER, 0x3A0A0C, 0xC24A2E, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<CrimsonSpitEntity>> CRIMSON_SPIT =
            ENTITY_TYPES.register(
                    "crimson_spit",
                    () -> EntityType.Builder.<CrimsonSpitEntity>of(CrimsonSpitEntity::new, MobCategory.MISC)
                            .sized(0.25F, 0.25F)
                            .clientTrackingRange(4)
                            .updateInterval(10)
                            .build("crimson_spit"));
    public static final DeferredHolder<EntityType<?>, EntityType<BranchEntity>> BRANCH = ENTITY_TYPES.register(
            "branch", () -> EntityType.Builder.of(BranchEntity::new, MobCategory.MONSTER)
                    .sized(3.2F, 2.8F).eyeHeight(1.6F).clientTrackingRange(10).updateInterval(1).build("branch"));
    public static final DeferredItem<DeferredSpawnEggItem> BRANCH_SPAWN_EGG = ITEMS.register(
            "branch_spawn_egg", () -> new DeferredSpawnEggItem(BRANCH, 0x291F42, 0x95ECFF, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<OriginEntity>> ORIGIN = ENTITY_TYPES.register(
            "origin", () -> EntityType.Builder.of(OriginEntity::new, MobCategory.MONSTER)
                    .sized(1.0F, 2.2F)
                    .eyeHeight(1.75F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .build("origin"));
    public static final DeferredItem<DeferredSpawnEggItem> ORIGIN_SPAWN_EGG = ITEMS.register(
            "origin_spawn_egg", () -> new DeferredSpawnEggItem(ORIGIN, 0x24212A, 0x842735, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<NewbornEntity>> NEWBORN =
            ENTITY_TYPES.register(
                    "newborn",
                    () -> EntityType.Builder.of(NewbornEntity::new, MobCategory.MONSTER)
                            .sized(1.0F, 2.7F)
                            .eyeHeight(2.3F)
                            .clientTrackingRange(10)
                            .build("newborn"));
    public static final DeferredItem<DeferredSpawnEggItem> NEWBORN_SPAWN_EGG = ITEMS.register(
            "newborn_spawn_egg",
            () -> new DeferredSpawnEggItem(NEWBORN, 0x17151A, 0xA32638, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<NewbornCageEntity>> NEWBORN_CAGE =
            ENTITY_TYPES.register("newborn_cage",
                    () -> EntityType.Builder.<NewbornCageEntity>of(NewbornCageEntity::new, MobCategory.MISC)
                            .sized(4.0F, 3.0F)
                            .eyeHeight(0.0F)
                            .clientTrackingRange(8)
                            .noSave()
                            .noSummon()
                            .build("newborn_cage"));
    public static final DeferredHolder<EntityType<?>, EntityType<NewbornBlackHoleEntity>> NEWBORN_BLACK_HOLE =
            ENTITY_TYPES.register("newborn_black_hole",
                    () -> EntityType.Builder.<NewbornBlackHoleEntity>of(NewbornBlackHoleEntity::new, MobCategory.MISC)
                            .sized(3.0F, 3.0F)
                            .eyeHeight(0.0F)
                            .clientTrackingRange(8)
                            .noSave()
                            .noSummon()
                            .build("newborn_black_hole"));
    public static final DeferredHolder<EntityType<?>, EntityType<NewbornBlackHoleEntity>> GRUDGE_REMAINS_BLACK_HOLE =
            ENTITY_TYPES.register("grudge_remains_black_hole",
                    () -> EntityType.Builder.<NewbornBlackHoleEntity>of(NewbornBlackHoleEntity::new, MobCategory.MISC)
                            .sized(1.5F, 1.5F)
                            .eyeHeight(0.0F)
                            .clientTrackingRange(6)
                            .noSave()
                            .noSummon()
                            .build("grudge_remains_black_hole"));
    public static final DeferredHolder<EntityType<?>, EntityType<GrudgeRemainsSpearEntity>> GRUDGE_REMAINS_SPEAR_PROJECTILE =
            ENTITY_TYPES.register("thrown_grudge_remains_spear",
                    () -> EntityType.Builder.<GrudgeRemainsSpearEntity>of(GrudgeRemainsSpearEntity::new, MobCategory.MISC)
                            .sized(0.3F, 0.3F)
                            .clientTrackingRange(8)
                            .updateInterval(1)
                            .noSave()
                            .noSummon()
                            .build("thrown_grudge_remains_spear"));
    public static final DeferredHolder<EntityType<?>, EntityType<BloodthirstSickleEntity>> BLOODTHIRST_SICKLE_PROJECTILE =
            ENTITY_TYPES.register("bloodthirst_sickle_projectile",
                    () -> EntityType.Builder.<BloodthirstSickleEntity>of(BloodthirstSickleEntity::new, MobCategory.MISC)
                            .sized(0.45F, 0.45F)
                            .clientTrackingRange(8)
                            .updateInterval(1)
                            .noSave()
                            .noSummon()
                            .build("bloodthirst_sickle_projectile"));
    public static final DeferredHolder<EntityType<?>, EntityType<BallLightning>> BALL_LIGHTNING =
            ENTITY_TYPES.register("ball_lightning", () -> EntityType.Builder.of(BallLightning::new, MobCategory.MISC)
                    .sized(1.5F, 1.5F).eyeHeight(.75F).clientTrackingRange(12).updateInterval(2)
                    .noSave().build("ball_lightning"));
    public static final DeferredHolder<EntityType<?>, EntityType<GrudgeFlameTornadoEntity>> GRUDGE_FLAME_TORNADO =
            ENTITY_TYPES.register(
                    "grudge_flame_tornado",
                    () -> EntityType.Builder.<GrudgeFlameTornadoEntity>of(GrudgeFlameTornadoEntity::new, MobCategory.MISC)
                            .sized(0.8F, 2.6F)
                            .eyeHeight(0.05F)
                            .clientTrackingRange(64)
                            .updateInterval(1)
                            .build("grudge_flame_tornado"));
    public static final DeferredHolder<EntityType<?>, EntityType<BloodHandEntity>> BLOOD_HAND = ENTITY_TYPES.register(
            "blood_hand",
            () -> EntityType.Builder.<BloodHandEntity>of(BloodHandEntity::new, MobCategory.MISC)
                    .sized(0.8F, 1.2F)
                    .clientTrackingRange(8)
                    .updateInterval(1)
                    .build("blood_hand"));
    public static final DeferredBlock<GrudgeEntanglingVineBlock> GRUDGE_ENTANGLING_VINE = BLOCKS.register(
            "grudge_entangling_vine",
            () -> new GrudgeEntanglingVineBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.VINE)));
    public static final DeferredItem<BlockItem> GRUDGE_ENTANGLING_VINE_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_entangling_vine", GRUDGE_ENTANGLING_VINE);
    public static final DeferredBlock<GrudgeFineGrassBlock> GRUDGE_FINE_GRASS = BLOCKS.register(
            "grudge_fine_grass",
            () -> new GrudgeFineGrassBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SHORT_GRASS)));
    public static final DeferredItem<BlockItem> GRUDGE_FINE_GRASS_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_fine_grass", GRUDGE_FINE_GRASS);
    public static final DeferredBlock<GrudgeShortGrassBlock> GRUDGE_SHORT_GRASS = BLOCKS.register(
            "grudge_short_grass",
            () -> new GrudgeShortGrassBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SHORT_GRASS)));
    public static final DeferredItem<BlockItem> GRUDGE_SHORT_GRASS_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_short_grass", GRUDGE_SHORT_GRASS);
    public static final DeferredBlock<GrudgeThornsBlock> GRUDGE_THORNS = BLOCKS.register(
            "grudge_thorns",
            () -> new GrudgeThornsBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.DEAD_BUSH)));
    public static final DeferredItem<BlockItem> GRUDGE_THORNS_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_thorns", GRUDGE_THORNS);
    public static final DeferredBlock<GrudgeShrineBricksBlock> GRUDGE_SHRINE_BRICKS = BLOCKS.register(
            "grudge_shrine_bricks",
            () -> new GrudgeShrineBricksBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SANDSTONE)));
    public static final DeferredItem<BlockItem> GRUDGE_SHRINE_BRICKS_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_shrine_bricks", GRUDGE_SHRINE_BRICKS);
    public static final DeferredItem<Item> BATTERY_PACK = ITEMS.registerSimpleItem("battery_pack");
    public static final DeferredItem<Item> NUT_BOLT = ITEMS.registerSimpleItem("nut_bolt");
    public static final DeferredItem<Item> STEEL_PLATE = ITEMS.registerSimpleItem("steel_plate");
    public static final DeferredItem<Item> WIRE = ITEMS.registerSimpleItem("wire");
    public static final DeferredBlock<GeneratorBlock> GENERATOR = BLOCKS.register("generator",
            () -> new GeneratorBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion()));
    public static final DeferredItem<BlockItem> GENERATOR_ITEM =
            ITEMS.registerSimpleBlockItem("generator", GENERATOR);
    public static final DeferredBlock<DarkErosionReactionVesselBlock> DARK_EROSION_REACTION_VESSEL = BLOCKS.register(
            "dark_erosion_reaction_vessel",
            () -> new DarkErosionReactionVesselBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.BLAST_FURNACE)
                            .lightLevel(state -> 0)));
    public static final DeferredItem<BlockItem> DARK_EROSION_REACTION_VESSEL_ITEM =
            ITEMS.registerSimpleBlockItem("dark_erosion_reaction_vessel", DARK_EROSION_REACTION_VESSEL);
    public static final DeferredBlock<LiquidStorageTankBlock> LIQUID_STORAGE_TANK = BLOCKS.register(
            "liquid_storage_tank",
            () -> new LiquidStorageTankBlock(
                    BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK)
                            .strength(3.5F, 6.0F)));
    public static final DeferredItem<BlockItem> LIQUID_STORAGE_TANK_ITEM =
            ITEMS.registerSimpleBlockItem("liquid_storage_tank", LIQUID_STORAGE_TANK);
    public static final DeferredBlock<LiquidPipeBlock> LIQUID_PIPE = BLOCKS.register(
            "liquid_pipe",
            () -> new LiquidPipeBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.COPPER_BLOCK)
                    .strength(2.0F, 3.0F)));
    public static final DeferredItem<BlockItem> LIQUID_PIPE_ITEM =
            ITEMS.registerSimpleBlockItem("liquid_pipe", LIQUID_PIPE);

    // ------------------------------------------------------------------
    // 怨渊海（abyssal grudge sea）相关方块
    // ------------------------------------------------------------------
    public static final DeferredBlock<BlightGritBlock> BLIGHTGRIT = BLOCKS.register(
            "blightgrit",
            () -> new BlightGritBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)
                    .mapColor(MapColor.COLOR_BLACK)
                    .speedFactor(0.6F)));
    public static final DeferredItem<BlockItem> BLIGHTGRIT_ITEM =
            ITEMS.registerSimpleBlockItem("blightgrit", BLIGHTGRIT);
    public static final DeferredBlock<GrievetangleKelpBlock> GRIEVETANGLE_KELP = BLOCKS.register(
            "grievetangle_kelp",
            () -> new GrievetangleKelpBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.KELP)));
    public static final DeferredItem<BlockItem> GRIEVETANGLE_KELP_ITEM =
            ITEMS.registerSimpleBlockItem("grievetangle_kelp", GRIEVETANGLE_KELP);
    public static final DeferredBlock<GrievetangleKelpPlantBlock> GRIEVETANGLE_KELP_PLANT = BLOCKS.register(
            "grievetangle_kelp_plant",
            () -> new GrievetangleKelpPlantBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.KELP_PLANT)));
    public static final DeferredItem<BlockItem> GRIEVETANGLE_KELP_PLANT_ITEM =
            ITEMS.registerSimpleBlockItem("grievetangle_kelp_plant", GRIEVETANGLE_KELP_PLANT);
    public static final DeferredBlock<Block> BLOODMARROW_CORAL_BLOCK = BLOCKS.register(
            "bloodmarrow_coral_block",
            () -> new Block(BlockBehaviour.Properties.ofFullCopy(Blocks.TUBE_CORAL_BLOCK)
                    .lightLevel(state -> 4)));
    public static final DeferredItem<BlockItem> BLOODMARROW_CORAL_BLOCK_ITEM =
            ITEMS.registerSimpleBlockItem("bloodmarrow_coral_block", BLOODMARROW_CORAL_BLOCK);
    public static final DeferredBlock<BaseCoralPlantBlock> BLOODMARROW_CORAL = BLOCKS.register(
            "bloodmarrow_coral",
            () -> new BaseCoralPlantBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.TUBE_CORAL)
                    .lightLevel(state -> 5)));
    public static final DeferredItem<BlockItem> BLOODMARROW_CORAL_ITEM =
            ITEMS.registerSimpleBlockItem("bloodmarrow_coral", BLOODMARROW_CORAL);
    public static final DeferredBlock<BaseCoralFanBlock> BLOODMARROW_CORAL_FAN = BLOCKS.register(
            "bloodmarrow_coral_fan",
            () -> new BaseCoralFanBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.TUBE_CORAL_FAN)
                    .lightLevel(state -> 5)));
    public static final DeferredItem<BlockItem> BLOODMARROW_CORAL_FAN_ITEM =
            ITEMS.registerSimpleBlockItem("bloodmarrow_coral_fan", BLOODMARROW_CORAL_FAN);
    public static final DeferredBlock<DarkErodedLiquidGoldBlock> DARK_ERODED_LIQUID_GOLD_BLOCK = BLOCKS.register(
            "dark_eroded_liquid_gold_block",
            () -> new DarkErodedLiquidGoldBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.MAGMA_BLOCK)
                    .lightLevel(state -> 12)));
    public static final DeferredItem<BlockItem> DARK_ERODED_LIQUID_GOLD_BLOCK_ITEM =
            ITEMS.registerSimpleBlockItem("dark_eroded_liquid_gold_block", DARK_ERODED_LIQUID_GOLD_BLOCK);

    // ------------------------------------------------------------------
    // 怨渊海新方块（abyssal grudge sea building blocks）
    // ------------------------------------------------------------------
    public static final DeferredBlock<GrudgeAbyssalRockBlock> GRUDGE_ABYSSAL_ROCK = BLOCKS.register(
            "grudge_abyssal_rock",
            () -> new GrudgeAbyssalRockBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)
                    .mapColor(MapColor.COLOR_BLACK)
                    .sound(SoundType.GRAVEL)
                    .strength(0.6F, 0.6F)));
    public static final DeferredItem<BlockItem> GRUDGE_ABYSSAL_ROCK_ITEM =
            ITEMS.registerSimpleBlockItem("grudge_abyssal_rock", GRUDGE_ABYSSAL_ROCK);

    public static final DeferredBlock<DarkErodedSeaCrystalBlock> DARK_ERODED_SEA_CRYSTAL = BLOCKS.register(
            "dark_eroded_sea_crystal",
            () -> new DarkErodedSeaCrystalBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STONE)
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(1.5F, 6.0F)
                    .requiresCorrectToolForDrops()));
    public static final DeferredItem<BlockItem> DARK_ERODED_SEA_CRYSTAL_ITEM =
            ITEMS.registerSimpleBlockItem("dark_eroded_sea_crystal", DARK_ERODED_SEA_CRYSTAL);

    public static final DeferredBlock<DarkGoldSiltBlock> DARK_GOLD_SILT = BLOCKS.register(
            "dark_gold_silt",
            () -> new DarkGoldSiltBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.SAND)
                    .mapColor(MapColor.COLOR_BROWN)
                    .sound(SoundType.SAND)
                    .speedFactor(0.85F)));
    public static final DeferredItem<BlockItem> DARK_GOLD_SILT_ITEM =
            ITEMS.registerSimpleBlockItem("dark_gold_silt", DARK_GOLD_SILT);

    public static final DeferredBlock<HateveinSeaPickleBlock> HATEVEIN_SEA_PICKLE = BLOCKS.register(
            "hatevein_sea_pickle",
            () -> new HateveinSeaPickleBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .lightLevel(state -> HateveinSeaPickleBlock.isDead(state)
                            ? 0
                            : 3 + 3 * state.getValue(HateveinSeaPickleBlock.PICKLES))
                    .sound(SoundType.SLIME_BLOCK)
                    .noOcclusion()
                    .pushReaction(PushReaction.DESTROY)));
    public static final DeferredItem<BlockItem> HATEVEIN_SEA_PICKLE_ITEM =
            ITEMS.registerSimpleBlockItem("hatevein_sea_pickle", HATEVEIN_SEA_PICKLE);

    public static final DeferredHolder<Feature<?>, HateveinSeaPickleFeature> HATEVEIN_SEA_PICKLE_FEATURE =
            FEATURES.register("hatevein_sea_pickle",
                    () -> new HateveinSeaPickleFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, GrievewraithNestFeature> GRIEVEWRAITH_NEST_FEATURE =
            FEATURES.register("grievewraith_nest",
                    () -> new GrievewraithNestFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, DarkGoldSiltLayerFeature> DARK_GOLD_SILT_LAYER_FEATURE =
            FEATURES.register("dark_gold_silt_layer",
                    () -> new DarkGoldSiltLayerFeature(NoneFeatureConfiguration.CODEC));

    public static final DeferredHolder<Feature<?>, GrievetangleKelpFeature> GRIEVETANGLE_KELP_FEATURE =
            FEATURES.register("grievetangle_kelp", () -> new GrievetangleKelpFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, QuicksilverVentFeature> QUICKSILVER_VENT_FEATURE =
            FEATURES.register("quicksilver_vent", () -> new QuicksilverVentFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, SunkenGrievetempleFeature> SUNKEN_GRIEVETEMPLE_FEATURE =
            FEATURES.register("sunken_grievetemple", () -> new SunkenGrievetempleFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, CystHighlandsFeature> CYST_HIGHLANDS_FEATURE =
            FEATURES.register("cyst_highlands", () -> new CystHighlandsFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, SaltCavernsFeature> SALT_CAVERNS_FEATURE =
            FEATURES.register("salt_caverns", () -> new SaltCavernsFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<Feature<?>, SaltCaveRockFeature> SALT_CAVE_ROCK_FEATURE =
            FEATURES.register("salt_cave_rock", () -> new SaltCaveRockFeature(NoneFeatureConfiguration.CODEC));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RubyClusterBlockEntity>> RUBY_CLUSTER_BE =
            BLOCK_ENTITY_TYPES.register("ruby_cluster",
                    () -> BlockEntityType.Builder.of(RubyClusterBlockEntity::new, RUBY_CLUSTER.get(), PURE_CLUSTER_BLOCK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BunkerControlEntity>> BUNKER_CONTROL_BE =
            BLOCK_ENTITY_TYPES.register("bunker_control",
                    () -> BlockEntityType.Builder.of(BunkerControlEntity::new, BUNKER_CONTROL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GeneratorBlockEntity>> GENERATOR_BE =
            BLOCK_ENTITY_TYPES.register("generator",
                    () -> BlockEntityType.Builder.of(GeneratorBlockEntity::new, GENERATOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DarkErosionReactionVesselBlockEntity>>
            DARK_EROSION_REACTION_VESSEL_BE = BLOCK_ENTITY_TYPES.register(
                    "dark_erosion_reaction_vessel",
                    () -> BlockEntityType.Builder.of(
                                    DarkErosionReactionVesselBlockEntity::new,
                                    DARK_EROSION_REACTION_VESSEL.get())
                            .build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LiquidStorageTankBlockEntity>>
            LIQUID_STORAGE_TANK_BE = BLOCK_ENTITY_TYPES.register(
                    "liquid_storage_tank",
                    () -> BlockEntityType.Builder.of(
                                    LiquidStorageTankBlockEntity::new,
                                    LIQUID_STORAGE_TANK.get())
                            .build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LiquidPipeBlockEntity>>
            LIQUID_PIPE_BE = BLOCK_ENTITY_TYPES.register(
                    "liquid_pipe",
                    () -> BlockEntityType.Builder.of(LiquidPipeBlockEntity::new, LIQUID_PIPE.get())
                            .build(null));
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> SPD_TAB = CREATIVE_MODE_TABS.register(
            "spd_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.spd"))
                    .icon(() -> HATEFUL_GRASS_BLOCK_ITEM.get().getDefaultInstance())
                    .withTabsBefore(CreativeModeTabs.NATURAL_BLOCKS)
                    .displayItems((parameters, output) -> {
                        output.accept(HATEFUL_EMERALD_ORE_ITEM);
                        output.accept(HATEFUL_REDSTONE_ORE_ITEM);
                        output.accept(HATEFUL_DIAMOND_ORE_ITEM);
                        output.accept(HATEFUL_IRON_ORE_ITEM);
                        output.accept(HATEFUL_LAPIS_ORE_ITEM);
                        output.accept(HATEFUL_GOLD_ORE_ITEM);
                        output.accept(LINGERING_REGRET_ITEM);
                        output.accept(HATEFUL_DIRT_ITEM);
                        output.accept(HATEFUL_GRASS_BLOCK_ITEM);
                        output.accept(LINGERING_TRACE);
                        output.accept(RESONANCE_PROBE);
                        output.accept(GRUDGE_FLESH_JAW_ITEM);
                        output.accept(GRUDGE_MARROW_LOG_ITEM);
                        output.accept(GRUDGE_MARROW_PLANKS_ITEM);
                        output.accept(GRUDGE_MARROW_PLANKS_STAIRS_ITEM);
                        output.accept(GRUDGE_MARROW_PLANKS_SLAB_ITEM);
                        output.accept(GRUDGE_MARROW_PLANKS_WALL_ITEM);
                        output.accept(GRUDGE_MARROW_PLANKS_FENCE_ITEM);
                        output.accept(GRUDGE_MARROW_PLANKS_FENCE_GATE_ITEM);
                        output.accept(GRUDGE_MARROW_PLANKS_DOOR_ITEM);
                        output.accept(GRUDGE_MARROW_PLANKS_TRAPDOOR_ITEM);
                        output.accept(GRUDGE_MARROW_PLANKS_BUTTON_ITEM);
                        output.accept(GRUDGE_MARROW_PLANKS_PRESSURE_PLATE_ITEM);
                        output.accept(GRUDGE_LEAVES_ITEM);
                        output.accept(GRUDGE_QUICKSAND_ITEM);
                        output.accept(CYST_ITEM);
                        output.accept(GRUDGE_ERODED_ROCK_ITEM);
                        output.accept(GRUDGE_ERODED_ROCK_STAIRS_ITEM);
                        output.accept(GRUDGE_ERODED_ROCK_SLAB_ITEM);
                        output.accept(GRUDGE_ERODED_ROCK_WALL_ITEM);
                        output.accept(GRUDGE_ERODED_ROCK_FENCE_ITEM);
                        output.accept(GRUDGE_ERODED_ROCK_FENCE_GATE_ITEM);
                        output.accept(GRUDGE_ERODED_ROCK_DOOR_ITEM);
                        output.accept(GRUDGE_ERODED_ROCK_TRAPDOOR_ITEM);
                        output.accept(GRUDGE_ERODED_ROCK_BUTTON_ITEM);
                        output.accept(GRUDGE_ERODED_ROCK_PRESSURE_PLATE_ITEM);
                        output.accept(GRUDGE_ABYSSAL_DEEPSLATE_ITEM);
                        output.accept(GRUDGE_SOIL_ITEM);
                        output.accept(SALT_CRYSTAL);
                        output.accept(LIGHTNING_SALT_CRYSTAL);
                        output.accept(RUBY_CLUSTER_ITEM);
                        output.accept(RED_CRYSTAL);
                        output.accept(PURE_CLUSTER);
                        output.accept(SALT_CRYSTAL_BLOCK_ITEM);
                        output.accept(LABORATORY_BLOCK_ITEM);
                        output.accept(RUSTED_WALL_ITEM);
                        output.accept(HAZARD_BLOCK_ITEM);
                        output.accept(MILITARY_WIRE_ITEM);
                        output.accept(NEWBORN_MOLD_ITEM);
                        output.accept(TORN_DOCUMENT_ITEM);
                        output.accept(LAB_STAIRS_ITEM);
                        output.accept(LAB_SLAB_ITEM);
                        output.accept(LAB_DOOR_ITEM);
                        output.accept(FIELD_VOUCHER);
                        output.accept(TECH_VOUCHER);
                        output.accept(RESERVE_VOUCHER);
                        output.accept(LAB_KEYCARD);
                        output.accept(LAB_KEYCARD_C);
                        output.accept(LAB_KEYCARD_B);
                        output.accept(LAB_KEYCARD_A);
                        output.accept(SERVER_BLOCK_ITEM);
                        output.accept(SOLIDIFIED_GRUDGE_REMAINS_ITEM);
                        output.accept(MOSS_ORE_ITEM);
                        output.accept(JADE_FRACTURE_ITEM);
                        output.accept(OLIVE_FRACTURE_ITEM);
                        output.accept(VERDANT_FRACTURE_ITEM);
                        output.accept(MOSS_ORE_STAIRS_ITEM);
                        output.accept(MOSS_ORE_SLAB_ITEM);
                        output.accept(JADE_FRACTURE_STAIRS_ITEM);
                        output.accept(JADE_FRACTURE_SLAB_ITEM);
                        output.accept(OLIVE_FRACTURE_STAIRS_ITEM);
                        output.accept(OLIVE_FRACTURE_SLAB_ITEM);
                        output.accept(VERDANT_FRACTURE_STAIRS_ITEM);
                        output.accept(VERDANT_FRACTURE_SLAB_ITEM);
                        output.accept(GRUDGE_STIGMA_ITEM);
                        output.accept(RESONANCE_NODE_ITEM);
                        output.accept(SCARLET_GRUDGE_ORE_ITEM);
                        output.accept(DARK_ERODED_LIQUID_GOLD_RAW);
                        output.accept(DARK_ERODED_LIQUID_GOLD);
                        output.accept(GRUDGE_CONDENSATE);
                        output.accept(GRUDGE_FORGED_POWDER);
                        output.accept(GRUDGE_FORGED_INGOT);
                        output.accept(GRUDGE_FLEECE);
                        output.accept(GRUDGE_BONE_SHARD);
                        output.accept(SCYTHE_BLADE_REMAINS);
                        output.accept(SHRIVELLED_WING_MEMBRANE);
                        output.accept(HATEFIRE_CORE);
                        output.accept(GRUDGE_FORGED_AXE);
                        output.accept(GRUDGE_FORGED_HOE);
                        output.accept(GRUDGE_FORGED_PICKAXE);
                        output.accept(GRUDGE_FORGED_SHOVEL);
                        output.accept(GRUDGE_FORGED_SWORD);
                        output.accept(GRUDGE_REMAINS_SPEAR);
                        output.accept(BLOODTHIRST_SICKLE);
                        output.accept(SALT_NUNCHAKU);
                        output.accept(SALT_CRYSTAL_HELMET);
                        output.accept(SALT_CRYSTAL_CHESTPLATE);
                        output.accept(SALT_CRYSTAL_LEGGINGS);
                        output.accept(SALT_CRYSTAL_BOOTS);
                        output.accept(GRUDGE_BONE_HANDLE);
                        output.accept(DAWN_ORB);
                        output.accept(SHADOWLESS_ORB);
                        output.accept(MOLD_ZOMBIE_SPAWN_EGG);
                        output.accept(MOLD_HUSK_SPAWN_EGG);
                        output.accept(ABYSSAL_DROWNED_SPAWN_EGG);
                        output.accept(ABYSSAL_ERODED_SILVERFISH_SPAWN_EGG);
                        output.accept(PLANT_DEW);
                        output.accept(STRANGE_MOSQUITO_SPAWN_EGG);
                        output.accept(SPIRIT_SPAWN_EGG);
                        output.accept(SOLDIER_SPAWN_EGG);
                        output.accept(SALT_SKELETON_SPAWN_EGG);
                        output.accept(PATROL_SPAWN_EGG);
                        output.accept(FORGING_GAZE_SPAWN_EGG);
                        output.accept(FORGE_SPAWN_EGG);
                        output.accept(GRUDGE_REMAINS_CRAWLER_SPAWN_EGG);
                        output.accept(GRIEVEWRAITH_SPAWN_EGG);
                        output.accept(AWAKENED_GRIEVEWRAITH_SPAWN_EGG);
                        output.accept(CRIMSON_RIPPER_SPAWN_EGG);
                        output.accept(NEWBORN_SPAWN_EGG);
                        output.accept(BRANCH_SPAWN_EGG);
                        output.accept(ORIGIN_SPAWN_EGG);
                        output.accept(GRUDGE_ENTANGLING_VINE_ITEM);
                        output.accept(GRUDGE_FINE_GRASS_ITEM);
                        output.accept(GRUDGE_SHORT_GRASS_ITEM);
                        output.accept(GRUDGE_THORNS_ITEM);
                        output.accept(GRUDGE_SHRINE_BRICKS_ITEM);
                        output.accept(CLONING_CHAMBER_ITEM);
                        output.accept(GENERATOR_ITEM);
                        output.accept(BATTERY_PACK);
                        output.accept(NUT_BOLT);
                        output.accept(STEEL_PLATE);
                        output.accept(WIRE);
                        output.accept(DARK_EROSION_REACTION_VESSEL_ITEM);
                        output.accept(LIQUID_STORAGE_TANK_ITEM);
                        output.accept(LIQUID_PIPE_ITEM);
                        output.accept(BLIGHTGRIT_ITEM);
                        output.accept(GRIEVETANGLE_KELP_ITEM);
                        output.accept(GRIEVETANGLE_KELP_PLANT_ITEM);
                        output.accept(BLOODMARROW_CORAL_BLOCK_ITEM);
                        output.accept(BLOODMARROW_CORAL_ITEM);
                        output.accept(BLOODMARROW_CORAL_FAN_ITEM);
                        output.accept(DARK_ERODED_LIQUID_GOLD_BLOCK_ITEM);
                        output.accept(GRUDGE_ABYSSAL_ROCK_ITEM);
                        output.accept(DARK_ERODED_SEA_CRYSTAL_ITEM);
                        output.accept(DARK_GOLD_SILT_ITEM);
                        output.accept(HATEVEIN_SEA_PICKLE_ITEM);
                        output.accept(PURIFYING_WATER);
                    })
                    .build());

    public Spd(IEventBus modEventBus, ModContainer modContainer) {
        SpdDifficultyGameRules.register();
        BLOCKS.register(modEventBus);
        ARMOR_MATERIALS.register(modEventBus);
        ATTACHMENTS.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);
        MOB_EFFECTS.register(modEventBus);
        ITEMS.register(modEventBus);
        // 旧存档的剑斧以字符串保存晶石 ID。仅兼容读取，避免整个物品栈解码失败。
        DeferredRegister<DataComponentType<?>> legacyComponents =
                DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, MOD_ID);
        legacyComponents.register("socket_crystal", () -> DataComponentType.<String>builder()
                .persistent(Codec.STRING).build());
        legacyComponents.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);
        BLOCK_ENTITY_TYPES.register(modEventBus);
        FEATURES.register(modEventBus);
        STRUCTURE_TYPES.register(modEventBus);
        STRUCTURE_PIECES.register(modEventBus);
        STRUCTURE_PLACEMENTS.register(modEventBus);
        SpdSounds.register(modEventBus);
        modEventBus.addListener((BlockEntityTypeAddBlocksEvent event) ->
                event.modify(BlockEntityType.BARREL, SUPPLY_CRATE.get()));
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(this::registerEntityAttributes);
        modEventBus.addListener(this::registerSpawnPlacements);
        NeoForge.EVENT_BUS.addListener(this::onLivingIncomingDamage);

        LOGGER.info("SPD initialized");
    }

    /**
     * TerraBlender 的群系区域与地表规则需要在本模组的方块都已注册完成后再登记，因此放在 common setup 阶段执行。
     */
    private void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            PatrolSpawnEggItem.registerDispenser();
            Regions.register(new SpdOverworldRegion());
            Regions.register(new SaltCrystalRegion());
            SurfaceRuleManager.addSurfaceRules(
                    SurfaceRuleManager.RuleCategory.OVERWORLD,
                    MOD_ID,
                    SpdSurfaceRules.overworldRules());
        });
    }

    private void registerEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(CLONING_CHAMBER.get(), CloningChamber.createAttributes().build());
        event.put(MOLD_ZOMBIE.get(), MoldZombieEntity.createAttributes().build());
        event.put(MOLD_HUSK.get(), MoldHuskEntity.createAttributes().build());
        event.put(GRUDGE_GUARDIAN.get(), GrudgeGuardianEntity.createAttributes().build());
        event.put(ABYSSAL_DROWNED.get(), AbyssalDrownedEntity.createAttributes().build());
        event.put(
                ABYSSAL_ERODED_SILVERFISH.get(),
                AbyssalErodedSilverfishEntity.createAttributes().build());
        event.put(STRANGE_MOSQUITO.get(), StrangeMosquitoEntity.createAttributes().build());
        event.put(SPIRIT.get(), SpiritEntity.createAttributes().build());
        event.put(SALT_SKELETON.get(), SaltSkeletonEntity.createAttributes().build());
        event.put(SOLDIER.get(), SoldierEntity.createAttributes().build());
        event.put(FORGING_GAZE.get(), ForgingGazeEntity.createAttributes().build());
        event.put(FORGE_SPAWN.get(), ForgeSpawnEntity.createAttributes().build());
        event.put(GRUDGE_REMAINS_CRAWLER.get(), GrudgeRemainsCrawlerEntity.createAttributes().build());
        event.put(GRIEVEWRAITH.get(), GrievewraithEntity.createAttributes().build());
        event.put(AWAKENED_GRIEVEWRAITH.get(), AwakenedGrievewraithEntity.createAttributes().build());
        event.put(CRIMSON_RIPPER.get(), CrimsonRipperEntity.createAttributes().build());
        event.put(NEWBORN.get(), NewbornEntity.createAttributes().build());
        event.put(BRANCH.get(), BranchEntity.createAttributes().build());
        event.put(ORIGIN.get(), OriginEntity.createAttributes().build());
    }

    private void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(SALT_SKELETON.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, SaltSkeletonEntity::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(
                MOLD_ZOMBIE.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                MoldZombieEntity::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(
                MOLD_HUSK.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                MoldHuskEntity::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(
                ABYSSAL_DROWNED.get(),
                SpawnPlacementTypes.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                AbyssalDrownedEntity::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(
                GRUDGE_GUARDIAN.get(),
                SpawnPlacementTypes.IN_WATER,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                GrudgeGuardianEntity::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(
                ABYSSAL_ERODED_SILVERFISH.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                AbyssalErodedSilverfishEntity::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(
                GRUDGE_REMAINS_CRAWLER.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                GrudgeRemainsCrawlerEntity::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        // 怨骸末影：主世界黑暗区域、Y ≤ 40（设计稿 §4.1）。
        event.register(
                GRIEVEWRAITH.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                GrievewraithEntity::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(
                BRANCH.get(), SpawnPlacementTypes.NO_RESTRICTIONS, Heightmap.Types.WORLD_SURFACE,
                BranchEntity::checkSpawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE);
        event.register(
                ORIGIN.get(),
                SpawnPlacementTypes.NO_RESTRICTIONS,
                Heightmap.Types.WORLD_SURFACE,
                OriginEntity::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
        // 赤臂裂口者：主世界地面怪，沿用原版怪物的亮度生成规则。
        event.register(
                CRIMSON_RIPPER.get(),
                SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                CrimsonRipperEntity::checkSpawnRules,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    private void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity().level().isClientSide || event.getAmount() <= 0.0F) {
            return;
        }

        if (event.getSource().is(SaltCrystalShield.CONTACT)) {
            // Contact pulses must not give the mob a fresh melee invulnerability window.
            event.setInvulnerabilityTicks(event.getEntity().invulnerableTime);
            return;
        }
        if (event.getEntity() instanceof Player player && (SpiritEntity.intercept(player, event.getSource())
                || SaltCrystalShield.intercept(player, event.getSource()))) {
            event.setCanceled(true);
            return;
        }

        Entity attackerEntity = event.getSource().getEntity();
        if (!(attackerEntity instanceof LivingEntity)) {
            attackerEntity = event.getSource().getDirectEntity();
        }

        if (attackerEntity instanceof LivingEntity attacker
                && attacker != event.getEntity()
                && attacker.hasEffect(GRUDGE)) {
            event.getEntity().addEffect(new MobEffectInstance(HATRED, HatredEffect.DURATION_TICKS));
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
                            BRAIN_HERNIA, BrainHerniaEffect.DURATION_TICKS, 0, false, true, true));
        }

        // 玩家攻击感染生物 → 累积“怨恨值”（GrudgeSense）。怨骸爬噬者已按需求改成"不主动攻击、
        // 见到模组外活体就逃"，因此当前没有 AI 消费这个值，但数值照旧累积，供后续内容读取。
        if (attackerEntity instanceof Player player
                && attackerEntity != event.getEntity()
                && GrudgeSense.isInfectedMob(event.getEntity())) {
            GrudgeSense.addGrudge(player, GrudgeSense.GRUDGE_PER_HIT);
            if (event.getEntity() instanceof LivingEntity infected) {
                EntityInfectionState.remember(infected, player, infected.level().getGameTime(), 5);
                if (infected.level() instanceof net.minecraft.server.level.ServerLevel server
                        && SpdPrey.isSpdEntity(infected)) {
                    WorldInfectionData.get(server).record(server, infected.blockPosition(), InfectionEvidence.CONFLICT_WITNESSED);
                }
            }
        }

        if (attackerEntity instanceof LivingEntity attacker
                && attacker != event.getEntity()
                && SpdPrey.isSpdEntity(attacker)
                && event.getEntity() instanceof LivingEntity victim
                && !(victim instanceof Player player && player.hasEffect(PURIFIED))) {
            EntityInfectionState.addExposure(victim, Math.max(1, (int) Math.ceil(event.getAmount())),
                    victim.level().getGameTime());
        }
    }
}
