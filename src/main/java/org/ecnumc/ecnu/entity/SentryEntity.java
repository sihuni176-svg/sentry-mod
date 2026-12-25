package org.ecnumc.ecnu.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.entity.monster.WitherSkeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.entity.projectile.LargeFireball;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public class SentryEntity extends Monster implements RangedAttackMob {
    private static final EntityDataAccessor<Boolean> IS_VOID = SynchedEntityData.defineId(SentryEntity.class, EntityDataSerializers.BOOLEAN);
    private int skillCooldown = 0;

    public SentryEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.moveControl = new FlyingMoveControl(this, 25, true);
        this.setNoGravity(true);
    }

    // 1. 초인 스펙 & 상시 비행
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 500.0D)
                .add(Attributes.FLYING_SPEED, 1.15D)
                .add(Attributes.MOVEMENT_SPEED, 0.5D)
                .add(Attributes.ATTACK_DAMAGE, 22.0D)
                .add(Attributes.ARMOR, 16.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.85D)
                .add(Attributes.FOLLOW_RANGE, 64.0D);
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
        this.goalSelector.addGoal(1, new RangedAttackGoal(this, 1.35D, 30, 34.0F));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.8D, false));
        this.goalSelector.addGoal(3, new WaterAvoidingRandomFlyingGoal(this, 1.0D));
        this.goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 20.0F));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Monster.class, true, e -> !(e instanceof SentryEntity) && !(e instanceof WitherSkeleton)));
    }

    // 센트리 4 / 보이드 9: 태양 에너지 블라스트 & 그림자 3연발 유성
    @Override
    public void performRangedAttack(LivingEntity target, float distanceFactor) {
        Vec3 view = this.getViewVector(1.0F);
        double dX = target.getX() - (this.getX() + view.x * 1.5D);
        double dY = target.getY(0.5D) - (this.getY(0.5D));
        double dZ = target.getZ() - (this.getZ() + view.z * 1.5D);

        int count = this.isVoid() ? 3 : 1;
        int power = this.isVoid() ? 4 : 2;

        for (int i = 0; i < count; i++) {
            double spreadX = dX + (i - 1) * (this.isVoid() ? 2.0D : 0.0D);
            double spreadZ = dZ + (i - 1) * (this.isVoid() ? 2.0D : 0.0D);
            LargeFireball blast = new LargeFireball(this.level(), this, spreadX, dY, spreadZ, power);
            blast.setPos(this.getX() + view.x * 1.5D, this.getY(0.5D), this.getZ() + view.z * 1.5D);
            this.level().addFreshEntity(blast);
        }
        this.playSound(SoundEvents.BLAZE_SHOOT, 2.5F, 0.75F);
    }

    @Override
    public void tick() {
        super.tick();

        if (!this.level().isClientSide && this.level() instanceof ServerLevel serverLevel) {
            // 센트리 2: 분자 초재생
            if (this.tickCount % 30 == 0 && this.getHealth() < this.getMaxHealth()) {
                this.heal(this.isVoid() ? 10.0F : 5.0F);
            }

            // 보이드 1 & 2: 썬더볼츠 그림자 각성 (체력 40% 이하)
            if (!this.isVoid() && this.getHealth() <= this.getMaxHealth() * 0.40F) {
                this.setVoid(true);
                this.heal(120.0F);
                this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(42.0D);
                this.playSound(SoundEvents.WITHER_SPAWN, 3.0F, 0.5F);
                serverLevel.sendParticles(ParticleTypes.SQUID_INK, this.getX(), this.getY() + 1.0D, this.getZ(), 140, 4.5, 2.5, 4.5, 0.25);
                this.voidShadowClones(serverLevel);
            }

            // 센트리 3 & 보이드 3: 초신성 열기 오라 / 그림자 잠식 오라
            if (this.tickCount % 15 == 0) {
                List<LivingEntity> nearby = this.level().getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(14.0D), e -> e != this && !(e instanceof WitherSkeleton));
                for (LivingEntity victim : nearby) {
                    if (this.isVoid()) {
                        serverLevel.sendParticles(ParticleTypes.SQUID_INK, victim.getX(), victim.getY() + 1.0D, victim.getZ(), 20, 0.35, 0.8, 0.35, 0.02);
                        serverLevel.sendParticles(ParticleTypes.ASH, victim.getX(), victim.getY() + 1.0D, victim.getZ(), 12, 0.4, 0.8, 0.4, 0.01);
                        if (!(victim instanceof Player)) {
                            victim.addEffect(new MobEffectInstance(MobEffects.WITHER, 80, 2));
                            victim.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0));
                        } else {
                            victim.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0));
                        }
                    } else if (!(victim instanceof Player)) {
                        victim.setSecondsOnFire(2);
                    }
                }
            }

            // 액티브 7종 로테이션
            LivingEntity target = this.getTarget();
            if (target != null && target.isAlive()) {
                if (this.skillCooldown > 0) {
                    this.skillCooldown--;
                } else {
                    int roll = this.random.nextInt(7);
                    if (!this.isVoid()) {
                        this.executeSentrySkill(serverLevel, target, roll);
                        this.skillCooldown = 60;
                    } else {
                        this.executeVoidSkill(serverLevel, target, roll);
                        this.skillCooldown = 45;
                    }
                }
            }
        } else {
            if (this.isVoid()) {
                for (int i = 0; i < 3; i++) {
                    this.level().addParticle(ParticleTypes.SQUID_INK, this.getRandomX(0.8D), this.getRandomY(), this.getRandomZ(0.8D), 0, 0.05D, 0);
                    this.level().addParticle(ParticleTypes.LARGE_SMOKE, this.getRandomX(0.6D), this.getRandomY(), this.getRandomZ(0.6D), 0, 0.05D, 0);
                }
            } else {
                this.level().addParticle(ParticleTypes.FLAME, this.getRandomX(0.6D), this.getRandomY(), this.getRandomZ(0.6D), 0, 0.03D, 0);
                this.level().addParticle(ParticleTypes.END_ROD, this.getRandomX(0.5D), this.getRandomY(), this.getRandomZ(0.5D), 0, 0.02D, 0);
            }
        }
    }

    // 센트리 액티브 7종 (4~10번 능력)
    private void executeSentrySkill(ServerLevel level, LivingEntity target, int id) {
        List<LivingEntity> enemies = level.getEntitiesOfClass(LivingEntity.class, this.getBoundingBox().inflate(12.0D), e -> e != this && !(e instanceof Player));
        switch (id) {
            case 0 -> this.performRangedAttack(target, 1.0F); // 4. 태양 블라스트
            case 1 -> { // 5. 히트 비전
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                if (bolt != null) { bolt.moveTo(target.getX(), target.getY(), target.getZ()); level.addFreshEntity(bolt); }
            }
            case 2 -> this.fireSonicBeam(level, target, 16.0F); // 6. 초음속 충격파
            case 3 -> { // 7. 태양 플레어 폭발
                this.playSound(SoundEvents.GENERIC_EXPLODE, 2.5F, 1.2F);
                level.sendParticles(ParticleTypes.FLAME, this.getX(), this.getY() + 1, this.getZ(), 50, 3, 1.5, 3, 0.2);
                enemies.forEach(e -> { e.hurt(this.damageSources().mobAttack(this), 15.0F); e.setSecondsOnFire(6); });
            }
            case 4 -> { // 8. 마하 텔레포트 강타
                this.teleportTo(target.getX() - target.getLookAngle().x * 2, target.getY(), target.getZ() - target.getLookAngle().z * 2);
                this.playSound(SoundEvents.ENDERMAN_TELEPORT, 2.0F, 1.2F);
                target.hurt(this.damageSources().mobAttack(this), 22.0F);
            }
            case 5 -> { // 9. 백만 태양의 섬광
                level.sendParticles(ParticleTypes.FLASH, this.getX(), this.getY() + 1.5, this.getZ(), 3, 0, 0, 0, 0);
                enemies.forEach(e -> { e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 1)); e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0)); });
            }
            case 6 -> { // 10. 대기권 돌파 돌격
                Vec3 dash = target.position().subtract(this.position()).normalize();
                this.setDeltaMovement(dash.scale(2.2D));
                target.hurt(this.damageSources().mobAttack(this), 20.0F);
            }
        }
    }
