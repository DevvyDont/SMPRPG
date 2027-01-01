package xyz.devvydont.smprpg.entity;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.generator.structure.Structure;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import xyz.devvydont.smprpg.entity.base.CustomEntityInstance;
import xyz.devvydont.smprpg.entity.base.LeveledEntity;
import xyz.devvydont.smprpg.entity.bosses.BlazeBoss;
import xyz.devvydont.smprpg.entity.creatures.*;
import xyz.devvydont.smprpg.entity.farming.*;
import xyz.devvydont.smprpg.entity.fishing.*;
import xyz.devvydont.smprpg.entity.npc.ReforgeNPC;
import xyz.devvydont.smprpg.entity.slayer.illager.*;
import xyz.devvydont.smprpg.entity.slayer.shambling.*;
import xyz.devvydont.smprpg.entity.spawning.EntitySpawnCondition;
import xyz.devvydont.smprpg.entity.spawning.EntitySpawner;
import xyz.devvydont.smprpg.gui.base.IMenuDisplayable;
import xyz.devvydont.smprpg.services.EntityService;
import xyz.devvydont.smprpg.util.persistence.CustomStructures;
import xyz.devvydont.smprpg.util.persistence.KeyStore;

import java.lang.reflect.InvocationTargetException;
import java.util.function.BiFunction;

// Enums to use for the retrieval, storage, and statistics of "custom" entities.
public enum CustomEntityType implements IMenuDisplayable {

    // Mobs that spawn in castles.
    CASTLE_DWELLER(EntityType.ZOMBIE_VILLAGER, "Castle Dweller",
            15, 400, 40,
            CastleDweller::new,
            EntitySpawnCondition.ComplexSpawnCondition
                    .withConditions(
                            EntitySpawnCondition.StructureSpawnCondition
                                    .structure(CustomStructures.CASTLE_DWELLING)
                                    .withChance(1f)  // All zombie villagers spawn as dwellers in the structure
                    )
            ),

    UNDEAD_ARCHER(EntityType.SKELETON, "Undead Archer",
            15, 350, 25,
            UndeadArcher::new,
            EntitySpawnCondition.ComplexSpawnCondition
                    .withConditions(
                            EntitySpawnCondition.StructureSpawnCondition
                                    .structure(CustomStructures.CASTLE_DWELLING)
                                    .withChance(1f)  // All skeletons spawn as undead archers in the structure
                    )
            ),

    // Mobs that spawn in woodland mansions.
    MANSION_SPIDER(EntityType.SPIDER, "Mansion Spider",
            25, 800, 90,
            MansionSpider::new,
            EntitySpawnCondition.StructureSpawnCondition
                    .structure(Structure.MANSION)
                    .withChance(1.00f)),

    WOODLAND_EXILE(EntityType.PILLAGER, "Woodland Exile",
            25, 1_100, 120,
            WoodlandExile::new,
            EntitySpawnCondition.StructureSpawnCondition
                    .structure(Structure.MANSION)
                    .withChance(.35f)),

    WOODLAND_BERSERKER(EntityType.VINDICATOR, "Woodland Berserker",
            25, 950, 140,
            WoodlandExile::new,
            EntitySpawnCondition.StructureSpawnCondition
                    .structure(Structure.MANSION)
                    .withChance(.35f)),

    PALACE_THUG(EntityType.WITHER_SKELETON, "Palace Thug",
            25, 1_250, 115,
            PalaceThug::new,
            EntitySpawnCondition.StructureSpawnCondition
                    .structure(Structure.FORTRESS)
                    .withChance(.10f)),

    PHANTOM_THIEF(EntityType.STRAY, "Phantom Thief",
            25, 900, 70,
            PhantomThief::new,
            EntitySpawnCondition.StructureSpawnCondition
                    .structure(Structure.FORTRESS)
                    .withChance(.10f)),

    FIERY_SYLPH(EntityType.BLAZE, "Fiery Sylph",
            35, 2_200, 300,
            FierySylph::new,
            EntitySpawnCondition.StructureSpawnCondition
                    .structure(Structure.FORTRESS)
                    .withChance(.05f)),

