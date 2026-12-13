package fourfootnothing.structuresexpanded.gametest;

import com.mojang.authlib.GameProfile;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossSaves;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import net.fabricmc.fabric.api.attachment.v1.AttachmentTarget;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.advancement.AdvancementEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.storage.NbtWriteView;
import net.minecraft.test.TestContext;
import net.minecraft.text.Text;
import net.minecraft.util.ErrorReporter;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import net.minecraft.world.Heightmap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;

// Saved fights the way a player meets them (TESTING.txt 3 / 4): a boss is summoned far from everything, two survival players start its
// fight, then both quit. The fight must pause (no AI, state frozen), the chunks unload and save it, and when one player logs back in
// out of range it loads still paused with the same health and fight state; walking up starts it again. Golem and The Withered then die
// with a second fighter 30 blocks off (gets the kill advancement) and a third 60 off (doesn't).
// Fills in fight_samples/<attachment>.snbt for any saved type that has no sample yet (FightSavesTest reads them).
public class BossFightsTest {

    private static final String ENV = "structuresexpanded-gametest:bosses";
    private static final int CHUNKS = 3; // forced round the boss: 7x7 chunks
    private static final int TICKS = 2400;

    @GameTest(environment = ENV, maxTicks = TICKS)
    public void golem(TestContext context) {
        fight(context, 0, "golem", "golem", "combat/no_more_protector");
    }

    @GameTest(environment = ENV, maxTicks = TICKS)
    public void alexnoseder(TestContext context) {
        fight(context, 1, "alexnoseder", "alexnoseder", null);
    }

    @GameTest(environment = ENV, maxTicks = TICKS)
    public void raverphalas(TestContext context) {
        fight(context, 2, "raverphalas", "raverphalas", null);
    }

    @GameTest(environment = ENV, maxTicks = TICKS)
    public void motherSpider(TestContext context) {
        fight(context, 3, "mother_spider", "mother_spider", null);
    }

    @GameTest(environment = ENV, maxTicks = TICKS)
    public void slimeKing(TestContext context) {
        fight(context, 4, "slime_king", "slime_king_guard", null, BossFightsTest::swallows);
    }

    @GameTest(environment = ENV, maxTicks = TICKS)
    public void lancaster(TestContext context) {
        fight(context, 5, "lancaster", "lancaster", null);
    }

    @GameTest(environment = ENV, maxTicks = TICKS)
    public void withered(TestContext context) {
        fight(context, 6, "withered", "the_withered", "combat/withered_away");
    }

    private static void fight(TestContext context, int index, String name, String tag, String killAdvancement) {
        fight(context, index, name, tag, killAdvancement, null);
    }

    // whilePaused: more checks on the reloaded, still paused boss (they get 40 ticks before its player walks up).
    private static void fight(TestContext context, int index, String name, String tag, String killAdvancement, BiConsumer<TestContext, MobEntity> whilePaused) {
        ServerWorld world = context.getWorld();
        MinecraftServer server = world.getServer();
        BlockPos origin = context.getAbsolutePos(BlockPos.ORIGIN);
        ChunkPos chunk = new ChunkPos(origin.add(2000 + 800 * index, 0, 0));
        force(world, chunk, true);
        context.waitAndRun(20, () -> summoned(context, world, chunk, name, tag, killAdvancement, whilePaused)); // the forced chunks load fully first
    }

