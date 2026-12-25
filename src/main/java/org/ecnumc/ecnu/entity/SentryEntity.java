package org.ecnumc.ecnu.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class SentryEntity extends Monster implements RangedAttackMob {
    private static final EntityDataAccessor<Boolean> IS_VOID = SynchedEntityData.defineId(SentryEntity.class, EntityDataSerializers.BOOLEAN);

    public SentryEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 20, true);
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 300.0D)
                .add(Attributes.FLYING_SPEED, 0.8D)
                .add(Attributes.MOVEMENT_SPEED, 0.4D)
                .add(Attributes.ATTACK_DAMAGE, 18.0D)
                .add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        return nav;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new RangedAttackGoal(this, 1.25D, 40, 25.0F));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.5D, false));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomFlyingGoal(this, 1.0D));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 16.0F));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Monster.class, true, e -> !(e instanceof SentryEntity)));
    }

    @Override
    public void performRangedAttack(LivingEntity target, float distanceFactor) {
        Vec3 view = this.getViewVector(1.0F);
        double dX = target.getX() - (this.getX() + view.x * 1.5D);
        double dY = target.getY(0.5D) - (this.getY(0.5D));
        double dZ = target.getZ() - (this.getZ() + view.z * 1.5D);

        int power = this.isVoid() ? 4 : 2;
        LargeFireball blast = new LargeFireball(this.level(), this, dX, dY, dZ, power);
        blast.setPos(this.getX() + view.x * 1.5D, this.getY(0.5D), this.getZ() + view.z * 1.5D);
        this.level().addFreshEntity(blast);
        this.playSound(SoundEvents.BLAZE_SHOOT, 2.0F, 0.8F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide) {
            if (!this.isVoid() && this.getHealth() <= this.getMaxHealth() * 0.3F) {
                this.setVoid(true);
                this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(32.0D);
                this.playSound(SoundEvents.WITHER_SPAWN, 2.0F, 0.7F);
            }

            if (this.isVoid() && this.tickCount % 20 == 0) {
                this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(8.0D), e -> e != this && !(e instanceof Player))
                        .forEach(enemy -> {
                            enemy.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1));
                            enemy.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 60, 0));
                        });
            }
        } else {
            if (this.isVoid()) {
                this.level().addParticle(ParticleTypes.LARGE_SMOKE, this.getRandomX(0.6D), this.getRandomY(), this.getRandomZ(0.6D), 0, 0.05D, 0);
            } else {
                this.level().addParticle(ParticleTypes.FLAME, this.getRandomX(0.5D), this.getRandomY(), this.getRandomZ(0.5D), 0, 0.02D, 0);
            }
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(IS_VOID, false);
    }

    public boolean isVoid() {
        return this.entityData.get(IS_VOID);
    }

    public void setVoid(boolean isVoid) {
        this.entityData.set(IS_VOID, isVoid);
    }
}
