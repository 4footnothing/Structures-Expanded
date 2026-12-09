package fourfootnothing.structuresexpanded.boss.illagossa;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import fourfootnothing.structuresexpanded.Structuresexpanded;
import fourfootnothing.structuresexpanded.boss.BossSaves;
import fourfootnothing.structuresexpanded.boss.StructureBosses;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import fourfootnothing.structuresexpanded.boss.copperca.CoppercaDisplays;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.entity.mob.VexEntity;
import net.minecraft.entity.mob.VindicatorEntity;
import net.minecraft.particle.DustParticleEffect;
import fourfootnothing.structuresexpanded.mixin.entity.EntityInvoker;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// The illager airship's crew: every pillager and vindicator the ship spawned with (CREW_TAG, StructureEntityFixes; they drop their loot
// table twice, MobEntityMixin) and Illagossa's flown-in vindicators (MINION_TAG) can't be knocked off: whoever leaves the ship's outline
// flies back to the middle of the top deck, trailing red, like Copperca flying home.
// Illagossa's goat horn calls vindicators (2x HP, 1.1x damage, Air Riders banner) that fly in from beside the ship; phase 4 adds vexes.
// A flight under way is kept on the flier (FLIGHT), so it is saved with it and goes on after a reload.
public class IllagossaCrew {

    public static final String CREW_TAG = "illager_airship_crew";
    private static final String MINION_TAG = "illagossa_minion";
    private static final String HOME_PREFIX = "airship_home:"; // + BlockPos.asLong of where they first stood on board
    private static final int CHECK_INTERVAL = 5;
    private static final double RETURN_SPEED = 1.0, ARC_HEIGHT = 3.0, TRAIL_SPACING = 0.25;
    private static final int MIN_FLIGHT_TICKS = 12, CALL_FLIGHT_TICKS = 50;
    private static final DustParticleEffect TRAIL = CoppercaDisplays.dust(0xC80000, 1.3F);
    private static final double MINION_HEALTH = 2, MINION_DAMAGE = 1.1;
    private static final int MAX_VEXES = 6;
    private static final int GLIDING_FLAG = 7; // Entity.GLIDING_FLAG_INDEX (protected)
    private static final double CALL_DISTANCE = 28, CALL_HEIGHT = 18, LANDING_RADIUS = 5, DECK_RADIUS = 3; // deck: clear of the rails

