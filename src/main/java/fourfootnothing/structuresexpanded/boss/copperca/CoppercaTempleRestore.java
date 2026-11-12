package fourfootnothing.structuresexpanded.boss.copperca;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.Oxidizable;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.HoneycombItem;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.gen.structure.Structure;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// Restores the temple's copper as the shield breaks: orb 1 oxidized->weathered, orb 2 weathered->exposed, slam exposed->copper
// (all waxed, shape kept) and verdant froglights -> ochre.
public class CoppercaTempleRestore {

    public static final RegistryKey<Structure> COPPER_TEMPLE =RegistryKey.of(RegistryKeys.STRUCTURE, Identifier.of("structuresexpanded", "copper_temple"));
    // Area used if the temple's structure data can't be found (around his spawn).
    private static final int FALLBACK_RADIUS = 40;
    private static final int FALLBACK_HEIGHT = 25;
    private static final int FLAGS = Block.NOTIFY_LISTENERS | Block.SKIP_DROPS; // no neighbour updates, nothing pops off

    private static final Map<UUID, BlockBox> templeAreas = new HashMap<>(); // Copperca -> temple area (found once)

    // Turns every copper block at 'from' in his temple into the next cleaner stage, waxed.
    public static void restoreStage(ServerWorld world, LivingEntity copperca, Oxidizable.OxidationLevel from) {
        BlockBox area = getTempleArea(world, copperca);
        Map<Block, Block> unwaxedToWaxed = HoneycombItem.UNWAXED_TO_WAXED_BLOCKS.get();
        Map<Block, Block> waxedToUnwaxed = HoneycombItem.WAXED_TO_UNWAXED_BLOCKS.get();
        int changed = 0;
        for (BlockPos mutable : BlockPos.iterate(area.getMinX(), area.getMinY(), area.getMinZ(), area.getMaxX(), area.getMaxY(), area.getMaxZ())) {
            BlockState state = world.getBlockState(mutable);
            // Last stage (back to full copper): verdant froglights become ochre.
            if (from == Oxidizable.OxidationLevel.EXPOSED && state.isOf(Blocks.VERDANT_FROGLIGHT)) {
                world.setBlockState(mutable.toImmutable(), Blocks.OCHRE_FROGLIGHT.getStateWithProperties(state), FLAGS);
                changed++;
                continue;
            }
            Block unwaxed = waxedToUnwaxed.getOrDefault(state.getBlock(), state.getBlock());
            if (!(unwaxed instanceof Oxidizable oxidizable) || oxidizable.getDegradationLevel() != from) {
                continue;
            }
            Block cleaner = Oxidizable.getDecreasedOxidationBlock(unwaxed).orElse(null);
            if (cleaner != null) {
                world.setBlockState(mutable.toImmutable(), unwaxedToWaxed.getOrDefault(cleaner, cleaner).getStateWithProperties(state), FLAGS);
                changed++;
            }
        }
        if (changed > 0) {
            Vec3d pos = copperca.getPos();
            CoppercaDisplays.playSound(world, pos, "minecraft:item.axe.scrape", 3.0F, 0.8F);
            CoppercaDisplays.particle(world, ParticleTypes.SCRAPE, pos.x, pos.y + 1.0, pos.z, 40, 3.0, 1.5, 3.0, 0.1);
        }
    }

    // His temple area (found once, reused). Also used for the leash and the attacks' range.
    public static BlockBox getTempleArea(ServerWorld world, LivingEntity copperca) {
        return templeAreas.computeIfAbsent(copperca.getUuid(), id -> findTempleArea(world, copperca));
    }

    public static void clear(UUID coppercaId) {
        templeAreas.remove(coppercaId);
    }

    static void clearAll() {
        templeAreas.clear();
    }

    // Temple bounding box from the structure data, checked at Copperca and at his spawn point (temple zone).
    private static BlockBox findTempleArea(ServerWorld world, LivingEntity copperca) {
        List<BlockPos> probes = new ArrayList<>();
        probes.add(copperca.getBlockPos());
        world.getEntitiesByType(EntityType.AREA_EFFECT_CLOUD, copperca.getBoundingBox().expand(64), cloud -> cloud.getCommandTags().contains("copper_temple_zone"))
                .forEach(cloud -> probes.add(cloud.getBlockPos()));
        for (BlockPos probe : probes) {
            StructureStart start = world.getStructureAccessor().getStructureContaining(probe, entry -> entry.matchesKey(COPPER_TEMPLE));
            if (start != null && start.hasChildren()) {
                return start.getBoundingBox();
            }
        }
        BlockPos centre = probes.get(probes.size() - 1);
        return BlockBox.create(centre.add(-FALLBACK_RADIUS, -FALLBACK_HEIGHT, -FALLBACK_RADIUS), centre.add(FALLBACK_RADIUS, FALLBACK_HEIGHT, FALLBACK_RADIUS));
    }
}
