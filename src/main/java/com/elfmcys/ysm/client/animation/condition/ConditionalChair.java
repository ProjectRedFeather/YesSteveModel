package com.elfmcys.ysm.client.animation.condition;

import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;

public class ConditionalChair {
    private static final String EMPTY = "";
    private final ObjectOpenHashSet<String> idTest = new ObjectOpenHashSet<>();
    private final String idPre;

    public ConditionalChair() {
        this.idPre = "chair$";
    }

    public void addTest(String name) {
        int preSize = this.idPre.length();
        if (name.length() <= preSize) {
            return;
        }
        String substring = name.substring(preSize);
        if (name.startsWith(idPre) && Identifier.tryParse(substring) != null) {
            idTest.add(substring);
        }
    }

    public String doTest(Entity entity) {
        return EMPTY;
    }
}