    private static void summoned(TestContext context, ServerWorld world, ChunkPos chunk, String name, String tag, String killAdvancement, BiConsumer<TestContext, MobEntity> whilePaused) {
        MinecraftServer server = world.getServer();
        int x = chunk.getCenterX(), z = chunk.getCenterZ(), y = world.getTopY(Heightmap.Type.MOTION_BLOCKING, x, z);
        Vec3d spot = new Vec3d(x + 0.5, y, z + 0.5);
        server.getCommandManager().executeWithPrefix(server.getCommandSource().withWorld(world).withPosition(spot).withSilent(), "structuresexpanded summon boss " + name);
        List<Entity> found = world.getOtherEntities(null, new net.minecraft.util.math.Box(spot, spot).expand(24), entity -> entity.getCommandTags().contains(tag));
        context.assertTrue(found.size() == 1 && found.getFirst() instanceof MobEntity, Text.literal(name + ": summoned " + found.size() + " entities tagged " + tag));
        MobEntity boss = (MobEntity) found.getFirst();
        UUID id = boss.getUuid();
        ServerPlayerEntity first = fighter(world, name + "1", spot.add(0, 0, 6));
        ServerPlayerEntity second = fighter(world, name + "2", spot.add(0, 0, -6));
        GameProfile profile = first.getGameProfile();
        boss.damage(world, world.getDamageSources().playerAttack(first), 1);

        context.waitAndRun(100, () -> {
            context.assertTrue(StructureBosses.isEngaged(boss), Text.literal(name + ": no fight after a survival player hit it"));
            TestPlayers.quit(first);
            TestPlayers.quit(second);
        });
        List<Snapshot> paused = new ArrayList<>();
        context.waitAndRun(115, () -> {
            context.assertTrue(BossSaves.isPaused(id) && boss.isAiDisabled(), Text.literal(name + ": fight not paused once its players left"));
            paused.add(snapshot(boss));
        });
        context.waitAndRun(160, () -> {
            assertSame(context, name + " while paused", paused.getFirst(), snapshot(boss));
            force(world, chunk, false);
        });
        poll(context, 160, 1500, () -> boss.isRemoved(), name + ": its chunk never unloaded", () -> {
            context.assertTrue(boss.getRemovalReason() == Entity.RemovalReason.UNLOADED_TO_CHUNK, Text.literal(name + ": removed, not unloaded: " + boss.getRemovalReason()));
            force(world, chunk, true);
            ServerPlayerEntity back = TestPlayers.join(world, profile, GameMode.SURVIVAL, spot.add(80, 0, 0)); // online, out of range
            back.getAbilities().invulnerable = true;
            poll(context, 0, 400, () -> world.getEntity(id) instanceof MobEntity, name + ": never loaded again", () -> context.waitAndRun(30, () -> {
                MobEntity loaded = (MobEntity) world.getEntity(id);
                context.assertTrue(BossSaves.isPaused(id) && loaded.isAiDisabled(), Text.literal(name + ": loaded with a fighter away, but not paused"));
                Snapshot after = snapshot(loaded);
                assertSame(context, name + " after unload and load", paused.getFirst(), after);
                addSamples(after.attachments);
                if (whilePaused != null) {
                    whilePaused.accept(context, loaded);
                }
                context.waitAndRun(whilePaused == null ? 0 : 40, () -> TestPlayers.moveTo(back, world, loaded.getPos().add(0, 0, 6)));
                poll(context, whilePaused == null ? 1 : 41, 100, () -> !BossSaves.isPaused(id) && !loaded.isAiDisabled(), name + ": didn't go on with its player back", () -> {
                    if (killAdvancement == null) {
                        TestPlayers.quit(back);
                        finish(context, world, chunk, loaded);
                        return;
                    }
                    ServerPlayerEntity near = fighter(world, name + "near", loaded.getPos().add(30, 0, 0)), far = fighter(world, name + "far", loaded.getPos().add(-60, 0, 0));
                    context.waitAndRun(20, () -> {
                        loaded.kill(world);
                        context.waitAndRun(5, () -> {
                            try {
                                context.assertTrue(loaded.isDead(), Text.literal(name + ": /kill didn't kill it"));
                                context.assertTrue(done(back, killAdvancement) && done(near, killAdvancement), Text.literal(name + ": a fighter within 45 blocks didn't get " + killAdvancement));
                                context.assertTrue(!done(far, killAdvancement), Text.literal(name + ": a player 60 blocks off got " + killAdvancement));
                            } finally {
                                TestPlayers.quit(back);
                                TestPlayers.quit(near);
                                TestPlayers.quit(far);
                            }
                            finish(context, world, chunk, loaded);
                        });
                    });
                });
            }));
        });
    }

    // 4: the Slime King's Guard swallows arrows (gone at once), each heals 1% of his max health, never back over his phase line
    // (in phase 3, just under 50% at most).
    private static void swallows(TestContext context, MobEntity guard) {
        float max = guard.getMaxHealth();
        guard.setHealth(max * 0.6F);
        ArrowEntity first = shoot(context.getWorld(), guard);
        context.waitAndRun(10, () -> {
            context.assertTrue(first.isRemoved(), Text.literal("slime_king: the guard didn't swallow an arrow"));
            context.assertTrue(Math.abs(guard.getHealth() - max * 0.61F) < 0.01F, Text.literal("slime_king: an arrow healed the guard " + (guard.getHealth() - max * 0.6F) + ", not 1% of " + max));
            guard.setHealth(max * 0.495F);
            ArrowEntity second = shoot(context.getWorld(), guard);
            context.waitAndRun(10, () -> {
                context.assertTrue(second.isRemoved(), Text.literal("slime_king: the guard didn't swallow the second arrow"));
                context.assertTrue(guard.getHealth() > max * 0.495F && guard.getHealth() < max * 0.5F, Text.literal("slime_king: phase 3 healed to " + guard.getHealth() / max * 100 + "%"));
            });
        });
    }

    private static ArrowEntity shoot(ServerWorld world, MobEntity target) {
        Vec3d above = target.getPos().add(0, target.getHeight() + 2, 0);
        ArrowEntity arrow = new ArrowEntity(world, above.x, above.y, above.z, new ItemStack(Items.ARROW), null);
        arrow.setVelocity(0, -1.5, 0);
        world.spawnEntity(arrow);
        return arrow;
    }

