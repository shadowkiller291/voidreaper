package fr.voidscythe;

import yesman.epicfight.world.capabilities.item.WeaponCategory;

/** Only the twin pistol may select the blade's dual stance. */
public enum FinalityCategory implements WeaponCategory {
    FINALITY_PULSE;

    private final int id = WeaponCategory.ENUM_MANAGER.assign(this);
    @Override public int universalOrdinal() { return id; }
}
