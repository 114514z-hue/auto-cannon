package dev.lorenzoellis.phalanx.block;

import dev.lorenzoellis.phalanx.combat.Hitscan;
import dev.lorenzoellis.phalanx.combat.Targeting;
import dev.lorenzoellis.phalanx.combat.Warhead;
import dev.lorenzoellis.phalanx.config.PhalanxConfig;
import dev.lorenzoellis.phalanx.registry.ModBlockEntities;
import dev.lorenzoellis.phalanx.registry.ModSounds;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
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

    /** Kills accumulated since the last chat summary, keyed by display name. */
    private final Map<String, Component> killNames = new LinkedHashMap<>();
    private final Map<String, Integer> killCounts = new LinkedHashMap<>();
    private int killTimer;

    public PhalanxBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PHALANX.get(), pos, state);
    }

    public static void serverTick(PhalanxBlockEntity be) {
        if (!(be.level instanceof ServerLevel server)) {
            return;
        }
        be.tickServer(server);
    }

    private void tickServer(ServerLevel level) {
        if (flash > 0) {
            flash--;
        }
        recoil = Math.max(0.0F, recoil - 0.25F);

        if (killTimer > 0 && --killTimer <= 0) {
            flushKillFeed(level);
        }

        if (!PhalanxConfig.ENABLED.get()) {
            firing = false;
            targetId = -1;
            return;
        }
        if (PhalanxConfig.REQUIRE_REDSTONE.get() && !level.hasNeighborSignal(worldPosition)) {
            firing = false;
            targetId = -1;
            return;
        }

        double radius = PhalanxConfig.ENGAGE_RADIUS.get();

        if (refreshTimer-- <= 0) {
            refreshTimer = TARGET_REFRESH;
            LivingEntity found = Targeting.findNearest(level, pivot(), radius);
            targetId = found == null ? -1 : found.getId();
        }

        LivingEntity target = resolve(level);
        if (target != null && !Targeting.hasLineOfSight(level, pivot(), target)) {
            // It ducked behind terrain, burrowed or was walled in: drop it instead of firing into the ground.
            targetId = -1;
            target = null;
        }
        if (target == null) {
            firing = false;
            aimAt(yaw, 10.0F);
            syncIfChanged();
            return;
        }

        float wantYaw = desiredYaw(target);
        float wantElev = desiredElevation(target);
        aimAt(wantYaw, wantElev);

        // The window shrinks with range: 2.5 degrees is nearly a block wide at ten steps but six
        // blocks wide at the rim of the envelope, which is how rounds used to sail past distant contacts.
        float tolerance = aimTolerance(target);
        boolean aligned = Math.abs(Mth.wrapDegrees(yaw - wantYaw)) <= tolerance
                && Math.abs(elevation - wantElev) <= tolerance;

        if (aligned && target.isAlive() && target.distanceToSqr(pivot()) <= radius * radius) {
            firing = true;
            double perTick = PhalanxConfig.FIRE_RATE_RPM.get() / 1200.0D;
            shotAccumulator += perTick;
            int guard = 0;
            while (shotAccumulator >= 1.0D && guard++ < 8) {
                shotAccumulator -= 1.0D;
                shoot(level, target);
            }
        } else {
            firing = false;
            shotAccumulator = Math.min(shotAccumulator, 0.9D);
        }
        syncIfChanged();
    }

    public static void clientTick(PhalanxBlockEntity be) {
        be.animPrevYaw = be.animYaw;
        be.animPrevElevation = be.animElevation;
        be.animYaw += Mth.wrapDegrees(be.yaw - be.animYaw) * 0.28F;
        be.animElevation += (be.elevation - be.animElevation) * 0.28F;
        be.animRecoil = Mth.lerp(0.35F, be.animRecoil, be.recoil);
    }

    private void aimAt(float wantYaw, float wantElevation) {
        float deltaYaw = Mth.wrapDegrees(wantYaw - yaw);
        yaw = Mth.wrapDegrees(yaw + Mth.clamp(deltaYaw, -YAW_RATE, YAW_RATE));
        float deltaElev = Mth.clamp(wantElevation, MIN_ELEV, MAX_ELEV) - elevation;
        elevation += Mth.clamp(deltaElev, -ELEV_RATE, ELEV_RATE);
    }

    @Nullable
    private LivingEntity resolve(ServerLevel level) {
        if (targetId < 0) {
            return null;
        }
        Entity entity = level.getEntity(targetId);
        if (!(entity instanceof LivingEntity living)) {
            return null;
        }
        if (!Targeting.isTarget(living)) {
            return null;
        }
        return living;
    }

    private Vec3 pivot() {
        return Vec3.atCenterOf(worldPosition).add(0.0D, 0.80D, 0.0D);
    }

    private float desiredYaw(LivingEntity target) {
        Vec3 delta = target.getEyePosition().subtract(pivot());
        return (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
    }

    private float desiredElevation(LivingEntity target) {
        Vec3 delta = target.getEyePosition().subtract(pivot());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float elev = (float) Math.toDegrees(Math.atan2(delta.y, horizontal));
        return Mth.clamp(elev, MIN_ELEV, MAX_ELEV);
    }

    /** Applies a small random cone around an already computed direction. */
    private Vec3 spread(Vec3 base, float spreadDegrees) {
        if (spreadDegrees <= 0.0F) {
            return base;
        }
        double jitterX = (level.random.nextDouble() - 0.5D) * Math.toRadians(spreadDegrees) * 2.0D;
        double jitterY = (level.random.nextDouble() - 0.5D) * Math.toRadians(spreadDegrees) * 2.0D;
        double yawRad = Math.toRadians(yaw);
        Vec3 right = new Vec3(Math.cos(yawRad), 0.0D, Math.sin(yawRad));
        Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);
        return base.add(right.scale(jitterX)).add(up.scale(jitterY)).normalize();
    }

    private Vec3 aimVector(float spreadDegrees) {
        double yawRad = Math.toRadians(yaw);
        double elevRad = Math.toRadians(elevation);
        Vec3 base = new Vec3(-Math.sin(yawRad) * Math.cos(elevRad),
                Math.sin(elevRad),
                Math.cos(yawRad) * Math.cos(elevRad));
        if (spreadDegrees <= 0.0F) {
            return base;
        }
        double jitterX = (level.random.nextDouble() - 0.5D) * Math.toRadians(spreadDegrees) * 2.0D;
        double jitterY = (level.random.nextDouble() - 0.5D) * Math.toRadians(spreadDegrees) * 2.0D;
        Vec3 right = new Vec3(Math.cos(yawRad), 0.0D, Math.sin(yawRad));
        Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);
        return base.add(right.scale(jitterX)).add(up.scale(jitterY)).normalize();
    }

    /** Angular error the servo has to reach before it is allowed to shoot at this range. */
    private float aimTolerance(LivingEntity target) {
        double distance = Math.sqrt(target.distanceToSqr(pivot()));
        float degrees = (float) Math.toDegrees(Math.atan2(0.75D, Math.max(1.0D, distance)));
        return Mth.clamp(degrees, AIM_TOLERANCE_MIN, AIM_TOLERANCE_MAX);
    }

    private void shoot(ServerLevel level, LivingEntity aimed) {
        Vec3 muzzle = pivot().add(aimVector(0.0F).scale(0.92D));
        Vec3 direction;
        if (aimed != null && aimed.isAlive()) {
            // Fire at where the contact actually is right now instead of along the lagging turret axis,
            // otherwise a 2.5 degree servo error turns into metres of miss at long range.
            direction = aimed.getBoundingBox().getCenter().subtract(muzzle).normalize();
            direction = spread(direction, 0.25F);
        } else {
            direction = aimVector(1.5F);
        }
        double range = PhalanxConfig.ENGAGE_RADIUS.get();

        Hitscan.Outcome outcome = Hitscan.trace(level, muzzle, direction, range);

        level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z,
                3, 0.05D, 0.05D, 0.05D, 0.02D);

        if (outcome.entity() != null) {
            recordKills(level, Warhead.impact(level, outcome.point(), (LivingEntity) outcome.entity()));
        } else if (outcome.point() != null) {
            level.sendParticles(ParticleTypes.CRIT, outcome.point().x, outcome.point().y, outcome.point().z,
                    3, 0.1D, 0.1D, 0.1D, 0.08D);
            level.sendParticles(ParticleTypes.SMOKE, outcome.point().x, outcome.point().y, outcome.point().z,
                    2, 0.1D, 0.1D, 0.1D, 0.02D);
        }

        float volume = (float) (double) PhalanxConfig.SOUND_VOLUME.get();
        level.playSound(null, worldPosition, ModSounds.FIRE.get(), SoundSource.NEUTRAL, volume, 1.0F);

        flash = 2;
        spin += 60.0F;
        recoil = 1.0F;
        shots++;
    }

    /* ------------------------------------------------------------ kill feed */

    /**
     * Collects what a single round finished off. Counts are grouped per display name so a sustained
     * burst of twenty rounds a second still produces one readable chat line instead of a wall of text.
     */
    private void recordKills(ServerLevel level, List<LivingEntity> killed) {
        if (!PhalanxConfig.KILL_FEED.get() || killed.isEmpty()) {
            return;
        }
        for (LivingEntity victim : killed) {
            Component name = victim.getDisplayName().copy();
            String key = name.getString();
            killNames.putIfAbsent(key, name);
            killCounts.merge(key, 1, Integer::sum);
        }
        int interval = PhalanxConfig.KILL_FEED_INTERVAL.get();
        if (interval <= 0) {
            flushKillFeed(level);
        } else if (killTimer <= 0) {
            killTimer = interval * 20;
        }
    }

    private void flushKillFeed(ServerLevel level) {
        killTimer = 0;
        if (killCounts.isEmpty()) {
            return;
        }
        MutableComponent body = Component.empty();
        int total = 0;
        boolean first = true;
        for (Map.Entry<String, Integer> entry : killCounts.entrySet()) {
            if (!first) {
                body.append(Component.literal("、"));
            }
            body.append(Component.translatable("phalanx.killfeed.entry",
                    killNames.get(entry.getKey()), entry.getValue()));
            total += entry.getValue();
            first = false;
        }
        killCounts.clear();
        killNames.clear();

        Component line = Component.translatable("phalanx.killfeed.header")
                .withStyle(ChatFormatting.AQUA)
                .copy()
                .append(body)
                .append(Component.translatable("phalanx.killfeed.total", total)
                        .withStyle(ChatFormatting.DARK_GRAY));

        double reach = PhalanxConfig.ENGAGE_RADIUS.get() + 32.0D;
        double reachSqr = reach * reach;
        Vec3 centre = Vec3.atCenterOf(worldPosition);
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(centre) <= reachSqr) {
                player.sendSystemMessage(line);
            }
        }
    }

    private void syncIfChanged() {
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
    }

    /* ---------------------------------------------------------------- sync */

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putFloat("Yaw", yaw);
        tag.putFloat("Elevation", elevation);
        tag.putFloat("Spin", spin);
        tag.putFloat("Recoil", recoil);
        tag.putInt("Flash", flash);
        tag.putInt("Shots", shots);
        tag.putBoolean("Firing", firing);
        tag.putInt("TargetId", targetId);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        yaw = tag.getFloat("Yaw");
        elevation = tag.getFloat("Elevation");
        spin = tag.getFloat("Spin");
        recoil = tag.getFloat("Recoil");
        flash = tag.getInt("Flash");
        shots = tag.getInt("Shots");
        firing = tag.getBoolean("Firing");
        targetId = tag.getInt("TargetId");
        animYaw = yaw;
        animPrevYaw = yaw;
        animElevation = elevation;
        animPrevElevation = elevation;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Nullable
    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(3.2D);
    }

    /* ------------------------------------------------------------ accessors */

    public float yaw(float partialTick) {
        return Mth.lerp(partialTick, animPrevYaw, animYaw);
    }

    public float elevation(float partialTick) {
        return Mth.lerp(partialTick, animPrevElevation, animElevation);
    }

    public float recoil() {
        return animRecoil;
    }

    public float spin(float partialTick) {
        return spin + (firing ? 55.0F * partialTick : 0.0F);
    }

    public boolean flashing() {
        return flash > 0;
    }

    public boolean firing() {
        return firing;
    }

    public int shots() {
        return shots;
    }

    public int targetId() {
        return targetId;
    }

    public static Level levelOf(PhalanxBlockEntity be) {
        return be.level;
    }
}
