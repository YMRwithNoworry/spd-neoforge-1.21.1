package com.example.spd.bunker;

import com.example.spd.Spd;
import com.lowdragmc.lowdraglib2.gui.texture.SpriteTexture;
import com.lowdragmc.lowdraglib2.gui.ui.ModularUI;
import com.lowdragmc.lowdraglib2.gui.ui.UI;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ItemSlot;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.inventory.InventorySlots;
import com.lowdragmc.lowdraglib2.gui.ui.style.StylesheetManager;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredItem;

public final class BunkerControlEntity extends BlockEntity {
    private static final List<DeferredItem<Item>> TICKETS = List.of(Spd.FIELD_VOUCHER, Spd.TECH_VOUCHER, Spd.RESERVE_VOUCHER);
    private static final int BELT_LENGTH = 8;
    private static final int DROP = 10;
    private static final int TOTAL = DROP + 5 * BELT_LENGTH;
    final SimpleContainer slot = new SimpleContainer(1);
    final BunkerLift lift;
    private final int line;
    private int remaining;
    private UUID visual;

    public BunkerControlEntity(BlockPos pos, BlockState state) {
        super(Spd.BUNKER_CONTROL_BE.get(), pos, state);
        line = state.getValue(BunkerControlBlock.LINE);
        lift = line == 0 ? new BunkerLift(this) : null;
        slot.addListener(container -> setChanged());
    }

    public LiftGateMotion gateMotion() {
        return lift == null ? null : lift.motion;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        if (lift != null) lift.motion.write(tag);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return lift == null ? null : ClientboundBlockEntityDataPacket.create(this);
    }

    boolean canUse(Player player) {
        return !isRemoved() && player.level() == level && !player.isSpectator() && player.isAlive()
                && (lift != null ? lift.available(player) : player.canInteractWithBlock(worldPosition, 1));
    }

