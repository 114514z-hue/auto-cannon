package dev.lorenzoellis.phalanx.client;

import dev.lorenzoellis.phalanx.block.PhalanxBlockEntity;
import dev.lorenzoellis.phalanx.config.PhalanxConfig;
import dev.lorenzoellis.phalanx.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;

import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Selects the nearest active turrets every client tick, with a global voice cap. */
@Mod.EventBusSubscriber(modid = "phalanx", value = Dist.CLIENT)
public final class TurretAudio {
    private static final int CAPACITY = 16;
    private static final Candidate[] candidates = new Candidate[CAPACITY];
    private static final Voice[] voices = new Voice[CAPACITY];
    private static final RandomSource random = RandomSource.create();
    private static ClientLevel level;
    private static int size, lockCooldown;

    static {
        for (int i = 0; i < CAPACITY; i++) {
            candidates[i] = new Candidate();
            voices[i] = new Voice();
        }
    }

    public static void offer(PhalanxBlockEntity turret, boolean moving, boolean acquired) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level != turret.getLevel()) return;
        boolean firing = turret.firing() && PhalanxConfig.LOOP_FIRE.get();
        moving &= PhalanxConfig.SERVO_SOUND.get();
        acquired &= PhalanxConfig.LOCK_ON_SOUND.get();
        if (!firing && !moving && !acquired) return;
        BlockPos pos = turret.getBlockPos();
        double distance = mc.player.distanceToSqr(pos.getX()+.5, pos.getY()+1.3, pos.getZ()+.5);
        if (distance >= 128*128) return;
        moving &= distance < 28*28;
        acquired &= distance < 28*28;
        if (!firing && !moving && !acquired) return;
        int limit = PhalanxConfig.MAX_SOUND_INSTANCES.get();
        int index = 0;
        while (index < size && candidates[index].distance <= distance) index++;
        if (index >= limit) return;
        int last = Math.min(size, limit-1);
        Candidate slot = candidates[last];
        for (int i = last; i > index; i--) candidates[i] = candidates[i-1];
        candidates[index] = slot;
        slot.pos = pos; slot.distance = distance; slot.firing = firing; slot.moving = moving; slot.lock = acquired;
        size = Math.min(size+1, limit);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        SoundManager manager = mc.getSoundManager();
        if (event.phase == TickEvent.Phase.START) {
            if (level != mc.level) {
                for (Voice voice : voices) voice.clear(manager);
                level = mc.level;
                lockCooldown = 0;
            }
            size = 0;
            return;
        }
        if (mc.isPaused()) return;
        if (lockCooldown > 0) lockCooldown--;
        if (level == null) return;
        float master = PhalanxConfig.SOUND_VOLUME.get().floatValue();
        if (master <= 0 || mc.options.getSoundSourceVolume(SoundSource.NEUTRAL) <= 0) {
            for (Voice voice : voices) voice.clear(manager);
            return;
        }
        for (Voice voice : voices) {
            if (voice.pos == null) continue;
            boolean keep = false;
            for (int i = 0; i < size; i++) if (voice.pos.equals(candidates[i].pos)) { keep = true; break; }
            if (!keep) voice.clear(manager);
        }
        // Attenuation also limits the combined output when several turrets run together.
        float gain = master / (float)Math.sqrt(Math.max(1, size));
        boolean layered = available(manager, ModSounds.RUMBLE.get()) && available(manager, ModSounds.SHRED.get());
        for (int i = 0; i < size; i++) {
            Candidate c = candidates[i];
            Voice voice = null;
            for (Voice v : voices) if (c.pos.equals(v.pos)) { voice = v; break; }
            if (voice == null) for (Voice v : voices) if (v.pos == null) { voice = v; v.pos = c.pos; break; }
            if (voice == null) continue;
            double distance = Math.sqrt(c.distance);
            float near = fade(distance, 10, 62), far = fade(distance, 12, 128);
            if (layered) {
                voice.layer(manager, 0, ModSounds.RUMBLE.get(), c.firing ? gain*1.25F*far : 0, 1);
                voice.layer(manager, 1, ModSounds.SHRED.get(), c.firing ? gain*1.22F*near : 0, 1);
                voice.layer(manager, 2, ModSounds.FEED.get(), c.firing && available(manager, ModSounds.FEED.get()) ? gain*.33F*fade(distance, 3, 24) : 0, 1);
            } else {
                // Existing recording as a single bounded loop until genuine layered assets are supplied.
                voice.layer(manager, 0, ModSounds.FIRE.get(), c.firing ? gain*1.2F*far : 0, .65F + .35F*near);
                voice.layer(manager, 1, ModSounds.SHRED.get(), 0, 1);
                voice.layer(manager, 2, ModSounds.FEED.get(), 0, 1);
            }
            SoundEvent servo = available(manager, ModSounds.SERVO.get()) ? ModSounds.SERVO.get() : null;
            voice.layer(manager, 3, servo, c.moving && servo != null ? gain*.19F*fade(distance, 3, 28) : 0, 1.15F);
            if (c.lock && lockCooldown == 0 && available(manager, ModSounds.LOCK.get())) {
                SoundEvent cue = ModSounds.LOCK.get();
                manager.play(new SimpleSoundInstance(cue, SoundSource.NEUTRAL, gain*.38F, 1.25F, random, c.pos));
                lockCooldown = 8;
            }
        }
    }

    private static boolean available(SoundManager manager, SoundEvent event) {
        return manager.getSoundEvent(event.getLocation()) != null;
    }

    private static float fade(double distance, double full, double cutoff) {
        float x = (float)Math.max(0, Math.min(1, (cutoff-distance)/(cutoff-full)));
        return x*x;
    }

    private static final class Candidate {
        BlockPos pos;
        double distance;
        boolean firing, moving, lock;
    }

    private static final class Voice {
        BlockPos pos;
        final Loop[] layers = new Loop[4];

        void layer(SoundManager manager, int index, SoundEvent sound, float volume, float pitch) {
            Loop current = layers[index];
            if (current != null && (!current.event.equals(sound) || volume < .001F || (current.ticks > 4 && !manager.isActive(current)))) {
                current.end(manager); layers[index] = current = null;
            }
            if (volume < .001F) return;
            if (current == null) {
                current = new Loop(sound, pos, volume, pitch);
                layers[index] = current;
                manager.play(current);
            } else current.update(volume, pitch);
        }

        void clear(SoundManager manager) {
            for (int i = 0; i < layers.length; i++) {
                if (layers[i] != null) { layers[i].end(manager); layers[i] = null; }
            }
            pos = null;
        }
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        final SoundEvent event;
        float wantedVolume, wantedPitch;
        int ticks;

        Loop(SoundEvent event, BlockPos pos, float volume, float pitch) {
            super(event, SoundSource.NEUTRAL, TurretAudio.random);
            this.event = event;
            this.x = pos.getX()+.5; this.y = pos.getY()+1.3; this.z = pos.getZ()+.5;
            this.looping = true; this.delay = 0; this.attenuation = SoundInstance.Attenuation.NONE;
            this.volume = wantedVolume = volume; this.pitch = wantedPitch = pitch;
        }
        void update(float volume, float pitch) { wantedVolume = volume; wantedPitch = pitch; }
        @Override public void tick() {
            ticks++;
            volume += (wantedVolume-volume)*.35F;
            pitch += (wantedPitch-pitch)*.35F;
        }
        void end(SoundManager manager) { stop(); manager.stop(this); }
    }
}

