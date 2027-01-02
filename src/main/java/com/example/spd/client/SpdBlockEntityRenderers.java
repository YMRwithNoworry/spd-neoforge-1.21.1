package com.example.spd.client;

import com.example.spd.Spd;
import com.example.spd.client.renderer.AbyssalDrownedRenderer;
import com.example.spd.client.renderer.AbyssalErodedSilverfishRenderer;
import com.example.spd.client.renderer.BloodHandRenderer;
import com.example.spd.client.renderer.BloodthirstSickleRenderer;
import com.example.spd.client.renderer.SaltNunchakuRenderer;
import com.example.spd.client.renderer.AwakenedGrievewraithRenderer;
import com.example.spd.client.renderer.CloningChamberRenderer;
import com.example.spd.client.renderer.CloneLayer;
import com.example.spd.client.renderer.CorpseFragmentRenderer;
import com.example.spd.client.renderer.CrimsonRipperRenderer;
import com.example.spd.client.renderer.DarkErosionReactionVesselRenderer;
import com.example.spd.client.renderer.LiquidStorageTankRenderer;
import com.example.spd.client.renderer.LiquidPipeRenderer;
import com.example.spd.client.renderer.GrievewraithRenderer;
import com.example.spd.client.renderer.GrudgeFleshChunkRenderer;
import com.example.spd.client.renderer.GrudgeGuardianRenderer;
import com.example.spd.client.renderer.GrudgeFlameTornadoRenderer;
import com.example.spd.client.renderer.SpiritRenderer;
import com.example.spd.client.renderer.StrangeMosquitoRenderer;
import com.example.spd.client.renderer.SaltSkeletonRenderer;
import com.example.spd.client.renderer.SoldierRenderer;
import com.example.spd.client.renderer.ForgingGazeRenderer;
import com.example.spd.client.renderer.ForgeSpawnRenderer;
import com.example.spd.client.renderer.GrudgeRemainsCrawlerRenderer;
import com.example.spd.client.renderer.GrudgeRemainsSpearRenderer;
import com.example.spd.client.renderer.MoldHuskRenderer;
import com.example.spd.client.renderer.MoldZombieRenderer;
import com.example.spd.client.renderer.NewbornCageRenderer;
import com.example.spd.client.renderer.NewbornRenderer;
import com.example.spd.client.renderer.BranchRenderer;
import com.example.spd.client.renderer.RubyClusterRenderer;
import com.example.spd.client.renderer.PureClusterRenderer;
import com.example.spd.client.renderer.OriginRenderer;
import com.example.spd.client.renderer.SaltCrystalArmorRenderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid = Spd.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SpdBlockEntityRenderers {
    private SpdBlockEntityRenderers() {
    }

    @SubscribeEvent
    public static void registerItemRenderers(RegisterClientExtensionsEvent event) {
        event.registerItem(armorExtension(SaltCrystalArmorRenderer.Piece.HELMET), Spd.SALT_CRYSTAL_HELMET.get());
        event.registerItem(armorExtension(SaltCrystalArmorRenderer.Piece.CHESTPLATE),
                Spd.SALT_CRYSTAL_CHESTPLATE.get());
        event.registerItem(armorExtension(SaltCrystalArmorRenderer.Piece.LEGGINGS),
                Spd.SALT_CRYSTAL_LEGGINGS.get());
        event.registerItem(armorExtension(SaltCrystalArmorRenderer.Piece.BOOTS), Spd.SALT_CRYSTAL_BOOTS.get());
        event.registerItem(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return GrudgeRemainsSpearRenderer.itemRenderer();
            }
        }, Spd.GRUDGE_REMAINS_SPEAR.get());
        event.registerItem(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return PureClusterRenderer.INSTANCE;
            }
        }, Spd.PURE_CLUSTER.get());
        event.registerItem(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return BloodthirstSickleRenderer.itemRenderer();
            }
        }, Spd.BLOODTHIRST_SICKLE.get());
        event.registerItem(new IClientItemExtensions() {
            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                return SaltNunchakuRenderer.INSTANCE;
            }
        }, Spd.SALT_NUNCHAKU.get());
    }

    private static IClientItemExtensions armorExtension(SaltCrystalArmorRenderer.Piece piece) {
        return new IClientItemExtensions() {
            private SaltCrystalArmorRenderer renderer;

            @Override
            public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack,
                                                          EquipmentSlot slot, HumanoidModel<?> original) {
                if (renderer == null) {
                    renderer = new SaltCrystalArmorRenderer(piece);
                }
                renderer.prepForRender(entity, stack, slot, original);
                return renderer;
            }
        };
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event) {
        LiftGateRenderer.registerModels(event);
        event.register(ModelResourceLocation.standalone(BloodthirstSickleRenderer.ICON_MODEL));
        event.register(ModelResourceLocation.standalone(SaltNunchakuRenderer.ICON_MODEL));
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Spd.CLONING_CHAMBER.get(), CloningChamberRenderer::new);
        event.registerEntityRenderer(Spd.CLONE_ENERGY.get(), NoopRenderer::new);
        event.registerEntityRenderer(Spd.MOLD_ZOMBIE.get(), CloneLayer.wrap(MoldZombieRenderer::new));
        event.registerEntityRenderer(Spd.BLOOD_HAND.get(), BloodHandRenderer::new);
        event.registerEntityRenderer(Spd.MOLD_HUSK.get(), CloneLayer.wrap(MoldHuskRenderer::new));
        event.registerEntityRenderer(Spd.ABYSSAL_DROWNED.get(), CloneLayer.wrap(AbyssalDrownedRenderer::new));
        event.registerEntityRenderer(
                Spd.ABYSSAL_ERODED_SILVERFISH.get(),
                CloneLayer.wrap(AbyssalErodedSilverfishRenderer::new));
        event.registerEntityRenderer(Spd.CORPSE_FRAGMENT.get(), CorpseFragmentRenderer::new);
        event.registerEntityRenderer(Spd.STRANGE_MOSQUITO.get(), StrangeMosquitoRenderer::new);
        event.registerEntityRenderer(Spd.SPIRIT.get(), SpiritRenderer::new);
        event.registerEntityRenderer(Spd.SALT_SKELETON.get(), CloneLayer.wrap(SaltSkeletonRenderer::new));
        event.registerEntityRenderer(Spd.SALT_ARROW.get(), net.minecraft.client.renderer.entity.TippableArrowRenderer::new);
        event.registerEntityRenderer(Spd.SOLDIER.get(), CloneLayer.wrap(SoldierRenderer::new));
        event.registerEntityRenderer(Spd.SOLDIER_BOLT.get(), net.minecraft.client.renderer.entity.TippableArrowRenderer::new);
        event.registerEntityRenderer(Spd.FORGING_GAZE.get(), ForgingGazeRenderer::new);
        event.registerEntityRenderer(Spd.FORGE_SPAWN.get(), CloneLayer.wrap(ForgeSpawnRenderer::new));
        event.registerEntityRenderer(
                Spd.GRUDGE_REMAINS_CRAWLER.get(),
                CloneLayer.wrap(GrudgeRemainsCrawlerRenderer::new));
        // 怨骸守卫者：渲染器早就写好了，但这里一直漏登记 —— 结果任何存档里只要有一只守卫者，
        // 客户端渲染它时就会 EntityRenderDispatcher NPE 崩掉（实测：进存档第一帧就崩）。
        event.registerEntityRenderer(Spd.GRUDGE_GUARDIAN.get(), CloneLayer.wrap(GrudgeGuardianRenderer::new));
        event.registerEntityRenderer(
                Spd.GRUDGE_FLESH_CHUNK.get(),
                GrudgeFleshChunkRenderer::new);
        event.registerEntityRenderer(Spd.GRIEVEWRAITH.get(), CloneLayer.wrap(GrievewraithRenderer::new));
        event.registerEntityRenderer(
                Spd.AWAKENED_GRIEVEWRAITH.get(),
                CloneLayer.wrap(AwakenedGrievewraithRenderer::new));
        event.registerEntityRenderer(Spd.CRIMSON_RIPPER.get(), CloneLayer.wrap(CrimsonRipperRenderer::new));
        event.registerEntityRenderer(Spd.CRIMSON_SPIT.get(), context -> new ThrownItemRenderer<>(context));
        event.registerEntityRenderer(Spd.GRUDGE_FLAME_TORNADO.get(), GrudgeFlameTornadoRenderer::new);
        event.registerEntityRenderer(Spd.NEWBORN.get(), NewbornRenderer::new);
        event.registerEntityRenderer(Spd.BRANCH.get(), BranchRenderer::new);
        event.registerEntityRenderer(Spd.ORIGIN.get(), OriginRenderer::new);
        event.registerEntityRenderer(Spd.NEWBORN_CAGE.get(), NewbornCageRenderer::new);
        event.registerEntityRenderer(Spd.BALL_LIGHTNING.get(), NoopRenderer::new);
        event.registerEntityRenderer(Spd.NEWBORN_BLACK_HOLE.get(), NoopRenderer::new);
        event.registerEntityRenderer(Spd.GRUDGE_REMAINS_BLACK_HOLE.get(), NoopRenderer::new);
        event.registerEntityRenderer(Spd.GRUDGE_REMAINS_SPEAR_PROJECTILE.get(), GrudgeRemainsSpearRenderer::new);
        event.registerEntityRenderer(Spd.BLOODTHIRST_SICKLE_PROJECTILE.get(), BloodthirstSickleRenderer::new);
        event.registerBlockEntityRenderer(Spd.GENERATOR_BE.get(), context -> new GeneratorRenderer());
        event.registerBlockEntityRenderer(Spd.BUNKER_CONTROL_BE.get(), context -> new LiftGateRenderer());
        event.registerBlockEntityRenderer(Spd.RUBY_CLUSTER_BE.get(), RubyClusterRenderer::new);
        event.registerBlockEntityRenderer(
                Spd.DARK_EROSION_REACTION_VESSEL_BE.get(),
                DarkErosionReactionVesselRenderer::new);
        event.registerBlockEntityRenderer(
                Spd.LIQUID_STORAGE_TANK_BE.get(),
                LiquidStorageTankRenderer::new);
        event.registerBlockEntityRenderer(Spd.LIQUID_PIPE_BE.get(), LiquidPipeRenderer::new);
    }
}
