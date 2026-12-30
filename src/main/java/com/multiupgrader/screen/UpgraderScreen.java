package com.multiupgrader.screen;

import com.multiupgrader.MultiUpgraderMod;
import com.multiupgrader.block.entity.UpgraderBlockEntity;
import com.multiupgrader.network.UpgradeActionPayload;
import com.multiupgrader.upgrade.UpgradeLogic;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public class UpgraderScreen extends HandledScreen<UpgraderScreenHandler> {
    private static final Identifier TEXTURE = Identifier.of(MultiUpgraderMod.MOD_ID, "textures/gui/upgrader_gui.png");

    // Interactive button bounds relative to (x, y)
    private static final int BTN_ALL_X = 10, BTN_ALL_Y = 114, BTN_ALL_W = 45, BTN_ALL_H = 13;
    private static final int BTN_CLR_X = 59, BTN_CLR_Y = 114, BTN_CLR_W = 45, BTN_CLR_H = 13;
    private static final int BTN_MODE_X = 150, BTN_MODE_Y = 27, BTN_MODE_W = 96, BTN_MODE_H = 14;
    private static final int BTN_SAFE_X = 150, BTN_SAFE_Y = 43, BTN_SAFE_W = 96, BTN_SAFE_H = 13;
    private static final int BTN_UPG_X = 150, BTN_UPG_Y = 113, BTN_UPG_W = 96, BTN_UPG_H = 14;

    public UpgraderScreen(UpgraderScreenHandler handler, PlayerInventory inventory, Text title) {
        super(handler, inventory, title);
        this.backgroundWidth = 256;
        this.backgroundHeight = 236;
    }

    @Override
    protected void init() {
        super.init();
    }

    private boolean isInside(double mouseX, double mouseY, int bx, int by, int bw, int bh) {
        int rx = this.x + bx;
        int ry = this.y + by;
        return mouseX >= rx && mouseX < rx + bw && mouseY >= ry && mouseY < ry + bh;
    }

    private void drawStyledButton(DrawContext ctx, int rx, int ry, int w, int h, boolean hovered, boolean active, int fillNormal, int fillHover, int borderColor, String label, int textColor) {
        int bx = this.x + rx;
        int by = this.y + ry;
        int fill = !active ? 0xFF1D222B : (hovered ? fillHover : fillNormal);
        int border = !active ? 0xFF363E4C : (hovered ? 0xFFE8C87A : borderColor);
        ctx.fill(bx, by, bx + w, by + h, border);
        ctx.fill(bx + 1, by + 1, bx + w - 1, by + h - 1, fill);
        ctx.fill(bx + 1, by + 1, bx + w - 1, by + 2, 0x33FFFFFF);
        drawScaledCenteredText(ctx, label, bx + w / 2f, by + (h - 6) / 2f + 0.5f, 0.72f, active ? textColor : 0xFF687080);
    }

    private void drawScaledText(DrawContext ctx, String text, float px, float py, float scale, int color) {
        ctx.getMatrices().push();
        ctx.getMatrices().translate(px, py, 0);
        ctx.getMatrices().scale(scale, scale, 1.0f);
        ctx.drawText(this.textRenderer, text, 0, 0, color, false);
        ctx.getMatrices().pop();
    }

    private void drawScaledCenteredText(DrawContext ctx, String text, float centerX, float py, float scale, int color) {
        int tw = this.textRenderer.getWidth(text);
        float drawX = centerX - (tw * scale) / 2.0f;
        drawScaledText(ctx, text, drawX, py, scale, color);
    }

    @Override
    protected void drawBackground(DrawContext context, float delta, int mouseX, int mouseY) {
        context.drawTexture(TEXTURE, this.x, this.y, 0, 0, this.backgroundWidth, this.backgroundHeight, 256, 256);

        int mask = handler.getSelectedMask();
        boolean upgrading = handler.isUpgrading();

        // Highlight frames and checkboxes for 3x3 slots
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int idx = row * 3 + col;
                int cx = this.x + 11 + col * 31;
                int cy = this.y + 36 + row * 26;
                ItemStack stack = handler.getBlockInventory().getStack(idx);
                boolean selected = (mask & (1 << idx)) != 0;
                boolean eligible = UpgradeLogic.canUpgradeFurther(stack);

                // Selection glow outline around occupied/selected slot
                if (selected) {
                    int frameCol = upgrading ? 0xFFFFD24B : (eligible ? 0xFF2EC4B6 : 0xFFFF5555);
                    context.drawBorder(cx - 1, cy - 1, 20, 20, frameCol);
                } else if (!stack.isEmpty() && UpgradeLogic.getLevel(stack) >= UpgradeLogic.MAX_LEVEL) {
                    context.drawBorder(cx - 1, cy - 1, 20, 20, 0xFFD76EFF);
                }

                // Checkbox button (10x10) right next to slot
                int chx = cx + 19;
                int chy = cy + 4;
                boolean chHover = mouseX >= chx && mouseX < chx + 10 && mouseY >= chy && mouseY < chy + 10;
                int chBorder = chHover ? 0xFFFFFFFF : (selected ? 0xFF42F5C8 : 0xFF54627A);
                int chFill = selected ? 0xFF145E58 : 0xFF161B24;
                context.fill(chx, chy, chx + 10, chy + 10, chBorder);
                context.fill(chx + 1, chy + 1, chx + 9, chy + 9, chFill);
                if (selected) {
                    // Draw crisp mini checkmark
                    context.fill(chx + 2, chy + 5, chx + 4, chy + 7, 0xFF75FFDD);
                    context.fill(chx + 4, chy + 4, chx + 6, chy + 8, 0xFF75FFDD);
                    context.fill(chx + 6, chy + 2, chx + 8, chy + 6, 0xFF75FFDD);
                }
            }
        }

        // Catalyst Tier Lamp (118, 106, w=18, h=16)
        ItemStack catalyst = handler.getBlockInventory().getStack(UpgraderBlockEntity.CATALYST_SLOT);
        UpgradeLogic.CatalystInfo catInfo = UpgradeLogic.getCatalystInfo(catalyst);
        int lx = this.x + 118;
        int ly = this.y + 106;
        if (catInfo != null) {
            int col = switch (catInfo.tier()) {
                case 5 -> 0xFFD76EFF;
                case 4 -> 0xFF46E1FF;
                case 3 -> 0xFF55E0FF;
                case 2 -> 0xFF55FF82;
                default -> 0xFFC8A0FF;
            };
            context.fill(lx + 2, ly + 2, lx + 16, ly + 14, (col & 0x00FFFFFF) | 0x44000000);
            drawScaledCenteredText(context, "T" + catInfo.tier(), lx + 9, ly + 5.5f, 0.75f, col);
        } else {
            drawScaledCenteredText(context, "--", lx + 9, ly + 5.5f, 0.75f, 0xFF606A7A);
        }

        // Animated Progress Bar (8, 134, w=240, h=8)
        if (upgrading) {
            int fillW = handler.getScaledProgress(240);
            for (int px = 0; px < fillW; px++) {
                float t = px / 240.0f;
                int r = (int) (46 + t * 209);
                int g = (int) (196 + t * 14);
                int b = (int) (182 - t * 112);
                int color = 0xFF000000 | (r << 16) | (g << 8) | b;
                context.fill(this.x + 8 + px, this.y + 134, this.x + 9 + px, this.y + 142, color);
            }
            context.fill(this.x + 8, this.y + 134, this.x + 8 + fillW, this.y + 136, 0x44FFFFFF);
        } else if (handler.getLastResult() == UpgraderBlockEntity.RESULT_SUCCESS) {
            context.fill(this.x + 8, this.y + 134, this.x + 248, this.y + 142, 0x4455FF82);
        } else if (handler.getLastResult() == UpgraderBlockEntity.RESULT_FAIL) {
            context.fill(this.x + 8, this.y + 134, this.x + 248, this.y + 142, 0x44FF5555);
        }

        // Styled interactive buttons
        drawStyledButton(context, BTN_ALL_X, BTN_ALL_Y, BTN_ALL_W, BTN_ALL_H,
            isInside(mouseX, mouseY, BTN_ALL_X, BTN_ALL_Y, BTN_ALL_W, BTN_ALL_H),
            !upgrading, 0xFF1F3840, 0xFF2B525C, 0xFF2EC4B6,
            Text.translatable("gui.multiupgrader.btn.all").getString(), 0xFFD9FFF8);

        drawStyledButton(context, BTN_CLR_X, BTN_CLR_Y, BTN_CLR_W, BTN_CLR_H,
            isInside(mouseX, mouseY, BTN_CLR_X, BTN_CLR_Y, BTN_CLR_W, BTN_CLR_H),
            !upgrading, 0xFF33262A, 0xFF4F343B, 0xFF8C5560,
            Text.translatable("gui.multiupgrader.btn.clear").getString(), 0xFFFFD8D8);

        String modeLabel = Text.translatable("gui.multiupgrader.mode_prefix").getString()
            + " " + Text.translatable(UpgradeLogic.getModeKey(handler.getMode())).getString();
        drawStyledButton(context, BTN_MODE_X, BTN_MODE_Y, BTN_MODE_W, BTN_MODE_H,
            isInside(mouseX, mouseY, BTN_MODE_X, BTN_MODE_Y, BTN_MODE_W, BTN_MODE_H),
            !upgrading, 0xFF2B2D42, 0xFF3E4260, 0xFF8C6F3E,
            modeLabel, 0xFFFFE599);

        boolean safe = handler.isSafeMode();
        String safeLabel = Text.translatable(safe ? "gui.multiupgrader.safe_on" : "gui.multiupgrader.safe_off").getString();
        drawStyledButton(context, BTN_SAFE_X, BTN_SAFE_Y, BTN_SAFE_W, BTN_SAFE_H,
            isInside(mouseX, mouseY, BTN_SAFE_X, BTN_SAFE_Y, BTN_SAFE_W, BTN_SAFE_H),
            !upgrading, safe ? 0xFF1B3A35 : 0xFF3A2424, safe ? 0xFF24544C : 0xFF543030,
            safe ? 0xFF2EC4B6 : 0xFFA64A4A,
            safeLabel, safe ? 0xFF8AF5DE : 0xFFFFAAAA);

        List<ItemStack> selected = collectSelectedStacks();
        boolean canClickUpgrade = !upgrading && !selected.isEmpty();
        drawStyledButton(context, BTN_UPG_X, BTN_UPG_Y, BTN_UPG_W, BTN_UPG_H,
            isInside(mouseX, mouseY, BTN_UPG_X, BTN_UPG_Y, BTN_UPG_W, BTN_UPG_H),
            canClickUpgrade, 0xFF254B36, 0xFF326B4A, 0xFFC49A4A,
            Text.translatable(upgrading ? "gui.multiupgrader.btn.running" : "gui.multiupgrader.btn.upgrade").getString(),
            0xFFFFF4C2);
    }

    @Override
    protected void drawForeground(DrawContext context, int mouseX, int mouseY) {
        // Header Title & Selected Counter Badge
        context.drawText(this.textRenderer, this.title, 11, 8, 0xFFE8C87A, false);

        List<ItemStack> selected = collectSelectedStacks();
        String countText = Text.translatable("gui.multiupgrader.selected_count", selected.size(), 9).getString();
        drawScaledText(context, countText, 180, 9, 0.72f, selected.isEmpty() ? 0xFF8C96A6 : 0xFF55F5D4);

        // Card Labels
        drawScaledText(context, Text.translatable("gui.multiupgrader.label.items").getString(), 11, 27, 0.72f, 0xFFC2CCD8);
        drawScaledCenteredText(context, Text.translatable("gui.multiupgrader.label.catalyst").getString(), 127, 29, 0.65f, 0xFFE0BA6E);
        drawScaledCenteredText(context, Text.translatable("gui.multiupgrader.label.stabilizer").getString(), 127, 73, 0.65f, 0xFF66E6DC);

        // Level Badges (+1..+10) directly underneath each occupied 3x3 slot
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int idx = row * 3 + col;
                ItemStack stack = handler.getBlockInventory().getStack(idx);
                if (!stack.isEmpty() && UpgradeLogic.isUpgradeable(stack)) {
                    int lvl = UpgradeLogic.getLevel(stack);
                    String lvlText = lvl >= UpgradeLogic.MAX_LEVEL ? "MAX" : "+" + lvl;
                    int color = UpgradeLogic.getTierColorRgb(lvl);
                    drawScaledCenteredText(context, lvlText, 20 + col * 31, 55.5f + row * 26, 0.62f, color);
                }
            }
        }

        // Inspector Stats Box (152..244, y: 62..108)
        drawInspectorStats(context, selected);

        // Progress Bar Percentage Text
        if (handler.isUpgrading()) {
            int pct = (handler.getProgress() * 100) / handler.getMaxProgress();
            drawScaledCenteredText(context, Text.translatable("gui.multiupgrader.progress", pct).getString(), 128, 135.5f, 0.68f, 0xFFFFFFFF);
        } else {
            drawScaledCenteredText(context, getStatusText().getString(), 128, 135.5f, 0.68f, getStatusColor());
        }

        // Left Legend text next to player inventory
        drawScaledText(context, "+1..4", 21, 158, 0.60f, 0xFF55FF82);
        drawScaledText(context, "+5..7", 21, 174, 0.60f, 0xFFFFD24B);
        drawScaledText(context, "+8..9", 21, 190, 0.60f, 0xFF46E1FF);
        drawScaledText(context, "+10", 21, 206, 0.60f, 0xFFD76EFF);

        // Right Legend text (Bulk discount hint)
        drawScaledCenteredText(context, "XP", 229.5f, 159, 0.65f, 0xFFE8C87A);
        drawScaledCenteredText(context, "3+:-10%", 229.5f, 174, 0.56f, 0xFF8EF0D8);
        drawScaledCenteredText(context, "6+:-20%", 229.5f, 188, 0.56f, 0xFF55FF82);
        drawScaledCenteredText(context, "T1-T5", 229.5f, 206, 0.58f, 0xFFC8A0FF);
    }

    private void drawInspectorStats(DrawContext ctx, List<ItemStack> selected) {
        ItemStack catalyst = handler.getBlockInventory().getStack(UpgraderBlockEntity.CATALYST_SLOT);
        ItemStack stabilizer = handler.getBlockInventory().getStack(UpgraderBlockEntity.STABILIZER_SLOT);
        UpgradeLogic.CatalystInfo catInfo = UpgradeLogic.getCatalystInfo(catalyst);

        int sx = 152;
        if (selected.isEmpty()) {
            drawScaledText(ctx, Text.translatable("gui.multiupgrader.stat.none1").getString(), sx, 68, 0.60f, 0xFF9AA4B4);
            drawScaledText(ctx, Text.translatable("gui.multiupgrader.stat.none2").getString(), sx, 78, 0.58f, 0xFF6B7688);
            drawScaledText(ctx, Text.translatable("gui.multiupgrader.stat.none3").getString(), sx, 88, 0.58f, 0xFF6B7688);
            return;
        }

        int totalChance = 0;
        int minTarget = 99;
        int maxTarget = 0;
        boolean catalystTooWeak = false;
        for (ItemStack s : selected) {
            int next = UpgradeLogic.getLevel(s) + 1;
            totalChance += UpgradeLogic.getSuccessChance(s, catalyst);
            minTarget = Math.min(minTarget, next);
            maxTarget = Math.max(maxTarget, next);
            if (catInfo != null && next > catInfo.maxTargetLevel()) {
                catalystTooWeak = true;
            }
        }
        int avgChance = totalChance / selected.size();
        int xpCost = UpgradeLogic.getTotalXpCost(selected);
        int discount = UpgradeLogic.getXpDiscountPercent(selected.size());
        int playerXp = (client != null && client.player != null) ? client.player.experienceLevel : 0;
        boolean creative = (client != null && client.player != null) && client.player.getAbilities().creativeMode;

        // Line 1: Targets
        String tgt = (minTarget == maxTarget) ? ("+" + minTarget) : ("+" + minTarget + "..+" + maxTarget);
        drawScaledText(ctx, Text.translatable("gui.multiupgrader.stat.targets", selected.size(), tgt).getString(), sx, 63, 0.66f, 0xFFE6ECF5);

        // Line 2: Chance
        int chCol = avgChance >= 75 ? 0xFF55FF82 : (avgChance >= 45 ? 0xFFFFD24B : 0xFFFF6B6B);
        int bonus = catInfo != null ? catInfo.chanceBonus() : 0;
        drawScaledText(ctx, Text.translatable("gui.multiupgrader.stat.chance", avgChance, bonus).getString(), sx, 71, 0.66f, chCol);

        // Line 3: Catalyst requirement
        boolean hasCat = creative || (catInfo != null && catalyst.getCount() >= selected.size() && !catalystTooWeak);
        String catStr = catInfo == null
            ? Text.translatable("gui.multiupgrader.stat.cat_missing").getString()
            : (catalystTooWeak
                ? Text.translatable("gui.multiupgrader.stat.cat_weak").getString()
                : Text.translatable("gui.multiupgrader.stat.cat_need", catalyst.getCount(), selected.size()).getString());
        drawScaledText(ctx, catStr, sx, 79, 0.65f, hasCat ? 0xFF8AF5DE : 0xFFFF7070);

        // Line 4: XP Cost
        boolean hasXp = creative || playerXp >= xpCost;
        String xpStr = discount > 0
            ? Text.translatable("gui.multiupgrader.stat.xp_disc", xpCost, discount).getString()
            : Text.translatable("gui.multiupgrader.stat.xp", xpCost).getString();
        drawScaledText(ctx, xpStr, sx, 87, 0.65f, hasXp ? 0xFF9EFF9E : 0xFFFF7070);

        // Line 5: Bonus profile preview
        String bonusKey = switch (handler.getMode()) {
            case UpgradeLogic.MODE_POWER -> "gui.multiupgrader.bonus.power";
            case UpgradeLogic.MODE_DURABILITY -> "gui.multiupgrader.bonus.durability";
            default -> "gui.multiupgrader.bonus.balanced";
        };
        drawScaledText(ctx, Text.translatable(bonusKey).getString(), sx, 95, 0.56f, 0xFFFFE599);

        // Line 6: Protection status
        boolean hasStab = creative || UpgradeLogic.isStabilizer(stabilizer);
        String protKey = (handler.isSafeMode() && hasStab)
            ? "gui.multiupgrader.prot.active"
            : "gui.multiupgrader.prot.risk";
        int protCol = (handler.isSafeMode() && hasStab) ? 0xFF66E6DC : 0xFFE8A060;
        drawScaledText(ctx, Text.translatable(protKey).getString(), sx, 102, 0.56f, protCol);
    }

    private Text getStatusText() {
        return switch (handler.getLastResult()) {
            case UpgraderBlockEntity.RESULT_SUCCESS -> Text.translatable("gui.multiupgrader.status.success", handler.getLastSuccess());
            case UpgraderBlockEntity.RESULT_PARTIAL -> Text.translatable("gui.multiupgrader.status.partial", handler.getLastSuccess(), handler.getLastFail());
            case UpgraderBlockEntity.RESULT_FAIL -> Text.translatable("gui.multiupgrader.status.fail", handler.getLastFail());
            case UpgraderBlockEntity.RESULT_NO_CATALYST -> Text.translatable("gui.multiupgrader.status.no_catalyst");
            case UpgraderBlockEntity.RESULT_NO_XP -> Text.translatable("gui.multiupgrader.status.no_xp");
            case UpgraderBlockEntity.RESULT_NONE_SELECTED -> Text.translatable("gui.multiupgrader.status.none");
            case UpgraderBlockEntity.RESULT_WEAK_CATALYST -> Text.translatable("gui.multiupgrader.status.weak");
            default -> Text.translatable("gui.multiupgrader.status.ready");
        };
    }

    private int getStatusColor() {
        return switch (handler.getLastResult()) {
            case UpgraderBlockEntity.RESULT_SUCCESS -> 0xFF55FF82;
            case UpgraderBlockEntity.RESULT_PARTIAL -> 0xFFFFD24B;
            case UpgraderBlockEntity.RESULT_FAIL,
                 UpgraderBlockEntity.RESULT_NO_CATALYST,
                 UpgraderBlockEntity.RESULT_NO_XP,
                 UpgraderBlockEntity.RESULT_WEAK_CATALYST -> 0xFFFF6B6B;
            default -> 0xFFAAB4C4;
        };
    }

    private List<ItemStack> collectSelectedStacks() {
        List<ItemStack> list = new ArrayList<>();
        int mask = handler.getSelectedMask();
        for (int i = 0; i < UpgraderBlockEntity.INPUT_SLOTS; i++) {
            if ((mask & (1 << i)) != 0) {
                ItemStack s = handler.getBlockInventory().getStack(i);
                if (UpgradeLogic.canUpgradeFurther(s)) {
                    list.add(s);
                }
            }
        }
        return list;
    }

    private void sendAction(int action, int mask) {
        if (this.client != null && this.client.player != null) {
            this.client.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.4f, 1.0f);
        }
        ClientPlayNetworking.send(new UpgradeActionPayload(action, mask, handler.getMode(), handler.isSafeMode()));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && !handler.isUpgrading()) {
            // Check 9 slot checkboxes
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 3; col++) {
                    int idx = row * 3 + col;
                    int chx = this.x + 11 + col * 31 + 19;
                    int chy = this.y + 36 + row * 26 + 4;
                    if (mouseX >= chx && mouseX < chx + 10 && mouseY >= chy && mouseY < chy + 10) {
                        int newMask = handler.getSelectedMask() ^ (1 << idx);
                        sendAction(UpgradeActionPayload.ACTION_SET_MASK, newMask);
                        return true;
                    }
                }
            }

            if (isInside(mouseX, mouseY, BTN_ALL_X, BTN_ALL_Y, BTN_ALL_W, BTN_ALL_H)) {
                sendAction(UpgradeActionPayload.ACTION_SELECT_ALL, handler.getSelectedMask());
                return true;
            }
            if (isInside(mouseX, mouseY, BTN_CLR_X, BTN_CLR_Y, BTN_CLR_W, BTN_CLR_H)) {
                sendAction(UpgradeActionPayload.ACTION_CLEAR_SELECTION, 0);
                return true;
            }
            if (isInside(mouseX, mouseY, BTN_MODE_X, BTN_MODE_Y, BTN_MODE_W, BTN_MODE_H)) {
                sendAction(UpgradeActionPayload.ACTION_CYCLE_MODE, handler.getSelectedMask());
                return true;
            }
            if (isInside(mouseX, mouseY, BTN_SAFE_X, BTN_SAFE_Y, BTN_SAFE_W, BTN_SAFE_H)) {
                sendAction(UpgradeActionPayload.ACTION_TOGGLE_SAFE, handler.getSelectedMask());
                return true;
            }
            if (isInside(mouseX, mouseY, BTN_UPG_X, BTN_UPG_Y, BTN_UPG_W, BTN_UPG_H)) {
                sendAction(UpgradeActionPayload.ACTION_START_UPGRADE, handler.getSelectedMask());
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void drawCustomTooltips(DrawContext ctx, int mouseX, int mouseY) {
        // Checkbox hover tooltips
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int idx = row * 3 + col;
                int chx = this.x + 11 + col * 31 + 19;
                int chy = this.y + 36 + row * 26 + 4;
                if (mouseX >= chx && mouseX < chx + 10 && mouseY >= chy && mouseY < chy + 10) {
                    boolean sel = (handler.getSelectedMask() & (1 << idx)) != 0;
                    ctx.drawTooltip(this.textRenderer,
                        List.of(Text.translatable(sel ? "tooltip.multiupgrader.checkbox.on" : "tooltip.multiupgrader.checkbox.off")
                            .formatted(sel ? Formatting.AQUA : Formatting.GRAY)),
                        mouseX, mouseY);
                    return;
                }
            }
        }

        // Catalyst slot info tooltip when empty
        if (mouseX >= this.x + 118 && mouseX < this.x + 136 && mouseY >= this.y + 38 && mouseY < this.y + 56
            && handler.getBlockInventory().getStack(UpgraderBlockEntity.CATALYST_SLOT).isEmpty()) {
            ctx.drawTooltip(this.textRenderer, List.of(
                Text.translatable("tooltip.multiupgrader.cat_slot.title").formatted(Formatting.GOLD),
                Text.translatable("tooltip.multiupgrader.cat_slot.t1").formatted(Formatting.LIGHT_PURPLE),
                Text.translatable("tooltip.multiupgrader.cat_slot.t2").formatted(Formatting.GREEN),
                Text.translatable("tooltip.multiupgrader.cat_slot.t3").formatted(Formatting.AQUA),
                Text.translatable("tooltip.multiupgrader.cat_slot.t4").formatted(Formatting.DARK_AQUA),
                Text.translatable("tooltip.multiupgrader.cat_slot.t5a").formatted(Formatting.GRAY),
                Text.translatable("tooltip.multiupgrader.cat_slot.t5b").formatted(Formatting.LIGHT_PURPLE)
            ), mouseX, mouseY);
            return;
        }

        if (mouseX >= this.x + 118 && mouseX < this.x + 136 && mouseY >= this.y + 82 && mouseY < this.y + 100
            && handler.getBlockInventory().getStack(UpgraderBlockEntity.STABILIZER_SLOT).isEmpty()) {
            ctx.drawTooltip(this.textRenderer, List.of(
                Text.translatable("tooltip.multiupgrader.stab_slot.title").formatted(Formatting.AQUA),
                Text.translatable("tooltip.multiupgrader.stab_slot.desc").formatted(Formatting.GRAY)
            ), mouseX, mouseY);
        }
    }

    @Override
    protected void drawMouseoverTooltip(DrawContext ctx, int x, int y) {
        if (this.handler.getCursorStack().isEmpty() && this.focusedSlot != null && this.focusedSlot.hasStack()) {
            ItemStack itemStack = this.focusedSlot.getStack();
            List<Text> tooltip = new ArrayList<>(this.getTooltipFromItem(itemStack));
            if (this.focusedSlot.id < UpgraderBlockEntity.INPUT_SLOTS && UpgradeLogic.canUpgradeFurther(itemStack)) {
                ItemStack cat = handler.getBlockInventory().getStack(UpgraderBlockEntity.CATALYST_SLOT);
                int next = UpgradeLogic.getLevel(itemStack) + 1;
                int chance = UpgradeLogic.getSuccessChance(itemStack, cat);
                tooltip.add(Text.literal("────────────────").formatted(Formatting.DARK_GRAY));
                tooltip.add(Text.translatable("tooltip.multiupgrader.preview_next", next, chance)
                    .formatted(chance >= 75 ? Formatting.GREEN : (chance >= 45 ? Formatting.GOLD : Formatting.RED)));
            }
            ctx.drawTooltip(this.textRenderer, tooltip, itemStack.getTooltipData(), x, y);
            return;
        }
        super.drawMouseoverTooltip(ctx, x, y);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        drawCustomTooltips(context, mouseX, mouseY);
        drawMouseoverTooltip(context, mouseX, mouseY);
    }
}