    PHOENIX(EntityType.BLAZE, "Phoenix",
            40, 5_000, 450,
            CustomEntityInstance::new),

    INFERNAL_PHOENIX(EntityType.BLAZE, "Infernal Phoenix",
            40, 750_000, 600, BlazeBoss::new),

    FLYING_COW(EntityType.COW, "Flying Cow",
            25, 1_000, 10,
            FlyingCow::new,
            EntitySpawnCondition.DimensionSpawnCondition.dimension(KeyStore.DIM_AETHER).withChance(1.0f)),

    ZEPHYR(EntityType.GHAST, "Zephyr",
            25, 1_500, 10,
            Zephyr::new,
            EntitySpawnCondition.DimensionSpawnCondition.dimension(KeyStore.DIM_AETHER).withChance(1.0f)),

    // Wither skeletons that spawn on the end island
    WITHERED_SERAPH(EntityType.WITHER_SKELETON, "Withered Seraph",
            45, 6_000, 550,
            WitheredSeraph::new,
            EntitySpawnCondition.BiomeSpawnCondition.biome(Biome.THE_END).withChance(.15f)),

    // Golems that spawn on the end island
    PROTOCOL_SENTINEL(EntityType.IRON_GOLEM, "Protocol Sentinel",
            45, 7_500, 400,
            ProtocolSentinel::new,
            EntitySpawnCondition.BiomeSpawnCondition.biome(Biome.THE_END).withChance(.05f)),

    VOIDSPINNER(EntityType.SPIDER, "Voidspinner",
            55, 15_000, 1250, Voidspinner::new),

    VOIDLURKER(EntityType.SHULKER, "Voidlurker",
            55, 20_000, 1000, Voidlurker::new),

    // Water fishing creatures.
    MINNOW(EntityType.SILVERFISH, "Minnow",
            5, 500, 10, Minnow::new),
    CUTTLEFISH(EntityType.SQUID, "Cuttlefish",
            5, 500, 10, Cuttlefish::new),
    DROWNLING(EntityType.DROWNED, "Drownling",
            5, 500, 10, Drownling::new),
    SNAPPING_TURTLE(EntityType.TURTLE, "Snapping Turtle",
            10, 1_250, 25, SnappingTurtle::new),
    SHARK(EntityType.AXOLOTL, "Shark",
            15, 2_250, 45, Shark::new),
    SEA_HAG(EntityType.WITCH, "Sea Hag",
            20, 3_000, 65, SeaHag::new),
    SEA_BEAR(EntityType.POLAR_BEAR, "Sea Bear",
            30, 7_500, 150, SeaBear::new),
    SCUBA_DROWNED(EntityType.DROWNED, "Scuba Drowned",
            40, 20_000, 500, ScubaDrowned::new),

    // Water "boss"
    KRAKEN(EntityType.GUARDIAN, "Kraken",
            55, 15_000_000, 1500, Kraken::new),

    // Lava fishing creatures.
    CINDERLING(EntityType.MAGMA_CUBE, "Cinderling",
            20, 2_750, 50, Cinderling::new),

    IMP(EntityType.BLAZE, "Imp",
            25, 4_000, 80, Imp::new),

    GHOST_KRAKEN(EntityType.GHAST, "Ghost Kraken",
            30, 6_500, 300, GhostKraken::new),

    FIRE_GIANT(EntityType.IRON_GOLEM, "Fire Giant",
            40, 25_000, 600, FireGiant::new),

    FLAMING_SIREN(EntityType.BOGGED, "Flaming Siren",
            50, 50_000, 1_000, FlamingSiren::new),

    MAGMAPOTAMUS(EntityType.HOGLIN, "Magmapotamus",
            60, 125_000, 2_500, Magmapotamus::new),

    // Lava fishing "boss"
    TYPHON(EntityType.PHANTOM, "Typhon",
            90, 400_000_000, 30_000, Typhon::new),


    ECHO_RAY(EntityType.PHANTOM, "Echo Ray",
            40, 20_000, 500, EchoRay::new),

