package de.texturemixer;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.item.Items;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Mace-Effekt: Wenn du mit der Mace einen Smash-Angriff landest (Fallstrecke > 1,5 Blöcke), läuft vom Ziel aus eine
 * Schockwelle als Ring über den Boden. Rein visuell auf deinem Bildschirm (Partikel), ändert nichts am Spiel.
 * Einstellungen (aktiv, Farbe, Größe, Geschwindigkeit) kommen aus MixerConfig (Reiter "Mace Effekt").
 */
public final class MaceEffect {
    private MaceEffect() {
    }

    private record Wave(ClientLevel world, Vec3 pos, int rgb, float maxRadius, float speed) {
    }

    private static final List<Wave> WAVES = new ArrayList<>();
    private static final List<Float> RADII = new ArrayList<>();

    public static void register() {
        // Läuft auf dem Client, wenn der lokale Spieler angreift
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            MixerConfig cfg = MixerConfig.get();
            if (world.isClientSide() && cfg.maceFxEnabled
                    && player == Minecraft.getInstance().player
                    && player.getMainHandItem().is(Items.MACE)
                    && player.fallDistance > 1.5f
                    && world instanceof ClientLevel cw) {
                spawn(cw, new Vec3(entity.getX(), entity.getY(), entity.getZ()), cfg);
            }
            return InteractionResult.PASS;
        });
        ClientTickEvents.END_CLIENT_TICK.register(client -> tick());
    }

    /** Startet eine Schockwelle (auch für die Vorschau/Tests nutzbar). */
    public static void spawn(ClientLevel world, Vec3 pos, MixerConfig cfg) {
        // Geschwindigkeit 1..10 = 0,15 .. 1,5 Blöcke pro Tick
        float speed = 0.15f * cfg.maceFxSpeed;
        WAVES.add(new Wave(world, pos, cfg.maceFxColor & 0xFFFFFF, cfg.maceFxSize, speed));
        RADII.add(0.4f);
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (WAVES.isEmpty()) return;
        if (mc.level == null) {
            WAVES.clear();
            RADII.clear();
            return;
        }
        for (int i = WAVES.size() - 1; i >= 0; i--) {
            Wave w = WAVES.get(i);
            float r = RADII.get(i);
            if (w.world() != mc.level || r > w.maxRadius()) {
                WAVES.remove(i);
                RADII.remove(i);
                continue;
            }
            ring(w, r);
            RADII.set(i, r + w.speed());
        }
    }

    /** Ein Ring aus Partikeln mit Radius r; wird nach außen hin etwas flacher/dünner. */
    private static void ring(Wave w, float r) {
        float fade = 1f - r / Math.max(0.5f, w.maxRadius());
        float scale = 0.8f + 1.2f * Math.max(0f, fade);
        int count = Math.max(12, (int) (r * 14));
        DustParticleOptions dust = new DustParticleOptions(w.rgb(), scale);
        for (int k = 0; k < count; k++) {
            double ang = (Math.PI * 2 * k) / count;
            double x = w.pos().x + Math.cos(ang) * r;
            double z = w.pos().z + Math.sin(ang) * r;
            w.world().addParticle(dust, x, w.pos().y + 0.1, z, 0, 0.02, 0);
        }
    }
}
