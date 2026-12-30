package com.example.spd.item;

import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class LaboratoryKeycardItem extends Item {
    public enum Grade implements StringRepresentable {
        D(0x55E587), C(0xCD83FF), B(0x559AFF), A(0xFFD44B);

        private final int color;

        Grade(int color) {
            this.color = color;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private final Grade grade;

    public LaboratoryKeycardItem(Grade grade) {
        super(new Item.Properties());
        this.grade = grade;
    }

    public static boolean grantsAccess(ItemStack stack, Grade required) {
        return stack.getItem() instanceof LaboratoryKeycardItem card && card.grade.compareTo(required) >= 0;
    }

    @Override
    public Component getName(ItemStack stack) {
        var name = Component.translatable(getDescriptionId(stack));
        if (grade != Grade.A) return name.withColor(grade.color);

        String text = name.getString();
        var rainbow = Component.empty();
        float phase = (Util.getMillis() % 3600L) / 3600.0F;
        for (int i = 0; i < text.length(); i++) {
            int color = Mth.hsvToRgb((phase + i * 0.115F) % 1.0F, 0.68F, 1.0F);
            rainbow.append(Component.literal(text.substring(i, i + 1)).withColor(color));
        }
        return rainbow;
    }
}
