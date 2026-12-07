package com.soulfire.block;

import com.soulfire.registry.ModBlockEntities;
import com.soulfire.registry.ModItems;
import com.soulfire.soul.SoulWorldInfusionHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.List;

/**
 * Deterministic & Hopper-Automatable FSM for SoulBrazierBlock (SM-3.3 & SM-6.1).
 */
public class SoulBrazierBlockEntity extends BlockEntity {
    public static final int CATALYSIS_GOAL = 900; // 45 seconds
    public static final int MAX_EMBER_ENERGY = 20;
    public static final double REPEL_RADIUS = 14.0;
    public static final double PIGLIN_REPEL_RADIUS = 12.0;

    private int catalysisProgress = 0;
    private int emberEnergy = 0;
    private int tickCounter = 0;

    private final ItemStackHandler outputInventory = new ItemStackHandler(1) {
        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
            syncCrystalState();
        }
    };

    private final IItemHandler extractOnlyHandler = new IItemHandler() {
        @Override public int getSlots() { return outputInventory.getSlots(); }
        @Override public ItemStack getStackInSlot(int slot) { return outputInventory.getStackInSlot(slot); }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return outputInventory.extractItem(slot, amount, simulate);
        }
        @Override public int getSlotLimit(int slot) { return outputInventory.getSlotLimit(slot); }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
    };

    public SoulBrazierBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SOUL_BRAZIER.get(), pos, state);
    }

    public IItemHandler getExtractHandler() {
        return extractOnlyHandler;
    }

    public ItemStack takeCrystal() {
        return outputInventory.extractItem(0, 64, false);
    }

    public boolean canAbsorbEmber() {
        if (!(level instanceof ServerLevel sl)) return false;
        if (!getBlockState().getValue(SoulBrazierBlock.LIT)) return false;
        return emberEnergy < MAX_EMBER_ENERGY || SoulWorldInfusionHandler.findCryingObsidianAbove(sl, worldPosition) != null;
    }

    public boolean absorbSoulEmber() {
        if (!(level instanceof ServerLevel sl)) return false;
        if (!getBlockState().getValue(SoulBrazierBlock.LIT)) return false;
        boolean catalyzing = SoulWorldInfusionHandler.findCryingObsidianAbove(sl, worldPosition) != null;
        if (emberEnergy >= MAX_EMBER_ENERGY && !catalyzing) return false;
        emberEnergy = Math.min(MAX_EMBER_ENERGY, emberEnergy + 4);
        if (catalyzing) {
            catalysisProgress = Math.min(CATALYSIS_GOAL, catalysisProgress + 40);
        }
        setChanged();
        return true;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, SoulBrazierBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) return;
        if (!state.getValue(SoulBrazierBlock.LIT)) {
            be.catalysisProgress = 0;
            return;
        }
        be.tickCounter++;

        // 1. Repel Phantoms (14m) & non-brute Piglins (12m) every 20 ticks
        if (be.tickCounter % 20 == 0) {
            AABB repelBox = new AABB(pos).inflate(REPEL_RADIUS);
            Vec3 center = Vec3.atCenterOf(pos);
            double phantomRadiusSqr = REPEL_RADIUS * REPEL_RADIUS;
            List<Phantom> phantoms = sl.getEntitiesOfClass(Phantom.class, repelBox);
            for (Phantom phantom : phantoms) {
                if (phantom.distanceToSqr(center) <= phantomRadiusSqr) {
                    Vec3 away = phantom.position().subtract(center).normalize().scale(0.35);
                    phantom.setDeltaMovement(away.x, Math.max(0.12, away.y), away.z);
                    phantom.setTarget(null);
                }
            }
            double piglinRadiusSqr = PIGLIN_REPEL_RADIUS * PIGLIN_REPEL_RADIUS;
            List<Piglin> piglins = sl.getEntitiesOfClass(Piglin.class, repelBox);
            for (Piglin piglin : piglins) {
                Vec3 away = piglin.position().subtract(center);
                if (away.lengthSqr() < piglinRadiusSqr) {
                    Vec3 dir = new Vec3(away.x, 0, away.z).normalize();
                    piglin.getNavigation().moveTo(piglin.getX() + dir.x * 6, piglin.getY(), piglin.getZ() + dir.z * 6, 1.15);
                }
            }
        }

        // 2. Ember-Fueled Mending Aura within 8m every 40 ticks (strictly requires stored emberEnergy!)
        if (be.tickCounter % 40 == 0 && be.emberEnergy > 0) {
            AABB auraBox = new AABB(pos).inflate(8.0);
            List<Player> players = sl.getEntitiesOfClass(Player.class, auraBox, p -> p.isAlive() && !p.isSpectator());
            var mendingHolder = sl.registryAccess().lookup(net.minecraft.core.registries.Registries.ENCHANTMENT)
                    .flatMap(l -> l.get(Enchantments.MENDING));
            if (mendingHolder.isPresent()) {
                for (Player player : players) {
                    if (be.emberEnergy <= 0) break;
                    for (EquipmentSlot slot : EquipmentSlot.values()) {
                        ItemStack eq = player.getItemBySlot(slot);
                        if (eq.isDamaged() && eq.getEnchantmentLevel(mendingHolder.get()) > 0) {
                            eq.setDamageValue(Math.max(0, eq.getDamageValue() - 1));
                            be.emberEnergy--;
                            be.setChanged();
                            sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                                    player.getX(), player.getY() + 1.0, player.getZ(),
                                    3, 0.25, 0.3, 0.25, 0.02);
                            break;
                        }
                    }
                }
            }
        }

        // 3. Purple Tear Catalysis (紫泪淬火) FSM
        BlockPos cryingPos = SoulWorldInfusionHandler.findCryingObsidianAbove(sl, pos);
        if (cryingPos != null) {
            be.catalysisProgress++;
            if (be.tickCounter % 8 == 0) {
                sl.sendParticles(ParticleTypes.DRIPPING_OBSIDIAN_TEAR,
                        cryingPos.getX() + 0.5, cryingPos.getY() - 0.05, cryingPos.getZ() + 0.5,
                        2, 0.14, 0.0, 0.14, 0.0);
                sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                        pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                        2, 0.16, 0.15, 0.16, 0.01);
            }
            if (be.catalysisProgress >= CATALYSIS_GOAL) {
                be.catalysisProgress = 0;
                ItemStack crystal = new ItemStack(ModItems.CRYING_SOUL_CRYSTAL.get());
                ItemStack remainder = be.outputInventory.insertItem(0, crystal, false);
                if (!remainder.isEmpty()) {
                    ItemEntity popped = new ItemEntity(sl, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, remainder);
                    popped.setDeltaMovement(0, 0.22, 0);
                    sl.addFreshEntity(popped);
                }
                sl.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.3F);
                sl.sendParticles(ParticleTypes.SOUL, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                        14, 0.25, 0.25, 0.25, 0.05);
                SoulWorldInfusionHandler.maybeDepleteCryingObsidian(sl, cryingPos);
                be.setChanged();
            }
        } else if (be.catalysisProgress > 0) {
            be.catalysisProgress = 0;
        }
    }

    private void syncCrystalState() {
        if (level == null || level.isClientSide) return;
        boolean hasCrystal = !outputInventory.getStackInSlot(0).isEmpty();
        BlockState state = getBlockState();
        if (state.hasProperty(SoulBrazierBlock.HAS_CRYSTAL) && state.getValue(SoulBrazierBlock.HAS_CRYSTAL) != hasCrystal) {
            level.setBlock(worldPosition, state.setValue(SoulBrazierBlock.HAS_CRYSTAL, hasCrystal), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("Catalysis", catalysisProgress);
        tag.putInt("EmberEnergy", emberEnergy);
        tag.put("Output", outputInventory.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        catalysisProgress = tag.getInt("Catalysis");
        emberEnergy = tag.getInt("EmberEnergy");
        if (tag.contains("Output")) {
            outputInventory.deserializeNBT(registries, tag.getCompound("Output"));
        }
    }
}
