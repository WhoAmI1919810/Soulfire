package com.soulfire.registry;

import com.mojang.serialization.Codec;
import com.soulfire.SoulfireMod;
import com.soulfire.soul.ItemInfusionData;
import com.soulfire.soul.SoulBurnData;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.function.Supplier;

public final class ModAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, SoulfireMod.MOD_ID);

    public static final Supplier<AttachmentType<SoulBurnData>> SOUL_BURN = ATTACHMENT_TYPES.register(
            "soul_burn",
            () -> AttachmentType.builder(SoulBurnData::new)
                    .serialize(SoulBurnData.CODEC)
                    .build()
    );

    public static final Supplier<AttachmentType<ItemInfusionData>> ITEM_INFUSION = ATTACHMENT_TYPES.register(
            "item_infusion",
            () -> AttachmentType.builder(ItemInfusionData::new)
                    .serialize(ItemInfusionData.CODEC)
                    .build()
    );

    public static final Supplier<AttachmentType<Boolean>> LAST_DEATH_RECORDED = ATTACHMENT_TYPES.register(
            "last_death_recorded",
            () -> AttachmentType.builder(() -> false)
                    .serialize(Codec.BOOL)
                    .build()
    );

    private ModAttachments() {}
}
