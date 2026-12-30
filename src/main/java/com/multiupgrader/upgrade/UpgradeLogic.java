package com.multiupgrader.upgrade;

import com.multiupgrader.MultiUpgraderMod;
import com.multiupgrader.item.ModItems;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.AttributeModifierSlot;
import net.minecraft.component.type.AttributeModifiersComponent;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.*;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public class UpgradeLogic {
    public static final int MAX_LEVEL = 10;

    public static final int MODE_BALANCED = 0;
    public static final int MODE_POWER = 1;
    public static final int MODE_DURABILITY = 2;

    public static final String KEY_LEVEL = "MultiUpgraderLevel";
    public static final String KEY_MODE = "MultiUpgraderMode";
    public static final String KEY_BASE_MAX_DAMAGE = "MultiUpgraderBaseMaxDamage";
    public static final String KEY_BASE_NAME = "MultiUpgraderBaseName";

    public record CatalystInfo(int tier, int maxTargetLevel, int chanceBonus, String nameKey) {}

    public static boolean isUpgradeable(ItemStack stack) {
        if (stack.isEmpty() || stack.isOf(ModItems.PORTABLE_UPGRADER)) return false;
        Item item = stack.getItem();
        if (stack.isDamageable()) return true;
        return item instanceof SwordItem
            || item instanceof MiningToolItem
            || item instanceof ArmorItem
            || item instanceof BowItem
            || item instanceof CrossbowItem
            || item instanceof TridentItem
            || item instanceof ShieldItem
            || item instanceof MaceItem;
    }

    public static boolean canUpgradeFurther(ItemStack stack) {
        return isUpgradeable(stack) && getLevel(stack) < MAX_LEVEL;
    }

    public static CatalystInfo getCatalystInfo(ItemStack catalyst) {
        if (catalyst.isEmpty()) return null;
        if (catalyst.isOf(ModItems.UPGRADE_CRYSTAL)) {
            return new CatalystInfo(5, 10, 20, "item.multiupgrader.upgrade_crystal");
        }
        if (catalyst.isOf(Items.NETHERITE_INGOT)) {
            return new CatalystInfo(5, 10, 15, "item.minecraft.netherite_ingot");
        }
        if (catalyst.isOf(Items.ECHO_SHARD)) {
            return new CatalystInfo(4, 9, 12, "item.minecraft.echo_shard");
        }
        if (catalyst.isOf(Items.DIAMOND)) {
            return new CatalystInfo(3, 7, 10, "item.minecraft.diamond");
        }
        if (catalyst.isOf(Items.EMERALD)) {
            return new CatalystInfo(2, 5, 5, "item.minecraft.emerald");
        }
        if (catalyst.isOf(Items.AMETHYST_SHARD)) {
            return new CatalystInfo(1, 3, 0, "item.minecraft.amethyst_shard");
        }
        return null;
    }

    public static boolean isCatalyst(ItemStack stack) {
        return getCatalystInfo(stack) != null;
    }

    public static boolean isStabilizer(ItemStack stack) {
        return stack.isOf(ModItems.STABILIZER_CORE);
    }

    public static int getLevel(ItemStack stack) {
        if (stack.isEmpty()) return 0;
        NbtComponent custom = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (custom == null) return 0;
        return Math.max(0, Math.min(MAX_LEVEL, custom.copyNbt().getInt(KEY_LEVEL)));
    }

    public static int getSavedMode(ItemStack stack) {
        NbtComponent custom = stack.get(DataComponentTypes.CUSTOM_DATA);
        if (custom == null) return MODE_BALANCED;
        return custom.copyNbt().getInt(KEY_MODE);
    }

    public static int getBaseChanceForTarget(int targetLevel) {
        return switch (targetLevel) {
            case 1 -> 100;
            case 2 -> 95;
            case 3 -> 88;
            case 4 -> 78;
            case 5 -> 68;
            case 6 -> 56;
            case 7 -> 45;
            case 8 -> 35;
            case 9 -> 25;
            case 10 -> 18;
            default -> 0;
        };
    }

    public static int getSuccessChance(ItemStack item, ItemStack catalyst) {
        int current = getLevel(item);
        if (current >= MAX_LEVEL) return 0;
        int target = current + 1;
        CatalystInfo info = getCatalystInfo(catalyst);
        int bonus = (info != null) ? info.chanceBonus() : 0;
        return Math.max(10, Math.min(100, getBaseChanceForTarget(target) + bonus));
    }

    public static int getXpDiscountPercent(int selectedCount) {
        if (selectedCount >= 6) return 20;
        if (selectedCount >= 3) return 10;
        return 0;
    }

    public static int getSingleXpCost(int targetLevel) {
        return Math.max(1, targetLevel);
    }

    public static int getTotalXpCost(List<ItemStack> selectedItems) {
        int sum = 0;
        for (ItemStack s : selectedItems) {
            if (canUpgradeFurther(s)) {
                sum += getSingleXpCost(getLevel(s) + 1);
            }
        }
        int discount = getXpDiscountPercent(selectedItems.size());
        return Math.max(selectedItems.isEmpty() ? 0 : 1, (int) Math.ceil(sum * (100 - discount) / 100.0));
    }

    public static Formatting getTierColor(int level) {
        if (level >= 10) return Formatting.LIGHT_PURPLE;
        if (level >= 8) return Formatting.AQUA;
        if (level >= 5) return Formatting.GOLD;
        if (level >= 1) return Formatting.GREEN;
        return Formatting.GRAY;
    }

    public static int getTierColorRgb(int level) {
        if (level >= 10) return 0xD76EFF;
        if (level >= 8) return 0x46E1FF;
        if (level >= 5) return 0xFFD24B;
        if (level >= 1) return 0x55FF82;
        return 0xA0A8B8;
    }

    public static String getModeKey(int mode) {
        return switch (mode) {
            case MODE_POWER -> "gui.multiupgrader.mode.power";
            case MODE_DURABILITY -> "gui.multiupgrader.mode.durability";
            default -> "gui.multiupgrader.mode.balanced";
        };
    }

    public static void applyUpgradeLevel(ItemStack stack, int newLevel, int mode) {
        newLevel = Math.max(0, Math.min(MAX_LEVEL, newLevel));

        NbtCompound tag = stack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();

        // Preserve original base max damage once
        if (!tag.contains(KEY_BASE_MAX_DAMAGE) && stack.isDamageable()) {
            Integer baseMax = stack.getItem().getComponents().get(DataComponentTypes.MAX_DAMAGE);
            if (baseMax != null && baseMax > 0) {
                tag.putInt(KEY_BASE_MAX_DAMAGE, baseMax);
            } else {
                tag.putInt(KEY_BASE_MAX_DAMAGE, stack.getMaxDamage());
            }
        }

        // Preserve original plain display name once (if user renamed in anvil before upgrading)
        if (!tag.contains(KEY_BASE_NAME)) {
            tag.putString(KEY_BASE_NAME, stack.getName().getString());
        }

        tag.putInt(KEY_LEVEL, newLevel);
        tag.putInt(KEY_MODE, mode);
        stack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(tag));

        // Update Max Durability & repair slightly on upgrade
        if (stack.isDamageable()) {
            int baseMax = tag.getInt(KEY_BASE_MAX_DAMAGE);
            if (baseMax > 0) {
                double durPerLevel = switch (mode) {
                    case MODE_DURABILITY -> 0.25;
                    case MODE_POWER -> 0.05;
                    default -> 0.15;
                };
                int updatedMax = (int) Math.round(baseMax * (1.0 + durPerLevel * newLevel));
                stack.set(DataComponentTypes.MAX_DAMAGE, updatedMax);
                // Repair item slightly when upgraded
                int currentDmg = stack.getOrDefault(DataComponentTypes.DAMAGE, 0);
                stack.set(DataComponentTypes.DAMAGE, Math.max(0, currentDmg - (int) (updatedMax * 0.25)));
            }
        }

        // Update Attribute Modifiers (preserving vanilla / other mods' base modifiers!)
        AttributeModifiersComponent existing = stack.contains(DataComponentTypes.ATTRIBUTE_MODIFIERS)
            ? stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS)
            : stack.getItem().getComponents().getOrDefault(DataComponentTypes.ATTRIBUTE_MODIFIERS, AttributeModifiersComponent.DEFAULT);

        AttributeModifiersComponent.Builder builder = AttributeModifiersComponent.builder();
        if (existing != null) {
            for (AttributeModifiersComponent.Entry entry : existing.modifiers()) {
                if (!entry.modifier().id().getNamespace().equals(MultiUpgraderMod.MOD_ID)) {
                    builder.add(entry.attribute(), entry.modifier(), entry.slot());
                }
            }
        }

        if (newLevel > 0) {
            double dmgPerLvl = switch (mode) {
                case MODE_POWER -> 1.1;
                case MODE_DURABILITY -> 0.25;
                default -> 0.65;
            };
            double spdPerLvl = switch (mode) {
                case MODE_POWER -> 0.08;
                case MODE_DURABILITY -> 0.01;
                default -> 0.04;
            };
            double armorPerLvl = switch (mode) {
                case MODE_POWER -> 0.4;
                case MODE_DURABILITY -> 0.7;
                default -> 0.55;
            };
            double minePerLvl = switch (mode) {
                case MODE_POWER -> 0.12;
                case MODE_DURABILITY -> 0.04;
                default -> 0.08;
            };

            Item item = stack.getItem();
            if (item instanceof SwordItem || item instanceof TridentItem || item instanceof MaceItem) {
                builder.add(
                    EntityAttributes.GENERIC_ATTACK_DAMAGE,
                    new EntityAttributeModifier(
                        Identifier.of(MultiUpgraderMod.MOD_ID, "upgrade_damage"),
                        Math.round(dmgPerLvl * newLevel * 10.0) / 10.0,
                        EntityAttributeModifier.Operation.ADD_VALUE
                    ),
                    AttributeModifierSlot.MAINHAND
                );
                builder.add(
                    EntityAttributes.GENERIC_ATTACK_SPEED,
                    new EntityAttributeModifier(
                        Identifier.of(MultiUpgraderMod.MOD_ID, "upgrade_speed"),
                        Math.round(spdPerLvl * newLevel * 100.0) / 100.0,
                        EntityAttributeModifier.Operation.ADD_VALUE
                    ),
                    AttributeModifierSlot.MAINHAND
                );
            } else if (item instanceof MiningToolItem) {
                builder.add(
                    EntityAttributes.PLAYER_BLOCK_BREAK_SPEED,
                    new EntityAttributeModifier(
                        Identifier.of(MultiUpgraderMod.MOD_ID, "upgrade_mining"),
                        Math.round(minePerLvl * newLevel * 100.0) / 100.0,
                        EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE
                    ),
                    AttributeModifierSlot.MAINHAND
                );
                builder.add(
                    EntityAttributes.GENERIC_ATTACK_DAMAGE,
                    new EntityAttributeModifier(
                        Identifier.of(MultiUpgraderMod.MOD_ID, "upgrade_tool_damage"),
                        Math.round(dmgPerLvl * 0.6 * newLevel * 10.0) / 10.0,
                        EntityAttributeModifier.Operation.ADD_VALUE
                    ),
                    AttributeModifierSlot.MAINHAND
                );
            } else if (item instanceof ArmorItem armor) {
                AttributeModifierSlot slot = AttributeModifierSlot.forEquipmentSlot(armor.getSlotType());
                builder.add(
                    EntityAttributes.GENERIC_ARMOR,
                    new EntityAttributeModifier(
                        Identifier.of(MultiUpgraderMod.MOD_ID, "upgrade_armor"),
                        Math.round(armorPerLvl * newLevel * 10.0) / 10.0,
                        EntityAttributeModifier.Operation.ADD_VALUE
                    ),
                    slot
                );
                if (newLevel >= 5) {
                    builder.add(
                        EntityAttributes.GENERIC_ARMOR_TOUGHNESS,
                        new EntityAttributeModifier(
                            Identifier.of(MultiUpgraderMod.MOD_ID, "upgrade_toughness"),
                            Math.round(0.25 * (newLevel - 4) * 10.0) / 10.0,
                            EntityAttributeModifier.Operation.ADD_VALUE
                        ),
                        slot
                    );
                }
            } else if (item instanceof ShieldItem) {
                builder.add(
                    EntityAttributes.GENERIC_KNOCKBACK_RESISTANCE,
                    new EntityAttributeModifier(
                        Identifier.of(MultiUpgraderMod.MOD_ID, "upgrade_shield_kb"),
                        Math.round(0.02 * newLevel * 100.0) / 100.0,
                        EntityAttributeModifier.Operation.ADD_VALUE
                    ),
                    AttributeModifierSlot.OFFHAND
                );
            }
        }

        stack.set(DataComponentTypes.ATTRIBUTE_MODIFIERS, builder.build());

        // Custom name with [+N] tag
        String baseName = tag.contains(KEY_BASE_NAME) ? tag.getString(KEY_BASE_NAME) : stack.getItem().getName().getString();
        if (newLevel > 0) {
            stack.set(DataComponentTypes.CUSTOM_NAME,
                Text.literal(baseName + " [+" + newLevel + "]")
                    .formatted(getTierColor(newLevel)));
        } else {
            stack.remove(DataComponentTypes.CUSTOM_NAME);
        }

        // Glint override on +5 and above
        if (newLevel >= 5) {
            stack.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, true);
        } else {
            stack.remove(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE);
        }

        // Detailed Lore
        List<Text> lore = new ArrayList<>();
        if (newLevel > 0) {
            lore.add(Text.literal("━━━━━━━━━━━━━━━━").formatted(Formatting.DARK_GRAY));
            lore.add(Text.translatable("lore.multiupgrader.level", newLevel, MAX_LEVEL).formatted(getTierColor(newLevel)));
            lore.add(Text.translatable("lore.multiupgrader.profile", Text.translatable(getModeKey(mode))).formatted(Formatting.GRAY));
            if (newLevel >= MAX_LEVEL) {
                lore.add(Text.translatable("lore.multiupgrader.maxed").formatted(Formatting.LIGHT_PURPLE));
            }
            stack.set(DataComponentTypes.LORE, new LoreComponent(lore));
        } else {
            stack.remove(DataComponentTypes.LORE);
        }
    }
}