    CHORUS_SLUG(EntityType.ENDERMITE, "Chorus Slug",
            45, 35_000, 700, ChorusSlug::new),

    SPACE_PIG(EntityType.PIG, "Space Pig",
            50, 50_000, 1_000, SpacePig::new),

    END_CUBE(EntityType.SHULKER, "Ç̵̻͆͒Ǘ̷̾́͝B̶̄́̒̒Ẻ̷̹͓̋ ",
            75, 500_000, 12_500, EndCube::new),

    NIDHOGG(EntityType.PHANTOM, "Níðhöggr",
            100, 1_000_000_000, 90_000, Nidhogg::new),

    // Crop Critters
    MITE(EntityType.SPIDER, "Mite",
            20, 2_500, 50, Mite::new),

    EARTHWORM(EntityType.SILVERFISH, "Earthworm",
            20, 2_500, 50, Earthworm::new),

    OGRELING(EntityType.ZOMBIE, "Ogreling",
            20, 2_500, 50, Ogreling::new),

    CARROT_CANNIBAL(EntityType.RABBIT, "Carrot Cannibal",
            20, 2_500, 50, CarrotCannibal::new),

    MELON_MASHER(EntityType.ENDERMITE, "Melon Masher",
            20, 2_500, 50, MelonMasher::new),

    // Test Monsters
    TEST_ZOMBIE(EntityType.ZOMBIE, "Test Zombie",
            5, 120, 15,
            TestZombie::new),

    TEST_SKELETON(EntityType.SKELETON, "Test Skeleton", 5, 100, 10),

    // SLAYER

    // SHAMBLING ABOMINATION
    SHAMBLING_ABOMINATION_1(EntityType.ZOMBIE, "Shambling Abomination", 10, 1_000, 10, ShamblingAbominationBasic::new),
    SHAMBLING_ABOMINATION_2(EntityType.ZOMBIE, "Shambling Abomination", 20, 25_000, 50, ShamblingAbominationIntermediate::new),
    SHAMBLING_ABOMINATION_3(EntityType.ZOMBIE, "Shambling Abomination", 30, 300_000, 150, ShamblingAbominationAdvanced::new),
    SHAMBLING_ABOMINATION_4(EntityType.ZOMBIE, "Shambling Abomination", 40, 1_500_000, 500, ShamblingAbominationExpert::new),
    SHAMBLING_ABOMINATION_5(EntityType.ZOMBIE, "Shambling Abomination", 50, 10_000_000, 1_500, ShamblingAbominationBrutal::new),

    SINFUL_SHAMBLER(EntityType.ZOMBIE, "Sinful Shambler", 25, 20_000, 50, SinfulShambler::new),
    REMORSELESS_ABOMINATION(EntityType.ZOMBIE, "Remorseless Abomination", 32, 250_000, 250, RemorselessAbomination::new),
    WRETCHED_ABOMINATION(EntityType.ZOMBIE, "Wretched Abomination", 36, 500_000, 400, WretchedAbomination::new),
    SHAMBLING_MALFEASANT(EntityType.ZOMBIE, "Shambling Malfeasant", 42, 1_000_000, 800, ShamblingMalfeasant::new),
    REMORSEFUL_ABOMINATION(EntityType.ZOMBIE, "Remorseful Abomination", 48, 2_400_000, 1_200, RemorsefulAbomination::new),

    // ILLAGER WARLOCK
    ILLAGER_WARLOCK_1(EntityType.EVOKER, "Illager Warlock", 20, 10_000, 100, IllagerWarlockBasic::new),
    ILLAGER_WARLOCK_2(EntityType.EVOKER, "Illager Warlock", 30, 100_000, 200, IllagerWarlockIntermediate::new),
    ILLAGER_WARLOCK_3(EntityType.EVOKER, "Illager Warlock", 40, 600_000, 500, IllagerWarlockAdvanced::new),
    ILLAGER_WARLOCK_4(EntityType.EVOKER, "Illager Warlock", 50, 2_000_000, 1_000, IllagerWarlockExpert::new),
    ILLAGER_WARLOCK_5(EntityType.EVOKER, "Illager Warlock", 60, 7_500_000, 2_000, IllagerWarlockBrutal::new),

