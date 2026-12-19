package dev.lorenzoellis.phalanx.block;

import dev.lorenzoellis.phalanx.combat.Hitscan;
import dev.lorenzoellis.phalanx.combat.Targeting;
import dev.lorenzoellis.phalanx.combat.Warhead;
import dev.lorenzoellis.phalanx.config.PhalanxConfig;
import dev.lorenzoellis.phalanx.registry.ModBlockEntities;
import dev.lorenzoellis.phalanx.network.FireVisualPacket;
import dev.lorenzoellis.phalanx.network.VisualNetwork;
import dev.lorenzoellis.phalanx.client.TurretAudio;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

public class PhalanxBlockEntity extends BlockEntity {
   private static final float YAW_RATE = 9.0F;
   private static final float ELEV_RATE = 7.0F;
   private static final float AIM_TOLERANCE_MIN = 0.8F;
   private static final float AIM_TOLERANCE_MAX = 2.5F;
   private static final float MIN_ELEV = -10.0F;
   private static final float MAX_ELEV = 85.0F;
   private static final int TARGET_REFRESH = 4;
   private float yaw;
   private float elevation = 10.0F;
   private float spin;
   private float recoil;
   private int flash;
   private int shots;
   private boolean firing;
   private int targetId = -1;
   private int refreshTimer;
   private double shotAccumulator;
   private float animYaw;
   private float animPrevYaw;
   private float animElevation;
   private float animPrevElevation;
   private float animRecoil;
   private final Map<String, Component> killNames = new LinkedHashMap<>();
   private final Map<String, Integer> killCounts = new LinkedHashMap<>();
   private int killTimer;
   private float syncedYaw = Float.NaN, syncedElevation = Float.NaN;
   private int syncedTarget = -1;
   private boolean syncedFiring;
   private long lastVisualSync = Long.MIN_VALUE;
   private double smokeCredit;
   private boolean animationInitialized;
   private float animSpin, prevAnimSpin;
   private int stableTicks, stableTarget = -1;
   private boolean syncedHolding;
   private static final int SETTLE_TICKS = 3;
   private int clientTarget = -1;

   public PhalanxBlockEntity(BlockPos pos, BlockState state) {
      super((BlockEntityType)ModBlockEntities.PHALANX.get(), pos, state);
   }

   public static void serverTick(PhalanxBlockEntity be) {
      if (be.level instanceof ServerLevel server) {
         be.tickServer(server);
      }
   }

   private void tickServer(ServerLevel level) {
      if (this.flash > 0) {
         this.flash--;
      }

      this.recoil = Math.max(0.0F, this.recoil - 0.25F);
      if (this.killTimer > 0 && --this.killTimer <= 0) {
         this.flushKillFeed(level);
      }

      if (!(Boolean)PhalanxConfig.ENABLED.get()) {
         this.firing = false;
         this.targetId = -1; stableTicks = 0;
         this.syncIfChanged();
      } else if ((Boolean)PhalanxConfig.REQUIRE_REDSTONE.get() && !level.hasNeighborSignal(this.worldPosition)) {
         this.firing = false;
         this.targetId = -1; stableTicks = 0;
         this.syncIfChanged();
      } else {
         double radius = (double)((Integer)PhalanxConfig.ENGAGE_RADIUS.get()).intValue();
         if (this.refreshTimer-- <= 0) {
            this.refreshTimer = 4;
            LivingEntity found = Targeting.findNearest(level, this.pivot(), radius);
            this.targetId = found == null ? -1 : found.getId();
         }

         LivingEntity target = this.resolve(level);
         if (target != null && !Targeting.hasLineOfSight(level, this.pivot(), target)) {
            this.targetId = -1; stableTicks = 0;
            target = null;
         }

         if (target == null) {
            stableTicks = 0;
            this.firing = false;
            this.aimAt(this.yaw, 10.0F);
            this.syncIfChanged();
         } else {
            float wantYaw = this.desiredYaw(target);
            float wantElev = this.desiredElevation(target);
            // A small tracking deadband keeps both axes stationary throughout a burst.
            float tolerance = this.aimTolerance(target);
            if (stableTarget != targetId || Math.abs(Mth.wrapDegrees(yaw - wantYaw)) > tolerance
                  || Math.abs(elevation - wantElev) > tolerance) {
               stableTarget = targetId;
               stableTicks = 0;
            }
            if (stableTicks == 0) {
               this.aimAt(wantYaw, wantElev);
               if (Math.abs(Mth.wrapDegrees(yaw - wantYaw)) < .001F && Math.abs(elevation - wantElev) < .001F)
                  stableTicks = 1;
            } else if (stableTicks <= SETTLE_TICKS) {
               stableTicks++;
            }
            if (stableTicks > SETTLE_TICKS && target.isAlive() && target.distanceToSqr(this.pivot()) <= radius * radius) {
               this.firing = true;
               double perTick = (double)((Integer)PhalanxConfig.FIRE_RATE_RPM.get()).intValue() / 1200.0;
               this.shotAccumulator += perTick;
               int guard = 0;

               while (this.shotAccumulator >= 1.0 && guard++ < 8 && target.isAlive()) {
                  this.shotAccumulator--;
                  this.shoot(level, target);
               }
            } else {
               this.firing = false;
               this.shotAccumulator = Math.min(this.shotAccumulator, 0.9);
            }

            this.syncIfChanged();
         }
      }
   }

