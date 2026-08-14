package com.elfmcys.ysm.init;

import com.elfmcys.ysm.capability.AuthModelsCapability;
import com.elfmcys.ysm.capability.ModelInfoCapability;
import com.elfmcys.ysm.capability.ProjectileModelInfoCapability;
import com.elfmcys.ysm.capability.StarModelsCapability;
import com.elfmcys.ysm.capability.VehicleModelInfoCapability;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, "ysm");

    public static final Supplier<AttachmentType<ModelInfoCapability>> MODEL_INFO =
            ATTACHMENT_TYPES.register("model_info", () -> AttachmentType.builder(ModelInfoCapability::new)
                    .serialize(new IAttachmentSerializer<>() {
                        @Override
                        public ModelInfoCapability read(IAttachmentHolder holder, ValueInput input) {
                            var cap = new ModelInfoCapability();
                            input.read("data", CompoundTag.CODEC).ifPresent(cap::deserializeNBT);
                            return cap;
                        }

                        @Override
                        public boolean write(ModelInfoCapability attachment, ValueOutput output) {
                            output.store("data", CompoundTag.CODEC, attachment.serializeNBT());
                            return true;
                        }
                    })
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<AuthModelsCapability>> AUTH_MODELS =
            ATTACHMENT_TYPES.register("auth_models", () -> AttachmentType.builder(AuthModelsCapability::new)
                    .serialize(new IAttachmentSerializer<>() {
                        @Override
                        public AuthModelsCapability read(IAttachmentHolder holder, ValueInput input) {
                            var cap = new AuthModelsCapability();
                            input.read("data", CompoundTag.CODEC).ifPresent(tag ->
                                    tag.getList("list").ifPresent(cap::deserializeNBT));
                            return cap;
                        }

                        @Override
                        public boolean write(AuthModelsCapability attachment, ValueOutput output) {
                            var wrapper = new CompoundTag();
                            wrapper.put("list", attachment.serializeNBT());
                            output.store("data", CompoundTag.CODEC, wrapper);
                            return true;
                        }
                    })
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<StarModelsCapability>> STAR_MODELS =
            ATTACHMENT_TYPES.register("star_models", () -> AttachmentType.builder(StarModelsCapability::new)
                    .serialize(new IAttachmentSerializer<>() {
                        @Override
                        public StarModelsCapability read(IAttachmentHolder holder, ValueInput input) {
                            var cap = new StarModelsCapability();
                            input.read("data", CompoundTag.CODEC).ifPresent(tag ->
                                    tag.getList("list").ifPresent(cap::deserializeNBT));
                            return cap;
                        }

                        @Override
                        public boolean write(StarModelsCapability attachment, ValueOutput output) {
                            var wrapper = new CompoundTag();
                            wrapper.put("list", attachment.serializeNBT());
                            output.store("data", CompoundTag.CODEC, wrapper);
                            return true;
                        }
                    })
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<VehicleModelInfoCapability>> VEHICLE_MODEL_INFO =
            ATTACHMENT_TYPES.register("vehicle_model_info", () -> AttachmentType.builder(VehicleModelInfoCapability::new)
                    .serialize(new IAttachmentSerializer<>() {
                        @Override
                        public VehicleModelInfoCapability read(IAttachmentHolder holder, ValueInput input) {
                            var cap = new VehicleModelInfoCapability();
                            input.read("data", CompoundTag.CODEC).ifPresent(cap::deserializeNBT);
                            return cap;
                        }

                        @Override
                        public boolean write(VehicleModelInfoCapability attachment, ValueOutput output) {
                            output.store("data", CompoundTag.CODEC, attachment.serializeNBT());
                            return true;
                        }
                    })
                    .copyOnDeath()
                    .build());

    public static final Supplier<AttachmentType<ProjectileModelInfoCapability>> PROJECTILE_MODEL_INFO =
            ATTACHMENT_TYPES.register("projectile_model_info", () -> AttachmentType.builder(ProjectileModelInfoCapability::new)
                    .serialize(new IAttachmentSerializer<>() {
                        @Override
                        public ProjectileModelInfoCapability read(IAttachmentHolder holder, ValueInput input) {
                            var cap = new ProjectileModelInfoCapability();
                            input.read("data", CompoundTag.CODEC).ifPresent(cap::deserializeNBT);
                            return cap;
                        }

                        @Override
                        public boolean write(ProjectileModelInfoCapability attachment, ValueOutput output) {
                            output.store("data", CompoundTag.CODEC, attachment.serializeNBT());
                            return true;
                        }
                    })
                    .copyOnDeath()
                    .build());
}
