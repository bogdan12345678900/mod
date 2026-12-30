package com.multiupgrader.upgrade;

import net.minecraft.entity.player.PlayerEntity;

public interface UpgraderBackend {
    void setSelectedMask(int mask);
    void requestStartUpgrade(PlayerEntity player);
    void selectAllEligible();
    void clearSelection();
    void cycleMode();
    void toggleSafeMode();
    void serverTick(PlayerEntity player);
    void onClosed(PlayerEntity player);
}