   public static void clientTick(PhalanxBlockEntity be) {
      be.animPrevYaw = be.animYaw;
      be.animPrevElevation = be.animElevation;
      float turn = Mth.wrapDegrees(be.yaw - be.animYaw);
      be.animYaw += Mth.clamp(turn, -2 * YAW_RATE, 2 * YAW_RATE);
      be.animElevation += Mth.clamp(be.elevation - be.animElevation, -2 * ELEV_RATE, 2 * ELEV_RATE);
      if (be.firing) be.holdPose(be.yaw, be.elevation);
      be.animRecoil = Mth.lerp(0.35F, be.animRecoil, be.firing ? 0.65F : 0.0F);
      be.prevAnimSpin = be.animSpin;
      if (be.firing) {
         be.animSpin += (360.0F / 6) * PhalanxConfig.FIRE_RATE_RPM.get() / 1200.0F;
         if (be.animSpin >= 360.0F) { be.animSpin -= 360.0F; be.prevAnimSpin -= 360.0F; }
      }
      boolean moving = Math.abs(Mth.wrapDegrees(be.yaw - be.animYaw)) > 0.35F || Math.abs(be.elevation - be.animElevation) > 0.35F;
      boolean acquired = be.targetId >= 0 && be.targetId != be.clientTarget;
      be.clientTarget = be.targetId;
      TurretAudio.offer(be, moving, acquired);
   }

   // The shot event can arrive before the matching block update on a busy connection.
   public void holdPose(float heading, float pitch) {
      animPrevYaw = animYaw = heading;
      animPrevElevation = animElevation = pitch;
   }

   private void aimAt(float wantYaw, float wantElevation) {
      float deltaYaw = Mth.wrapDegrees(wantYaw - this.yaw);
      this.yaw = Mth.wrapDegrees(this.yaw + Mth.clamp(deltaYaw, -9.0F, 9.0F));
      float deltaElev = Mth.clamp(wantElevation, -10.0F, 85.0F) - this.elevation;
      this.elevation = this.elevation + Mth.clamp(deltaElev, -7.0F, 7.0F);
   }

   @Nullable
   private LivingEntity resolve(ServerLevel level) {
      if (this.targetId < 0) {
         return null;
      } else if (level.getEntity(this.targetId) instanceof LivingEntity living) {
         return !Targeting.isTarget(living) ? null : living;
      } else {
         return null;
      }
   }

   private Vec3 pivot() {
      return Vec3.atCenterOf(this.worldPosition).add(0.0, 0.8, 0.0);
   }

   private float desiredYaw(LivingEntity target) {
      Vec3 delta = target.getBoundingBox().getCenter().subtract(this.pivot());
      return (float)Math.toDegrees(Math.atan2(-delta.x, delta.z));
   }

   private float desiredElevation(LivingEntity target) {
      Vec3 delta = target.getBoundingBox().getCenter().subtract(this.pivot());
      double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
      float elev = (float)Math.toDegrees(Math.atan2(delta.y, horizontal));
      return Mth.clamp(elev, -10.0F, 85.0F);
   }

   private Vec3 spread(Vec3 base, float spreadDegrees) {
      if (spreadDegrees <= 0.0F) {
         return base;
      } else {
         double jitterX = (this.level.random.nextDouble() - 0.5) * Math.toRadians((double)spreadDegrees) * 2.0;
         double jitterY = (this.level.random.nextDouble() - 0.5) * Math.toRadians((double)spreadDegrees) * 2.0;
         double yawRad = Math.toRadians((double)this.yaw);
         Vec3 right = new Vec3(Math.cos(yawRad), 0.0, Math.sin(yawRad));
         Vec3 up = new Vec3(0.0, 1.0, 0.0);
         return base.add(right.scale(jitterX)).add(up.scale(jitterY)).normalize();
      }
   }

