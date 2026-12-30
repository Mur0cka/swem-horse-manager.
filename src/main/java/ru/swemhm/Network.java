package ru.swemhm;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import ru.swemhm.core.Breeds;

import java.util.function.Supplier;

public final class Network {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(HorseManager.ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public static void register() {
        CHANNEL.registerMessage(0, Summon.class, Summon::encode, Summon::decode, Summon::handle);
    }

    public static class Summon {
        final String breed;
        final ResourceLocation coat;

        public Summon(String breed, ResourceLocation coat) {
            this.breed = breed;
            this.coat = coat;
        }

        static void encode(Summon m, FriendlyByteBuf buf) {
            buf.writeUtf(m.breed, 64);
            buf.writeResourceLocation(m.coat);
        }

        static Summon decode(FriendlyByteBuf buf) {
            return new Summon(buf.readUtf(64), buf.readResourceLocation());
        }

        static void handle(Summon m, Supplier<NetworkEvent.Context> context) {
            context.get().enqueueWork(() -> spawn(context.get().getSender(), m));
            context.get().setPacketHandled(true);
        }

        private static void spawn(ServerPlayer player, Summon m) {
            if (player == null) return;
            if (!player.isCreative() && !player.hasPermissions(2)) {
                say(player, "Призыв доступен в творческом режиме или оператору (/op).");
                return;
            }
            if (!Breeds.NAMES.containsKey(m.breed) || !m.coat.getPath().startsWith(m.breed + "/")
                    || !m.coat.getPath().endsWith(".png")) return;
            ServerLevel level = player.getLevel();
            Entity horse = Steeds.create(m.breed, level);
            if (horse == null) {
                say(player, "Порода не зарегистрирована на сервере.");
                return;
            }
            Vec3 look = Vec3.directionFromRotation(0, player.getYRot());
            horse.moveTo(player.getX() + look.x * 3, player.getY(), player.getZ() + look.z * 3, player.getYRot() + 180, 0);
            if (!level.noCollision(horse)) horse.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
            if (horse instanceof Mob mob)
                mob.finalizeSpawn(level, level.getCurrentDifficultyAt(player.blockPosition()), MobSpawnType.COMMAND, null, null);
            // Окрас задаётся до добавления в мир, иначе Addendum выберет случайный.
            if (!Steeds.setCoat(horse, m.coat)) {
                say(player, "Несовместимая версия SWEM Addendum.");
                return;
            }
            if (horse instanceof AbstractHorse steed) steed.tameWithName(player);
            level.addFreshEntity(horse);
        }

        private static void say(ServerPlayer player, String text) {
            player.displayClientMessage(new TextComponent(text), false);
        }
    }

    private Network() {}
}
