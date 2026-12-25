package org.ecnumc.ecnu.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.*;
import net.minecraft.world.entity.ai.navigation.*;
import net.minecraft.world.entity.monster.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class SentryEntity extends Monster implements RangedAttackMob {
    private static final EntityDataAccessor<Boolean> IS_VOID = SynchedEntityData.defineId(SentryEntity.class, EntityDataSerializers.BOOLEAN);
    private int cd = 0;

    public SentryEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 25, true);
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 500).add(Attributes.FLYING_SPEED, 1.15).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.ATTACK_DAMAGE, 22).add(Attributes.ARMOR, 16).add(Attributes.FOLLOW_RANGE, 64);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, level);
        nav.setCanFloat(true);
        return nav;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new RangedAttackGoal(this, 1.35, 30, 34));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.8, false));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomFlyingGoal(this, 1.0));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 20));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Monster.class, true, e -> !(e instanceof SentryEntity) && !(e instanceof WitherSkeleton)));
    }

    @Override
    public void performRangedAttack(LivingEntity t, float f) {
        Vec3 v = this.getViewVector(1.0F);
        int cnt = this.isVoid() ? 3 : 1;
        for (int i = 0; i < cnt; i++) {
            double sp = (i - 1) * (this.isVoid() ? 2.0 : 0.0);
            LargeFireball b = new LargeFireball(this.level(), this, t.getX() - this.getX() + sp, t.getY(0.5) - this.getY(0.5), t.getZ() - this.getZ() + sp, this.isVoid() ? 4 : 2);
            b.setPos(this.getX() + v.x * 1.5, this.getY(0.5), this.getZ() + v.z * 1.5);
            this.level().addFreshEntity(b);
        }
        this.playSound(SoundEvents.BLAZE_SHOOT, 2.5F, 0.75F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.level() instanceof ServerLevel sl) {
            if (this.tickCount % 30 == 0 && this.getHealth() < this.getMaxHealth()) this.heal(this.isVoid() ? 10 : 5);
            if (!this.isVoid() && this.getHealth() <= this.getMaxHealth() * 0.4F) {
                this.setVoid(true);
                this.heal(120);
                this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(42);
                this.playSound(SoundEvents.WITHER_SPAWN, 3.0F, 0.5F);
                sl.sendParticles(ParticleTypes.SQUID_INK, this.getX(), this.getY() + 1, this.getZ(), 120, 4, 2, 4, 0.2);
                this.spawnShadows(sl);
            }
            if (this.isVoid() && this.tickCount % 15 == 0) {
                this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(14), e -> e != this && !(e instanceof WitherSkeleton)).forEach(e -> {
                    sl.sendParticles(ParticleTypes.SQUID_INK, e.getX(), e.getY() + 1, e.getZ(), 18, 0.35, 0.8, 0.35, 0.02);
                    if (e instanceof Player) e.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
                    else { e.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 2)); e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0)); }
                });
            }
            LivingEntity t = this.getTarget();
            if (t != null && t.isAlive() && --this.cd <= 0) {
                int r = this.random.nextInt(3);
                if (!this.isVoid()) {
                    if (r == 0) { LightningBolt b = EntityType.LIGHTNING_BOLT.create(sl); if (b != null) { b.moveTo(t.getX(), t.getY(), t.getZ()); sl.addFreshEntity(b); } }
                    else if (r == 1) {
                        Vec3 s = this.position().add(0, 1.2, 0), d = t.position().add(0, 1, 0).subtract(s), dir = d.normalize();
                        for (int i = 1; i < Math.min(d.length(), 28); i++) { Vec3 p = s.add(dir.scale(i)); sl.sendParticles(ParticleTypes.SONIC_BOOM, p.x, p.y, p.z, 1, 0, 0, 0, 0); }
                        this.playSound(SoundEvents.WARDEN_SONIC_BOOM, 3.0F, 1.0F);
                        t.hurt(this.damageSources().sonicBoom(this), 18);
                        t.push(dir.x * 2.5, 0.8, dir.z * 2.5);
                    } else {
                        this.playSound(SoundEvents.GENERIC_EXPLODE, 2.5F, 1.2F);
                        sl.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 1, this.getZ(), 40, 3, 1.5, 3, 0.2);
                        this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(8), e -> e != this && !(e instanceof Player)).forEach(e -> { e.hurt(this.damageSources().mobAttack(this), 16); e.setSecondsOnFire(6); });
                    }
                    this.cd = 65;
                } else {
                    if (r == 0) this.spawnShadows(sl);
                    else if (r == 1) { for (int i = 0; i < 8; i++) { double a = i * (Math.PI / 4); sl.addFreshEntity(new EvokerFangs(sl, t.getX() + Math.cos(a) * 1.8, t.getY(), t.getZ() + Math.sin(a) * 1.8, (float) a, i * 2, this)); } }
                    else { t.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 50, 4)); t.addEffect(new MobEffectInstance(MobEffects.WITHER, 120, 2)); }
                    this.cd = 50;
                }
            }
        } else {
            this.level().addParticle(this.isVoid() ? ParticleTypes.SQUID_INK : ParticleTypes.FLAME, this.getRandomX(0.7), this.getRandomY(), this.getRandomZ(0.7), 0, 0.04, 0);
        }
    }

    private void spawnShadows(ServerLevel sl) {
        this.playSound(SoundEvents.WARDEN_EMERGE, 2.5F, 0.6F);
        for (int i = 0; i < 3; i++) {
            WitherSkeleton s = EntityType.WITHER_SKELETON.create(sl);
            if (s != null) { s.moveTo(this.getX() + (this.random.nextDouble() - 0.5) * 5, this.getY(), this.getZ() + (this.random.nextDouble() - 0.5) * 5); sl.addFreshEntity(s); }
        }
    }

    @Override protected void defineSynchedData() { super.defineSynchedData(); this.entityData.define(IS_VOID, false); }
    public boolean isVoid() { return this.entityData.get(IS_VOID); }
    public void setVoid(boolean v) { this.entityData.set(IS_VOID, v); }
}