   private Vec3 aimVector(float spreadDegrees) {
      double yawRad = Math.toRadians((double)this.yaw);
      double elevRad = Math.toRadians((double)this.elevation);
      Vec3 base = new Vec3(-Math.sin(yawRad) * Math.cos(elevRad), Math.sin(elevRad), Math.cos(yawRad) * Math.cos(elevRad));
      if (spreadDegrees <= 0.0F) {
         return base;
      } else {
         double jitterX = (this.level.random.nextDouble() - 0.5) * Math.toRadians((double)spreadDegrees) * 2.0;
         double jitterY = (this.level.random.nextDouble() - 0.5) * Math.toRadians((double)spreadDegrees) * 2.0;
         Vec3 right = new Vec3(Math.cos(yawRad), 0.0, Math.sin(yawRad));
         Vec3 up = new Vec3(0.0, 1.0, 0.0);
         return base.add(right.scale(jitterX)).add(up.scale(jitterY)).normalize();
      }
   }

   private float aimTolerance(LivingEntity target) {
      double distance = Math.sqrt(target.distanceToSqr(this.pivot()));
      float degrees = (float)Math.toDegrees(Math.atan2(0.75, Math.max(1.0, distance)));
      return Mth.clamp(degrees, 0.8F, 2.5F);
   }

   private void shoot(ServerLevel level, LivingEntity aimed) {
      Vec3 muzzle = this.pivot().add(this.aimVector(0.0F).scale(0.92));
      Vec3 direction;
      if (aimed != null && aimed.isAlive()) {
         direction = aimed.getBoundingBox().getCenter().subtract(muzzle).normalize();
         direction = this.spread(direction, 0.25F);
      } else {
         direction = this.aimVector(1.5F);
      }

      double range = (double)((Integer)PhalanxConfig.ENGAGE_RADIUS.get()).intValue();
      Hitscan.Outcome outcome = Hitscan.trace(level, muzzle, direction, range);
      Vec3 visualHit = outcome.point();
      if (outcome.entity() != null) {
         // Combat uses a padded hit box. Place sparks on the unpadded entity instead.
         AABB bounds = outcome.entity().getBoundingBox();
         visualHit = bounds.clip(muzzle, muzzle.add(direction.scale(range))).orElseGet(() ->
            new Vec3(Mth.clamp(outcome.point().x,bounds.minX,bounds.maxX),
                     Mth.clamp(outcome.point().y,bounds.minY,bounds.maxY),
                     Mth.clamp(outcome.point().z,bounds.minZ,bounds.maxZ)));
         this.recordKills(level, Warhead.impact(level, outcome.point(), (LivingEntity)outcome.entity()));
      }
      this.flash = 2;
      this.spin = (this.spin + 360.0F / 6) % 360.0F;
      this.recoil = 1.0F;
      this.shots++;
      int flags = 0;
      if (PhalanxConfig.MUZZLE_SMOKE.get()) {
         smokeCredit += PhalanxConfig.SMOKE_RATE.get() * 60.0 / PhalanxConfig.FIRE_RATE_RPM.get();
         if (smokeCredit >= 1.0) {
            flags |= FireVisualPacket.SMOKE;
            smokeCredit %= 1.0;
         }
      }
      int casingEvery = PhalanxConfig.SHELL_CASING_EVERY.get();
      if (PhalanxConfig.SHELL_CASINGS.get() && casingEvery > 0 && Math.floorMod(shots, casingEvery) == 0) flags |= FireVisualPacket.CASING;
      if (PhalanxConfig.IMPACT_EFFECTS.get() && (outcome.entity() != null || muzzle.distanceToSqr(outcome.point()) < (range - .001) * (range - .001))) {
         flags |= FireVisualPacket.IMPACT;
      }
      VisualNetwork.send(level, FireVisualPacket.from(worldPosition, muzzle, visualHit, shots, flags));
   }

   private void recordKills(ServerLevel level, List<LivingEntity> killed) {
      if ((Boolean)PhalanxConfig.KILL_FEED.get() && !killed.isEmpty()) {
         for (LivingEntity victim : killed) {
            Component name = victim.getDisplayName().copy();
            String key = name.getString();
            this.killNames.putIfAbsent(key, name);
            this.killCounts.merge(key, 1, Integer::sum);
         }

         int interval = (Integer)PhalanxConfig.KILL_FEED_INTERVAL.get();
         if (interval <= 0) {
            this.flushKillFeed(level);
         } else if (this.killTimer <= 0) {
            this.killTimer = interval * 20;
         }
      }
   }

