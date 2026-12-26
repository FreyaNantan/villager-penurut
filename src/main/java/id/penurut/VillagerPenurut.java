package id.penurut;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraftforge.event.ServerChatEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("villager_penurut")
public class VillagerPenurut {
    private enum Mode { IKUT, DIAM, PULANG }

    private static class Perintah {
        Villager villager;
        ServerPlayer tuan;
        BlockPos rumah;
        Mode mode;
    }

    private final Map<UUID, Perintah> daftar = new HashMap<>();

    public VillagerPenurut(FMLJavaModLoadingContext context) {
        ServerChatEvent.BUS.addListener(this::saatChat);
        TickEvent.ServerTickEvent.Post.BUS.addListener(this::saatTick);
        ServerStoppingEvent.BUS.addListener(this::saatBerhenti);
    }

    private void saatChat(ServerChatEvent event) {
        ServerPlayer player = event.getPlayer();
        switch (event.getRawText().toLowerCase().trim()) {
            case "ikut aku" -> perintah(player, Mode.IKUT, "Siap, bos! Asal jangan ke lava.");
            case "diam di sini" -> perintah(player, Mode.DIAM, "Hmm. Aku jadi patung dulu.");
            case "pulang" -> perintah(player, Mode.PULANG, "Akhirnya! Kakiku sudah pegal.");
            default -> { }
        }
    }

    private void saatTick(TickEvent.ServerTickEvent.Post event) {
        if (event.server().getTickCount() % 10 != 0) return;
        daftar.values().removeIf(p -> !p.villager.isAlive());
        for (Perintah p : daftar.values()) {
            if (p.mode == Mode.IKUT && p.villager.level() == p.tuan.level() && !p.tuan.isRemoved()) {
                p.villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET,
                        new WalkTarget(new EntityTracker(p.tuan, true), 0.7f, 2));
            } else if (p.mode == Mode.PULANG) {
                p.villager.getBrain().setMemory(MemoryModuleType.WALK_TARGET,
                        new WalkTarget(p.rumah, 0.6f, 1));
                if (p.villager.blockPosition().closerThan(p.rumah, 2)) p.mode = null;
            }
        }
    }

    private void saatBerhenti(ServerStoppingEvent event) {
        // Lepaskan villager yang diam supaya tidak beku permanen
        daftar.values().forEach(p -> p.villager.setNoAi(false));
        daftar.clear();
    }

    private void perintah(ServerPlayer player, Mode mode, String balasan) {
        Villager dekat = player.level()
                .getEntitiesOfClass(Villager.class, player.getBoundingBox().inflate(16))
                .stream()
                .min((a, b) -> Double.compare(a.distanceToSqr(player), b.distanceToSqr(player)))
                .orElse(null);
        if (dekat == null) {
            player.sendSystemMessage(Component.literal("Tidak ada villager di dekatmu."));
            return;
        }
        Perintah p = daftar.computeIfAbsent(dekat.getUUID(), id -> {
            Perintah baru = new Perintah();
            baru.rumah = dekat.blockPosition();
            return baru;
        });
        p.villager = dekat;
        p.tuan = player;
        p.mode = mode;
        dekat.setNoAi(mode == Mode.DIAM);
        player.sendSystemMessage(Component.literal("<Villager> " + balasan));
    }
}