    ILLAGER_POPPET(EntityType.PILLAGER, "Illager Poppet", 35, 250_000, 0, IllagerPoppet::new),
    RAVAGER_FAMILIAR(EntityType.RAVAGER, "Ravager Familiar", 42, 250_000, 350, RavagerFamiliar::new),
    HEXED_VEX(EntityType.VEX, "Hexed Vex", 46, 250_000, 400, HexedVex::new),
    WARLOCK_APPRENTICE(EntityType.EVOKER, "Warlock Apprentice", 52, 250_000, 1250, WarlockApprentice::new),
    WARLOCK_SHADOW(EntityType.EVOKER, "Warlock Shadow", 58, 250_000, 1500, WarlockShadow::new),

    // NPCs
    REFORGE_NPC(EntityType.VILLAGER, "Tool Reforger", ReforgeNPC::new),

    // Spawner
    SPAWNER(EntityType.ITEM_DISPLAY, "Spawner", EntitySpawner.class)
    ;


    // The vanilla entity that this entity will display as and spawn as.
    public final EntityType Type;
    // The name of this entity
    public final String Name;
    // The "power level" that this entity is, affects default spawning level as well as base for scaling
    public final int Level;
    // The HP this entity will have when their level is at its base level
    public final int Hp;
    // The base damage this entity will do when their level is at its base level
    public final int Damage;
    public final EntitySpawnCondition SpawnCondition;

    // More of a compatibility thing for weird entities like spawners. Most entities shouldn't have this property.
    public  @Nullable Class<CustomEntityInstance<Entity>> rawClass = null;

    private final BiFunction<LivingEntity, CustomEntityType, LeveledEntity<?>> Factory;

    CustomEntityType(EntityType type, String name, int Level, int Hp, int Damage, BiFunction<LivingEntity, CustomEntityType, LeveledEntity<?>> factory, EntitySpawnCondition condition) {
        this.Type = type;
        this.Name = name;
        this.Level = Level;
        this.Hp = Hp;
        this.Damage = Damage;
        this.Factory = factory;
        this.SpawnCondition = condition;
    }

    CustomEntityType(EntityType type, String name, int Level, int Hp, int Damage, BiFunction<LivingEntity, CustomEntityType, LeveledEntity<?>> factory) {
        this(type, name, Level, Hp, Damage, factory, EntitySpawnCondition.ImpossibleSpawnCondition.create());
    }

    CustomEntityType(EntityType Type, String name, int Level, int Hp, int Damage) {
        this(Type, name, Level, Hp, Damage, CustomEntityInstance::new);
    }

    CustomEntityType(EntityType Type, String name, BiFunction<LivingEntity, CustomEntityType, LeveledEntity<?>> factory) {
        this(Type, name, 0, 999_999_999, 0, factory, EntitySpawnCondition.ImpossibleSpawnCondition.create());
    }

    CustomEntityType(EntityType entityType, String name, Class entitySpawnerClass) {
        this.Type = entityType;
        this.Name = name;
        this.Level = 0;
        this.Hp = 2_000_000_000;
        this.Damage = 0;
        this.Factory = null;
        this.SpawnCondition = EntitySpawnCondition.ImpossibleSpawnCondition.create();
        this.rawClass = entitySpawnerClass;
    }

    public LeveledEntity<?> create(LivingEntity entity) {
        return Factory.apply(entity, this);
    }