   private void flushKillFeed(ServerLevel level) {
      this.killTimer = 0;
      if (!this.killCounts.isEmpty()) {
         MutableComponent body = Component.empty();
         int total = 0;
         boolean first = true;

         for (Entry<String, Integer> entry : this.killCounts.entrySet()) {
            if (!first) {
               body.append(Component.literal("、"));
            }

            body.append(Component.translatable("phalanx.killfeed.entry", new Object[]{this.killNames.get(entry.getKey()), entry.getValue()}));
            total += entry.getValue();
            first = false;
         }

         this.killCounts.clear();
         this.killNames.clear();
         Component line = Component.translatable("phalanx.killfeed.header")
            .withStyle(ChatFormatting.AQUA)
            .copy()
            .append(body)
            .append(Component.translatable("phalanx.killfeed.total", new Object[]{total}).withStyle(ChatFormatting.DARK_GRAY));
         double reach = (double)((Integer)PhalanxConfig.ENGAGE_RADIUS.get()).intValue() + 32.0;
         double reachSqr = reach * reach;
         Vec3 centre = Vec3.atCenterOf(this.worldPosition);

         for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(centre) <= reachSqr) {
               player.sendSystemMessage(line);
            }
         }
      }
   }

   private void syncIfChanged() {
      if (this.level != null && !this.level.isClientSide) {
         long tick = this.level.getGameTime();
         boolean holding = stableTicks > 0;
         boolean transition = holding != syncedHolding || Float.isNaN(syncedYaw) || syncedFiring != firing || syncedTarget != targetId;
         boolean moved = Math.abs(Mth.wrapDegrees(yaw - syncedYaw)) > .05F || Math.abs(elevation - syncedElevation) > .05F;
         if (transition || (moved && tick - lastVisualSync >= Math.min(4, PhalanxConfig.VISUAL_SYNC_INTERVAL.get()))) {
            syncedHolding = holding;
            syncedYaw = yaw;
            syncedElevation = elevation;
            syncedFiring = firing;
            syncedTarget = targetId;
            lastVisualSync = tick;
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 2);
         }
      }
   }

   protected void saveAdditional(CompoundTag tag) {
      super.saveAdditional(tag);
      tag.putFloat("Yaw", this.yaw);
      tag.putFloat("Elevation", this.elevation);
      tag.putFloat("Spin", this.spin);
      tag.putFloat("Recoil", this.recoil);
      tag.putInt("Flash", this.flash);
      tag.putInt("Shots", this.shots);
      tag.putBoolean("Firing", this.firing);
      tag.putInt("TargetId", this.targetId);
   }

   public void load(CompoundTag tag) {
      super.load(tag);
      this.yaw = tag.getFloat("Yaw");
      this.elevation = tag.getFloat("Elevation");
      this.spin = tag.getFloat("Spin");
      this.recoil = tag.getFloat("Recoil");
      this.flash = tag.getInt("Flash");
      this.shots = tag.getInt("Shots");
      this.firing = tag.getBoolean("Firing") && (level == null || level.isClientSide);
      this.targetId = tag.getInt("TargetId");
      if (!animationInitialized) {
         this.animYaw = this.animPrevYaw = this.yaw;
         this.animElevation = this.animPrevElevation = this.elevation;
         this.animSpin = this.prevAnimSpin = this.spin % 360.0F;
         animationInitialized = true;
      }
   }

   public CompoundTag getUpdateTag() {
      CompoundTag tag = new CompoundTag();
      this.saveAdditional(tag);
      return tag;
   }

   @Nullable
   public ClientboundBlockEntityDataPacket getUpdatePacket() {
      return ClientboundBlockEntityDataPacket.create(this);
   }

   public AABB getRenderBoundingBox() {
      return new AABB(this.worldPosition).inflate(3.2);
   }

   public float yaw(float partialTick) {
      return Mth.lerp(partialTick, this.animPrevYaw, this.animYaw);
   }

   public float elevation(float partialTick) {
      return Mth.lerp(partialTick, this.animPrevElevation, this.animElevation);
   }

   public float recoil() {
      return this.animRecoil;
   }

   public float spin(float partialTick) {
      return Mth.lerp(partialTick, prevAnimSpin, animSpin);
   }

   public boolean flashing() {
      return this.flash > 0;
   }

   public boolean firing() {
      return this.firing;
   }

   public int shots() {
      return this.shots;
   }

   public int targetId() {
      return this.targetId;
   }

   public static Level levelOf(PhalanxBlockEntity be) {
      return be.level;
   }
}
