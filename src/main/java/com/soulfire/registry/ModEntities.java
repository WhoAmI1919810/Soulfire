package com.soulfire.registry;

import com.soulfire.SoulfireMod;
import com.soulfire.entity.CinderedSkeletonEntity;
import com.soulfire.entity.EyeOfSoulEntity;
import com.soulfire.entity.SoulBlazeEntity;
import com.soulfire.entity.SoulEmberEntity;
import com.soulfire.entity.SoulFireballEntity;
import com.soulfire.entity.SoulFlareEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, SoulfireMod.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<SoulBlazeEntity>> SOUL_BLAZE =
            ENTITY_TYPES.register("soul_blaze", () -> EntityType.Builder.<SoulBlazeEntity>of(SoulBlazeEntity::new, MobCategory.MONSTER)
                    .fireImmune()
                    .sized(0.65F, 1.85F)
                    .clientTrackingRange(10)
                    .build("soul_blaze"));

    public static final DeferredHolder<EntityType<?>, EntityType<CinderedSkeletonEntity>> CINDERED_SKELETON =
            ENTITY_TYPES.register("cindered_skeleton", () -> EntityType.Builder.<CinderedSkeletonEntity>of(CinderedSkeletonEntity::new, MobCategory.MONSTER)
                    .fireImmune()
                    .sized(0.6F, 1.99F)
                    .clientTrackingRange(8)
                    .build("cindered_skeleton"));

    public static final DeferredHolder<EntityType<?>, EntityType<SoulEmberEntity>> SOUL_EMBER =
            ENTITY_TYPES.register("soul_ember", () -> EntityType.Builder.<SoulEmberEntity>of(SoulEmberEntity::new, MobCategory.MISC)
                    .fireImmune()
                    .sized(0.35F, 0.35F)
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build("soul_ember"));

    public static final DeferredHolder<EntityType<?>, EntityType<SoulFireballEntity>> SOUL_FIREBALL =
            ENTITY_TYPES.register("soul_fireball", () -> EntityType.Builder.<SoulFireballEntity>of(SoulFireballEntity::new, MobCategory.MISC)
                    .fireImmune()
                    .sized(0.45F, 0.45F)
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build("soul_fireball"));

    public static final DeferredHolder<EntityType<?>, EntityType<SoulFlareEntity>> SOUL_FLARE =
            ENTITY_TYPES.register("soul_flare", () -> EntityType.Builder.<SoulFlareEntity>of(SoulFlareEntity::new, MobCategory.MISC)
                    .fireImmune()
                    .sized(0.3F, 0.3F)
                    .clientTrackingRange(12)
                    .updateInterval(2)
                    .build("soul_flare"));

    public static final DeferredHolder<EntityType<?>, EntityType<EyeOfSoulEntity>> EYE_OF_SOUL =
            ENTITY_TYPES.register("eye_of_soul", () -> EntityType.Builder.<EyeOfSoulEntity>of(EyeOfSoulEntity::new, MobCategory.MISC)
                    .fireImmune()
                    .sized(0.3F, 0.3F)
                    .clientTrackingRange(10)
                    .updateInterval(2)
                    .build("eye_of_soul"));

    private ModEntities() {}
}