    private static ServerPlayerEntity fighter(ServerWorld world, String name, Vec3d pos) {
        ServerPlayerEntity player = TestPlayers.join(world, name, GameMode.SURVIVAL, pos);
        player.getAbilities().invulnerable = true; // the fight runs without anyone dying
        return player;
    }

    private static void finish(TestContext context, ServerWorld world, ChunkPos chunk, Entity boss) {
        world.getOtherEntities(null, boss.getBoundingBox().expand(64), entity -> !(entity instanceof ServerPlayerEntity)).forEach(Entity::discard);
        force(world, chunk, false);
        context.complete();
    }

    private static void force(ServerWorld world, ChunkPos centre, boolean forced) {
        for (int dx = -CHUNKS; dx <= CHUNKS; dx++) {
            for (int dz = -CHUNKS; dz <= CHUNKS; dz++) {
                world.setChunkForced(centre.x + dx, centre.z + dz, forced);
            }
        }
    }

    // Checks every 5 ticks from `after` on; `then` runs once it holds, a failure past `limit`.
    private static void poll(TestContext context, int after, int limit, BooleanSupplier condition, String failure, Runnable then) {
        context.waitAndRun(after, () -> {
            if (condition.getAsBoolean()) {
                then.run();
            } else if (limit <= 0) {
                context.throwGameTestException(Text.literal(failure));
            } else {
                poll(context, 5, limit - 5, condition, failure, then);
            }
        });
    }

    private static boolean done(ServerPlayerEntity player, String advancement) {
        AdvancementEntry entry = player.getServer().getAdvancementLoader().get(Identifier.of(Structuresexpanded.MOD_ID, advancement));
        return entry != null && player.getAdvancementTracker().getProgress(entry).isDone();
    }

    // The boss (and whoever it rides or carries, the Slime King on his guard): health and our saved attachments.
    private record Snapshot(List<Float> health, NbtCompound attachments) {
    }

    private static Snapshot snapshot(MobEntity boss) {
        List<Float> health = new ArrayList<>();
        NbtCompound attachments = new NbtCompound();
        List<Entity> entities = new ArrayList<>(boss.getPassengerList());
        entities.addFirst(boss);
        for (Entity entity : entities) {
            if (entity instanceof LivingEntity living) {
                health.add(living.getHealth());
            }
            NbtWriteView view = NbtWriteView.create(ErrorReporter.EMPTY, entity.getRegistryManager());
            entity.saveSelfData(view);
            NbtCompound saved = view.getNbt().getCompoundOrEmpty(AttachmentTarget.NBT_ATTACHMENT_KEY);
            for (String key : saved.getKeys()) {
                if (key.startsWith(Structuresexpanded.MOD_ID + ":")) {
                    attachments.put(entity.getCommandTags().stream().sorted().findFirst().orElse("?") + "/" + key, saved.get(key).copy());
                }
            }
        }
        return new Snapshot(health, attachments);
    }

    private static void assertSame(TestContext context, String when, Snapshot before, Snapshot after) {
        context.assertTrue(before.health.equals(after.health), Text.literal(when + ": health " + before.health + " -> " + after.health));
        for (String key : before.attachments.getKeys()) {
            NbtElement was = before.attachments.get(key), now = after.attachments.get(key);
            context.assertTrue(was.equals(now), Text.literal(when + ": " + key + " changed\n" + was + "\n->\n" + now));
        }
        context.assertTrue(before.attachments.getKeys().equals(after.attachments.getKeys()),
                Text.literal(when + ": saved state " + before.attachments.getKeys() + " -> " + after.attachments.getKeys()));
    }

    // A saved type with no sample file yet gets this fight's value as its first sample.
    private static void addSamples(NbtCompound attachments) {
        Path folder = samplesFolder();
        if (folder == null) {
            Structuresexpanded.LOGGER.warn("BossFightsTest: no src/gametest/resources/fight_samples found above {}", FabricLoader.getInstance().getGameDir());
            return;
        }
        for (String key : attachments.getKeys()) {
            Path file = folder.resolve(key.substring(key.indexOf(':') + 1) + ".snbt");
            if (!Files.exists(file)) {
                try {
                    Files.writeString(file, attachments.get(key).toString() + "\n");
                    Structuresexpanded.LOGGER.info("BossFightsTest: new fight sample {}", file.getFileName());
                } catch (IOException e) {
                    Structuresexpanded.LOGGER.warn("BossFightsTest: couldn't write {}", file, e);
                }
            }
        }
    }

    private static Path samplesFolder() {
        for (Path dir = FabricLoader.getInstance().getGameDir().toAbsolutePath(); dir != null; dir = dir.getParent()) {
            Path folder = dir.resolve("src/gametest/resources/fight_samples");
            if (Files.isDirectory(folder)) {
                return folder;
            }
        }
        return null;
    }
}
