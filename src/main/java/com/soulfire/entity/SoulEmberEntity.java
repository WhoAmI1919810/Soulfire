package com.soulfire.entity;

import com.soulfire.block.SoulAnchorBlock;
import com.soulfire.block.SoulAnchorBlockEntity;
import com.soulfire.block.SoulBrazierBlock;
import com.soulfire.block.SoulBrazierBlockEntity;
import com.soulfire.item.SoulLanternItem;
import com.soulfire.registry.ModBlocks;
import com.soulfire.registry.ModEnchantments;
import com.soulfire.registry.ModEntities;
import com.soulfire.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Soul Ember (余魂微粒): floating cyan spirit orb spawned when a Soul Burning mob dies.
 * Automatically homes toward nearby Soul Anchors, lit Soul Braziers, or players holding a Soul Lantern.
 */
public class SoulEmberEntity extends Entity {
    private static final int MAX_LIFETIME = 400;
    private int age = 0;

    public SoulEmberEntity(EntityType<? extends SoulEmberEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public SoulEmberEntity(Level level, double x, double y, double z) {
        this(ModEntities.SOUL_EMBER.get(), level);
        this.setPos(x, y, z);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {}

    @Override
    public void tick() {
        super.tick();
        age++;

        if (level().isClientSide) {
            if (age % 2 == 0) {
                level().addParticle(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY() + 0.1, getZ(), 0, 0.01, 0);
            }
            move(MoverType.SELF, getDeltaMovement());
            return;
        }

        if (!(level() instanceof ServerLevel sl)) return;

        if (age >= MAX_LIFETIME) {
            sl.sendParticles(ParticleTypes.SOUL, getX(), getY(), getZ(), 4, 0.1, 0.1, 0.1, 0.02);
            discard();
            return;
        }

        // Priority 1: Homing to player holding SoulLanternItem with room for charge (base 16m; Soul Siphon I/II -> 22m/28m & +2/+3 charges!)
        Player lanternHolder = findLanternHolder(sl);
        if (lanternHolder != null) {
            ItemStack lantern = getChargeableLantern(lanternHolder);
            int siphonLvl = ModEnchantments.getLevel(sl, lantern, ModEnchantments.SOUL_SIPHON);
            Vec3 targetPos = lanternHolder.getEyePosition().subtract(0, 0.35, 0);
            steerToward(targetPos, 0.38 + 0.08 * siphonLvl);
            if (position().distanceToSqr(targetPos) < 1.25) {
                int gain = 1 + siphonLvl;
                if (!lantern.isEmpty() && SoulLanternItem.addCharges(lantern, gain)) {
                    sl.playSound(null, lanternHolder.blockPosition(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.65F, 1.5F + siphonLvl * 0.1F);
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, getX(), getY(), getZ(), 6 + siphonLvl * 3, 0.1, 0.1, 0.1, 0.03);
                    discard();
                    return;
                }
            }
        } else {
            // Priority 2: Homing to SoulAnchor (charges < 4) or lit SoulBrazier within 16m
            BlockPos blockTarget = findSinkBlock(sl);
            if (blockTarget != null) {
                Vec3 center = Vec3.atCenterOf(blockTarget).add(0, 0.35, 0);
                steerToward(center, 0.28);
                if (position().distanceToSqr(center) < 0.85) {
                    if (sl.getBlockEntity(blockTarget) instanceof SoulAnchorBlockEntity anchorBe && anchorBe.absorbSoulEmber()) {
                        sl.playSound(null, blockTarget, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 0.7F, 1.4F);
                        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y, center.z, 8, 0.15, 0.15, 0.15, 0.03);
                        discard();
                        return;
                    }
                    if (sl.getBlockEntity(blockTarget) instanceof SoulBrazierBlockEntity brazierBe && brazierBe.absorbSoulEmber()) {
                        sl.playSound(null, blockTarget, SoundEvents.SOUL_ESCAPE.value(), SoundSource.BLOCKS, 0.7F, 1.4F);
                        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x, center.y, center.z, 8, 0.15, 0.15, 0.15, 0.03);
                        discard();
                        return;
                    }
                }
            } else {
                // Gentle floating hover
                double bob = Math.sin(age * 0.15) * 0.015;
                setDeltaMovement(getDeltaMovement().scale(0.92).add(0, bob, 0));
            }
        }

        move(MoverType.SELF, getDeltaMovement());
    }

    private void steerToward(Vec3 target, double speed) {
        Vec3 dir = target.subtract(position());
        double len = dir.length();
        if (len > 1e-4) {
            Vec3 desired = dir.scale(speed / len);
            setDeltaMovement(getDeltaMovement().lerp(desired, 0.28));
        }
    }

    @Nullable
    private Player findLanternHolder(ServerLevel sl) {
        AABB box = getBoundingBox().inflate(28.0);
        List<Player> players = sl.getEntitiesOfClass(Player.class, box, p -> {
            if (!p.isAlive() || p.isSpectator()) return false;
            ItemStack lantern = getChargeableLantern(p);
            if (lantern.isEmpty()) return false;
            int siphonLvl = ModEnchantments.getLevel(sl, lantern, ModEnchantments.SOUL_SIPHON);
            double range = 16.0 + 6.0 * siphonLvl;
            return p.distanceToSqr(this) <= range * range;
        });
        Player best = null;
        double bestDist = Double.MAX_VALUE;
        for (Player p : players) {
            double d = p.distanceToSqr(this);
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    private static ItemStack getChargeableLantern(Player player) {
        ItemStack main = player.getMainHandItem();
        if (main.is(ModItems.SOUL_LANTERN_ITEM.get())
                && !SoulLanternItem.isDeployed(main)
                && SoulLanternItem.getCharges(main) < SoulLanternItem.MAX_CHARGES) {
            return main;
        }
        ItemStack off = player.getOffhandItem();
        if (off.is(ModItems.SOUL_LANTERN_ITEM.get())
                && !SoulLanternItem.isDeployed(off)
                && SoulLanternItem.getCharges(off) < SoulLanternItem.MAX_CHARGES) {
            return off;
        }
        return ItemStack.EMPTY;
    }

    @Nullable
    private BlockPos findSinkBlock(ServerLevel sl) {
        if (age % 5 != 0) return null;
        BlockPos origin = blockPosition();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-12, -5, -12), origin.offset(12, 5, 12))) {
            BlockState st = sl.getBlockState(pos);
            boolean match = (st.is(ModBlocks.SOUL_ANCHOR.get()) && st.getValue(SoulAnchorBlock.CHARGES) < 4)
                    || (st.is(ModBlocks.SOUL_BRAZIER.get()) && st.getValue(SoulBrazierBlock.LIT)
                    && sl.getBlockEntity(pos) instanceof SoulBrazierBlockEntity be && be.canAbsorbEmber());
            if (match) {
                double d = pos.distSqr(origin);
                if (d < bestDist) {
                    bestDist = d;
                    best = pos.immutable();
                }
            }
        }
        return best;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        age = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Age", age);
    }
}
