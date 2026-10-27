package com.elfmcys.ysm.capability;

import com.elfmcys.ysm.model.domain.Hash256;
import com.google.common.collect.Sets;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;

import java.util.Set;

public class StarModelsCapability {
    private Set<Hash256> starModels = Sets.newHashSet();

    public void addModel(Hash256 modelHash) {
        starModels.add(modelHash);
    }

    public void copyFrom(StarModelsCapability source) {
        this.starModels = source.starModels;
    }

    public void removeModel(Hash256 modelHash) {
        starModels.remove(modelHash);
    }

    public boolean containModel(Hash256 modelHash) {
        return starModels.contains(modelHash);
    }

    public Set<Hash256> getStarModels() {
        return starModels;
    }

    public void setStarModels(Set<Hash256> starModels) {
        this.starModels = Sets.newHashSet(starModels);
    }

    public void clear() {
        starModels.clear();
    }

    public ListTag serializeNBT() {
        ListTag listTag = new ListTag();
        for (Hash256 modelHash : starModels) {
            listTag.add(StringTag.valueOf(modelHash.toString()));
        }
        return listTag;
    }

    public void deserializeNBT(ListTag nbt) {
        this.starModels.clear();
        for (int i = 0; i < nbt.size(); i++) {
            nbt.getString(i).ifPresent(value -> {
                try {
                    starModels.add(Hash256.parse(value));
                } catch (IllegalArgumentException ignored) {
                }
            });
        }
    }
}