    ModularUI menu(Player player) {
        var root = new UIElement().layout(layout -> layout.width(184).paddingAll(10).gapAll(7)).addClass("panel_bg");
        if (lift != null) {
            boolean below = level.dimension() == BunkerLift.DIMENSION;
            root.addChild(new Label().setText(Component.translatable(below ? "gui.spd.b1" : "gui.spd.surface")));
            root.addChild(new Button().setText(Component.translatable(below ? "gui.spd.up" : "gui.spd.down"))
                    .setOnServerClick(event -> {
                        if (player instanceof ServerPlayer server && canUse(server)) lift.depart(server);
                    }));
        } else {
            var ticket = TICKETS.get(line - 1);
            root.addChild(new Label().setText(Component.translatable("gui.spd.line" + line)));
            root.addChild(new Label().setText(ticket.get().getDescription()));
            var input = new Slot(slot, 0, 0, 0) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.is(ticket.get()) && remaining == 0;
                }
            };
            var icon = ResourceLocation.fromNamespaceAndPath(Spd.MOD_ID, "textures/item/" + ticket.getId().getPath() + ".png");
            root.addChild(new ItemSlot(input).slotStyle(style -> style.slotOverlay(SpriteTexture.of(icon)
                    .setColor(0x88FFFFFF)).showSlotOverlayOnlyEmpty(true)));
            root.addChild(new Button().setText(Component.translatable("gui.spd.redeem")).setOnServerClick(event -> {
                if (player instanceof ServerPlayer server && canUse(server)) redeem(server);
            }));
            root.addChild(new InventorySlots());
        }
        return new ModularUI(UI.of(root, StylesheetManager.INSTANCE.getStylesheetSafe(StylesheetManager.GDP)), player);
    }

    // The terminal is immediately north of the collection point.
    private BlockPos output() {
        return worldPosition.south().above();
    }

    void redeem(ServerPlayer player) {
        if (remaining > 0 || !slot.getItem(0).is(TICKETS.get(line - 1).get())) {
            player.displayClientMessage(Component.translatable("gui.spd.ticket_needed"), true);
            return;
        }
        for (int i = 0; i <= BELT_LENGTH; i++) {
            var pos = output().east(i);
            if (!level.isEmptyBlock(pos) || !level.getBlockState(pos.below()).is(Spd.CONVEYOR.get())) {
                player.displayClientMessage(Component.translatable("gui.spd.blocked"), true);
                return;
            }
        }
        slot.removeItem(0, 1);
        remaining = TOTAL;
        setChanged();
        player.closeContainer();
        level.playSound(null, output().east(BELT_LENGTH), SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1, 0.7f);
    }

    void tick() {
        if (lift != null) {
            lift.tick((ServerLevel) level);
        } else if (remaining > 0) {
            convey((ServerLevel) level);
        }
    }

    private void convey(ServerLevel world) {
        BlockPos end = output();
        if (!world.hasChunkAt(end) || !world.hasChunkAt(end.east(BELT_LENGTH))) return;
        var crate = Spd.SUPPLY_CRATE.get().defaultBlockState().setValue(BarrelBlock.FACING, Direction.WEST);
        if (remaining == 1) {
            if (world.isEmptyBlock(end) && world.setBlockAndUpdate(end, crate)) {
                if (world.getBlockEntity(end) instanceof BarrelBlockEntity box) {
                    var data = new CompoundTag();
                    data.putString("CustomName", Component.Serializer.toJson(
                            Component.translatable("gui.spd.line" + line), world.registryAccess()));
                    box.loadCustomOnly(data, world.registryAccess());
                    box.setLootTable(switch (line) {
                        case 1 -> BuiltInLootTables.SIMPLE_DUNGEON;
                        case 2 -> BuiltInLootTables.ABANDONED_MINESHAFT;
                        default -> BuiltInLootTables.BURIED_TREASURE;
                    }, world.random.nextLong());
                    box.setChanged();
                }
                removeVisual();
                remaining = 0;
                setChanged();
                world.playSound(null, end, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 1, 0.8f);
            }
            return;
        }
        int elapsed = TOTAL - remaining;
        double x = end.getX() + BELT_LENGTH - Math.max(0, elapsed - DROP) / 5.0;
        double y = end.getY() + 2 * (1 - Math.pow(Math.min(elapsed, DROP) / (double) DROP, 2));
        if (visual != null && world.getEntity(visual) instanceof Display.BlockDisplay display) {
            display.setPos(x, y, end.getZ());
        } else {
            var display = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, world);
            var tag = new CompoundTag();
            tag.put("block_state", NbtUtils.writeBlockState(crate));
            tag.putInt("teleport_duration", 3);
            display.load(tag);
            display.setPos(x, y, end.getZ());
            if (!world.addFreshEntity(display)) return;
            visual = display.getUUID();
        }
        if (elapsed == DROP) world.playSound(null, end.east(BELT_LENGTH), SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1, 0.6f);
        remaining--;
        setChanged();
    }

    void removeVisual() {
        if (visual != null && level instanceof ServerLevel world && world.getEntity(visual) instanceof Display.BlockDisplay display) {
            display.discard();
        }
        visual = null;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (lift != null) {
            tag.putInt("SurfaceY", lift.surfaceY);
            lift.motion.write(tag);
        } else {
            ContainerHelper.saveAllItems(tag, slot.getItems(), registries);
            tag.putInt("Remaining", remaining);
            if (visual != null) tag.putUUID("Crate", visual);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (lift != null) {
            lift.surfaceY = tag.getInt("SurfaceY");
            if (tag.contains("GateStart")) lift.motion.read(tag);
        } else {
            ContainerHelper.loadAllItems(tag, slot.getItems(), registries);
            remaining = tag.getInt("Remaining");
            visual = tag.hasUUID("Crate") ? tag.getUUID("Crate") : null;
        }
    }
}