    /**
     * Creates an entity instance by using reflection since the LivingEntity factory is not available.
     * This is considered a pretty unsafe operation, so it should be used sparingly.
     * @param entity The entity to wrap over.
     * @return A wrapper instance.
     */
    public LeveledEntity<?> create(Entity entity) {
        if (this.rawClass == null)
            throw new IllegalStateException("Entity " + entity + " has no CustomEntityInstance class association. Are you using the right CustomEntityType constructor?");
        try {
            var constructor = this.rawClass.getConstructor(Entity.class, CustomEntityType.class);
            return constructor.newInstance(entity, this);
        } catch (InvocationTargetException | NoSuchMethodException | InstantiationException | IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Returns the key of the entity to store in the PDC
     *
     * @return
     */
    public String key() {
        return name().toLowerCase();
    }

    /**
     * Returns whether or not a given entity is of this custom entity type.
     *
     * @param entityService
     * @param entity
     * @return
     */
    public boolean isOfType(EntityService entityService, Entity entity) {
        return entity.getPersistentDataContainer().getOrDefault(EntityService.getClassNamespacedKey(), PersistentDataType.STRING, "").equals(key());
    }

    public EntityType getType() {
        return Type;
    }

    public String getName() {
        return Name;
    }

    public int getLevel() {
        return Level;
    }

    public int getHp() {
        return Hp;
    }

    public int getDamage() {
        return Damage;
    }

    public boolean testNaturalSpawn(Location location) {
        return SpawnCondition.test(location);
    }

    /**
     * Determine if an entity type is allowed to spawn from a custom entity spawner instance.
     *
     * @return
     */
    public boolean canBeSpawnerSpawned() {
        return switch (this) {
            case SPAWNER, TEST_SKELETON, TEST_ZOMBIE, REFORGE_NPC -> false;
            default -> true;
        };
    }

    @Override
    public @NotNull Material getDisplayMaterial() {
        return switch (this) {
            case REFORGE_NPC -> Material.ANVIL;
            case CASTLE_DWELLER -> Material.WOODEN_SHOVEL;
            case UNDEAD_ARCHER -> Material.BOW;
            case SPAWNER -> Material.BARRIER;
            case TEST_ZOMBIE -> Material.ROTTEN_FLESH;
            case TEST_SKELETON -> Material.BONE;
            case WITHERED_SERAPH -> Material.NETHERITE_HOE;
            case MANSION_SPIDER -> Material.STRING;
            case WOODLAND_EXILE -> Material.CROSSBOW;
            case WOODLAND_BERSERKER -> Material.IRON_AXE;
            case FIERY_SYLPH -> Material.BLAZE_ROD;
            case PALACE_THUG -> Material.DIAMOND_BLOCK;
            case INFERNAL_PHOENIX -> Material.BLAZE_POWDER;
            case PHOENIX -> Material.FIRE_CHARGE;
            case SNAPPING_TURTLE -> Material.TURTLE_SCUTE;
            case SEA_BEAR -> Material.SALMON;
            case MINNOW -> Material.COD;
            case CUTTLEFISH -> Material.INK_SAC;
            case DROWNLING -> Material.NAUTILUS_SHELL;
            case PROTOCOL_SENTINEL -> Material.IRON_INGOT;
            case PHANTOM_THIEF -> Material.STRAY_SPAWN_EGG;
            case CINDERLING -> Material.MAGMA_CREAM;
            case ECHO_RAY -> Material.PHANTOM_MEMBRANE;
            case SHARK -> Material.PRISMARINE_SHARD;
            case CHORUS_SLUG -> Material.ENDERMITE_SPAWN_EGG;
            case NIDHOGG -> Material.DRAGON_HEAD;
            case END_CUBE -> Material.SHULKER_BOX;
            case SPACE_PIG -> Material.PORKCHOP;
            case VOIDLURKER -> Material.SHULKER_SHELL;
            case VOIDSPINNER -> Material.STRING;
            case IMP -> Material.RED_DYE;
            case KRAKEN -> Material.TRIDENT;
            case TYPHON -> Material.BLAZE_SPAWN_EGG;
            case SEA_HAG -> Material.WITHER_SPAWN_EGG;
            case GHOST_KRAKEN -> Material.GHAST_SPAWN_EGG;
            case FIRE_GIANT -> Material.RESIN_BRICK;
            case MAGMAPOTAMUS -> Material.HOGLIN_SPAWN_EGG;
            case FLAMING_SIREN -> Material.BOGGED_SPAWN_EGG;
            case SCUBA_DROWNED -> Material.DROWNED_SPAWN_EGG;
            default -> Material.SKELETON_SKULL;
        };
    }

}