    private static final class Flight {
        static final Codec<Flight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Vec3d.CODEC.fieldOf("from").forGetter(f -> f.from),
                Vec3d.CODEC.fieldOf("to").forGetter(f -> f.to),
                Codec.INT.fieldOf("duration").forGetter(f -> f.duration),
                Codec.BOOL.fieldOf("glide").forGetter(f -> f.glide),
                Codec.INT.fieldOf("age").forGetter(f -> f.age),
                Vec3d.CODEC.fieldOf("last").forGetter(f -> f.last)
        ).apply(instance, (from, to, duration, glide, age, last) -> {
            Flight f = new Flight(from, to, duration, glide);
            f.age = age;
            f.last = last;
            return f;
        }));

        final Vec3d from, to;
        final int duration;
        final boolean glide; // called-in vindicators swoop in on elytras, the crew is pulled back along an arc
        int age;
        Vec3d last;

        Flight(Vec3d from, Vec3d to, int duration, boolean glide) {
            this.from = from;
            this.to = to;
            this.duration = duration;
            this.glide = glide;
            this.last = from;
        }
    }

    private static final Map<UUID, ServerWorld> CREW = new HashMap<>();   // loaded crew
    private static final Map<UUID, BlockBox> SHIPS = new HashMap<>();     // crew -> its ship's outline
    private static final Map<UUID, BlockPos> DECKS = new HashMap<>();    // crew -> its ship's top deck middle (its home on a /place'd ship)
    private static final AttachmentType<Flight> FLIGHT = AttachmentRegistry.createPersistent(Structuresexpanded.id("airship_flight"), Flight.CODEC);

    static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (!(entity instanceof MobEntity mob) || !isCrew(mob)) {
                return;
            }
            CREW.put(mob.getUuid(), world);
            if (!mob.hasAttached(FLIGHT) && mob.isAiDisabled() && !mob.getCommandTags().contains(BossSaves.PAUSED_TAG)) { // saved mid-flight before flights were saved
                mob.setAiDisabled(false);
                mob.setNoGravity(false);
                foldWings(mob);
            }
            if (home(mob) == null) {
                mob.addCommandTag(HOME_PREFIX + mob.getBlockPos().asLong()); // first load: the template put it on board
            }
        });
    }

    static void clear() {
        CREW.clear();
        SHIPS.clear();
        DECKS.clear();
    }

    // Frozen with her paused fight: her crew, flown-in vindicators, vexes and scout pillagers.
    static boolean isMinion(net.minecraft.entity.Entity entity) {
        return entity instanceof VexEntity || entity instanceof MobEntity mob && (isCrew(mob) || mob.getCommandTags().contains(IllagossaScouts.CREW_TAG));
    }

    private static boolean isCrew(MobEntity mob) {
        return (mob instanceof PillagerEntity || mob instanceof VindicatorEntity)
                && (mob.getCommandTags().contains(CREW_TAG) || mob.getCommandTags().contains(MINION_TAG));
    }

    // The ship spawned it (not a boss, not a flown-in minion): its loot table drops twice.
    public static boolean doublesLoot(MobEntity mob) {
        return mob.getCommandTags().contains(CREW_TAG) && !StructureBosses.isStructureBoss(mob);
    }

    private static BlockPos home(MobEntity mob) {
        for (String tag : mob.getCommandTags()) {
            if (tag.startsWith(HOME_PREFIX)) {
                try {
                    return BlockPos.fromLong(Long.parseLong(tag.substring(HOME_PREFIX.length())));
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }
        return null;
    }

    static void tickWorld(ServerWorld world) {
        boolean check = world.getTime() % CHECK_INTERVAL == 0;
        for (Map.Entry<UUID, ServerWorld> entry : List.copyOf(CREW.entrySet())) { // a copy: checkOnBoard can load the ship's chunks, whose crew join CREW
            if (entry.getValue() != world) {
                continue;
            }
            UUID id = entry.getKey();
            if (!(world.getEntity(id) instanceof MobEntity mob) || !mob.isAlive()) {
                CREW.remove(id); // died or unloaded (loading again re-adds it)
                SHIPS.remove(id);
                DECKS.remove(id);
                continue;
            }
            Flight flight = mob.getAttached(FLIGHT);
            if (mob.getCommandTags().contains(BossSaves.PAUSED_TAG)) {
                continue; // her fight is paused: it hangs where it is
            }
            if (flight != null) {
                tickFlight(world, mob, flight);
            } else if (check) {
                checkOnBoard(world, mob);
            }
        }
    }

    private static void checkOnBoard(ServerWorld world, MobEntity mob) {
        BlockPos home = home(mob);
        if (home == null) {
            return;
        }
        BlockBox ship = SHIPS.computeIfAbsent(mob.getUuid(), id -> IllagossaBoss.shipBox(world, home));
        if (ship.contains(mob.getBlockPos())) {
            return;
        }
        if (mob.hasVehicle()) {
            mob.stopRiding();
        }
        BlockPos deck = DECKS.computeIfAbsent(mob.getUuid(), id -> {
            BlockPos middle = IllagossaBoss.deckMiddle(world, home);
            return middle != null ? middle : home;
        });
        fly(world, mob, Vec3d.ofBottomCenter(landingSpot(world, deck, ship, DECK_RADIUS, world.getRandom())), 0, false);
    }

    // Flies the mob along an arc to 'to' (duration 0 = by distance), AI off on the way.
    private static void fly(ServerWorld world, MobEntity mob, Vec3d to, int duration, boolean glide) {
        Vec3d from = mob.getPos();
        int ticks = duration > 0 ? duration : Math.max(MIN_FLIGHT_TICKS, (int) Math.ceil(from.distanceTo(to) / RETURN_SPEED));
        mob.setAttached(FLIGHT, new Flight(from, to, ticks, glide));
        mob.setNoGravity(true);
        mob.setVelocity(Vec3d.ZERO);
        mob.setAiDisabled(true);
        if (glide) {
            mob.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
            mob.setEquipmentDropChance(EquipmentSlot.CHEST, 0.0F);
            ((EntityInvoker) mob).structuresexpanded$setFlag(GLIDING_FLAG, true); // kept while airborne with an elytra on (LivingEntity.tickGliding)
        }
        CoppercaDisplays.playSound(world, from, glide ? "minecraft:entity.phantom.swoop" : "minecraft:item.trident.return", 2.0F, glide ? 1.0F : 0.6F);
    }

    // Elytra off after a glide (also for one saved mid-flight).
    private static void foldWings(MobEntity mob) {
        if (mob.getEquippedStack(EquipmentSlot.CHEST).isOf(Items.ELYTRA)) {
            ((EntityInvoker) mob).structuresexpanded$setFlag(GLIDING_FLAG, false);
            mob.equipStack(EquipmentSlot.CHEST, ItemStack.EMPTY);
        }
    }

    private static void tickFlight(ServerWorld world, MobEntity mob, Flight flight) {
        flight.age++;
        double t = Math.min(1.0, flight.age / (double) flight.duration);
        Vec3d pos;
        if (flight.glide) { // a swoop: dives steeply first, levels out over the deck and slows to land
            Vec3d flat = flight.from.lerp(flight.to, CoppercaDisplays.smooth(t));
            pos = new Vec3d(flat.x, flight.to.y + (flight.from.y - flight.to.y) * (1 - t) * (1 - t), flat.z);
            face(mob, pos.subtract(flight.last));
            if (flight.age % 3 == 0) {
                CoppercaDisplays.particle(world, ParticleTypes.CLOUD, pos.x, pos.y + 0.5, pos.z, 1, 0.1, 0.1, 0.1, 0);
            }
        } else {
            pos = flight.from.lerp(flight.to, CoppercaDisplays.smooth(t)).add(0, Math.sin(Math.PI * t) * ARC_HEIGHT, 0);
            double mid = mob.getHeight() * 0.5;
            CoppercaDisplays.line(world, TRAIL, flight.last.add(0, mid, 0), pos.add(0, mid, 0), TRAIL_SPACING);
        }
        mob.setPosition(pos.x, pos.y, pos.z);
        mob.setVelocity(Vec3d.ZERO);
        flight.last = pos;
        if (t < 1.0) {
            return;
        }
        mob.removeAttached(FLIGHT);
        mob.setPosition(flight.to.x, flight.to.y, flight.to.z);
        mob.setNoGravity(false);
        mob.onLanding();
        mob.setAiDisabled(false);
        if (flight.glide) {
            foldWings(mob);
            mob.setPitch(0);
            CoppercaDisplays.particle(world, ParticleTypes.CLOUD, flight.to.x, flight.to.y + 0.2, flight.to.z, 8, 0.4, 0.1, 0.4, 0.02);
            CoppercaDisplays.playSound(world, flight.to, "minecraft:item.armor.equip_elytra", 1.0F, 1.0F);
        } else {
            CoppercaDisplays.particle(world, TRAIL, flight.to.x, flight.to.y + 1, flight.to.z, 20, 0.4, 0.6, 0.4, 0);
            CoppercaDisplays.playSound(world, flight.to, "minecraft:entity.enderman.teleport", 1.0F, 0.7F);
        }
        ServerPlayerEntity target = StructureBosses.nearestFighter(world, flight.to, StructureBosses.FIGHT_RANGE);
        if (target != null && mob.getTarget() == null) {
            mob.setTarget(target);
        }
    }

    // Looks along its flight: yaw from the way it moves, pitch down as steep as it dives.
    private static void face(MobEntity mob, Vec3d step) {
        if (step.lengthSquared() < 1.0E-4) {
            return;
        }
        float yaw = (float) Math.toDegrees(Math.atan2(-step.x, step.z));
        mob.setYaw(yaw);
        mob.setBodyYaw(yaw);
        mob.setHeadYaw(yaw);
        mob.setPitch((float) -Math.toDegrees(Math.atan2(step.y, step.horizontalLength())));
    }

    // Goat horn: vindicators swoop in on elytras from beside the ship and land on deck around her. False (no horn) while the last ones still live.
    static boolean callVindicators(MobEntity boss, ServerWorld world, IllagossaBoss.Ship ship, int count) {
        if (!world.getEntitiesByClass(VindicatorEntity.class, boss.getBoundingBox().expand(64),
                mob -> mob.isAlive() && mob.getCommandTags().contains(MINION_TAG)).isEmpty()) {
            return false;
        }
        boss.swingHand(Hand.MAIN_HAND);
        CoppercaDisplays.playSound(world, boss.getPos(), "minecraft:item.goat_horn.sound.2", 4F, 1F); // volume > 1 = heard further
        CoppercaDisplays.particle(world, ParticleTypes.NOTE, boss.getX(), boss.getBodyY(1.2), boss.getZ(), 3, 0.3, 0.2, 0.3, 1);
        Random random = world.getRandom();
        for (int i = 0; i < count; i++) {
            VindicatorEntity vindicator = EntityType.VINDICATOR.create(world, SpawnReason.MOB_SUMMONED);
            if (vindicator == null) {
                return true;
            }
            BlockPos landing = landingSpot(world, boss.getBlockPos(), ship.box(), LANDING_RADIUS, random);
            double angle = random.nextDouble() * Math.PI * 2;
            Vec3d start = Vec3d.ofBottomCenter(landing).add(Math.cos(angle) * CALL_DISTANCE, CALL_HEIGHT, Math.sin(angle) * CALL_DISTANCE);
            vindicator.refreshPositionAndAngles(start.x, start.y, start.z, (float) Math.toDegrees(angle) + 90, 0);
            vindicator.initialize(world, world.getLocalDifficulty(landing), SpawnReason.MOB_SUMMONED, null); // its axe
            multiply(vindicator, EntityAttributes.MAX_HEALTH, MINION_HEALTH);
            multiply(vindicator, EntityAttributes.ATTACK_DAMAGE, MINION_DAMAGE);
            vindicator.setHealth(vindicator.getMaxHealth());
            IllagossaBoss.wearBanner(vindicator, world);
            vindicator.addCommandTag(MINION_TAG);
            vindicator.addCommandTag(HOME_PREFIX + landing.asLong());
            vindicator.setPersistent();
            world.spawnEntity(vindicator); // ENTITY_LOAD adds it to the crew
            CREW.put(vindicator.getUuid(), world);
            CoppercaDisplays.particle(world, ParticleTypes.CLOUD, start.x, start.y + 1, start.z, 15, 0.5, 0.5, 0.5, 0.02);
            fly(world, vindicator, Vec3d.ofBottomCenter(landing), CALL_FLIGHT_TICKS + random.nextInt(10), true);
        }
        return true;
    }

    // Phase 4: vexes burst out of her (at most MAX_VEXES of hers alive).
    static void summonVexes(MobEntity boss, ServerWorld world, int count) {
        long alive = world.getEntitiesByClass(VexEntity.class, boss.getBoundingBox().expand(64), vex -> vex.isAlive() && vex.getOwner() == boss).size();
        count = (int) Math.min(count, MAX_VEXES - alive);
        Random random = world.getRandom();
        ServerPlayerEntity target = StructureBosses.nearestFighter(world, boss.getPos(), StructureBosses.FIGHT_RANGE);
        CoppercaDisplays.playSound(world, boss.getPos(), "minecraft:entity.evoker.prepare_summon", 2F, 1F);
        for (int i = 0; i < count; i++) {
            VexEntity vex = EntityType.VEX.create(world, SpawnReason.MOB_SUMMONED);
            if (vex == null) {
                return;
            }
            BlockPos pos = boss.getBlockPos().up().add(random.nextInt(3) - 1, 0, random.nextInt(3) - 1);
            vex.refreshPositionAndAngles(pos, 0, 0);
            vex.initialize(world, world.getLocalDifficulty(pos), SpawnReason.MOB_SUMMONED, null);
            vex.setOwner(boss);
            vex.setBounds(pos);
            vex.setLifeTicks(20 * (30 + random.nextInt(90))); // like an evoker's
            if (target != null) {
                vex.setTarget(target);
            }
            world.spawnEntity(vex);
            CoppercaDisplays.particle(world, ParticleTypes.WITCH, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.3, 0.3, 0.3, 0.05);
        }
    }

    // A free deck spot within radius of centre (solid floor, two blocks of air), else centre itself.
    private static BlockPos landingSpot(ServerWorld world, BlockPos centre, BlockBox ship, double radius, Random random) {
        for (int tries = 0; tries < 16; tries++) {
            BlockPos column = centre.add((int) Math.round((random.nextDouble() * 2 - 1) * radius), 3, (int) Math.round((random.nextDouble() * 2 - 1) * radius));
            for (BlockPos pos = column; pos.getY() >= centre.getY() - 4; pos = pos.down()) {
                if (ship.contains(pos) && world.getBlockState(pos.down()).isSideSolidFullSquare(world, pos.down(), Direction.UP)
                        && world.getBlockState(pos).getCollisionShape(world, pos).isEmpty() && world.getBlockState(pos.up()).getCollisionShape(world, pos.up()).isEmpty()) {
                    return pos;
                }
            }
        }
        return centre;
    }

    private static void multiply(MobEntity mob, RegistryEntry<EntityAttribute> attribute, double multiplier) {
        EntityAttributeInstance instance = mob.getAttributeInstance(attribute);
        if (instance != null) {
            instance.setBaseValue(instance.getBaseValue() * multiplier);
        }
    }
}
